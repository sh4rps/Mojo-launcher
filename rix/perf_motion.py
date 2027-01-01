#!/usr/bin/env python3
"""RixLauncher2: Forced 100 FPS+, recording lag fix,
and removal of all lightning lines (glow only, colour still follows the wallpaper).

Runs after fastclient_ui.py (and after framegen.py). usage: perf_motion.py <aerix-source-dir> <rix-dir>
"""
import os
import shutil
import sys

here = os.path.dirname(os.path.abspath(__file__))
src, rix = os.path.abspath(sys.argv[1]), os.path.abspath(sys.argv[2])
app = f'{src}/app_pojavlauncher'
main = f'{app}/src/main'
java = f'{main}/java/net/kdt/pojavlaunch'
jni = f'{main}/jni'
T = f'{java}/aerix/theme'


def rd(p):
    return open(p, encoding='utf-8').read()


def wr(p, s):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    open(p, 'w', encoding='utf-8').write(s)


def sub(p, old, new, count=1, must=True):
    s = rd(p)
    if old not in s:
        if must:
            raise SystemExit(f'PATCH FAILED: pattern missing in {p}: {old[:90]!r}')
        print('WARN missing in', os.path.basename(p), ':', old[:70])
        return False
    wr(p, s.replace(old, new, count) if count else s.replace(old, new))
    return True


# =====================================================================================
# 1. NO LIGHTNING LINES: static glow only (liquidGlass rim + coloured shadow).
# =====================================================================================
wr(f'{T}/RixElectric.kt', '''
/*
 * RixLauncher2 electric lighting: static neon glow only.
 */
package net.kdt.pojavlaunch.aerix.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

@Composable
fun Modifier.rixLightning(
    shape: Shape,
    color: Color = Color.Unspecified,
    intensity: Float = 1f,
    boltCount: Int = 2
): Modifier = this

@Composable
fun RixElectricField(modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
}
''')

# =====================================================================================
# 1b. SAME FASTCLIENT WINDOW FOR EVERY SECTION
# =====================================================================================
fh = f'{java}/aerix/ui/screens/FastClientHome.kt'
sub(fh,
    '''private fun FastClientSidebar(
    accent: Color,
    version: String,
    width: Dp,
    compact: Boolean,
    onHome: () -> Unit,''',
    '''private fun FastClientSidebar(
    accent: Color,
    version: String,
    width: Dp,
    compact: Boolean,
    selectedTab: Int = 0,
    onHome: () -> Unit,''')
for label, icon, cb, idx in [
    ('PLAY', 'aerix_ic_home_filled', 'onHome', 0),
    ('PROFILES', 'aerix_ic_person_outlined', 'onAccounts', 1),
    ('EXPLORE', 'aerix_ic_public', 'onExplore', 2),
    ('CHAT', 'aerix_ic_chat', 'onChat', 3),
    ('LOOKS', 'aerix_ic_style_outlined', 'onLooks', 4),
    ('SERVERS', 'aerix_ic_sports_esports_outlined', 'onServers', 5),
    ('STORE', 'aerix_ic_archive_filled', 'onStore', 6),
    ('SETTINGS', 'aerix_ic_settings_filled', 'onSettings', 7),
]:
    sub(fh,
        f'FastSideItem("{label}", R.drawable.{icon}, selected = ' + ('true' if idx == 0 else 'false') +
        f', accent = accent, compact = compact, onClick = {cb})',
        f'FastSideItem("{label}", R.drawable.{icon}, selected = selectedTab == {idx}' +
        f', accent = accent, compact = compact, onClick = {cb})')
