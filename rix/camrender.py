#!/usr/bin/env python3
"""Adds "1st Person Camera Render" to RixLauncher2.

* Renderer tab (Settings -> Renderer): a "1st Person Camera Render" switch.
* In-game: the same switch in the Quick Settings side dialog.
* Effect: in first person and in the front ("2nd person") view only what the camera can see is
  rendered; entities, block entities, particles and chunk sections fully behind the camera are
  skipped. Normal third-person (behind) view stays unchanged. As the camera moves or turns, the
  newly visible area renders and what is no longer visible is skipped.
* The rendering culling lives in the Rix Client Fabric mod (1.21.11); this patch adds the
  launcher bridge that saves the switch and writes config/rix_camera_render.properties into the
  game directory so Rix Client applies it live (also while the game is running).

usage: camrender.py <aerix-source-dir>   (run after framegen.py)
"""
import os
import shutil
import sys

here = os.path.dirname(os.path.abspath(__file__))
src = os.path.abspath(sys.argv[1])
app = f'{src}/app_pojavlauncher'
main = f'{app}/src/main'
java = f'{main}/java/net/kdt/pojavlaunch'


def rd(p):
    return open(p, encoding='utf-8').read()


def wr(p, s):
    open(p, 'w', encoding='utf-8').write(s)


def sub1(p, old, new):
    s = rd(p)
    assert old in s, 'pattern missing in ' + p + ': ' + old[:90].replace('\n', '\\n')
    assert s.count(old) == 1, 'pattern not unique in ' + p + ': ' + old[:90].replace('\n', '\\n')
    wr(p, s.replace(old, new, 1))


# ---- 1. launcher bridge ----------------------------------------------------------------------
shutil.copy(f'{here}/RixCameraRender.java', f'{java}/game/RixCameraRender.java')

# ---- 2. apply the saved switch when the game starts (before launchGame) -----------------------
ga = f'{java}/game/GameActivity.java'
sub1(ga,
     '        File gamedir = instance.getGameDirectory();\n',
     '        File gamedir = instance.getGameDirectory();\n'
     '        // 1st Person Camera Render: remember the active game dir and apply the saved switch.\n'
     '        try { net.kdt.pojavlaunch.game.RixCameraRender.applySaved(this, gamedir); } catch (Throwable ignored) { }\n')

# ---- 3. Renderer tab: state + switch card ----------------------------------------------------
ss = f'{java}/aerix/ui/screens/SettingsScreen.kt'
sub1(ss,
     '    var frameGenEnabled by remember(revision) {\n'
     '        mutableStateOf(net.kdt.pojavlaunch.game.RixFrameGen.isEnabled(activity))\n'
     '    }\n',
     '    var frameGenEnabled by remember(revision) {\n'
     '        mutableStateOf(net.kdt.pojavlaunch.game.RixFrameGen.isEnabled(activity))\n'
     '    }\n'
     '    var camRenderEnabled by remember(revision) {\n'
     '        mutableStateOf(net.kdt.pojavlaunch.game.RixCameraRender.isEnabled(activity))\n'
     '    }\n')
sub1(ss,
     '                MiraiSwitchSettingsCard(\n'
     '                    position = CardPosition.Top,\n'
     '                    title = "DLSS 5 Frame Generation",\n',
     '                MiraiSwitchSettingsCard(\n'
     '                    position = CardPosition.Top,\n'
     '                    title = "1st Person Camera Render",\n'
     '                    summary = "In first-person and front (2nd person) view, only what the camera can see is rendered; things behind or outside the view are not drawn, so the device has less to render. As the camera moves or turns, the newly visible area renders and hidden things are skipped. Normal third-person view stays unchanged. Works with Rix Client (Fabric 1.21.11). Applies at once, also in game.",\n'
     '                    checked = camRenderEnabled,\n'
     '                    onCheckedChange = { isOn ->\n'
     '                        camRenderEnabled = isOn\n'
     '                        net.kdt.pojavlaunch.game.RixCameraRender.save(activity, isOn)\n'
     '                        Toast.makeText(activity, if (isOn) "1st Person Camera Render: ON" else "1st Person Camera Render: OFF", Toast.LENGTH_SHORT).show()\n'
     '                    }\n'
     '                )\n'
     '                MiraiSwitchSettingsCard(\n'
     '                    position = CardPosition.Middle,\n'
     '                    title = "DLSS 5 Frame Generation",\n')

# ---- 4. Quick Settings side dialog (in game) -------------------------------------------------
q = f'{java}/prefs/QuickSettingSideDialog.java'
sub1(q,
     '    private SwitchCompat mFrameGenSwitch;\n'
     '    private boolean mOriginalFrameGen;\n',
     '    private SwitchCompat mFrameGenSwitch;\n'
     '    private boolean mOriginalFrameGen;\n'
     '    private SwitchCompat mCamRenderSwitch;\n'
     '    private boolean mOriginalCamRender;\n')
sub1(q,
     '        mGestureSwitch = mDialogContent.findViewById(R.id.checkboxGesture);\n'
     '        mFrameGenSwitch = mDialogContent.findViewById(R.id.checkboxFrameGen);\n',
     '        mGestureSwitch = mDialogContent.findViewById(R.id.checkboxGesture);\n'
     '        mFrameGenSwitch = mDialogContent.findViewById(R.id.checkboxFrameGen);\n'
     '        mCamRenderSwitch = mDialogContent.findViewById(R.id.checkboxCamRender);\n')
