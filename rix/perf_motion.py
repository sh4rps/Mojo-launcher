#!/usr/bin/env python3
"""RixLauncher2: Forced 100 FPS+, built-in Motion Blur (with strength slider), recording lag fix,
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
#    The wallpaper accent still drives the glow colour.
# =====================================================================================
wr(f'{T}/RixElectric.kt', '''
/*
 * RixLauncher2 electric lighting: static neon glow only.
 * The glow rim, inner sheen and coloured shadow live in liquidGlass and take their colour
 * from the current wallpaper accent. No lightning lines or arcs are drawn anywhere.
 */

package net.kdt.pojavlaunch.aerix.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/** Kept so existing call sites compile; draws nothing. */
@Composable
fun Modifier.rixLightning(
    shape: Shape,
    color: Color = Color.Unspecified,
    intensity: Float = 1f,
    boltCount: Int = 2
): Modifier = this

/** Kept for the launcher shell; no full-screen lightning lines are drawn. */
@Composable
fun RixElectricField(modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
}
''')

# =====================================================================================
# 1b. SAME FASTCLIENT WINDOW FOR EVERY SECTION
#     Reuse the home window's pieces in FastClientHome.kt and wrap every non-home page in it.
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
/** Same FastClient window frame as the home page, around every other section's page. */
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
    '''
                // Home carries its own FastClient-style sidebar and right panel; keep the utility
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
sub(ls,
    'import net.kdt.pojavlaunch.aerix.ui.screens.FastClientFrame\n',
    'import net.kdt.pojavlaunch.aerix.ui.screens.FastClientFrame\n', must=False)

# =====================================================================================
# 2. FORCED 100 FPS+ (Render tab + in-game Quick Settings)
# =====================================================================================
wr(f'{java}/game/RixFpsBoost.kt', '''package net.kdt.pojavlaunch.game

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import net.kdt.pojavlaunch.aerix.client.ClientPerformanceSettings
import net.kdt.pojavlaunch.aerix.perf.AerixPerfTuner
import net.kdt.pojavlaunch.prefs.LauncherPreferences
import net.kdt.pojavlaunch.utils.DisplayRefreshMode

/**
 * RixLauncher2 "Forced 100 FPS+" switch.
 *
 * When ON it unlocks Minecraft's own FPS cap (VSync off, maxFps 260), pins the game to the big
 * CPU cores, switches the JVM GC to the low-pause tier, asks Android for the performance game
 * mode, requests the fastest display refresh mode and keeps shader caches warm. These are the
 * same real mechanisms the Performance tab uses; the switch simply applies them together so a
 * low-RAM (4 GB) device gets the highest frame rate it can hold.
 */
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

    /** Writes the performance preferences that make the boost real, and applies what can change live. */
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

    /** Called by GameActivity before the window and renderer are set up. */
    @JvmStatic
    fun applySaved(context: Context?) {
        if (context == null || !isEnabled(context)) return
        applyPerformance(context)
    }
}
''')

# Renderer tab switch in SettingsScreen.kt (placed at the top, above DLSS 5 Frame Generation).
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
                    summary = "Maximum performance mode for every device, including 4 GB RAM phones: unlocks the FPS cap (maxFps 260) and turns VSync off, pins the game to the big CPU cores, uses the low-pause JVM GC, asks Android for the performance game mode and the fastest display refresh, and keeps shader caches warm. Applies on the next launch; also in the in-game Quick Settings.",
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

# Enforce the boost in the game's options at launch and in the JVM GC choice.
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
        // RixLauncher2: Forced 100 FPS+ always uses the low-pause GC tier.
        if (prefs(ctx).getBoolean("rix_force_fps", false)) return 1
        return when (prefs(ctx).getString(PREF_GC_MODE, "auto")) {''')

# =====================================================================================
# 3. BUILT-IN MOTION BLUR (native GL engine + Java controls)
# =====================================================================================
mb_java = f'{java}/game/RixMotionBlur.java'
mb_src = f'{here}/motionblur_src'
os.makedirs(f'{jni}/motionblur', exist_ok=True)
for name in ['motionblur.h', 'motionblur.c']:
    shutil.copy(f'{mb_src}/{name}', f'{jni}/motionblur/{name}')
wr(mb_java, '''package net.kdt.pojavlaunch.game;

import android.content.Context;
import android.content.SharedPreferences;

import net.kdt.pojavlaunch.prefs.LauncherPreferences;

/**
 * RixLauncher2 built-in Motion Blur (Quick Settings switch + strength slider).
 *
 * The effect itself runs in libaerix_motionblur.so (linked into the bundled libglfw.so, the
 * game's swap path): before each real buffer swap the previous frame is blended into the
 * current one. The game runs in the launcher's process, so changing the switch or the slider
 * takes effect immediately, also in the middle of a running game.
 */
public final class RixMotionBlur {
    public static final String PREF_KEY = "rix_motionblur_enabled";
    public static final String PREF_STRENGTH = "rix_motionblur_strength";
    public static final int DEFAULT_STRENGTH = 50;

    private static final boolean AVAILABLE;
    static {
        boolean loaded;
        try {
            System.loadLibrary("aerix_motionblur");
            loaded = true;
        } catch (Throwable t) {
            loaded = false;
        }
        AVAILABLE = loaded;
    }

    private RixMotionBlur() { }

    private static SharedPreferences prefs(Context context) {
        SharedPreferences prefs = LauncherPreferences.DEFAULT_PREF;
        if (prefs != null) return prefs;
        return context.getSharedPreferences("launcherpreferences", Context.MODE_PRIVATE);
    }

    public static boolean isAvailable() {
        return AVAILABLE;
    }

    public static boolean isEnabled(Context context) {
        if (context == null || !AVAILABLE) return false;
        try {
            return prefs(context).getBoolean(PREF_KEY, false);
        } catch (Throwable t) {
            return false;
        }
    }

    public static int strengthPercent(Context context) {
        if (context == null) return DEFAULT_STRENGTH;
        try {
            int value = prefs(context).getInt(PREF_STRENGTH, DEFAULT_STRENGTH);
            return Math.max(1, Math.min(100, value));
        } catch (Throwable t) {
            return DEFAULT_STRENGTH;
        }
    }

    /** Saves the switch and applies it at once; the strength slider is shown by Quick Settings. */
    public static void save(Context context, boolean enabled) {
        if (context == null) return;
        try {
            prefs(context).edit().putBoolean(PREF_KEY, enabled).apply();
        } catch (Throwable ignored) { }
        setStrength(strengthPercent(context) / 100f);
        setEnabled(enabled && AVAILABLE);
    }

    /** Saves the blur strength (1..100) and updates the running game at once. */
    public static void saveStrength(Context context, int percent) {
        if (context == null) return;
        int pct = Math.max(1, Math.min(100, percent));
        try {
            prefs(context).edit().putInt(PREF_STRENGTH, pct).apply();
        } catch (Throwable ignored) { }
        setStrength(pct / 100f);
        if (isEnabled(context)) setEnabled(true);
    }

    /** Applies the saved state; called by the game activity before the game starts rendering. */
    public static void applySaved(Context context) {
        if (context == null || !AVAILABLE) return;
        setStrength(strengthPercent(context) / 100f);
        setEnabled(isEnabled(context));
    }

    public static void setEnabled(boolean enabled) {
        if (!AVAILABLE) return;
        try {
            nativeSetEnabled(enabled);
        } catch (Throwable ignored) { }
    }

    public static void setStrength(float strength) {
        if (!AVAILABLE) return;
        try {
            nativeSetStrength(Math.max(0f, Math.min(1f, strength)));
        } catch (Throwable ignored) { }
    }

    public static boolean nativeEnabled() {
        if (!AVAILABLE) return false;
        try {
            return nativeIsEnabled();
        } catch (Throwable t) {
            return false;
        }
    }

    private static native void nativeSetEnabled(boolean enabled);
    private static native void nativeSetStrength(float strength);
    private static native boolean nativeIsEnabled();
}
''')

cmake = f'{jni}/CMakeLists.txt'
sub(cmake,
    'target_link_libraries(aerix_framegen PRIVATE log)\n',
    'target_link_libraries(aerix_framegen PRIVATE log)\n'
    'add_library(aerix_motionblur SHARED motionblur/motionblur.c)\n'
    'set_target_properties(aerix_motionblur PROPERTIES C_STANDARD 11 C_STANDARD_REQUIRED ON)\n'
    'target_link_libraries(aerix_motionblur PRIVATE log)\n')
sub(cmake,
    'target_link_libraries(glfw PRIVATE aerix_frame_counter aerix_ltw_guard aerix_framegen)',
    'target_link_libraries(glfw PRIVATE aerix_frame_counter aerix_ltw_guard aerix_framegen aerix_motionblur)')
sub(cmake,
    '    "${CMAKE_CURRENT_SOURCE_DIR}/framegen")\n',
    '    "${CMAKE_CURRENT_SOURCE_DIR}/framegen"\n'
    '    "${CMAKE_CURRENT_SOURCE_DIR}/motionblur")\n')

hook = f'{jni}/fps/glfw_frame_hook.c'
sub(hook, '#include "framegen.h"\n', '#include "framegen.h"\n#include "motionblur.h"\n')
sub(hook,
    '''    // DLSS 5 Frame Generation: capture this frame and estimate its motion before it is shown.
    if (hasContext && rix_fg_is_enabled()) {''',
    '''    // Rix motion blur: blend the previous frame into this one before it is presented.
    if (hasContext && rix_mb_is_enabled()) {
        rix_mb_pre_swap(window->android.width, window->android.height,
                        window->context.egl.handle, rix_framegen_resolve);
    }
    // DLSS 5 Frame Generation: capture this frame and estimate its motion before it is shown.
    if (hasContext && rix_fg_is_enabled()) {''')

# Game activity: apply both saved switches before the game starts rendering.
ga = f'{java}/game/GameActivity.java'
sub(ga,
    '''        // DLSS 5 Frame Generation: apply the saved switch before the game starts rendering.
        try { net.kdt.pojavlaunch.game.RixFrameGen.applySaved(this); } catch (Throwable ignored) { }
''',
    '''        // DLSS 5 Frame Generation: apply the saved switch before the game starts rendering.
        try { net.kdt.pojavlaunch.game.RixFrameGen.applySaved(this); } catch (Throwable ignored) { }
        // Rix: Forced 100 FPS+ performance preferences and built-in Motion Blur state.
        try { net.kdt.pojavlaunch.game.RixFpsBoost.applySaved(this); } catch (Throwable ignored) { }
        try { net.kdt.pojavlaunch.game.RixMotionBlur.applySaved(this); } catch (Throwable ignored) { }
''')

# Java agent: find the world render target before the GUI draws, so motion blur only touches the
# 3D world (camera) and never blurs the HUD, chat, text or menus.
gr = f'{java}/utils/jre/GameRunner.java'
sub(gr,
    '''            JavaRunner.nativeSetupExit(activity);
            JavaRunner.startJvm(runtime, javaArgList, launchClassPath, mainClass, launchArgs, launchMemoryMb);''',
    '''            // Rix: install the Java agent that hooks the GUI renderer for world-only motion blur.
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
            JavaRunner.startJvm(runtime, javaArgList, launchClassPath, mainClass, launchArgs, launchMemoryMb);''')

# =====================================================================================
# 4. IN-GAME QUICK SETTINGS: Forced 100 FPS+ switch, Motion Blur switch + strength slider
# =====================================================================================
q = f'{java}/prefs/QuickSettingSideDialog.java'
sub(q,
    '    private boolean mOriginalFrameGen;\n',
    '    private boolean mOriginalFrameGen;\n'
    '    private SwitchCompat mForceFpsSwitch, mMotionBlurSwitch;\n'
    '    private CustomSeekbar mMotionBlurBar;\n'
    '    private TextView mMotionBlurLabel, mMotionBlurText;\n'
    '    private boolean mOriginalForceFps, mOriginalMotionBlur;\n'
    '    private int mOriginalMotionBlurStrength;\n')
sub(q,
    '        mFrameGenSwitch = mDialogContent.findViewById(R.id.checkboxFrameGen);\n',
    '        mFrameGenSwitch = mDialogContent.findViewById(R.id.checkboxFrameGen);\n'
    '        mForceFpsSwitch = mDialogContent.findViewById(R.id.checkboxForceFps);\n'
    '        mMotionBlurSwitch = mDialogContent.findViewById(R.id.checkboxMotionBlur);\n'
    '        mMotionBlurBar = mDialogContent.findViewById(R.id.editMotionBlur_seekbar);\n'
    '        mMotionBlurLabel = mDialogContent.findViewById(R.id.editMotionBlur_textView);\n'
    '        mMotionBlurText = mDialogContent.findViewById(R.id.editMotionBlur_textView_percent);\n')
sub(q,
    '        mOriginalZoomStrength = PREF_ZOOM_FOV_SCALE;\n',
    '        mOriginalZoomStrength = PREF_ZOOM_FOV_SCALE;\n'
    '        mOriginalForceFps = net.kdt.pojavlaunch.game.RixFpsBoost.isEnabled(mDialogContent.getContext());\n'
    '        mOriginalMotionBlur = net.kdt.pojavlaunch.game.RixMotionBlur.isEnabled(mDialogContent.getContext());\n'
    '        mOriginalMotionBlurStrength = net.kdt.pojavlaunch.game.RixMotionBlur.strengthPercent(mDialogContent.getContext());\n')
sub(q,
    '''        updateGyroVisibility(mOriginalGyroEnabled);
        updateGestureVisibility(mOriginalGestureDisabled);
    }
''',
    '''        // Rix: Forced 100 FPS+ switch.
        mForceFpsSwitch.setChecked(mOriginalForceFps);
        mForceFpsSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            net.kdt.pojavlaunch.game.RixFpsBoost.save(mForceFpsSwitch.getContext(), isChecked);
            android.widget.Toast.makeText(mForceFpsSwitch.getContext(),
                    isChecked ? "Forced 100 FPS+: ON (game options apply on next launch)"
                            : "Forced 100 FPS+: OFF",
                    android.widget.Toast.LENGTH_SHORT).show();
        });

        // Rix: built-in Motion Blur (takes effect at once) with a strength slider below it.
        mMotionBlurSwitch.setChecked(mOriginalMotionBlur);
        mMotionBlurBar.setProgress(mOriginalMotionBlurStrength);
        setSeekTextPercent(mMotionBlurText, mOriginalMotionBlurStrength);
        mMotionBlurSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            net.kdt.pojavlaunch.game.RixMotionBlur.save(mMotionBlurSwitch.getContext(), isChecked);
            updateMotionBlurVisibility(isChecked);
        });
        mMotionBlurBar.setOnSeekBarChangeListener((SimpleSeekBarListener) (seekBar, progress, fromUser) -> {
            net.kdt.pojavlaunch.game.RixMotionBlur.saveStrength(mMotionBlurBar.getContext(), progress);
            setSeekTextPercent(mMotionBlurText, progress);
        });
        updateMotionBlurVisibility(mOriginalMotionBlur);

        updateGyroVisibility(mOriginalGyroEnabled);
        updateGestureVisibility(mOriginalGestureDisabled);
    }
''')
sub(q,
    '''    private void updateGestureVisibility(boolean isDisabled) {
        int visibility = isDisabled ? View.GONE : View.VISIBLE;
        mGestureDelayBar.setVisibility(visibility);
        mGestureDelayText.setVisibility(visibility);
        mGestureDelayDisplayText.setVisibility(visibility);
    }
''',
    '''    private void updateGestureVisibility(boolean isDisabled) {
        int visibility = isDisabled ? View.GONE : View.VISIBLE;
        mGestureDelayBar.setVisibility(visibility);
        mGestureDelayText.setVisibility(visibility);
        mGestureDelayDisplayText.setVisibility(visibility);
    }

    private void updateMotionBlurVisibility(boolean isEnabled) {
        int visibility = isEnabled ? View.VISIBLE : View.GONE;
        mMotionBlurLabel.setVisibility(visibility);
        mMotionBlurBar.setVisibility(visibility);
        mMotionBlurText.setVisibility(visibility);
    }
''')
sub(q,
    '        mFrameGenSwitch.setOnCheckedChangeListener(null);\n',
    '        mFrameGenSwitch.setOnCheckedChangeListener(null);\n'
    '        mForceFpsSwitch.setOnCheckedChangeListener(null);\n'
    '        mMotionBlurSwitch.setOnCheckedChangeListener(null);\n'
    '        mMotionBlurBar.setOnSeekBarChangeListener(null);\n')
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
            // The FPS boost and motion blur switches also apply at once, so Cancel undoes them.
            if (mMotionBlurSwitch != null) {
                net.kdt.pojavlaunch.game.RixMotionBlur.save(mMotionBlurSwitch.getContext(), mOriginalMotionBlur);
                net.kdt.pojavlaunch.game.RixMotionBlur.saveStrength(mMotionBlurSwitch.getContext(), mOriginalMotionBlurStrength);
                net.kdt.pojavlaunch.game.RixFpsBoost.save(mForceFpsSwitch.getContext(), mOriginalForceFps);
            }

            onGyroStateChanged();''')

layout = f'{main}/res/layout/dialog_quick_setting.xml'
sub(layout,
    '</androidx.constraintlayout.widget.ConstraintLayout>',
    '''    <!-- Rix: Forced 100 FPS+ switch -->
    <androidx.appcompat.widget.SwitchCompat
        android:id="@+id/checkboxForceFps"
        android:layout_width="match_parent"
        android:layout_height="@dimen/_36sdp"
        android:text="@string/rix_force_fps_title"

        app:layout_constraintStart_toStartOf="parent"
        app:layout_constraintTop_toBottomOf="@id/buttonTransparency_seekBar"/>

    <!-- Rix: built-in Motion Blur switch + strength slider shown below when it is on -->
    <androidx.appcompat.widget.SwitchCompat
        android:id="@+id/checkboxMotionBlur"
        android:layout_width="match_parent"
        android:layout_height="@dimen/_36sdp"
        android:text="@string/rix_motion_blur_title"

        app:layout_constraintStart_toStartOf="parent"
        app:layout_constraintTop_toBottomOf="@id/checkboxForceFps"/>

    <TextView
        android:id="@+id/editMotionBlur_textView"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginTop="@dimen/_5sdp"
        android:gravity="center"
        android:paddingEnd="5dp"
        android:text="@string/rix_motion_blur_strength"

        app:layout_constraintStart_toStartOf="parent"
        app:layout_constraintTop_toBottomOf="@id/checkboxMotionBlur" />

    <com.kdt.CustomSeekbar
        android:id="@+id/editMotionBlur_seekbar"
        android:layout_width="0dp"
        android:layout_height="@dimen/_36sdp"
        android:min="1"
        android:max="100"
        app:seekBarIncrement="1"

        app:layout_constraintEnd_toEndOf="parent"
        app:layout_constraintHorizontal_bias="0.538"
        app:layout_constraintStart_toStartOf="parent"
        app:layout_constraintTop_toBottomOf="@+id/editMotionBlur_textView" />

    <TextView
        android:id="@+id/editMotionBlur_textView_percent"
        android:layout_width="150dp"
        android:layout_height="0dp"
        android:gravity="end"
        tools:text="50%"

        app:layout_constraintBottom_toBottomOf="@id/editMotionBlur_textView"
        app:layout_constraintEnd_toEndOf="parent"
        app:layout_constraintTop_toTopOf="@id/editMotionBlur_textView" />

</androidx.constraintlayout.widget.ConstraintLayout>''')

wr(f'{main}/res/values/rix_perf_motion_strings.xml',
   '<?xml version="1.0" encoding="utf-8"?>\n'
   '<resources>\n'
   '    <string name="rix_force_fps_title">Forced 100 FPS+</string>\n'
   '    <string name="rix_motion_blur_title">Motion Blur</string>\n'
   '    <string name="rix_motion_blur_strength">Blur strength</string>\n'
   '</resources>\n')

# =====================================================================================
# 5. SCREEN RECORDING LAG FIX
#    Default to clean game-surface capture (no MediaProjection VirtualDisplay mirror, which
#    forces system GPU composition and drops game FPS) and give the surface tee thread the
#    highest display priority with a non-blocking display swap.
# =====================================================================================
rc = f'{java}/recording/RecorderController.kt'
sub(rc,
    '    private var controlsInRecording = prefs.getBoolean(WITH_CONTROLS, true)',
    '    // Rix: clean game-surface capture by default; it avoids the laggy VirtualDisplay mirror.\n'
    '    private var controlsInRecording = prefs.getBoolean(WITH_CONTROLS, false)')
tee = f'{java}/recording/RecordingSurfaceTee.kt'
sub(tee,
    'val t = HandlerThread("AerixSurfaceTee", Process.THREAD_PRIORITY_DISPLAY).apply { start() }',
    'val t = HandlerThread("AerixSurfaceTee", Process.THREAD_PRIORITY_URGENT_DISPLAY).apply { start() }')
sub(tee,
    '''        if (!EGL14.eglMakeCurrent(eglDisplay, surf, surf, eglContext)) return
        val dims = IntArray(2)''',
    '''        if (!EGL14.eglMakeCurrent(eglDisplay, surf, surf, eglContext)) return
        // Rix: never block the tee thread on the display's VSync while recording.
        EGL14.eglSwapInterval(eglDisplay, 0)
        val dims = IntArray(2)''')

# ---- final checks -------------------------------------------------------------------
assert 'rix_mb_pre_swap' in rd(hook) and 'aerix_motionblur' in rd(cmake)
assert 'rix_camera_engine.jar' in rd(gr) and '-javaagent:' in rd(gr)
assert 'checkboxMotionBlur' in rd(layout) and 'checkboxForceFps' in rd(layout)
assert 'RixFpsBoost' in rd(ss) and 'RixMotionBlur' in rd(q)
assert 'rixLightning' in rd(f'{T}/RixElectric.kt')
assert 'drawRixBolts' not in rd(f'{T}/RixElectric.kt')
print('RixLauncher2 Forced 100 FPS+, Motion Blur, recording fix and glow-only lighting done')
