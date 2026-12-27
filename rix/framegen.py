#!/usr/bin/env python3
"""Adds "DLSS 5 Frame Generation" to RixLauncher2.

* Renderer tab (Settings -> Renderer): a "DLSS 5 Frame Generation" switch at the top of the
  switch cards.
* In-game: the same switch in the Quick Settings side dialog that opens in the game.
* Engine: libaerix_framegen.so, linked into the bundled libglfw.so, hooks glfwSwapBuffers. It
  captures each real frame, estimates a dense optical flow to the previous frame on the GPU
  (small three-level Lucas-Kanade pyramid, half-float targets, both directions, 3x3-smoothed)
  and presents one motion-compensated in-between frame between two real frames. Soft
  round-trip and photometric confidence weights fall back to the exact current frame, so a
  generated frame is never blurred, smeared, torn or noisy; the real frame is always shown
  untouched first. An adaptive gate keeps the effect idle when the game already runs close to
  the display refresh rate, and the FPS counter counts the generated frames.

usage: framegen.py <aerix-source-dir>
"""
import os
import shutil
import sys

here = os.path.dirname(os.path.abspath(__file__))
src = os.path.abspath(sys.argv[1])
app = f'{src}/app_pojavlauncher'
main = f'{app}/src/main'
java = f'{main}/java/net/kdt/pojavlaunch'
jni = f'{main}/jni'
engine_src = f'{here}/framegen_src'


def rd(p):
    return open(p, encoding='utf-8').read()


def wr(p, s):
    open(p, 'w', encoding='utf-8').write(s)


def sub1(p, old, new):
    s = rd(p)
    assert old in s, 'pattern missing in ' + p + ': ' + old[:90].replace('\n', '\\n')
    assert s.count(old) == 1, 'pattern not unique in ' + p + ': ' + old[:90].replace('\n', '\\n')
    wr(p, s.replace(old, new, 1))


# ---- 1. native engine files + Java bridge ----------------------------------------------------
jni_fg = f'{jni}/framegen'
os.makedirs(jni_fg, exist_ok=True)
for name in ['framegen.h', 'framegen_internal.h', 'framegen_shaders.h', 'framegen.c', 'framegen_gl.c', 'framegen_jni.c']:
    shutil.copy(f'{engine_src}/{name}', f'{jni_fg}/{name}')
shutil.copy(f'{engine_src}/RixFrameGen.java', f'{java}/game/RixFrameGen.java')
shutil.copy(f'{engine_src}/glfw_frame_hook.c', f'{jni}/fps/glfw_frame_hook.c')

# ---- 2. CMake: build libaerix_framegen.so and link it into the bundled GLFW ----------------
cmake = f'{jni}/CMakeLists.txt'
sub1(cmake,
     'target_link_libraries(aerix_ltw_guard PRIVATE dl log)\n',
     'target_link_libraries(aerix_ltw_guard PRIVATE dl log)\n'
     'add_library(aerix_framegen SHARED framegen/framegen.c framegen/framegen_gl.c framegen/framegen_jni.c)\n'
     'set_target_properties(aerix_framegen PROPERTIES C_STANDARD 11 C_STANDARD_REQUIRED ON)\n'
     'target_link_libraries(aerix_framegen PRIVATE log)\n')
sub1(cmake,
     'target_link_libraries(glfw PRIVATE aerix_frame_counter aerix_ltw_guard)',
     'target_link_libraries(glfw PRIVATE aerix_frame_counter aerix_ltw_guard aerix_framegen)')
sub1(cmake,
     '    "${CMAKE_CURRENT_SOURCE_DIR}/fps"\n'
     '    "${CMAKE_CURRENT_SOURCE_DIR}/ltw_guard")\n',
     '    "${CMAKE_CURRENT_SOURCE_DIR}/fps"\n'
     '    "${CMAKE_CURRENT_SOURCE_DIR}/ltw_guard"\n'
     '    "${CMAKE_CURRENT_SOURCE_DIR}/framegen")\n')

# ---- 3. apply the saved switch when the game activity starts ---------------------------------
ga = f'{java}/game/GameActivity.java'
sub1(ga,
     '        LaunchDiagnostics.mark(this, "Game activity created");\n',
     '        LaunchDiagnostics.mark(this, "Game activity created");\n'
     '        // DLSS 5 Frame Generation: apply the saved switch before the game starts rendering.\n'
     '        try { net.kdt.pojavlaunch.game.RixFrameGen.applySaved(this); } catch (Throwable ignored) { }\n')