sub1(q,
     '        mFrameGenSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {\n'
     '            net.kdt.pojavlaunch.game.RixFrameGen.save(mFrameGenSwitch.getContext(), isChecked);\n'
     '            android.widget.Toast.makeText(mFrameGenSwitch.getContext(),\n'
     '                    isChecked ? "DLSS 5 Frame Generation: ON" : "DLSS 5 Frame Generation: OFF",\n'
     '                    android.widget.Toast.LENGTH_SHORT).show();\n'
     '        });\n',
     '        mFrameGenSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {\n'
     '            net.kdt.pojavlaunch.game.RixFrameGen.save(mFrameGenSwitch.getContext(), isChecked);\n'
     '            android.widget.Toast.makeText(mFrameGenSwitch.getContext(),\n'
     '                    isChecked ? "DLSS 5 Frame Generation: ON" : "DLSS 5 Frame Generation: OFF",\n'
     '                    android.widget.Toast.LENGTH_SHORT).show();\n'
     '        });\n'
     '\n'
     '        // 1st Person Camera Render: camera-view only rendering in first/front view, live in game.\n'
     '        mOriginalCamRender = net.kdt.pojavlaunch.game.RixCameraRender.isEnabled(mCamRenderSwitch.getContext());\n'
     '        mCamRenderSwitch.setChecked(mOriginalCamRender);\n'
     '        mCamRenderSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {\n'
     '            net.kdt.pojavlaunch.game.RixCameraRender.save(mCamRenderSwitch.getContext(), isChecked);\n'
     '            android.widget.Toast.makeText(mCamRenderSwitch.getContext(),\n'
     '                    isChecked ? "1st Person Camera Render: ON" : "1st Person Camera Render: OFF",\n'
     '                    android.widget.Toast.LENGTH_SHORT).show();\n'
     '        });\n')
sub1(q,
     '        mGestureSwitch.setOnCheckedChangeListener(null);\n'
     '        mFrameGenSwitch.setOnCheckedChangeListener(null);\n',
     '        mGestureSwitch.setOnCheckedChangeListener(null);\n'
     '        mFrameGenSwitch.setOnCheckedChangeListener(null);\n'
     '        mCamRenderSwitch.setOnCheckedChangeListener(null);\n')
sub1(q,
     '            if (mFrameGenSwitch != null) {\n'
     '                mFrameGenSwitch.setChecked(mOriginalFrameGen);\n'
     '                net.kdt.pojavlaunch.game.RixFrameGen.save(mFrameGenSwitch.getContext(), mOriginalFrameGen);\n'
     '            }\n',
     '            if (mFrameGenSwitch != null) {\n'
     '                mFrameGenSwitch.setChecked(mOriginalFrameGen);\n'
     '                net.kdt.pojavlaunch.game.RixFrameGen.save(mFrameGenSwitch.getContext(), mOriginalFrameGen);\n'
     '            }\n'
     '            if (mCamRenderSwitch != null) {\n'
     '                mCamRenderSwitch.setChecked(mOriginalCamRender);\n'
     '                net.kdt.pojavlaunch.game.RixCameraRender.save(mCamRenderSwitch.getContext(), mOriginalCamRender);\n'
     '            }\n')

# ---- 5. Quick settings layout: the switch right under DLSS 5 Frame Generation ----------------
layout = f'{main}/res/layout/dialog_quick_setting.xml'
sub1(layout,
     '        app:layout_constraintStart_toStartOf="parent"\n'
     '        app:layout_constraintTop_toBottomOf="@id/checkboxGyroY"/>\n'
     '\n'
     '    <!-- Gyroscope sensitivity -->\n',
     '        app:layout_constraintStart_toStartOf="parent"\n'
     '        app:layout_constraintTop_toBottomOf="@id/checkboxGyroY"/>\n'
     '\n'
     '    <!-- 1st Person Camera Render (Rix): only camera-visible things render in first/front view -->\n'
     '    <androidx.appcompat.widget.SwitchCompat\n'
     '        android:id="@+id/checkboxCamRender"\n'
     '        android:layout_width="match_parent"\n'
     '        android:layout_height="@dimen/_36sdp"\n'
     '        android:text="@string/rix_camrender_title"\n'
     '\n'
     '        app:layout_constraintStart_toStartOf="parent"\n'
     '        app:layout_constraintTop_toBottomOf="@id/checkboxFrameGen"/>\n'
     '\n'
     '    <!-- Gyroscope sensitivity -->\n')
sub1(layout,
     '        app:layout_constraintTop_toBottomOf="@id/checkboxFrameGen" />\n',
     '        app:layout_constraintTop_toBottomOf="@id/checkboxCamRender" />\n')

# ---- 6. string resource ----------------------------------------------------------------------
wr(f'{main}/res/values/rix_camrender_strings.xml',
   '<?xml version="1.0" encoding="utf-8"?>\n'
   '<resources>\n'
   '    <string name="rix_camrender_title">1st Person Camera Render</string>\n'
   '</resources>\n')

# ---- final checks ----------------------------------------------------------------------------
assert '1st Person Camera Render' in rd(ss) and 'camRenderEnabled' in rd(ss)
assert 'checkboxCamRender' in rd(q) and 'checkboxCamRender' in rd(layout)
assert 'RixCameraRender' in rd(ga)
assert os.path.isfile(f'{java}/game/RixCameraRender.java')
print('1st Person Camera Render added: Renderer tab switch, in-game Quick Settings switch, Rix Client live bridge')