wr(fh, rd(fh) + '''
@Composable
fun FastClientFrame(
    activity: FragmentActivity,
    section: LauncherSection,
    navigate: (LauncherSection) -> Unit,
    content: @Composable () -> Unit
) {
    if (section == LauncherSection.HOME) {
        content()
        return
    }
    LaunchedEffect(Unit) { PojavAccountBridge.ensureLoaded() }
    val account = PojavAccountBridge.current
    val accent = AerixSurface.electric
    val context = LocalContext.current
    val servers = remember { runCatching { SavedServers.load(context) }.getOrDefault(emptyList<SavedServer>()) }
    val version = runCatching { BuildConfig.VERSION_NAME }.getOrDefault("2.5")
    val selectedTab = when (section) {
        LauncherSection.QUICK_TOOLS, LauncherSection.INSTANCE_SELECTOR -> 0
        LauncherSection.ACCOUNTS, LauncherSection.AERIX_ACCOUNT, LauncherSection.ADD_ACCOUNT, LauncherSection.OFFLINE_ACCOUNT -> 1
        LauncherSection.DISCOVER, LauncherSection.DOWNLOADS -> 2
        LauncherSection.SOCIALS -> 3
        LauncherSection.CREATE_INSTANCE, LauncherSection.INSTANCE_EDITOR, LauncherSection.CONTENT -> 4
        LauncherSection.SERVERS -> 5
        LauncherSection.MODPACKS -> 6
        else -> 7
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp)) {
        val compact = maxHeight < 400.dp
        val narrow = maxWidth < 640.dp
        val sideWidth = if (narrow) 72.dp else 88.dp
        val rightWidth = if (narrow) 152.dp else 200.dp
        val topHeight = if (compact) 34.dp else 42.dp
        val windowShape = RoundedCornerShape(if (compact) 10.dp else 14.dp)
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlass(shape = windowShape, tint = accent, strength = 0.9f, elevation = 0.dp),
            shape = windowShape,
            color = Color(0xFF070D16).copy(alpha = 0.93f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.42f))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                FastClientTopBar(
                    account = account,
                    accent = accent,
                    compact = compact,
                    height = topHeight,
                    onBell = { navigate(LauncherSection.SOCIALS) },
                    onAccount = { navigate(LauncherSection.ACCOUNTS) },
                    onClient = { navigate(LauncherSection.AERIX_CLIENT) }
                )
                Row(modifier = Modifier.fillMaxSize()) {
                    FastClientSidebar(
                        accent = accent,
                        version = version,
                        width = sideWidth,
                        compact = compact,
                        selectedTab = selectedTab,
                        onHome = { navigate(LauncherSection.HOME) },
                        onAccounts = { navigate(LauncherSection.ACCOUNTS) },
                        onExplore = { navigate(LauncherSection.DISCOVER) },
                        onChat = { navigate(LauncherSection.SOCIALS) },
                        onLooks = { navigate(LauncherSection.ACCOUNTS) },
                        onServers = { navigate(LauncherSection.SERVERS) },
                        onStore = { navigate(LauncherSection.MODPACKS) },
                        onSettings = { navigate(LauncherSection.SETTINGS) }
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        content()
                    }
                    FastClientRightPanel(
                        accent = accent,
                        servers = servers,
                        version = version,
                        compact = compact,
                        width = rightWidth,
                        onFriends = { navigate(LauncherSection.SOCIALS) },
                        onServers = { navigate(LauncherSection.SERVERS) },
                        onNews = { navigate(LauncherSection.SETTINGS) },
                        onExplore = { navigate(LauncherSection.DISCOVER) },
                        onStore = { navigate(LauncherSection.MODPACKS) }
                    )
                }
            }
        }
    }
}
''')
ls = f'{java}/aerix/ui/AerixLauncherScreen.kt'
sub(ls,
    'import net.kdt.pojavlaunch.aerix.ui.screens.HomeScreen\n',
    'import net.kdt.pojavlaunch.aerix.ui.screens.FastClientFrame\n'
    'import net.kdt.pojavlaunch.aerix.ui.screens.HomeScreen\n')
sub(ls,
    '''            Row(modifier = Modifier.fillMaxSize()) {
                // Socials has its own navigation. The utility rail at the far right stays in the
                // shell for every destination.
                if (section != LauncherSection.SOCIALS && section != LauncherSection.HOME) {
                    AerixNavigationRail(
                        selectedSection = section,
                        onNavigate = navigate,
                        onCreateInstance = { AerixNav.navigate(LauncherSection.CREATE_INSTANCE) }
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {''',
    '''            FastClientFrame(activity = activity, section = section, navigate = navigate) {
                Box(modifier = Modifier.fillMaxSize()) {''')
sub(ls,
    '''                // Home carries its own FastClient-style sidebar and right panel; keep the utility
                // rail for the other destinations.
                if (section != LauncherSection.HOME) {
                    AerixHomeUtilityRail(
                        selectedSection = section,
                        onNavigate = navigate,
                        onOpenProfile = {
                            SocialsNavigation.requestMyProfile()
                            navigate(LauncherSection.SOCIALS)
                        },
                        onQuickTools = { navigate(LauncherSection.QUICK_TOOLS) },
                        onInstances = { navigate(LauncherSection.INSTANCE_SELECTOR) }
                    )
                }''', '')