# ---- 4. Renderer tab: switch + state ---------------------------------------------------------
ss = f'{java}/aerix/ui/screens/SettingsScreen.kt'
sub1(ss,
     '    var vulkanRenderer by remember(revision) {\n'
     '        mutableStateOf(LauncherPreferences.DEFAULT_PREF.getBoolean("rix_vulkan_renderer", false))\n'
     '    }\n',
     '    var vulkanRenderer by remember(revision) {\n'
     '        mutableStateOf(LauncherPreferences.DEFAULT_PREF.getBoolean("rix_vulkan_renderer", false))\n'
     '    }\n'
     '    var frameGenEnabled by remember(revision) {\n'
     '        mutableStateOf(net.kdt.pojavlaunch.game.RixFrameGen.isEnabled(activity))\n'
     '    }\n')
sub1(ss,
     '                MiraiSwitchSettingsCard(\n'
     '                    position = CardPosition.Top,\n'
     '                    title = "Vulkan Renderer",\n',
     '                MiraiSwitchSettingsCard(\n'
     '                    position = CardPosition.Top,\n'
     '                    title = "DLSS 5 Frame Generation",\n'
     '                    summary = "Fake DLSS-style frame generation: puts one smooth, motion-tracked in-between frame between real frames, so 30 FPS feels like 60. Motion data is kept in high precision and smoothed, and uncertain pixels show the exact real frame, so frames stay sharp and clean. It stays idle when your FPS is already near the screen refresh rate, so high-FPS games are not slowed down. Works on OpenLTW and Vulkan. Applies at once, also in game.",\n'
     '                    checked = frameGenEnabled,\n'
     '                    onCheckedChange = { isOn ->\n'
     '                        frameGenEnabled = isOn\n'
     '                        net.kdt.pojavlaunch.game.RixFrameGen.save(activity, isOn)\n'
     '                        Toast.makeText(activity, if (isOn) "DLSS 5 Frame Generation: ON" else "DLSS 5 Frame Generation: OFF", Toast.LENGTH_SHORT).show()\n'
     '                    }\n'
     '                )\n'
     '                MiraiSwitchSettingsCard(\n'
     '                    position = CardPosition.Middle,\n'
     '                    title = "Vulkan Renderer",\n')

# ---- 5. Quick Settings side dialog (in game) -------------------------------------------------
q = f'{java}/prefs/QuickSettingSideDialog.java'
sub1(q,
     '    private SwitchCompat mGyroSwitch, mGyroXSwitch, mGyroYSwitch, mGestureSwitch;\n',
     '    private SwitchCompat mGyroSwitch, mGyroXSwitch, mGyroYSwitch, mGestureSwitch;\n'
     '    private SwitchCompat mFrameGenSwitch;\n'
     '    private boolean mOriginalFrameGen;\n')
sub1(q,
     '        mGestureSwitch = mDialogContent.findViewById(R.id.checkboxGesture);\n',
     '        mGestureSwitch = mDialogContent.findViewById(R.id.checkboxGesture);\n'
     '        mFrameGenSwitch = mDialogContent.findViewById(R.id.checkboxFrameGen);\n')
sub1(q,
     '        mGestureSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {\n'
     '            PREF_DISABLE_GESTURES = isChecked;\n'
     '            updateGestureVisibility(isChecked);\n'
     '            mEditor.putBoolean("disableGestures", isChecked);\n'
     '        });\n',
     '        mGestureSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {\n'
     '            PREF_DISABLE_GESTURES = isChecked;\n'
     '            updateGestureVisibility(isChecked);\n'
     '            mEditor.putBoolean("disableGestures", isChecked);\n'
     '        });\n'
     '\n'
     '        // DLSS 5 Frame Generation: takes effect at once, also while the game is running.\n'
     '        mOriginalFrameGen = net.kdt.pojavlaunch.game.RixFrameGen.isEnabled(mFrameGenSwitch.getContext());\n'
     '        mFrameGenSwitch.setChecked(mOriginalFrameGen);\n'
     '        mFrameGenSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {\n'
     '            net.kdt.pojavlaunch.game.RixFrameGen.save(mFrameGenSwitch.getContext(), isChecked);\n'
     '            android.widget.Toast.makeText(mFrameGenSwitch.getContext(),\n'
     '                    isChecked ? "DLSS 5 Frame Generation: ON" : "DLSS 5 Frame Generation: OFF",\n'
     '                    android.widget.Toast.LENGTH_SHORT).show();\n'
     '        });\n')