# =====================================================================================
# 2. FORCED 100 FPS+
# =====================================================================================
wr(f'{java}/game/RixFpsBoost.kt', '''package net.kdt.pojavlaunch.game

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import net.kdt.pojavlaunch.aerix.client.ClientPerformanceSettings
import net.kdt.pojavlaunch.aerix.perf.AerixPerfTuner
import net.kdt.pojavlaunch.prefs.LauncherPreferences
import net.kdt.pojavlaunch.utils.DisplayRefreshMode

object RixFpsBoost {
    const val PREF_KEY = "rix_force_fps"

    private fun prefs(context: Context): SharedPreferences =
        LauncherPreferences.DEFAULT_PREF
            ?: context.getSharedPreferences("launcherpreferences", Context.MODE_PRIVATE)

    @JvmStatic
    fun isEnabled(context: Context?): Boolean {
        if (context == null) return false
        return try {
            prefs(context).getBoolean(PREF_KEY, false)
        } catch (t: Throwable) {
            false
        }
    }

    @JvmStatic
    fun save(context: Context?, enabled: Boolean) {
        if (context == null) return
        try {
            prefs(context).edit().putBoolean(PREF_KEY, enabled).apply()
        } catch (_: Throwable) { }
        if (enabled) applyPerformance(context)
    }

    @JvmStatic
    fun applyPerformance(context: Context) {
        try {
            prefs(context).edit()
                .putBoolean("bigCoreAffinity", true)
                .putBoolean("force_vsync", false)
                .putBoolean("requestMaxRefreshRate", true)
                .putBoolean(AerixPerfTuner.PREF_GC_MODE, "pause")
                .putBoolean(AerixPerfTuner.PREF_GAME_MODE, true)
                .putBoolean(AerixPerfTuner.PREF_SHADER_WARMUP, true)
                .putBoolean(AerixPerfTuner.PREF_PAUSE_BACKGROUND, true)
                .apply()
        } catch (_: Throwable) { }
        runCatching { LauncherPreferences.loadPreferences(context) }
        runCatching {
            ClientPerformanceSettings.init(context.applicationContext)
            ClientPerformanceSettings.set("enableVsync", "false")
            ClientPerformanceSettings.set("maxFps", "260")
        }
        if (context is Activity) {
            runCatching { DisplayRefreshMode.applyTo(context) }
        }
    }

    @JvmStatic
    fun applySaved(context: Context?) {
        if (context == null || !isEnabled(context)) return
        applyPerformance(context)
    }
}
''')

ss = f'{java}/aerix/ui/screens/SettingsScreen.kt'
sub(ss,
    '''    var frameGenEnabled by remember(revision) {
        mutableStateOf(net.kdt.pojavlaunch.game.RixFrameGen.isEnabled(activity))
    }
''',
    '''    var frameGenEnabled by remember(revision) {
        mutableStateOf(net.kdt.pojavlaunch.game.RixFrameGen.isEnabled(activity))
    }
    var forceFpsEnabled by remember(revision) {
        mutableStateOf(net.kdt.pojavlaunch.game.RixFpsBoost.isEnabled(activity))
    }
''')
sub(ss,
    '''                MiraiSwitchSettingsCard(
                    position = CardPosition.Top,
                    title = "DLSS 5 Frame Generation",''',
    '''                MiraiSwitchSettingsCard(
                    position = CardPosition.Top,
                    title = "Forced 100 FPS+",
                    summary = "Maximum performance mode: unlocks the FPS cap (maxFps 260) and turns VSync off, pins the game to the big CPU cores, uses the low-pause JVM GC, asks Android for the performance game mode and the fastest display refresh, and keeps shader caches warm.",
                    checked = forceFpsEnabled,
                    onCheckedChange = { isOn ->
                        forceFpsEnabled = isOn
                        net.kdt.pojavlaunch.game.RixFpsBoost.save(activity, isOn)
                        Toast.makeText(activity, if (isOn) "Forced 100 FPS+: ON" else "Forced 100 FPS+: OFF", Toast.LENGTH_SHORT).show()
                    }
                )
                MiraiSwitchSettingsCard(
                    position = CardPosition.Middle,
                    title = "DLSS 5 Frame Generation",''')

cps = f'{java}/aerix/client/ClientPerformanceSettings.kt'
sub(cps,
    '''    fun applyAtLaunch(gameDir: File, mcVersion: String) {
        val selected = ClientVersionOptions.translate(mcVersion, overrides.filterKeys { it in supportedKeys })''',
    '''    fun applyAtLaunch(gameDir: File, mcVersion: String) {
        val ctx = context
        val boost = ctx != null && runCatching {
            net.kdt.pojavlaunch.game.RixFpsBoost.isEnabled(ctx)
        }.getOrDefault(false)
        val effective = if (boost) {
            overrides + mapOf("enableVsync" to "false", "maxFps" to "260")
        } else {
            overrides
        }
        val selected = ClientVersionOptions.translate(mcVersion, effective.filterKeys { it in supportedKeys })''')
pt = f'{java}/aerix/perf/AerixPerfTuner.kt'
sub(pt,
    '''    fun gcModeInt(context: Context? = null): Int {
        val ctx = context ?: appContext ?: return 0
        return when (prefs(ctx).getString(PREF_GC_MODE, "auto")) {''',
    '''    fun gcModeInt(context: Context? = null): Int {
        val ctx = context ?: appContext ?: return 0
        if (prefs(ctx).getBoolean("rix_force_fps", false)) return 1
        return when (prefs(ctx).getString(PREF_GC_MODE, "auto")) {''')

# Game activity: apply saved FPS boost before game starts rendering.
ga = f'{java}/game/GameActivity.java'
sub(ga,
    '''        // DLSS 5 Frame Generation: apply the saved switch before the game starts rendering.
        try { net.kdt.pojavlaunch.game.RixFrameGen.applySaved(this); } catch (Throwable ignored) { }
''',
    '''        // DLSS 5 Frame Generation: apply the saved switch before the game starts rendering.
        try { net.kdt.pojavlaunch.game.RixFrameGen.applySaved(this); } catch (Throwable ignored) { }
        // Rix: Forced 100 FPS+ performance preferences.
        try { net.kdt.pojavlaunch.game.RixFpsBoost.applySaved(this); } catch (Throwable ignored) { }
''')

# =====================================================================================
# 3. SCREEN RECORDING LAG FIX
# =====================================================================================
rc = f'{java}/recording/RecorderController.kt'
sub(rc,
    '    private var controlsInRecording = prefs.getBoolean(WITH_CONTROLS, true)',
    '    private var controlsInRecording = prefs.getBoolean(WITH_CONTROLS, false)')
tee = f'{java}/recording/RecordingSurfaceTee.kt'
sub(tee,
    'val t = HandlerThread("AerixSurfaceTee", Process.THREAD_PRIORITY_DISPLAY).apply { start() }',
    'val t = HandlerThread("AerixSurfaceTee", Process.THREAD_PRIORITY_URGENT_DISPLAY).apply { start() }')
sub(tee,
    '''        if (!EGL14.eglMakeCurrent(eglDisplay, surf, surf, eglContext)) return
        val dims = IntArray(2)''',
    '''        if (!EGL14.eglMakeCurrent(eglDisplay, surf, surf, eglContext)) return
        EGL14.eglSwapInterval(eglDisplay, 0)
        val dims = IntArray(2)''')

# =====================================================================================
# 4. IN-GAME QUICK SETTINGS: Forced 100 FPS+ switch only (motion blur removed)
# =====================================================================================
q = f'{java}/prefs/QuickSettingSideDialog.java'
sub(q,
    '    private boolean mOriginalFrameGen;\n',
    '    private boolean mOriginalFrameGen;\n'
    '    private SwitchCompat mForceFpsSwitch;\n'
    '    private boolean mOriginalForceFps;\n')
sub(q,
    '        mFrameGenSwitch = mDialogContent.findViewById(R.id.checkboxFrameGen);\n',
    '        mFrameGenSwitch = mDialogContent.findViewById(R.id.checkboxFrameGen);\n'
    '        mForceFpsSwitch = mDialogContent.findViewById(R.id.checkboxForceFps);\n')
sub(q,
    '        mOriginalZoomStrength = PREF_ZOOM_FOV_SCALE;\n',
    '        mOriginalZoomStrength = PREF_ZOOM_FOV_SCALE;\n'
    '        mOriginalForceFps = net.kdt.pojavlaunch.game.RixFpsBoost.isEnabled(mDialogContent.getContext());\n')