sub1(q,
     '        mGyroYSwitch.setOnCheckedChangeListener(null);\n'
     '        mGestureSwitch.setOnCheckedChangeListener(null);\n',
     '        mGyroYSwitch.setOnCheckedChangeListener(null);\n'
     '        mGestureSwitch.setOnCheckedChangeListener(null);\n'
     '        mFrameGenSwitch.setOnCheckedChangeListener(null);\n')
sub1(q,
     '            PREF_ZOOM_FOV_SCALE = mOriginalZoomStrength;\n'
     '\n'
     '            onGyroStateChanged();\n',
     '            PREF_ZOOM_FOV_SCALE = mOriginalZoomStrength;\n'
     '\n'
     '            // The frame generation switch applies immediately, so Cancel has to undo it too.\n'
     '            if (mFrameGenSwitch != null) {\n'
     '                mFrameGenSwitch.setChecked(mOriginalFrameGen);\n'
     '                net.kdt.pojavlaunch.game.RixFrameGen.save(mFrameGenSwitch.getContext(), mOriginalFrameGen);\n'
     '            }\n'
     '\n'
     '            onGyroStateChanged();\n')

# ---- 6. Quick settings layout: the switch right under the gyro switches -----------------------
layout = f'{main}/res/layout/dialog_quick_setting.xml'
sub1(layout,
     '        app:layout_constraintStart_toStartOf="parent"\n'
     '        app:layout_constraintTop_toBottomOf="@id/checkboxGyroX"/>\n'
     '\n'
     '    <!-- Gyroscope sensitivity -->\n'
     '    <TextView\n'
     '        android:id="@+id/editGyro_textView"\n',
     '        app:layout_constraintStart_toStartOf="parent"\n'
     '        app:layout_constraintTop_toBottomOf="@id/checkboxGyroX"/>\n'
     '\n'
     '    <!-- DLSS 5 Frame Generation (Rix): adds a motion-tracked frame between real frames -->\n'
     '    <androidx.appcompat.widget.SwitchCompat\n'
     '        android:id="@+id/checkboxFrameGen"\n'
     '        android:layout_width="match_parent"\n'
     '        android:layout_height="@dimen/_36sdp"\n'
     '        android:text="@string/rix_framegen_title"\n'
     '\n'
     '        app:layout_constraintStart_toStartOf="parent"\n'
     '        app:layout_constraintTop_toBottomOf="@id/checkboxGyroY"/>\n'
     '\n'
     '    <!-- Gyroscope sensitivity -->\n'
     '    <TextView\n'
     '        android:id="@+id/editGyro_textView"\n')
sub1(layout,
     '        app:layout_constraintTop_toBottomOf="@id/checkboxGyroY" />\n',
     '        app:layout_constraintTop_toBottomOf="@id/checkboxFrameGen" />\n')

# ---- 7. string resource ----------------------------------------------------------------------
wr(f'{main}/res/values/rix_framegen_strings.xml',
   '<?xml version="1.0" encoding="utf-8"?>\n'
   '<resources>\n'
   '    <string name="rix_framegen_title">DLSS 5 Frame Generation</string>\n'
   '</resources>\n')

# ---- final checks ----------------------------------------------------------------------------
assert 'aerix_framegen' in rd(cmake) and 'framegen/framegen_gl.c' in rd(cmake)
assert 'rix_fg_pre_swap' in rd(f'{jni}/fps/glfw_frame_hook.c')
assert 'DLSS 5 Frame Generation' in rd(ss) and 'frameGenEnabled' in rd(ss)
assert 'checkboxFrameGen' in rd(q) and 'checkboxFrameGen' in rd(layout)
assert 'RixFrameGen' in rd(ga)
assert os.path.isfile(f'{java}/game/RixFrameGen.java')
print('DLSS 5 Frame Generation added: Renderer tab switch, in-game Quick Settings switch, libaerix_framegen engine')