sub(q,
    '''        updateGyroVisibility(mOriginalGyroEnabled);
        updateGestureVisibility(mOriginalGestureDisabled);
    }
''',
    '''        mForceFpsSwitch.setChecked(mOriginalForceFps);
        mForceFpsSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            net.kdt.pojavlaunch.game.RixFpsBoost.save(mForceFpsSwitch.getContext(), isChecked);
            android.widget.Toast.makeText(mForceFpsSwitch.getContext(),
                    isChecked ? "Forced 100 FPS+: ON (game options apply on next launch)"
                            : "Forced 100 FPS+: OFF",
                    android.widget.Toast.LENGTH_SHORT).show();
        });

        updateGyroVisibility(mOriginalGyroEnabled);
        updateGestureVisibility(mOriginalGestureDisabled);
    }
''')
sub(q,
    '        mFrameGenSwitch.setOnCheckedChangeListener(null);\n',
    '        mFrameGenSwitch.setOnCheckedChangeListener(null);\n'
    '        mForceFpsSwitch.setOnCheckedChangeListener(null);\n')
sub(q,
    '''            // The frame generation switch applies immediately, so Cancel has to undo it too.
            if (mFrameGenSwitch != null) {
                mFrameGenSwitch.setChecked(mOriginalFrameGen);
                net.kdt.pojavlaunch.game.RixFrameGen.save(mFrameGenSwitch.getContext(), mOriginalFrameGen);
            }

            onGyroStateChanged();''',
    '''            // The frame generation switch applies immediately, so Cancel has to undo it too.
            if (mFrameGenSwitch != null) {
                mFrameGenSwitch.setChecked(mOriginalFrameGen);
                net.kdt.pojavlaunch.game.RixFrameGen.save(mFrameGenSwitch.getContext(), mOriginalFrameGen);
            }
            if (mForceFpsSwitch != null) {
                net.kdt.pojavlaunch.game.RixFpsBoost.save(mForceFpsSwitch.getContext(), mOriginalForceFps);
            }

            onGyroStateChanged();''')

layout = f'{main}/res/layout/dialog_quick_setting.xml'
sub(layout,
    '</androidx.constraintlayout.widget.ConstraintLayout>',
    '''    <androidx.appcompat.widget.SwitchCompat
        android:id="@+id/checkboxForceFps"
        android:layout_width="match_parent"
        android:layout_height="@dimen/_36sdp"
        android:text="@string/rix_force_fps_title"
        app:layout_constraintStart_toStartOf="parent"
        app:layout_constraintTop_toBottomOf="@id/buttonTransparency_seekBar"/>

</androidx.constraintlayout.widget.ConstraintLayout>''')

wr(f'{main}/res/values/rix_perf_motion_strings.xml',
   '<?xml version="1.0" encoding="utf-8"?>\n'
   '<resources>\n'
   '    <string name="rix_force_fps_title">Forced 100 FPS+</string>\n'
   '</resources>\n')

# Remove the Java agent install block (motion blur camera engine) from GameRunner.
gr = f'{java}/utils/jre/GameRunner.java'
old_agent = '''            // Rix: install the Java agent that hooks the GUI renderer for world-only motion blur.
            try {
                java.io.File rixAgentDir = new java.io.File(Tools.DIR_DATA, "rix_camera_engine");
                rixAgentDir.mkdirs();
                java.io.File rixAgentJar = new java.io.File(rixAgentDir, "rix_camera_engine.jar");
                try (java.io.InputStream rixIn = activity.getAssets().open("components/rix_camera_engine/rix_camera_engine.jar");
                     java.io.FileOutputStream rixOut = new java.io.FileOutputStream(rixAgentJar)) {
                    byte[] rixBuf = new byte[8192];
                    int rixN;
                    while ((rixN = rixIn.read(rixBuf)) > 0) rixOut.write(rixBuf, 0, rixN);
                }
                if (rixAgentJar.isFile() && rixAgentJar.length() > 1024L) {
                    javaArgList.add("-javaagent:" + rixAgentJar.getAbsolutePath());
                }
            } catch (Throwable ignored) { }
            JavaRunner.nativeSetupExit(activity);
            JavaRunner.startJvm(runtime, javaArgList, launchClassPath, mainClass, launchArgs, launchMemoryMb);'''
new_agent = '''            JavaRunner.nativeSetupExit(activity);
            JavaRunner.startJvm(runtime, javaArgList, launchClassPath, mainClass, launchArgs, launchMemoryMb);'''
sub(gr, old_agent, new_agent, must=False)

assert 'RixFpsBoost' in rd(ss)
assert 'checkboxForceFps' in rd(layout)
print('RixLauncher2 Forced 100 FPS+, recording fix and glow-only lighting done (motion blur removed)')