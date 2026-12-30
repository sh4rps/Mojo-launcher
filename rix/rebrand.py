#!/usr/bin/env python3
"""Rebrands the Aerix Launcher source (LGPL-3.0, github.com/entitybrian69-bit/Aerix-launcher) as RixLauncher.
usage: rebrand.py <aerix-source-dir> <rix-dir>"""
import os, re, sys, shutil
src, rix = os.path.abspath(sys.argv[1]), os.path.abspath(sys.argv[2])
app = f'{src}/app_pojavlauncher'; main = f'{app}/src/main'
def rd(p): return open(p, encoding='utf-8').read()
def wr(p, s): open(p, 'w', encoding='utf-8').write(s)
def sub1(p, old, new, count=1):
    s = rd(p)
    if old not in s: print('WARN pattern missing in', p, ':', old[:60]); return
    wr(p, s.replace(old, new, count) if count else s.replace(old, new))

# ---- 0. trim: no Contribution entry, no Aerix client (Fast client stays), no Aetherium card -------------------
A = f'{main}/java/net/kdt/pojavlaunch/aerix/ui'
p = f'{A}/AerixNavigationRail.kt'; s0 = rd(p)
s1 = re.sub(r'\n\s*RailIconItem\(R\.drawable\.aerix_ic_group_outlined, stringResource\(R\.string\.aerix_nav_contribution\),.*?onNavigate\(LauncherSection\.CONTRIBUTION\) \}\n', '\n', s0, flags=re.S)
print('contribution removed' if s1 != s0 else 'WARN contribution not found'); wr(p, s1)
p = f'{A}/screens/ClientHubScreen.kt'; s0 = rd(p)
s1 = s0.replace('photo = R.drawable.client_owner_sahil,\n                            label = "Aerix client",', 'photo = R.drawable.rix_client_card,\n                            label = "Rix Client",')
assert s1 != s0, 'client card not found'
shutil.copy(f'{rix}/rix_mark.png', f'{main}/res/drawable-nodpi/rix_client_card.png')
print('Rix Client card kept (R logo)'); wr(p, s1)
p = f'{A}/screens/SettingsScreen.kt'; s0 = rd(p)
s1 = re.sub(r'\n\s*// Group 5: the Aetherium mod\..*?onClick = \{ AerixNav\.navigate\(LauncherSection\.DISCOVER\) \}\s*\)\s*\}\s*\}\n', '\n', s0, count=1, flags=re.S)
print('aetherium card removed' if s1 != s0 else 'WARN aetherium card not found'); wr(p, s1)
sub_ok = rd(f'{A}/AerixNavigationRail.kt').replace('R.drawable.aerix_ic_client_crystal, "Aerix Client"', 'R.drawable.aerix_ic_client_crystal, "Clients"'); wr(f'{A}/AerixNavigationRail.kt', sub_ok)
# own intro video (the original shows another launcher's logo)
os.makedirs(f'{main}/res/raw', exist_ok=True)
for f in os.listdir(f'{rix}/raw'): shutil.copy(f'{rix}/raw/{f}', f'{main}/res/raw/{f}')

# ---- 1. user-visible text -------------------------------------------------------------------------
def brand(t):
    t = t.replace('Aerix Launcher', 'RixLauncher').replace('AerixLauncher', 'RixLauncher').replace('Aerix launcher', 'RixLauncher')
    return re.sub(r'\bAerix\b(?![-/_]|\.[A-Za-z])', 'Rix', t)
def protected(t): return 'http' in t or 'github' in t or '@' in t
LIT = re.compile(r'"(?:[^"\\\n]|\\.)*"')
n = 0
for root, _, files in os.walk(f'{main}/java'):
    for f in files:
        if not f.endswith(('.java', '.kt')): continue
        p = os.path.join(root, f); s = rd(p)
        def lit(m):
            t = m.group(0)
            if 'Aerix' not in t or protected(t): return t
            return brand(t)
        s2 = LIT.sub(lit, s)
        if s2 != s: wr(p, s2); n += 1
print('string literals rebranded in', n, 'files')
n = 0
for d in os.listdir(f'{main}/res'):
    if not d.startswith('values'): continue
    for f in os.listdir(f'{main}/res/{d}'):
        if not f.endswith('.xml'): continue
        p = f'{main}/res/{d}/{f}'; lines = rd(p).split('\n'); ch = False
        for i, l in enumerate(lines):
            if 'Aerix' in l and not protected(l) and 'name="aerix' not in l.split('>')[0] or ('Aerix' in l and not protected(l)):
                nl = brand(l)
                if nl != l: lines[i] = nl; ch = True
        if ch: wr(p, '\n'.join(lines)); n += 1
print('values files rebranded:', n)

# ---- 2. package id + labels + size -----------------------------------------------------------------
NEW_ID = 'dev.robin.rixlauncher'
for p in [f'{app}/build.gradle', f'{main}/AndroidManifest.xml', f'{main}/java/net/kdt/pojavlaunch/tasks/DataMigrationPolicy.java',
          f'{main}/java/net/kdt/pojavlaunch/LauncherActivity.java']:
    wr(p, rd(p).replace('net.al.aerixlauncher', NEW_ID))
g = rd(f'{app}/build.gradle')
g = g.replace('Aerix Launcher', 'RixLauncher')
# release: own key, arm64 only, English + Hindi only (smaller APK)
g = g.replace('signingConfig signingConfigs.aerixRelease', 'signingConfig signingConfigs.rixKey')
g = g.replace('    signingConfigs {\n', '''    signingConfigs {
        rixKey {
            storeFile file("rix.jks")
            storePassword "rixlauncher123"
            keyAlias "rix"
            keyPassword "rixlauncher123"
        }
''', 1)
g = g.replace('        multiDexEnabled false //important', '''        multiDexEnabled false //important
        ndk { abiFilters "arm64-v8a" }
        resourceConfigurations += ["en", "hi"]''', 1)
wr(f'{app}/build.gradle', g)
shutil.copy(f'{rix}/rix.jks', f'{app}/rix.jks')

# ---- 3. icon ----------------------------------------------------------------------------------------
for f in ['ic_aerix_adaptive_foreground.xml', 'ic_aerix_adaptive_monochrome.xml']:
    p = f'{main}/res/drawable/{f}'
    if os.path.exists(p): os.remove(p)
for d in os.listdir(f'{rix}/res'):
    os.makedirs(f'{main}/res/{d}', exist_ok=True)
    for f in os.listdir(f'{rix}/res/{d}'):
        shutil.copy(f'{rix}/res/{d}/{f}', f'{main}/res/{d}/{f}')
for f in ['aerix-logo.png', 'aerix-launcher-logo.png']:
    if os.path.exists(f'{src}/assets/{f}'): shutil.copy(f'{rix}/logo-preview.png', f'{src}/assets/{f}')

# ---- 4. game folder: /storage/emulated/0/games/RixLauncher (needs "All files access") ------------------
t = f'{main}/java/net/kdt/pojavlaunch/Tools.java'
s = rd(t).replace('games/PojavLauncher', 'games/RixLauncher')
s = s.replace('''    private static @Nullable File getPojavStorageRoot(Context ctx) {
''', '''    private static @Nullable File getPojavStorageRoot(Context ctx) {
        if (SDK_INT >= 30 && Environment.isExternalStorageManager()) {
            File rixRoot = new File(Environment.getExternalStorageDirectory(), "games/RixLauncher");
            if (isWritableStorageRoot(rixRoot)) return rixRoot;
        }
''', 1)
wr(t, s)
m = f'{main}/AndroidManifest.xml'
sub1(m, '<uses-permission android:name="android.permission.INTERNET" />', '<uses-permission android:name="android.permission.INTERNET" />\n    <uses-permission android:name="android.permission.MANAGE_EXTERNAL_STORAGE" tools:ignore="ScopedStorage" />')
la = f'{main}/java/net/kdt/pojavlaunch/LauncherActivity.java'
sub1(la, '        Tools.ensureStorageConstants(getApplicationContext());\n', '''        if (Build.VERSION.SDK_INT >= 30 && !android.os.Environment.isExternalStorageManager()) {
            // RixLauncher keeps its files in the "games/RixLauncher" folder of internal storage, which needs "All files access".
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                try { startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); } catch (Exception ignored) { }
            }
            android.widget.Toast.makeText(this, "Allow \\"All files access\\", then reopen RixLauncher: your games folder is games/RixLauncher", android.widget.Toast.LENGTH_LONG).show();
        }
        Tools.ensureStorageConstants(getApplicationContext());
''')
print('rebrand done')

# ---- 5. quick settings mouse speed must take effect immediately, in the game and on in-game menus ----------
q = f'{main}/java/net/kdt/pojavlaunch/prefs/QuickSettingSideDialog.java'
sub1(q, '            PREF_GAME_MOUSE_SENSITIVITY = progress / 100f;\n            mEditor.putInt("gameMouseSensitivity", progress);',
        '            PREF_GAME_MOUSE_SENSITIVITY = progress / 100f;\n            PREF_MOUSESPEED = progress / 100f; // the pointer on inventory/menus uses this one\n            mEditor.putInt("gameMouseSensitivity", progress);\n            mEditor.putInt("mousespeed", progress);')
sub1(q, '        mOriginalMouseSpeed = PREF_GAME_MOUSE_SENSITIVITY;', '        mOriginalMouseSpeed = PREF_GAME_MOUSE_SENSITIVITY;\n        mOriginalCursorSpeed = PREF_MOUSESPEED;')
sub1(q, '    private float mOriginalGyroSensitivity, mOriginalMouseSpeed, mOriginalResolution;', '    private float mOriginalGyroSensitivity, mOriginalMouseSpeed, mOriginalResolution, mOriginalCursorSpeed;')
sub1(q, '            PREF_GAME_MOUSE_SENSITIVITY = mOriginalMouseSpeed;', '            PREF_GAME_MOUSE_SENSITIVITY = mOriginalMouseSpeed;\n            PREF_MOUSESPEED = mOriginalCursorSpeed;')

# ---- 6. notification icon = white "R", no rocket (Team Aerix) entry, no Music, Discord "Playing RixLauncher" ---------
shutil.copy(f'{rix}/notif_icon.png', f'{main}/res/drawable-nodpi/notif_icon.png')

nav = f'{main}/java/net/kdt/pojavlaunch/aerix/ui/AerixNavigationRail.kt'
s = rd(nav)
import re as _re
s, n1 = _re.subn(r'\n\s*RailIconItem\(R\.drawable\.aerix_ic_rocket_launch_filled, "Our other new releases",[^\n]*\n[^\n]*OTHER_RELEASES\) \}', '', s)
s, n2 = _re.subn(r'\n\s*RailIconItem\(R\.drawable\.aerix_ic_music_note, "Music\'s",\n[^\n]*\n[^\n]*MUSICS\) \}\)', '', s)
s, n3 = _re.subn(r'\n\s*RailIconItem\(\n\s*R\.drawable\.aerix_ic_music_note,\n\s*"Music\'s",\n[^\n]*\n\s*\) \{ onNavigate\(LauncherSection\.MUSICS\) \}', '', s)
print('rail removed', n1, n2, n3)
assert n1 == 1 and n2 == 1 and n3 == 1
wr(nav, s)

dp = f'{main}/java/net/kdt/pojavlaunch/aerix/discord/AerixDiscordPresence.kt'
_appid = open(f'{rix}/discord_app_id.txt').read().strip() if os.path.exists(f'{rix}/discord_app_id.txt') else ''
if _appid.isdigit():
    sub1(dp, 'const val DEFAULT_APPLICATION_ID = "1563812135744839771"', f'const val DEFAULT_APPLICATION_ID = "{_appid}"')
ap = f'{main}/java/net/kdt/pojavlaunch/aerix/bridge/AerixPreferences.kt'
s = rd(ap).replace('var discordGameProfileMode by mutableStateOf(true)', 'var discordGameProfileMode by mutableStateOf(false)')
s = s.replace('p.getBoolean(KEY_DISCORD_GAME_PROFILE_MODE, true)', 'p.getBoolean(KEY_DISCORD_GAME_PROFILE_MODE, false)')
wr(ap, s)

# ---- 7. in-launcher logos (above Home icon, About, Discord card) + "Built by Robin" ---------------------------
for _n in ['ic_aerix_mark.png', 'aerix_logo.png']:
    shutil.copy(f'{rix}/rix_mark.png', f'{main}/res/drawable-nodpi/{_n}')
sub1(nav, 'text = "AERIX"', 'text = "RIX"')
sub1(f'{main}/java/net/kdt/pojavlaunch/aerix/ui/screens/SettingsScreen.kt', 'Built by entitybrian"', 'Built by Robin"')

# ---- 8. About page, Discord "coming soon", own update channel (GitHub release "rixlauncher" of sh4rps/Mojo-launcher) ----
ss = f'{main}/java/net/kdt/pojavlaunch/aerix/ui/screens/SettingsScreen.kt'
s = rd(ss)
s, n = re.subn(r'\n\s*AboutRowCard\(\s*iconRes = R\.drawable\.aerix_img_avatar_entitybrian,.*?\n                    \)\n', '\n', s, count=1, flags=re.S)
assert n == 1, 'owner card'
s = s.replace('"https://github.com/entitybrian69-bit/Aerix-launcher")\n                            }\n                            AboutPillButton("Discord", accent) {\n                                PojavNavigator.openDiscord(activity)',
              '"https://github.com/sh4rps/Mojo-launcher/releases/tag/rixlauncher")\n                            }\n                            AboutPillButton("Discord", accent) {\n                                android.widget.Toast.makeText(activity, "Discord: coming soon", android.widget.Toast.LENGTH_SHORT).show()')
assert 'Discord: coming soon' in s and 'sh4rps/Mojo-launcher/releases/tag/rixlauncher' in s
wr(ss, s)

B = f'{main}/java/net/kdt/pojavlaunch/aerix/bridge'
up = f'{B}/LauncherUpdater.kt'
sub1(up, 'https://api.github.com/repos/entitybrian69-bit/Aerix-launcher/releases/latest', 'https://api.github.com/repos/sh4rps/Mojo-launcher/releases/tags/rixlauncher')
s = rd(up).replace('github.com/entitybrian69-bit/Aerix-launcher/releases/latest', 'github.com/sh4rps/Mojo-launcher/releases/tag/rixlauncher')
s = s.replace('LauncherUpdatePolicy.versionMatchesTag(next.versionName, update.tag)', 'LauncherUpdatePolicy.versionMatchesTag(next.versionName, "${update.version.major}.${update.version.minor}.${update.version.patch}")')
wr(up, s)
pol = f'{B}/LauncherUpdatePolicy.kt'
s = rd(pol)
s = s.replace('uri.path.startsWith("/entitybrian69-bit/Aerix-launcher/releases/download/")', 'uri.path.startsWith("/sh4rps/Mojo-launcher/releases/download/")')
s = s.replace('''        require(Regex("^v?\\\\d+\\\\.\\\\d+\\\\.\\\\d+$").matches(tag)) { "Unsupported stable version tag" }
        val version = LauncherVersion.parse(tag) ?: error("Release has an unsupported version tag")''',
'''        val notesText = root.get("body")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
        val version = Regex("rix-version: (\\\\d+\\\\.\\\\d+\\\\.\\\\d+)").find(notesText)?.groupValues?.get(1)?.let { LauncherVersion.parse(it) } ?: error("Release has no version")''')
s = s.replace('''        val selected = candidateNames(tag, noRuntime, abi)
            .asSequence()
            .mapNotNull { name -> assets.firstOrNull { it.get("name").asString == name } }
            .firstOrNull()
            ?: error("This release has no APK for your launcher edition")''', '''        val selected = assets.firstOrNull { it.get("name").asString == "RixLauncher.apk" } ?: error("This release has no APK")''')
s = s.replace('URI(url).path == "/entitybrian69-bit/Aerix-launcher/releases/download/$tag/', 'URI(url).path == "/sh4rps/Mojo-launcher/releases/download/$tag/')
wr(pol, s)
assert 'rix-version' in s and 'RixLauncher.apk' in s and 'sh4rps/Mojo-launcher/releases/download/$tag' in s

# every CI build gets a higher version (2.5.N), which is what the update check compares
run = min(int(os.environ.get('GITHUB_RUN_NUMBER', '1')), 99)
vp = f'{src}/version.properties'
s = rd(vp); print(s)
wr(vp, re.sub(r'versionName\s*=\s*\d+\.\d+\.\d+', f'versionName=2.5.{run}', s))
print('rix version 2.5.%d' % run)

# ---- 9. remove the old (PREMIUM) dashboard UI and its Old/New switch: always the character-stage Home -------------
hs = f'{main}/java/net/kdt/pojavlaunch/aerix/ui/screens/HomeScreen.kt'
sub1(hs, 'if (AerixPreferences.uiStyle == AerixLauncherUiStyle.PREMIUM) {', 'if (false) {')
sub1(hs, 'private fun AerixUiStyleSwitch(modifier: Modifier = Modifier) {', 'private fun AerixUiStyleSwitch(modifier: Modifier = Modifier) {\n    if (true) return')
sub1(f'{main}/java/net/kdt/pojavlaunch/aerix/bridge/AerixPreferences.kt', '''        uiStyle = runCatching {
            AerixLauncherUiStyle.valueOf(p.getString(KEY_UI_STYLE, AerixLauncherUiStyle.CLEAN.name)!!)
        }.getOrDefault(AerixLauncherUiStyle.CLEAN)''', '        uiStyle = AerixLauncherUiStyle.CLEAN')

# ---- 10. screen recording: Pause/Resume, no red on-screen "REC" pill, controls live in the in-game menu ----------------
J = f'{main}/java/net/kdt/pojavlaunch'
R = f'{J}/recording'
rs = f'{R}/RecordingState.kt'
sub1(rs, '    private const val EXTRA_LONG = "long_notice"\n', '    private const val EXTRA_LONG = "long_notice"\n    private const val EXTRA_PAUSED = "paused"\n')
sub1(rs, '    private val listeners = CopyOnWriteArrayList<() -> Unit>()', '    @Volatile\n    var paused: Boolean = false\n        private set\n\n    private val listeners = CopyOnWriteArrayList<() -> Unit>()')
sub1(rs, '        phase = next\n        detail = info\n', '        phase = next\n        if (next != Phase.RECORDING) paused = false\n        detail = info\n')
sub1(rs, '            RecorderUiState.phase.value = next\n', '            RecorderUiState.phase.value = next\n            RecorderUiState.paused.value = paused\n')
sub1(rs, '            .putExtra(EXTRA_LONG, longNotice)\n', '            .putExtra(EXTRA_LONG, longNotice)\n            .putExtra(EXTRA_PAUSED, paused)\n')
sub1(rs, '                update(parsed, info, startedAt)\n                val notice', '                update(parsed, info, startedAt)\n                paused = parsed == Phase.RECORDING && intent.getBooleanExtra(EXTRA_PAUSED, false)\n                RecorderUiState.paused.value = paused\n                val notice')
sub1(rs, '    fun register(context: Context): BroadcastReceiver {', '    fun publishPaused(context: Context, value: Boolean) {\n        paused = value\n        publish(context, phase, detail)\n    }\n\n    fun register(context: Context): BroadcastReceiver {')
sub1(f'{R}/RecorderUiState.kt', '    val active = mutableStateOf(false)\n', '    val active = mutableStateOf(false)\n    val paused = mutableStateOf(false)\n')

wr(f'{R}/RecordingTimestamps.kt', '''package net.kdt.pojavlaunch.recording

/** Surface frames use a monotonic clock; AAC is fed session-relative PCM timestamps. Pausing removes the paused gap. */
internal class RecordingTimestamps(private val epochUs: Long) {
    private var videoBase: Long? = null
    private var lastVideo = -1L
    private var lastAudio = -1L
    private var videoOffset = 0L
    private var audioOffset = 0L
    @Volatile private var resumeVideo = false
    @Volatile private var resumeAudio = false
    fun beginResume() { resumeVideo = true; resumeAudio = true }
    fun video(raw: Long): Long {
        if (videoBase == null) videoBase = if (raw >= epochUs) epochUs else raw
        val rel = (raw - videoBase!!).coerceAtLeast(0)
        if (resumeVideo) { videoOffset = (rel - (lastVideo + 33_333)).coerceAtLeast(0); resumeVideo = false }
        lastVideo = maxOf(lastVideo + 1, rel - videoOffset)
        return lastVideo
    }
    fun audio(relative: Long): Long {
        if (resumeAudio) { audioOffset = (relative - (lastAudio + 21_333)).coerceAtLeast(0); resumeAudio = false }
        lastAudio = maxOf(lastAudio + 1, (relative - audioOffset).coerceAtLeast(0))
        return lastAudio
    }
}
''')

sv = f'{R}/ScreenRecordingService.kt'
sub1(sv, '        const val STOP = "net.al.aerixlauncher.recorder.STOP"\n', '        const val STOP = "net.al.aerixlauncher.recorder.STOP"\n        const val PAUSE = "net.al.aerixlauncher.recorder.PAUSE"\n        const val RESUME = "net.al.aerixlauncher.recorder.RESUME"\n')
sub1(sv, '    private var videoEncoder: MediaCodec? = null\n', '    private var videoEncoder: MediaCodec? = null\n    @Volatile private var paused = false\n    @Volatile private var needKey = false\n')
sub1(sv, '            else -> {\n                worker.post {\n                    if (!active) stopForegroundAndSelf()', '            PAUSE, RESUME -> worker.post { setPaused(action == PAUSE) }\n            else -> {\n                worker.post {\n                    if (!active) stopForegroundAndSelf()')
sub1(sv, '        RecordingState.publish(this, RecordingState.Phase.STARTING, sessionDetail)\n', '        paused = false\n        needKey = false\n        RecordingState.publish(this, RecordingState.Phase.STARTING, sessionDetail)\n')
sub1(sv, '                    val pts = timestamps?.video(info.presentationTimeUs) ?: info.presentationTimeUs.coerceAtLeast(0L)\n',
 '                    val skip = paused || (needKey && !isSync)\n                    if (!skip) needKey = false\n                    val pts = if (skip) 0L else (timestamps?.video(info.presentationTimeUs) ?: info.presentationTimeUs.coerceAtLeast(0L))\n')
sub1(sv, '                    if (muxerStarted) {\n                        if (muxedVideoFrames > 0 || isSync) {', '                    if (skip) {\n                        // paused (or waiting for the keyframe after resume): frame is dropped\n                    } else if (muxerStarted) {\n                        if (muxedVideoFrames > 0 || isSync) {')
sub1(sv, '            if (finished) return\n            val pts = timestamps?.audio(', '            if (finished || paused || needKey) return\n            val pts = timestamps?.audio(')
sub1(sv, '    private fun stopRecording() {', '''    private fun setPaused(p: Boolean) {
        if (!active || stopping || paused == p) return
        if (p) {
            paused = true
        } else {
            needKey = true
            timestamps?.beginResume()
            runCatching {
                videoEncoder?.setParameters(android.os.Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0) })
            }
            paused = false
        }
        RecordingState.publishPaused(this, p)
        updateNotification(if (p) "Recording paused" else "Recording · $sessionDetail")
    }

    private fun stopRecording() {''')

rc = f'{R}/RecorderController.kt'
sub1(rc, '        indicator.visibility = if (shouldShow) View.VISIBLE else View.GONE', '        indicator.visibility = View.GONE // no red on-screen REC pill; controls are in the in-game menu')
sub1(rc, '    fun setControlsDuringRecording(visible: Boolean) {', '''    private fun sendRecorderAction(action: String) {
        val intent = Intent(activity, ScreenRecordingService::class.java).setAction(action)
        runCatching { ContextCompat.startForegroundService(activity, intent) }
    }

    fun pause() = sendRecorderAction(ScreenRecordingService.PAUSE)

    fun resume() = sendRecorderAction(ScreenRecordingService.RESUME)

    fun setControlsDuringRecording(visible: Boolean) {''')

gm = f'{J}/aerix/ui/game/GameMenuScreen.kt'
sub1(gm, '    fun onScreenRecorder()\n', '    fun onScreenRecorder()\n    fun onRecorderPause(pause: Boolean)\n    fun onRecorderStop()\n')
sub1(gm, '''                    CompactMenuButton(
                        label = if (net.kdt.pojavlaunch.recording.RecordingState.isActive()) "Stop recording" else "Screen recorder",
                        iconRes = R.drawable.aerix_ic_record,
                        color = palette.tiles[0],
                        compact = compact,
                        height = rowHeight,
                        onClick = { onCloseRequest(); callbacks.onScreenRecorder() }
                    )''', '''                    if (net.kdt.pojavlaunch.recording.RecorderUiState.active.value) {
                        val recPaused = net.kdt.pojavlaunch.recording.RecorderUiState.paused.value
                        CompactMenuButton(
                            label = if (recPaused) "Resume recording" else "Pause recording",
                            iconRes = R.drawable.aerix_ic_record,
                            color = palette.tiles[0],
                            compact = compact,
                            height = rowHeight,
                            onClick = { onCloseRequest(); callbacks.onRecorderPause(!recPaused) }
                        )
                        CompactMenuButton(
                            label = "Stop recording",
                            iconRes = R.drawable.aerix_ic_record,
                            color = palette.tiles[1],
                            compact = compact,
                            height = rowHeight,
                            onClick = { onCloseRequest(); callbacks.onRecorderStop() }
                        )
                    } else {
                        CompactMenuButton(
                            label = "Screen recorder",
                            iconRes = R.drawable.aerix_ic_record,
                            color = palette.tiles[0],
                            compact = compact,
                            height = rowHeight,
                            onClick = { onCloseRequest(); callbacks.onScreenRecorder() }
                        )
                    }''')
sub1(f'{J}/aerix/ui/game/GameMenuOverlayView.kt', '        override fun onScreenRecorder() = Unit\n', '        override fun onScreenRecorder() = Unit\n        override fun onRecorderPause(pause: Boolean) = Unit\n        override fun onRecorderStop() = Unit\n')
sub1(f'{J}/game/GameActivity.java', '''            @Override public void onScreenRecorder() {
                hideGameMenu();
                mRecorder.show();
            }
''', '''            @Override public void onScreenRecorder() {
                hideGameMenu();
                mRecorder.show();
            }

            @Override public void onRecorderPause(boolean pause) {
                hideGameMenu();
                if (pause) mRecorder.pause(); else mRecorder.resume();
            }

            @Override public void onRecorderStop() {
                hideGameMenu();
                mRecorder.stop();
            }
''')

# ---- 11. call recording: mic keeps working in Discord/other calls (source fallback + accessibility priority), other side's voice ----
ra = f'{R}/RecordingAudio.kt'
sub1(ra, '    private var finishedReported = false\n', '''    private var finishedReported = false
    private val micOrder = intArrayOf(
        MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.VOICE_RECOGNITION,
        MediaRecorder.AudioSource.VOICE_COMMUNICATION, MediaRecorder.AudioSource.CAMCORDER,
        MediaRecorder.AudioSource.UNPROCESSED
    )
    private var micIdx = 0
    private var micSilent = 0
''')
sub1(ra, '            gameRecord = openGameRecord()\n', '            gameRecord = openGameRecord(true) ?: openGameRecord(false)\n')
sub1(ra, '            micRecord = openMicRecord()\n', '''            for (i in micOrder.indices) {
                micRecord = openMicRecord(micOrder[i])
                if (micRecord != null) { micIdx = i; break }
            }
''')
sub1(ra, '    private fun openGameRecord(): AudioRecord? {', '    private fun openGameRecord(voice: Boolean): AudioRecord? {')
sub1(ra, '                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)\n                .build()', '                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)\n                .also { if (voice) it.addMatchingUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION) }\n                .build()')
sub1(ra, '    private fun openMicRecord(): AudioRecord? {', '    private fun openMicRecord(src: Int = MediaRecorder.AudioSource.MIC): AudioRecord? {')
sub1(ra, '            AudioRecord(\n                MediaRecorder.AudioSource.MIC,', '            AudioRecord(\n                src,')
sub1(ra, '                    } else {\n                        micErrors = 0\n                    }', '''                    } else {
                        micErrors = 0
                        var pk = 0
                        for (i in 0 until framesPerChunk) {
                            val v = micPcm[i].toInt()
                            val a = if (v < 0) -v else v
                            if (a > pk) pk = a
                        }
                        // Android hands back digital zeros while another app (a call) owns the mic: try the next source.
                        if (pk > 0) micSilent = 0 else if (++micSilent >= 150) { micSilent = 0; rotateMic() }
                    }''')
sub1(ra, '    private fun readNonBlocking(', '''    private fun rotateMic() {
        val old = micRecord ?: return
        runCatching { old.stop(); old.release() }
        micRecord = null
        for (step in 1..micOrder.size) {
            val idx = (micIdx + step) % micOrder.size
            val r = openMicRecord(micOrder[idx]) ?: continue
            if (runCatching { r.startRecording() }.isSuccess) { micRecord = r; micIdx = idx; return }
            runCatching { r.release() }
        }
        micRecord = openMicRecord(micOrder[micIdx])?.also { runCatching { it.startRecording() } }
    }

    private fun readNonBlocking(''')

# accessibility service: Android gives apps with an enabled accessibility service mic priority during calls
wr(f'{R}/RixCallA11y.java', '''package net.kdt.pojavlaunch.recording;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

/** Intentionally empty. While enabled, Android lets the launcher keep recording the microphone during calls. Reads no screen content. */
public class RixCallA11y extends AccessibilityService {
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }
}
''')
os.makedirs(f'{main}/res/xml', exist_ok=True)
wr(f'{main}/res/xml/rix_call_a11y.xml', '''<?xml version="1.0" encoding="utf-8"?>
<accessibility-service xmlns:android="http://schemas.android.com/apk/res/android"
    android:accessibilityEventTypes="typeWindowStateChanged"
    android:accessibilityFeedbackType="feedbackGeneric"
    android:canRetrieveWindowContent="false"
    android:isAccessibilityTool="true"
    android:description="@string/rix_a11y_desc"
    android:notificationTimeout="1000"/>
''')
sub1(f'{main}/res/values/strings.xml', '</resources>', '    <string name="rix_a11y_desc">Lets RixLauncher keep recording your microphone while a call (Discord, WhatsApp, phone) is active. RixLauncher does not read your screen or any text.</string>\n</resources>')
sub1(f'{main}/AndroidManifest.xml', '    </application>', '''        <service android:name="net.kdt.pojavlaunch.recording.RixCallA11y" android:exported="true"
            android:label="RixLauncher call recording"
            android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE">
            <intent-filter><action android:name="android.accessibilityservice.AccessibilityService"/></intent-filter>
            <meta-data android:name="android.accessibilityservice" android:resource="@xml/rix_call_a11y"/>
        </service>
    </application>''')

sub1(rc, '''        controlsInRecording = withControls
        prefs.edit()
            .putInt("quality", config.quality)''', '''        if (audio.microphone && !callA11yEnabled()) {
            // Without an enabled accessibility service Android silences the mic during Discord/phone calls.
            Toast.makeText(activity, "Turn ON \\"RixLauncher call recording\\" in Accessibility (Installed apps), then press Start again. Needed so your voice is recorded during calls.", Toast.LENGTH_LONG).show()
            runCatching { activity.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            if (!prefs.getBoolean("a11y_skip_once", false)) {
                prefs.edit().putBoolean("a11y_skip_once", true).apply()
                return
            }
        }
        controlsInRecording = withControls
        prefs.edit()
            .putInt("quality", config.quality)''')
sub1(rc, '    private fun sendRecorderAction(action: String) {', '''    private fun callA11yEnabled(): Boolean {
        val enabled = runCatching {
            android.provider.Settings.Secure.getString(activity.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        }.getOrNull().orEmpty()
        return enabled.contains(activity.packageName + "/")
    }

    private fun sendRecorderAction(action: String) {''')

# ---- 12. call recording diagnostics + call-aware mic order -------------------------------------------------------------
sub1(ra, '    private val micOrder = intArrayOf(', '    var extraInfo: () -> String = { "" }\n    var inCall: () -> Boolean = { false }\n    private var micPeakMax = 0\n    private var gamePeakMax = 0\n    private var rotations = 0\n    private var reported = false\n    private var micOrder = intArrayOf(')
sub1(ra, '            for (i in micOrder.indices) {\n                micRecord = openMicRecord(micOrder[i])', '            if (runCatching { inCall() }.getOrDefault(false)) {\n                micOrder = intArrayOf(MediaRecorder.AudioSource.VOICE_COMMUNICATION, MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.CAMCORDER, MediaRecorder.AudioSource.UNPROCESSED)\n            }\n            for (i in micOrder.indices) {\n                micRecord = openMicRecord(micOrder[i])')
sub1(ra, '                        if (pk > 0) micSilent = 0 else if (++micSilent >= 150) { micSilent = 0; rotateMic() }', '                        if (pk > micPeakMax) micPeakMax = pk\n                        if (pk > 0) micSilent = 0 else if (++micSilent >= 50) { micSilent = 0; rotations++; rotateMic() }')
sub1(ra, '                    } else {\n                        gameErrors = 0\n                    }', '''                    } else {
                        gameErrors = 0
                        var gp = 0
                        for (i in 0 until framesPerChunk * 2) {
                            val v = gamePcm[i].toInt()
                            val a = if (v < 0) -v else v
                            if (a > gp) gp = a
                        }
                        if (gp > gamePeakMax) gamePeakMax = gp
                    }''')
sub1(ra, '                val ptsUs = (framesSubmitted * 1_000_000L) / sampleRate\n                val inIndex', '''                if (!reported && framesSubmitted >= sampleRate.toLong() * 8) {
                    reported = true
                    val srcName = when (micOrder.getOrNull(micIdx)) {
                        MediaRecorder.AudioSource.MIC -> "MIC"
                        MediaRecorder.AudioSource.VOICE_RECOGNITION -> "VOICE_RECOGNITION"
                        MediaRecorder.AudioSource.VOICE_COMMUNICATION -> "VOICE_COMMUNICATION"
                        MediaRecorder.AudioSource.CAMCORDER -> "CAMCORDER"
                        else -> "UNPROCESSED"
                    }
                    val msg = "Audio check: mic " + (if (micRecord != null) "$srcName peak=$micPeakMax" else "off") +
                        " | game peak=$gamePeakMax | switches=$rotations | " + runCatching { extraInfo() }.getOrDefault("")
                    Log.w(tag, msg)
                    worker.post { listener.onAudioWarning(msg) }
                }
                val ptsUs = (framesSubmitted * 1_000_000L) / sampleRate
                val inIndex''')
sub1(sv, 'audio = RecordingAudio(worker, audioSource, proj, audioListener).also { it.start() }', '''audio = RecordingAudio(worker, audioSource, proj, audioListener).also {
                it.extraInfo = {
                    val en = android.provider.Settings.Secure.getString(contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
                    "accessibility " + (if (en.contains(packageName + "/")) "ON" else "OFF")
                }
                it.inCall = {
                    val m = getSystemService(android.media.AudioManager::class.java)?.mode
                    m == android.media.AudioManager.MODE_IN_COMMUNICATION || m == android.media.AudioManager.MODE_IN_CALL
                }
                it.start()
            }''')
sub1(f'{R}/RecordingOptions.kt', 'if (sdkInt >= 29) GAME else MICROPHONE', 'if (sdkInt >= 29) BOTH else MICROPHONE')

# ---- 13. Rix Client: extra info-HUD items that the launcher can compute itself (speed meter, system resources) -------------
C = f'{J}/aerix/client'
cs = f'{C}/AerixClientStore.kt'
sub1(cs, '    var clockHudEnabled by mutableStateOf(false)\n', '    var clockHudEnabled by mutableStateOf(false)\n    var speedHudEnabled by mutableStateOf(false)\n    var sysHudEnabled by mutableStateOf(false)\n')
sub1(cs, '        clockHudEnabled = p.getBoolean("clockHudEnabled", false)\n', '        clockHudEnabled = p.getBoolean("clockHudEnabled", false)\n        speedHudEnabled = p.getBoolean("speedHudEnabled", false)\n        sysHudEnabled = p.getBoolean("sysHudEnabled", false)\n')
sub1(cs, '            putBoolean("clockHudEnabled", clockHudEnabled)\n', '            putBoolean("clockHudEnabled", clockHudEnabled)\n            putBoolean("speedHudEnabled", speedHudEnabled)\n            putBoolean("sysHudEnabled", sysHudEnabled)\n')
co = f'{C}/AerixClientOverlayView.kt'
s = rd(co)
n = s.count('AerixClientStore.coordsHudEnabled ||')
assert n == 4, n
s = s.replace('AerixClientStore.coordsHudEnabled ||', 'AerixClientStore.coordsHudEnabled || AerixClientStore.speedHudEnabled || AerixClientStore.sysHudEnabled ||')
a = '        ClientInformationToggle("Phone clock", AerixClientStore.clockHudEnabled) { AerixClientStore.clockHudEnabled = it }\n'
assert s.count(a) == 1
s = s.replace(a, a + '        ClientInformationToggle("Speed meter (blocks/s)", AerixClientStore.speedHudEnabled) { AerixClientStore.speedHudEnabled = it }\n        ClientInformationToggle("System resources (RAM, battery, temperature)", AerixClientStore.sysHudEnabled) { AerixClientStore.sysHudEnabled = it }\n')
b = '                    if (AerixClientStore.clockHudEnabled) Text("Clock $wallClock", color = Color.White, fontSize = 10.sp)\n'
assert s.count(b) == 1
s = s.replace(b, b + '''                    if (AerixClientStore.sysHudEnabled) Text("RAM ${ramMb} MB · Battery ${batteryPct}% · ${"%.0f".format(tempC)}°C", color = Color.White, fontSize = 10.sp)
                    if (AerixClientStore.speedHudEnabled && telemetry != null) Text("Speed ${"%.1f".format(RixSpeedMeter.update(telemetry.x, telemetry.z, nowMs))} blocks/s", color = Color.White, fontSize = 10.sp)
''')
s += '''
/** Horizontal speed in blocks per second from successive telemetry positions. */
internal object RixSpeedMeter {
    private var lastX = 0.0
    private var lastZ = 0.0
    private var lastMs = 0L
    private var shown = 0.0
    fun update(x: Double, z: Double, nowMs: Long): Double {
        if (lastMs == 0L || nowMs - lastMs > 3000L) { lastX = x; lastZ = z; lastMs = nowMs; shown = 0.0; return shown }
        val dt = nowMs - lastMs
        if (dt >= 250L) {
            val d = Math.hypot(x - lastX, z - lastZ)
            shown = if (d > 40.0) 0.0 else d * 1000.0 / dt
            lastX = x; lastZ = z; lastMs = nowMs
        }
        return shown
    }
}
'''
wr(co, s)

# ---- 14. Rix Client page: downloads the 1.21.11 Fabric mod (+ Fabric API) into the selected instance ---------------------
shutil.copy(f'{rix}/RixClientScreen.kt', f'{A}/screens/RixClientScreen.kt')
hub = f'{A}/screens/ClientHubScreen.kt'
sub1(hub, 'enum class ClientOwnerPage { OWNERS, SAHIL, MX_INSPIRE }', 'enum class ClientOwnerPage { OWNERS, SAHIL, MX_INSPIRE, RIX }')
sub1(hub, '        ClientOwnerPage.SAHIL -> AerixClientScreen(activity, onBack = back)\n', '        ClientOwnerPage.SAHIL -> AerixClientScreen(activity, onBack = back)\n        ClientOwnerPage.RIX -> RixClientScreen(activity, onBack = back)\n')
sub1(hub, 'label = "Rix Client",\n                            onClick = { onPageChange(ClientOwnerPage.SAHIL) }', 'label = "Rix Client",\n                            onClick = { onPageChange(ClientOwnerPage.RIX) }')

# ---- 15. recorder engine = Robincord's (voice is recorded there); launcher keeps its panel/menu/state --------------------
RC = os.path.join(os.path.dirname(rix), 'robincord/app/src/main/java/com/robin/cord')
RD = f'{J}/../../../com/robin/cord'
os.makedirs(RD, exist_ok=True)
for f in ('Recorder.java', 'Out.java'):
    shutil.copy(f'{RC}/{f}', f'{RD}/{f}')
# trimmed Cfg: just the settings holder (no app preferences)
cfgsrc = rd(f'{RC}/Cfg.java')
cfgsrc = cfgsrc[:cfgsrc.index('    static SharedPreferences sp(')] + '    java.io.File dir;\n    boolean audio() { return mic || internal != 0; }\n}\n'
cfgsrc = cfgsrc.replace('import android.content.Context;\nimport android.content.SharedPreferences;\nimport org.json.JSONArray;\nimport org.json.JSONObject;\n', '')
wr(f'{RD}/Cfg.java', cfgsrc)
op = f'{RD}/Out.java'
sub1(op, '    boolean media;\n', '    boolean media;\n    java.io.File file;\n')
sub1(op, '        Out o = new Out(c);\n        o.name = name;\n', '''        Out o = new Out(c);
        o.name = name;
        if (cfg.dir != null) {
            cfg.dir.mkdirs();
            o.file = new java.io.File(cfg.dir, name);
            o.uri = Uri.fromFile(o.file);
            o.pfd = ParcelFileDescriptor.open(o.file, ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE);
            return o;
        }
''')
sub1(op, '        ContentResolver r = ctx.getContentResolver();\n        try {\n            if (!ok) {', '        if (file != null) { if (!ok) file.delete(); return; }\n        ContentResolver r = ctx.getContentResolver();\n        try {\n            if (!ok) {')
sub1(op, 'String name = "Robincord_"', 'String name = "RixLauncher_"')
for f in ('Recorder.java',):
    s = rd(f'{RD}/{f}').replace('Enable Robincord in Accessibility', 'Turn ON RixLauncher call recording in Accessibility').replace('"Robincord"', '"RixLauncher"')
    wr(f'{RD}/{f}', s)
wr(f'{RD}/RixBridge.java', '''package com.robin.cord;

import android.content.Context;
import android.media.projection.MediaProjection;
import java.io.File;

/** Thin public door to the Robincord recorder engine for the launcher's recording service. */
public final class RixBridge {
    private Recorder rec;
    public String summary = "", report = "", savedName = "";
    public long savedSize;
    public final java.util.ArrayList<String> warnings = new java.util.ArrayList<>();

    private static int nearest(int[] a, int v, boolean desc) {
        int best = 0;
        for (int i = 0; i < a.length; i++) if (Math.abs(a[i] - v) < Math.abs(a[best] - v)) best = i;
        return best;
    }

    public void start(Context c, MediaProjection mp, int height, int fps, int mbps, boolean mic, boolean game, File dir) throws Exception {
        Cfg g = new Cfg();
        g.res = nearest(Cfg.RES, height, true); g.fps = nearest(Cfg.FPS, fps, false); g.br = nearest(Cfg.BR, mbps, true);
        g.codec = 0; g.orient = 0; g.internal = game ? 1 : 0; g.mic = mic; g.micSrc = 0; g.store = 0; g.countdown = 0;
        g.expVoice = false; g.gainMic = 100; g.gainInt = 100; g.dir = dir;
        rec = new Recorder(c, g, mp);
        rec.start();
        summary = rec.summary; warnings.addAll(rec.warnings);
    }

    public void pause() { if (rec != null) rec.pause(); }
    public void resume() { if (rec != null) rec.resume(); }

    /** Finishes the file; returns true when something was saved. */
    public boolean stop() {
        if (rec == null) return false;
        Recorder r = rec; rec = null;
        Out o = r.stop();
        report = r.report;
        if (o == null) return false;
        savedName = o.name; savedSize = o.size;
        return true;
    }
}
''')
# service: Robincord engine replaces the old pipeline when a capture consent exists
sv = f'{R}/ScreenRecordingService.kt'
sub1(sv, '        val needsProjection = withControls || audioSource.game\n\n        // Always promote', '        val needsProjection = true\n\n        // Always promote')
sub1(sv, '                worker.post {\n                    startRecording(', '                worker.post {\n                    startRobin(resultCode, consent, File(instancePath), config = RecordingOptions.Config(quality, fps, width, height, bitrate, encoder), audioSource = audioSource)\n                }\n                if (false) worker.post {\n                    startRecording(')
sub1(sv, '            PAUSE, RESUME -> worker.post { setPaused(action == PAUSE) }', '            PAUSE, RESUME -> worker.post { robinPause(action == PAUSE) }')
sub1(sv, '                    if (active) stopRecording() else {', '                    if (robin != null) robinStop() else if (active) stopRecording() else {')
sub1(sv, '    private fun setPaused(p: Boolean) {', '''    private var robin: com.robin.cord.RixBridge? = null
    private var robinProj: MediaProjection? = null
    private var robinPaused = false

    private fun startRobin(resultCode: Int, consent: Intent?, instanceRoot: File, config: RecordingOptions.Config, audioSource: RecordingOptions.AudioSource) {
        if (robin != null) return
        sessionDetail = config.label
        RecordingState.publish(this, RecordingState.Phase.STARTING, sessionDetail)
        try {
            val mgr = getSystemService(MediaProjectionManager::class.java)
            val proj = consent?.let { mgr?.getMediaProjection(resultCode, it) } ?: throw IllegalStateException("Screen capture session could not be created")
            proj.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { worker.post { if (robin != null) robinStop() } }
            }, android.os.Handler(android.os.Looper.getMainLooper()))
            robinProj = proj
            val b = com.robin.cord.RixBridge()
            b.start(this, proj, minOf(config.width, config.height), config.fps, (config.bitrate / 1_000_000L).toInt().coerceAtLeast(2), audioSource.microphone, audioSource.game, RecordingPaths.directory(instanceRoot, true))
            robin = b
            robinPaused = false
            active = true
            RecordingState.publish(this, RecordingState.Phase.RECORDING, "${b.summary}", android.os.SystemClock.elapsedRealtime())
            for (w in b.warnings) RecordingState.publish(this, RecordingState.Phase.RECORDING, b.summary, notice = w, longNotice = true)
            updateNotification("Recording · ${b.summary}")
        } catch (t: Throwable) {
            Log.e(TAG, "Robin engine failed", t)
            runCatching { robinProj?.stop() }
            robinProj = null; robin = null; active = false
            RecordingState.publish(this, RecordingState.Phase.IDLE, "", notice = "Recording failed: ${t.message}", longNotice = true)
            stopForegroundAndSelf()
        }
    }

    private fun robinPause(p: Boolean) {
        val b = robin ?: return
        if (robinPaused == p) return
        robinPaused = p
        if (p) b.pause() else b.resume()
        RecordingState.publishPaused(this, p)
        updateNotification(if (p) "Recording paused" else "Recording · ${b.summary}")
    }

    private fun robinStop() {
        val b = robin ?: return
        robin = null
        RecordingState.publish(this, RecordingState.Phase.STOPPING, sessionDetail)
        val ok = runCatching { b.stop() }.getOrDefault(false)
        runCatching { robinProj?.stop() }
        robinProj = null
        active = false
        val msg = if (ok) "Saved ${b.savedName}  |  ${b.report}" else "Nothing was recorded"
        RecordingState.publish(this, RecordingState.Phase.IDLE, "", notice = msg, longNotice = true)
        stopForegroundAndSelf()
    }

    private fun setPaused(p: Boolean) {''')

sub1(rc, '        if (current.withControls || current.audioSource.game) {\n            requestCaptureConsent()', '        if (true) {\n            requestCaptureConsent()')

# ---- 16. renderer: "Max refresh rate" becomes a 90 Hz / 120 Hz choice (the launcher asks the panel for that rate) ----------
dr = f'{J}/utils/DisplayRefreshMode.kt'
sub1(dr, '''        val current = currentModeOf(display) ?: return null
        return RefreshModeChoice.choose(modesOf(display), current)''', '''        val current = currentModeOf(display) ?: return null
        val modes = modesOf(display)
        val target = runCatching {
            val p = LauncherPreferences.DEFAULT_PREF
            if (p?.getBoolean("rixHz120", false) == true) 120 else if (p?.getBoolean("rixHz90", false) == true) 90 else 0
        }.getOrDefault(0)
        if (target > 0) {
            // Same resolution only (a resolution change would resize the GL surface); the slowest mode that still reaches the target.
            val ok = modes.filter { it.width == current.width && it.height == current.height && it.peakHz + 1f >= target }
                .sortedWith(compareBy<ScreenMode> { it.peakHz }.thenBy { it.modeId }).firstOrNull()
            if (ok != null) {
                return Plan(ok.modeId, current.modeId, ok.width, ok.height, target.toFloat(), current.liveHz, 1)
            }
        }
        return RefreshModeChoice.choose(modes, current)''')
ss = f'{J}/aerix/ui/screens/SettingsScreen.kt'
sub1(ss, '''                MiraiSwitchSettingsCard(
                    position = CardPosition.Middle,
                    title = activity.getString(R.string.aerix_max_refresh_title),
                    summary = maxRefreshSummary,
                    checked = maxRefreshEnabled,
                    onCheckedChange = { isOn ->
                        maxRefreshEnabled = isOn
                        PojavSettingsBridge.writeBoolean(activity, DisplayRefreshMode.PREF_KEY, isOn)
                    }
                )''', '''                var hz90 by remember { mutableStateOf(LauncherPreferences.DEFAULT_PREF?.getBoolean("rixHz90", false) ?: false) }
                var hz120 by remember { mutableStateOf(LauncherPreferences.DEFAULT_PREF?.getBoolean("rixHz120", false) ?: false) }
                MiraiSwitchSettingsCard(
                    position = CardPosition.Middle,
                    title = "Request max refresh rate: 90 Hz",
                    summary = if (maxRefreshCeilingHz in 1..89) "Your screen tops out at $maxRefreshCeilingHz Hz" else "Ask the display for 90 Hz while the game runs. Now at $maxRefreshActiveHz Hz.",
                    checked = hz90,
                    onCheckedChange = { isOn ->
                        hz90 = isOn
                        if (isOn) { hz120 = false; PojavSettingsBridge.writeBoolean(activity, "rixHz120", false) }
                        PojavSettingsBridge.writeBoolean(activity, "rixHz90", isOn)
                        maxRefreshEnabled = hz90 || hz120
                        PojavSettingsBridge.writeBoolean(activity, DisplayRefreshMode.PREF_KEY, maxRefreshEnabled)
                    }
                )
                MiraiSwitchSettingsCard(
                    position = CardPosition.Middle,
                    title = "Request max refresh rate: 120 Hz",
                    summary = if (maxRefreshCeilingHz in 1..119) "Your screen tops out at $maxRefreshCeilingHz Hz" else "Ask the display for 120 Hz while the game runs. Now at $maxRefreshActiveHz Hz.",
                    checked = hz120,
                    onCheckedChange = { isOn ->
                        hz120 = isOn
                        if (isOn) { hz90 = false; PojavSettingsBridge.writeBoolean(activity, "rixHz90", false) }
                        PojavSettingsBridge.writeBoolean(activity, "rixHz120", isOn)
                        maxRefreshEnabled = hz90 || hz120
                        PojavSettingsBridge.writeBoolean(activity, DisplayRefreshMode.PREF_KEY, maxRefreshEnabled)
                    }
                )''')

# ---- 17. big modpacks / VulkanMod: never start them with a tiny heap (a 904 MB heap with 90 mods freezes in GC) ----------
gr = f'{J}/utils/jre/GameRunner.java'
sub1(gr, '        final int requestedMemoryMb = InstanceMemory.effectiveMb(instance.jvmArgs, LauncherPreferences.PREF_RAM_ALLOCATION);',
'''        int wantMb = InstanceMemory.effectiveMb(instance.jvmArgs, LauncherPreferences.PREF_RAM_ALLOCATION);
        try {
            if (InstanceMemory.overrideMb(instance.jvmArgs) <= 0) {
                final java.io.File[] modJars = new java.io.File(instance.getGameDirectory(), "mods").listFiles(
                        (d, n) -> n.toLowerCase(java.util.Locale.ROOT).endsWith(".jar"));
                int heavy = 0;
                boolean vulkan = false;
                if (modJars != null) for (java.io.File m : modJars) {
                    heavy++;
                    if (m.getName().toLowerCase(java.util.Locale.ROOT).contains("vulkan")) vulkan = true;
                }
                final int devMb = net.kdt.pojavlaunch.Tools.getTotalDeviceMemory(activity);
                final int floorMb = vulkan ? 2048 : (heavy >= 15 ? 1536 : 0);
                if (floorMb > 0 && wantMb < floorMb && devMb >= 4096) {
                    Logger.appendToLog("Rix: " + heavy + " mods" + (vulkan ? " incl. VulkanMod" : "")
                            + " - raising the heap from " + wantMb + " MB to " + floorMb + " MB to stop GC freezes\\n");
                    wantMb = floorMb;
                }
            }
        } catch (Throwable ignored) { }
        final int requestedMemoryMb = wantMb;''')

# ---- 18. not a "game" for Android: OEM game modes (Xiaomi Game Turbo etc.) cap games at 60 Hz ----------------------------
_mf = f'{main}/AndroidManifest.xml'
_t = rd(_mf)
assert 'android:appCategory="game"' in _t and 'android:isGame="true"' in _t
_t = _t.replace('        android:appCategory="game"\n', '').replace('        android:isGame="true"\n', '')
wr(_mf, _t)

# ---- 19. the 90/120 Hz request also applies to the launcher screens themselves (it was only applied inside the game) -------
la = f'{J}/LauncherActivity.java'
sub1(la, '    protected void onResume() {\n        super.onResume();', '    protected void onResume() {\n        super.onResume();\n        try { net.kdt.pojavlaunch.utils.DisplayRefreshMode.applyTo(this); } catch (Throwable ignored) { }')
s_ = rd(ss)
n_ = s_.count('                        PojavSettingsBridge.writeBoolean(activity, DisplayRefreshMode.PREF_KEY, maxRefreshEnabled)\n')
assert n_ == 2, n_
s_ = s_.replace('                        PojavSettingsBridge.writeBoolean(activity, DisplayRefreshMode.PREF_KEY, maxRefreshEnabled)\n',
  '                        PojavSettingsBridge.writeBoolean(activity, DisplayRefreshMode.PREF_KEY, maxRefreshEnabled)\n                        runCatching { DisplayRefreshMode.applyTo(activity) }\n')
wr(ss, s_)

# ---- 20. refresh-rate hint on the game surface itself; report the result once instead of on every keyboard/mouse plug ----
sub1(dr, '    @JvmStatic\n    fun applyTo(activity: Activity?): Boolean', '''    /** Surface-level frame-rate vote (what SurfaceView apps use on Android 11+); the window-level request alone is ignored by some ROMs. */
    @JvmStatic
    fun hintSurface(context: Context?, surface: android.view.Surface?) {
        if (surface == null || context == null || !LauncherPreferences.PREF_MAX_REFRESH_RATE) return
        val hz = planFor(context)?.requestedHz ?: return
        runCatching {
            android.view.Surface::class.java.getMethod("setFrameRate", Float::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .invoke(surface, hz, 0)
        }
    }

    @JvmStatic
    fun applyTo(activity: Activity?): Boolean''')
gv = f'{J}/game/GameView.java'
sub1(gv, '        mDisplaySurface = surface;', '        mDisplaySurface = surface;\n        net.kdt.pojavlaunch.utils.DisplayRefreshMode.hintSurface(getContext(), surface);')
ga = f'{J}/game/GameActivity.java'
sub1(ga, '    private void reportRefreshHz(float activeHz) {\n        if (activeHz <= 0f) return;', '    private boolean mRefreshReported;\n    private void reportRefreshHz(float activeHz) {\n        if (activeHz <= 0f || mRefreshReported) return;\n        mRefreshReported = true;')


# ---- 21. no start-up intro animation: the launcher opens straight on the main screen ------------------------------------
sub1(f'{J}/LauncherActivity.java', '        if (savedInstanceState != null || intent == null) return false;\n        if (!intent.getBooleanExtra(EXTRA_PLAY_INTRO, false)) return false;',
     '        if (true) return false; // Rix: intro animation removed\n        if (savedInstanceState != null || intent == null) return false;\n        if (!intent.getBooleanExtra(EXTRA_PLAY_INTRO, false)) return false;')


# ---- 22. declare the app as a Social app (not a game) so OEM game modes leave its refresh rate alone ----------------------
_t = rd(_mf)
assert 'android:appCategory=' not in _t
_t = _t.replace('        android:hasFragileUserData="true"\n', '        android:appCategory="social"\n        android:hasFragileUserData="true"\n', 1)
assert 'android:appCategory="social"' in _t
wr(_mf, _t)


# ---- 23. (only when ROBINCORD_MERGE=1) the whole Robincord app lives inside this APK: id com.robin.cord, own icon entry, Play button ----
if os.environ.get('ROBINCORD_MERGE') == '1':
    root_repo = os.path.dirname(rix)
    RCM = f'{root_repo}/robincord/app/src/main'
    # 23a. application id + Robincord's signing key (so it updates an installed Robincord)
    for base, _, files in os.walk(src):
        if '/.git' in base or '/build' in base: continue
        for f in files:
            if f.endswith(('.gradle', '.xml', '.java', '.kt', '.pro', '.properties')):
                fp = os.path.join(base, f)
                try: t = rd(fp)
                except Exception: continue
                if NEW_ID in t: wr(fp, t.replace(NEW_ID, 'com.robin.cord'))
    shutil.copy(f'{root_repo}/v2/robin.jks', f'{app}/robin.jks')
    gg = rd(f'{app}/build.gradle')
    gg = gg.replace('storeFile file("rix.jks")', 'storeFile file("robin.jks")').replace('storePassword "rixlauncher123"', 'storePassword "mojogames"').replace('keyAlias "rix"', 'keyAlias "mojo"').replace('keyPassword "rixlauncher123"', 'keyPassword "mojogames"')
    assert 'robin.jks' in gg
    wr(f'{app}/build.gradle', gg)
    # 23b. Robincord's classes (own package, so they never clash with the recorder engine copy above)
    CA = f'{main}/java/com/robin/cordapp'
    os.makedirs(CA, exist_ok=True)
    for f in os.listdir(f'{RCM}/java/com/robin/cord'):
        t = rd(f'{RCM}/java/com/robin/cord/{f}').replace('package com.robin.cord;', 'package com.robin.cordapp;')
        t = t.replace('R.drawable.ic_stat', 'net.kdt.pojavlaunch.R.drawable.rc_ic_stat')
        wr(f'{CA}/{f}', t)
    # resources
    os.makedirs(f'{main}/res/xml', exist_ok=True)
    shutil.copy(f'{RCM}/res/drawable/ic_stat.xml', f'{main}/res/drawable/rc_ic_stat.xml')
    wr(f'{main}/res/xml/rc_a11y.xml', rd(f'{RCM}/res/xml/a11y.xml').replace('@string/a11y_desc', '@string/rc_a11y_desc'))
    wr(f'{main}/res/values/rc_values.xml', '''<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="rc_bg">#0D0D10</color>
    <string name="rc_a11y_desc">Lets Robincord keep recording your microphone while a call (Discord, WhatsApp, phone) is active. Robincord does not read your screen or any text.</string>
    <style name="RcTheme" parent="android:Theme.Material.NoActionBar">
        <item name="android:windowBackground">@color/rc_bg</item>
        <item name="android:colorAccent">#E53935</item>
        <item name="android:colorControlActivated">#E53935</item>
        <item name="android:statusBarColor">#0D0D10</item>
        <item name="android:navigationBarColor">#0D0D10</item>
    </style>
</resources>
''')
    # Play button on the Robincord home screen
    mp = f'{CA}/MainActivity.java'
    sub1(mp, '        root.addView(tv("Screen recorder with game sound + mic", 13, DIM, false));\n',
'''        root.addView(tv("Screen recorder with game sound + mic", 13, DIM, false));
        Button play = btn("\u25B6  PLAY MINECRAFT", 0xFF2E7D32);
        play.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            try { startActivity(new Intent().setClassName(getPackageName(), "net.kdt.pojavlaunch.TestStorageActivity")); }
            catch (Throwable e) { Toast.makeText(MainActivity.this, "Cannot open the launcher: " + e, Toast.LENGTH_LONG).show(); }
        } });
        root.addView(play, lp(-1, 56, 0, 14, 0, 0));
''')
    # manifest: Robincord becomes the app icon; the launcher is opened from its Play button
    mf = rd(f'{main}/AndroidManifest.xml')
    i0 = mf.index('net.kdt.pojavlaunch.TestStorageActivity')
    j0 = mf.index('<category android:name="android.intent.category.LAUNCHER" />', i0)
    mf = mf[:j0] + mf[j0 + len('<category android:name="android.intent.category.LAUNCHER" />'):]
    mf = re.sub(r'(<application[^>]*?)android:label="[^"]*"', r'\1android:label="Robincord"', mf, count=1, flags=re.S)
    perms = '''<uses-permission android:name="android.permission.RECORD_AUDIO"/>
    <uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS"/>
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE"/>
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION"/>
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE"/>
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE"/>
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>
    <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"/>
    <uses-permission android:name="android.permission.WRITE_SECURE_SETTINGS" tools:ignore="ProtectedPermissions"/>
    '''
    k = mf.index('<application')
    mf = mf[:k] + perms + mf[k:]
    comps = '''
        <activity android:name="com.robin.cordapp.MainActivity" android:exported="true" android:theme="@style/RcTheme"
            android:label="Robincord"
            android:configChanges="orientation|screenSize|keyboardHidden|uiMode"
            android:windowSoftInputMode="adjustPan">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
        <service android:name="com.robin.cordapp.RobinA11y" android:exported="true" android:label="Robincord call recording"
            android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE">
            <intent-filter><action android:name="android.accessibilityservice.AccessibilityService"/></intent-filter>
            <meta-data android:name="android.accessibilityservice" android:resource="@xml/rc_a11y"/>
        </service>
        <service android:name="com.robin.cordapp.GuardService" android:exported="false" android:foregroundServiceType="specialUse">
            <property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="Keeps the call-recording accessibility service alive and tells you if Android turns it off"/>
        </service>
        <receiver android:name="com.robin.cordapp.BootReceiver" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED"/>
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED"/>
            </intent-filter>
        </receiver>
        <service android:name="com.robin.cordapp.RecService" android:exported="false"
            android:foregroundServiceType="mediaProjection|microphone"/>
    '''
    e = mf.rindex('</application>')
    mf = mf[:e] + comps + mf[e:]
    wr(f'{main}/AndroidManifest.xml', mf)
    print('Robincord merged into the launcher APK')


# ---- 24. (only when VULKAN_RED=1) separate "Rix Vulkan" launcher: red theme, Vulkan (Zink) as the default renderer, own package ----------
if os.environ.get('VULKAN_RED') == '1':
    VID = 'com.robin.rixvulkan'
    for base, _, files in os.walk(src):
        if '/.git' in base or '/build' in base: continue
        for f in files:
            if f.endswith(('.gradle', '.xml', '.java', '.kt', '.pro', '.properties')):
                fp = os.path.join(base, f)
                try: t = rd(fp)
                except Exception: continue
                if NEW_ID in t: wr(fp, t.replace(NEW_ID, VID))
    sub1(f'{A}/../theme/AerixSurface.kt', 'val canvas = Color(0xFF07131D)', 'val canvas = Color(0xFF140708)')
    sub1(f'{A}/../theme/AerixSurface.kt', 'val accentDefault = Color(0xFF8DEFE0)', 'val accentDefault = Color(0xFFE53935)')
    sub1(f'{J}/prefs/LauncherPreferences.java', '    public static String defaultRendererId(Context ctx){\n', '    public static String defaultRendererId(Context ctx){\n        if (true) return Renderers.ZINK_RENDERER; // Rix Vulkan: Vulkan (Zink) by default\n')
    for d in os.listdir(f'{main}/res'):
        if not d.startswith('values'): continue
        for f in os.listdir(f'{main}/res/{d}'):
            if f.endswith('.xml'):
                fp = f'{main}/res/{d}/{f}'; t = rd(fp)
                t2 = re.sub(r'(<string name="aerix_app_label"[^>]*>)[^<]*', r'\1Rix Vulkan', t)
                if t2 != t: wr(fp, t2)
    print('Rix Vulkan variant prepared')


# ---- 25. "Keep system bars + respect notch" switch: the game stays inside the status/navigation bars and the notch ---------------
tl = f'{J}/Tools.java'
sub1(tl, '    public static void setInsetsMode(Activity activity, boolean noSystemBars, boolean ignoreNotch) {\n',
'''    /** Rix: user switch "Keep system bars and respect the notch" (no fullscreen). */
    public static boolean rixKeepBars(android.content.Context c) {
        try { return android.preference.PreferenceManager.getDefaultSharedPreferences(c).getBoolean("rixKeepBars", false); }
        catch (Throwable t) { return false; }
    }

    public static void setInsetsMode(Activity activity, boolean noSystemBars, boolean ignoreNotch) {
        if (rixKeepBars(activity)) setInsetsModeRix(activity, false, false);
        else setInsetsModeRix(activity, noSystemBars, ignoreNotch);
    }

    private static void setInsetsModeRix(Activity activity, boolean noSystemBars, boolean ignoreNotch) {
''')
gaf = f'{J}/game/GameActivity.java'
t = rd(gaf)
old = 'view.setSystemUiVisibility(View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN);'
assert t.count(old) == 2
wr(gaf, t.replace(old, 'if (!net.kdt.pojavlaunch.Tools.rixKeepBars(view.getContext())) ' + old))
sub1(ss, '''                MiraiSwitchSettingsCard(
                    position = CardPosition.Bottom,
                    title = stringResource(R.string.mcl_setting_title_ignore_notch),
                    summary = stringResource(R.string.mcl_setting_subtitle_ignore_notch),
                    checked = LauncherPreferences.PREF_IGNORE_NOTCH,
                    onCheckedChange = { PojavSettingsBridge.writeBoolean(activity, "ignoreNotch", it) }
                )''',
'''                MiraiSwitchSettingsCard(
                    position = CardPosition.Middle,
                    title = stringResource(R.string.mcl_setting_title_ignore_notch),
                    summary = stringResource(R.string.mcl_setting_subtitle_ignore_notch),
                    checked = LauncherPreferences.PREF_IGNORE_NOTCH,
                    onCheckedChange = { PojavSettingsBridge.writeBoolean(activity, "ignoreNotch", it) }
                )
                val rixKeepBarsState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(LauncherPreferences.DEFAULT_PREF.getBoolean("rixKeepBars", false)) }
                MiraiSwitchSettingsCard(
                    position = CardPosition.Bottom,
                    title = "Keep system bars + respect notch",
                    summary = "No fullscreen: the game stays between the status bar and the navigation bar and does not draw under the notch. Applies the next time the game opens.",
                    checked = rixKeepBarsState.value,
                    onCheckedChange = { rixKeepBarsState.value = it; PojavSettingsBridge.writeBoolean(activity, "rixKeepBars", it) }
                )''')




# ---- 27. RixLauncher: "Permissions" settings tab with its own icon, one-tap opener for every Xiaomi/Android permission ----
wr(f'{main}/res/drawable/rix_ic_permissions.xml', '''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp" android:height="24dp" android:viewportWidth="960" android:viewportHeight="960">
  <path android:pathData="M480,880Q339,842 249.5,719T160,440v-240l320,-120 320,120v240q0,163 -89.5,286T480,880ZM480,796Q602,756 681,648T760,440v-186l-280,-105 -280,105v186q0,124 79,232T480,796ZM480,620q25,0 42.5,-17.5T540,560q0,-25 -17.5,-42.5T480,500q-25,0 -42.5,17.5T420,560q0,25 17.5,42.5T480,620ZM360,460h240v-60q0,-50 -35,-85T480,280q-50,0 -85,35T360,400v60Z" android:fillColor="#1f1f1f"/>
</vector>''')
sub1(ss, 'SettingTabItem(AerixNav.TAB_ABOUT, R.drawable.aerix_ic_info_outlined, "About")',
     'SettingTabItem(AerixNav.TAB_ABOUT, R.drawable.aerix_ic_info_outlined, "About"),\n    SettingTabItem("rix_permissions", R.drawable.rix_ic_permissions, "Permissions")')
sub1(ss, '                AerixNav.TAB_ABOUT -> AboutInfoTabContent(activity)',
     '                AerixNav.TAB_ABOUT -> AboutInfoTabContent(activity)\n                "rix_permissions" -> RixPermissionsTabContent(activity)')
sub1(ss, '@Composable\nprivate fun AboutInfoTabContent(activity: FragmentActivity) {',
'''private data class RixPerm(val title: String, val subtitle: String, val action: () -> Unit)

@Composable
private fun RixPermissionsTabContent(activity: FragmentActivity) {
    val ctx = activity
    val pkg = ctx.packageName
    val permItems = remember {
        listOf(
            RixPerm("App info", "Android's own permission list for RixLauncher (storage, microphone, notifications, etc.)") {
                ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg")))
            },
            RixPerm("Autostart", "Xiaomi: let RixLauncher start in the background (needed for recording / cloud features to keep running)") {
                try { ctx.startActivity(android.content.Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")) }
                catch (e: Exception) { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg"))) }
            },
            RixPerm("Other permissions", "Xiaomi's own permission manager: display pop-up windows, show on lock screen, show floating window, etc.") {
                try {
                    val i = android.content.Intent("miui.intent.action.APP_PERM_EDITOR")
                    i.setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
                    i.putExtra("extra_pkgname", pkg)
                    ctx.startActivity(i)
                } catch (e: Exception) { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg"))) }
            },
            RixPerm("Battery saver", "Set RixLauncher to No restrictions so Xiaomi does not freeze it in the background") {
                try { ctx.startActivity(android.content.Intent().setClassName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity").putExtra("package_name", pkg).putExtra("package_label", "RixLauncher")) }
                catch (e: Exception) { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg"))) }
            },
            RixPerm("Display over other apps", "Needed for the in-game overlay / floating controls") {
                ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$pkg")))
            },
            RixPerm("Modify system settings", "Needed for the refresh-rate tools") {
                ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:$pkg")))
            },
            RixPerm("Notifications", "So RixLauncher can show download / crash notifications") {
                if (android.os.Build.VERSION.SDK_INT >= 33) ActivityCompat.requestPermissions(activity, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 9001)
                else ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg")))
            },
            RixPerm("Storage / files", "Needed to read and write instances, mods and worlds") {
                try { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, android.net.Uri.parse("package:$pkg"))) }
                catch (e: Exception) { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg"))) }
            }
        )
    }
    val accent = AerixThemeManager.currentAccent()
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = AerixSpacing.xs, vertical = AerixSpacing.xxs),
        contentPadding = PaddingValues(bottom = AerixSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(AerixSpacing.sm)
    ) {
        item {
            Text("Permissions", style = MaterialTheme.typography.titleLarge)
            Text(
                "Android does not let one normal app silently flip on another app's permissions. What this screen CAN do is open every relevant Android and Xiaomi (MIUI/HyperOS) permission page for RixLauncher in one tap each, so you can turn them all on quickly instead of hunting through Settings.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        item {
            AerixPrimaryButton("Open every permission page, one after another", null, { permItems.forEach { it.action() } })
        }
        items(permItems.size, key = { "rixperm_${permItems[it].title}" }) { idx ->
            val p = permItems[idx]
            Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.title, style = MaterialTheme.typography.titleSmall)
                        Text(p.subtitle, style = MaterialTheme.typography.bodySmall)
                    }
                    AerixPrimaryButton("Open", null, p.action)
                }
            }
        }
    }
}

@Composable
private fun AboutInfoTabContent(activity: FragmentActivity) {''')


# ---- 28. Permissions tab plumbing: ActivityCompat import + Xiaomi package visibility ---------------------------------------
sub1(ss, 'import androidx.compose.ui.Alignment', 'import androidx.compose.ui.Alignment\nimport androidx.core.app.ActivityCompat')
mff = f'{main}/AndroidManifest.xml'
sub1(mff, '<package android:name="net.kdt.pojavlaunch.ffmpeg"/>',
     '<package android:name="net.kdt.pojavlaunch.ffmpeg"/>\n        <package android:name="com.miui.securitycenter"/>\n        <package android:name="com.miui.powerkeeper"/>')


# ---- 29. (only when MJLAUNCHER2=1) "RixLauncher2": same launcher, own package id + label, installs alongside RixLauncher ----
if os.environ.get('MJLAUNCHER2') == '1':
    MID = 'dev.robin.mjlauncher2'  # package id kept exactly as before: this is what makes a reinstall land as an
                                    # update instead of "package conflicts with an existing package" - only the
                                    # user-visible label below changes, never this id or the signing key.
    for base, _, files in os.walk(src):
        if '/.git' in base or '/build' in base: continue
        for f in files:
            if f.endswith(('.gradle', '.xml', '.java', '.kt', '.pro', '.properties')):
                fp = os.path.join(base, f)
                try: t = rd(fp)
                except Exception: continue
                if NEW_ID in t: wr(fp, t.replace(NEW_ID, MID))
    gg2 = rd(f'{app}/build.gradle')
    gg2 = re.sub(r'resValue "string", "aerix_app_label", "[^"]*"', 'resValue "string", "aerix_app_label", "RixLauncher2"', gg2)
    wr(f'{app}/build.gradle', gg2)
    assert 'RixLauncher2' in gg2
    print('RixLauncher2 variant prepared (own package id + label, non-game category)')

    # the generic update-checker (section 8) points every variant at the "rixlauncher" release and the
    # "RixLauncher.apk" asset - which belongs to the OTHER variant (package dev.robin.rixlauncher). An
    # in-app "check for update" on this variant would therefore try to install a differently-packaged
    # APK over itself, which is exactly the kind of mismatch that produces an install conflict. Point
    # this variant at its own release tag and its own asset name instead.
    sub1(f'{B}/LauncherUpdater.kt', 'https://api.github.com/repos/sh4rps/Mojo-launcher/releases/tags/rixlauncher',
         'https://api.github.com/repos/sh4rps/Mojo-launcher/releases/tags/mjlauncher2')
    sub1(f'{B}/LauncherUpdater.kt', 'github.com/sh4rps/Mojo-launcher/releases/tag/rixlauncher',
         'github.com/sh4rps/Mojo-launcher/releases/tag/mjlauncher2')
    sub1(pol, '"RixLauncher.apk"', '"RixLauncher2.apk"')

    # ---- dark red default theme (instead of the stock teal) ----
    surf = f'{A}/../theme/AerixSurface.kt'
    sub1(surf, 'Color(0xFF07131D)', 'Color(0xFF160808)')             # canvas
    sub1(surf, 'val accentDefault = Color(0xFF8DEFE0)', 'val accentDefault = Color(0xFFE53935)')
    sub1(surf, 'Color(0x668DEFE0)', 'Color(0x66E53935)')             # accentGlow
    sub1(surf, 'Color(0x5539C8C1)', 'Color(0x55B71C1C)')             # accentContainerDefault
    sub1(surf, 'Color(0xFF06201D)', 'Color(0xFFFFFFFF)')             # onAccentDefault - white reads better on red

    # ---- slightly sharper corners, so the shape language doesn't read as identical to stock Aerix ----
    sub1(surf, '''object AerixRadii {
    val square: Dp = 0.dp
    val tiny: Dp = 4.dp
    val micro: Dp = 6.dp
    val compact: Dp = 8.dp
    val controlSmall: Dp = 10.dp
    val control: Dp = 12.dp
    val cardSmall: Dp = 16.dp
    val card: Dp = 18.dp
    val cardLarge: Dp = 20.dp
    val panelSmall: Dp = 22.dp
    val panel: Dp = 24.dp
    val dialog: Dp = 28.dp
    val hero: Dp = 32.dp
    val pill: Dp = 50.dp
}''', '''object AerixRadii {
    val square: Dp = 0.dp
    val tiny: Dp = 4.dp
    val micro: Dp = 6.dp
    val compact: Dp = 8.dp
    val controlSmall: Dp = 9.dp
    val control: Dp = 10.dp
    val cardSmall: Dp = 13.dp
    val card: Dp = 15.dp
    val cardLarge: Dp = 16.dp
    val panelSmall: Dp = 18.dp
    val panel: Dp = 20.dp
    val dialog: Dp = 22.dp
    val hero: Dp = 26.dp
    val pill: Dp = 50.dp
}''')

    # ---- bundled video wallpaper (CI downloads + encodes it into rix/res before this script runs), ----
    # ---- set as the default background. Falls back to the stock default if that step didn't run. ----
    has_clip = os.path.exists(f'{rix}/res/raw/aerix_clip_rix_wallpaper.mp4') and \
               os.path.exists(f'{rix}/res/drawable-nodpi/aerix_clip_poster_rix_wallpaper.jpg')
    if has_clip:
        clips_kt = f'{main}/java/net/kdt/pojavlaunch/aerix/components/BundledClips.kt'
        sub1(clips_kt, 'val BundledClips: List<BundledClip> = listOf(\n',
             'val BundledClips: List<BundledClip> = listOf(\n'
             '    BundledClip("rix_wallpaper", "RixLauncher2", "Your own clip", Color(0xFFE53935), '
             'R.raw.aerix_clip_rix_wallpaper, R.drawable.aerix_clip_poster_rix_wallpaper),\n')
        sub1(f'{B}/AerixPreferences.kt', 'const val DEFAULT_WALLPAPER = "wp_01_lush_caves"',
             'const val DEFAULT_WALLPAPER = "clipasset:rix_wallpaper"')
        print('rix_wallpaper clip wired in and set as the default background')
    else:
        print('WARN rix_wallpaper clip/poster not found under rix/res - default wallpaper left unchanged')

    # ---- particle spark effect around the 3D character/skin viewer (Account "Character" screen, ----
    # ---- and anywhere else AerixSkinPreview3D is used) - purely a decorative Compose Canvas layer ----
    # ---- drawn over the existing skinview3d WebView, no change to the 3D renderer itself. ----
    skin_kt = f'{main}/java/net/kdt/pojavlaunch/aerix/components/AerixPlayerSkin.kt'
    sub1(skin_kt,
         'import androidx.compose.foundation.Image\nimport androidx.compose.foundation.layout.Box\n',
         'import androidx.compose.foundation.Canvas\n'
         'import androidx.compose.foundation.Image\n'
         'import androidx.compose.foundation.layout.Box\n')
    sub1(skin_kt,
         'import androidx.compose.runtime.mutableIntStateOf\nimport androidx.compose.runtime.mutableStateOf\n',
         'import androidx.compose.runtime.mutableIntStateOf\n'
         'import androidx.compose.runtime.mutableStateListOf\n'
         'import androidx.compose.runtime.mutableStateOf\n')
    sub1(skin_kt,
         'import androidx.compose.ui.draw.alpha\nimport androidx.compose.ui.graphics.FilterQuality\n',
         'import androidx.compose.ui.draw.alpha\n'
         'import androidx.compose.ui.geometry.Offset\n'
         'import androidx.compose.ui.graphics.Color\n'
         'import androidx.compose.ui.graphics.FilterQuality\n')
    sub1(skin_kt,
         '''        webview = null
    }
}

/**
 * 3D skin preview (mirai SkinPreview3D) with automatic 2D pixel-body fallback on devices whose
 * Android System WebView lacks WebGL or while the WebView canvas finishes painting.
 */
@Composable
fun AerixSkinPreview3D(''',
         '''        webview = null
    }
}

/**
 * RixLauncher2: decorative particle-spark effect drawn over the 3D skin preview. Small glowing
 * motes spawn near the character's feet, drift upward/outward and fade out, looping continuously
 * while the skin is visible. Plain Canvas draw loop, independent of the skinview3d WebView under it.
 */
private data class SkinSpark(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    var life: Float,
    val maxLife: Float,
    val radius: Float
)

@Composable
private fun SkinSparkleOverlay(modifier: Modifier = Modifier, color: Color = Color(0xFFFFC65C)) {
    val sparks = remember { mutableStateListOf<SkinSpark>() }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        var lastSpawn = 0L
        while (true) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0f else (nanos - lastNanos) / 1_000_000_000f
                lastNanos = nanos

                if (sparks.size < 26 && (nanos - lastSpawn) > 90_000_000L) {
                    lastSpawn = nanos
                    val sideways = kotlin.random.Random.nextFloat() * 2f - 1f
                    sparks.add(
                        SkinSpark(
                            x = 0.5f + sideways * 0.32f,
                            y = 0.92f + kotlin.random.Random.nextFloat() * 0.06f,
                            vx = sideways * 0.05f,
                            vy = -(0.16f + kotlin.random.Random.nextFloat() * 0.22f),
                            life = 0f,
                            maxLife = 1.1f + kotlin.random.Random.nextFloat() * 0.9f,
                            radius = 2.2f + kotlin.random.Random.nextFloat() * 2.6f
                        )
                    )
                }

                val iterator = sparks.iterator()
                while (iterator.hasNext()) {
                    val s = iterator.next()
                    s.life += dt
                    s.x += s.vx * dt
                    s.y += s.vy * dt
                    if (s.life >= s.maxLife) iterator.remove()
                }
            }
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        for (s in sparks) {
            val progress = (s.life / s.maxLife).coerceIn(0f, 1f)
            val fade = if (progress < 0.15f) progress / 0.15f else (1f - progress)
            if (fade <= 0f) continue
            drawCircle(
                color = color.copy(alpha = fade.coerceIn(0f, 1f) * 0.85f),
                radius = s.radius * (0.6f + 0.4f * (1f - progress)),
                center = Offset(s.x * w, s.y * h)
            )
        }
    }
}

/**
 * 3D skin preview (mirai SkinPreview3D) with automatic 2D pixel-body fallback on devices whose
 * Android System WebView lacks WebGL or while the WebView canvas finishes painting.
 */
@Composable
fun AerixSkinPreview3D(''')
    sub1(skin_kt,
         '''                update = { container ->
                    container.gateOpen = interactionEnabled && isVisible
                }
            )
        }

        if (!webglPainted || webglFailed) {''',
         '''                update = { container ->
                    container.gateOpen = interactionEnabled && isVisible
                }
            )
        }

        if (webglPainted && !webglFailed) {
            SkinSparkleOverlay(modifier = Modifier.matchParentSize())
        }

        if (!webglPainted || webglFailed) {''')
    print('particle spark overlay wired into AerixSkinPreview3D')

    # ---- Home screen: reshape the Clean-skin stage into a top-tab-bar + corner-docked play panel
    # layout (closer to a cabinet MC client's home screen) instead of the full-width stacked column.
    # Navigation (LauncherSection/AerixNav) and every action are untouched - only HomeScreen.kt's own
    # layout changes, so nothing else in the shell is at risk if a Yarn-style guess here is wrong
    # (there isn't one: this is plain Compose layout, no mixins/reflection).
    home_kt = f'{main}/java/net/kdt/pojavlaunch/aerix/ui/screens/HomeScreen.kt'
    sub1(home_kt,
         'import androidx.compose.foundation.layout.width\nimport androidx.compose.foundation.lazy.LazyColumn',
         'import androidx.compose.foundation.layout.width\nimport androidx.compose.foundation.layout.widthIn\nimport androidx.compose.foundation.lazy.LazyColumn')
    sub1(home_kt,
         '''    } else {
        HomeCharacterStage(
            selected = selected,
            actions = actions,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = AerixSpacing.mdPlus, end = AerixSpacing.xs, top = AerixSpacing.smPlus, bottom = AerixSpacing.smPlus)
        )
    }
}''',
         '''    } else {
        HomeCharacterStage(
            selected = selected,
            actions = actions,
            navigate = navigate,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = AerixSpacing.mdPlus, end = AerixSpacing.xs, top = AerixSpacing.smPlus, bottom = AerixSpacing.smPlus)
        )
    }
}''')
    sub1(home_kt,
         '''@Composable
private fun HomeCharacterStage(
    selected: AerixInstance?,
    actions: HomeActions,
    modifier: Modifier = Modifier
) {
    val account = PojavAccountBridge.current
    val accent = AerixThemeManager.currentAccent()
    val vanilla = stringResource(R.string.aerix_home_vanilla)
    var dollAzimuth by remember(account?.username) { mutableFloatStateOf(28f) }
    val flingScope = rememberCoroutineScope()
    val velocityTracker = remember(account?.username) { VelocityTracker() }
    var flingJob by remember(account?.username) { mutableStateOf<Job?>(null) }
    val versionLabel = remember(selected, vanilla) {
        selected?.let { instanceVersionLabel(it.versionId, vanilla) } ?: "Choose a Minecraft instance"
    }
    // Premium UI is the older, heavier skin - wide glass stage, pill buttons, generous padding.
    // Clean UI is the newer flat one: the same controls, tighter rows, smaller stage. Reading the
    // preference as Compose state is what makes the switch take effect on the spot.
    val clean = AerixPreferences.uiStyle == AerixLauncherUiStyle.CLEAN
    val stageGap by animateDpAsState(if (clean) AerixSpacing.xs else AerixSpacing.sm, label = "stageGap")
    val stagePadding by animateDpAsState(if (clean) AerixSpacing.xs else AerixSpacing.smPlus, label = "stagePadding")
    val buttonHeight by animateDpAsState(if (clean) 40.dp else 46.dp, label = "playHeight")
    val buttonRadius by animateDpAsState(if (clean) 14.dp else 999.dp, label = "playRadius")
    val panelAlpha by animateFloatAsState(if (clean) 0.55f else 0.8f, label = "panelAlpha")

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(stageGap)
    ) {
        AerixUiStyleSwitch(
            modifier = Modifier.fillMaxWidth().padding(horizontal = stagePadding, vertical = AerixSpacing.xxs)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = stagePadding, vertical = AerixSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(if (clean) "CHARACTER" else "YOUR CHARACTER", color = AerixSurface.textSecondary,
                    fontSize = if (clean) 9.sp else 10.sp,
                    fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                Text(account?.username ?: "Rix", color = AerixSurface.textPrimary,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Surface(
                onClick = actions.accounts,
                shape = RoundedCornerShape(999.dp),
                color = if (account == null) accent.copy(alpha = 0.16f) else AerixSurface.panel.copy(alpha = 0.8f),
                border = BorderStroke(AerixSpacing.hairline, if (account == null) accent.copy(alpha = 0.7f) else AerixSurface.borderSoft)
            ) {
                Text(
                    if (account == null) "ADD MINECRAFT ACCOUNT" else "DRAG TO ROTATE",
                    color = if (account == null) accent else AerixSurface.textSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = AerixSpacing.smPlus)
                .clipToBounds()
                .let { if (AerixSolidTheme.isSolid()) it else it.drawWithCache {
                    val glow = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.58f),
                        radius = size.minDimension * 0.54f
                    )
                    onDrawBehind { drawRect(glow) }
                } }
                .pointerInput(account?.username) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            flingJob?.cancel()
                            flingJob = null
                            velocityTracker.resetTracking()
                        },
                        onDragEnd = {
                            val releaseVelocity = -velocityTracker.calculateVelocity().x * DOLL_DRAG_DEG_PER_PX
                            flingJob?.cancel()
                            if (abs(releaseVelocity) < DOLL_FLING_MIN_VELOCITY) {
                                flingJob = null
                                return@detectHorizontalDragGestures
                            }
                            flingJob = flingScope.launch {
                                var velocity = releaseVelocity
                                var lastFrame = withFrameNanos { it }
                                while (abs(velocity) > DOLL_FLING_STOP_VELOCITY) {
                                    ensureActive()
                                    val now = withFrameNanos { it }
                                    val dt = ((now - lastFrame) / 1_000_000_000f).coerceIn(0f, 0.05f)
                                    lastFrame = now
                                    dollAzimuth = (dollAzimuth + velocity * dt).mod(360f)
                                    velocity *= exp(-DOLL_FLING_FRICTION * dt)
                                }
                                flingJob = null
                            }
                        },
                        onDragCancel = { flingJob?.cancel(); flingJob = null },
                        onHorizontalDrag = { change, dragAmount ->
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            dollAzimuth = (dollAzimuth - dragAmount * DOLL_DRAG_DEG_PER_PX).mod(360f)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            AerixSkinPreview3D(
                account = account,
                azimuth = dollAzimuth.roundToInt(),
                interactionEnabled = false,
                useClientCape = true,
                showOfficialCape = true,
                animationName = "NewIdle",
                cameraDistance = 48,
                modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 8.dp)
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = stagePadding),
            shape = RoundedCornerShape(AerixRadii.cardSmall),
            color = AerixSurface.panel.copy(alpha = panelAlpha),
            border = BorderStroke(AerixSpacing.hairline, AerixSurface.borderSoft),
            onClick = actions.instanceSelector
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = AerixSpacing.smPlus, vertical = AerixSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(painterResource(R.drawable.aerix_ic_videogame_asset_outlined), contentDescription = null,
                    tint = accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(AerixSpacing.xs))
                Text(selected?.name ?: "Select instance", color = AerixSurface.textPrimary,
                    fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(AerixSpacing.xs))
                Text(versionLabel, color = accent, fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = stagePadding).height(buttonHeight)
                .guideAnchor(AerixGuideState.PLAY),
            shape = RoundedCornerShape(buttonRadius),
            color = accent,
            contentColor = AerixSurface.onAccent,
            onClick = if (selected != null) actions.play else actions.instanceSelector
        ) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center) {
                Text("PLAY", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                    color = AerixSurface.onAccent)
                Spacer(Modifier.width(AerixSpacing.xs))
                Icon(painterResource(R.drawable.aerix_ic_play_arrow_filled), contentDescription = "Play",
                    tint = AerixSurface.onAccent, modifier = Modifier.size(18.dp))
            }
        }
    }
}''',
         '''@Composable
private fun HomeCharacterStage(
    selected: AerixInstance?,
    actions: HomeActions,
    navigate: (LauncherSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val account = PojavAccountBridge.current
    val accent = AerixThemeManager.currentAccent()
    val vanilla = stringResource(R.string.aerix_home_vanilla)
    var dollAzimuth by remember(account?.username) { mutableFloatStateOf(28f) }
    val flingScope = rememberCoroutineScope()
    val velocityTracker = remember(account?.username) { VelocityTracker() }
    var flingJob by remember(account?.username) { mutableStateOf<Job?>(null) }
    val versionLabel = remember(selected, vanilla) {
        selected?.let { instanceVersionLabel(it.versionId, vanilla) } ?: "Choose a Minecraft instance"
    }
    // Premium UI is the older, heavier skin - wide glass stage, pill buttons, generous padding.
    // Clean UI is the newer flat one: the same controls, tighter rows, smaller stage. Reading the
    // preference as Compose state is what makes the switch take effect on the spot.
    val clean = AerixPreferences.uiStyle == AerixLauncherUiStyle.CLEAN
    val stagePadding by animateDpAsState(if (clean) AerixSpacing.xs else AerixSpacing.smPlus, label = "stagePadding")
    val buttonHeight by animateDpAsState(if (clean) 40.dp else 46.dp, label = "playHeight")
    val buttonRadius by animateDpAsState(if (clean) 14.dp else 999.dp, label = "playRadius")
    val panelAlpha by animateFloatAsState(if (clean) 0.62f else 0.85f, label = "panelAlpha")
    var multiplayerTab by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        // Full-bleed 360 degree character, drawn first so every overlay below sits on top of it.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .let { if (AerixSolidTheme.isSolid()) it else it.drawWithCache {
                    val glow = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = size.minDimension * 0.58f
                    )
                    onDrawBehind { drawRect(glow) }
                } }
                .pointerInput(account?.username) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            flingJob?.cancel()
                            flingJob = null
                            velocityTracker.resetTracking()
                        },
                        onDragEnd = {
                            val releaseVelocity = -velocityTracker.calculateVelocity().x * DOLL_DRAG_DEG_PER_PX
                            flingJob?.cancel()
                            if (abs(releaseVelocity) < DOLL_FLING_MIN_VELOCITY) {
                                flingJob = null
                                return@detectHorizontalDragGestures
                            }
                            flingJob = flingScope.launch {
                                var velocity = releaseVelocity
                                var lastFrame = withFrameNanos { it }
                                while (abs(velocity) > DOLL_FLING_STOP_VELOCITY) {
                                    ensureActive()
                                    val now = withFrameNanos { it }
                                    val dt = ((now - lastFrame) / 1_000_000_000f).coerceIn(0f, 0.05f)
                                    lastFrame = now
                                    dollAzimuth = (dollAzimuth + velocity * dt).mod(360f)
                                    velocity *= exp(-DOLL_FLING_FRICTION * dt)
                                }
                                flingJob = null
                            }
                        },
                        onDragCancel = { flingJob?.cancel(); flingJob = null },
                        onHorizontalDrag = { change, dragAmount ->
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            dollAzimuth = (dollAzimuth - dragAmount * DOLL_DRAG_DEG_PER_PX).mod(360f)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            AerixSkinPreview3D(
                account = account,
                azimuth = dollAzimuth.roundToInt(),
                interactionEnabled = false,
                useClientCape = true,
                showOfficialCape = true,
                animationName = "NewIdle",
                cameraDistance = 48,
                modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 64.dp)
            )
        }

        // Top: the uiStyle switch, then a row of destination tabs styled like a cabinet client's
        // top bar (Play / Mods / Looks / Chat / Stats / Settings / Store), scrollable on narrow phones.
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = stagePadding, vertical = AerixSpacing.xxs),
            verticalArrangement = Arrangement.spacedBy(AerixSpacing.xxs)
        ) {
            AerixUiStyleSwitch(modifier = Modifier.fillMaxWidth())
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AerixSpacing.xs)
            ) {
                HomeTopTab("PLAY", R.drawable.aerix_ic_play_arrow_filled, selected = true, accent = accent, onClick = {})
                HomeTopTab("MODS", R.drawable.aerix_ic_extension_outlined, selected = false, accent = accent, onClick = actions.library)
                HomeTopTab("LOOKS", R.drawable.aerix_ic_style_outlined, selected = false, accent = accent, onClick = actions.accounts)
                HomeTopTab("CHAT", R.drawable.aerix_ic_chat, selected = false, accent = accent, onClick = actions.socials)
                HomeTopTab("STATS", R.drawable.aerix_ic_dashboard_outlined, selected = false, accent = accent, onClick = actions.quickTools)
                HomeTopTab("SETTINGS", R.drawable.aerix_ic_settings_filled, selected = false, accent = accent, onClick = { navigate(LauncherSection.SETTINGS) })
                HomeTopTab("STORE", R.drawable.aerix_ic_public, selected = false, accent = accent, onClick = actions.explore)
            }
        }

        // Bottom-left: Friends / Discover, the social shortcuts the reference client keeps outside
        // the main tab row.
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = stagePadding, bottom = stagePadding),
            horizontalArrangement = Arrangement.spacedBy(AerixSpacing.xs)
        ) {
            HomeCornerChip("Friends", R.drawable.aerix_ic_group_outlined, onClick = actions.socials)
            HomeCornerChip("Discover", R.drawable.aerix_ic_search, onClick = actions.explore)
        }

        // Bottom-right: Singleplayer/Multiplayer switch, the active world and PLAY, docked in the
        // corner instead of the full-width bar the Clean skin used before.
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = stagePadding, bottom = stagePadding)
                .widthIn(max = 230.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AerixSpacing.xs)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = AerixSurface.canvas.copy(alpha = panelAlpha),
                border = BorderStroke(AerixSpacing.hairline, AerixSurface.borderSoft)
            ) {
                Row(modifier = Modifier.padding(2.dp)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (!multiplayerTab) accent else Color.Transparent,
                        onClick = { multiplayerTab = false }
                    ) {
                        Text("Singleplayer", fontSize = 9.sp, fontWeight = FontWeight.Bold,
                            color = if (!multiplayerTab) AerixSurface.onAccent else AerixSurface.textSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (multiplayerTab) accent else Color.Transparent,
                        onClick = {
                            multiplayerTab = true
                            navigate(LauncherSection.SERVERS)
                        }
                    ) {
                        Text("Multiplayer", fontSize = 9.sp, fontWeight = FontWeight.Bold,
                            color = if (multiplayerTab) AerixSurface.onAccent else AerixSurface.textSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(AerixRadii.cardSmall),
                color = AerixSurface.panel.copy(alpha = panelAlpha),
                border = BorderStroke(AerixSpacing.hairline, AerixSurface.borderSoft),
                onClick = actions.instanceSelector
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = AerixSpacing.smPlus, vertical = AerixSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(painterResource(R.drawable.aerix_ic_videogame_asset_outlined), contentDescription = null,
                        tint = accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(AerixSpacing.xs))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(selected?.name ?: "Select instance", color = AerixSurface.textPrimary,
                            fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(versionLabel, color = accent, fontWeight = FontWeight.SemiBold,
                            fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth().height(buttonHeight)
                    .guideAnchor(AerixGuideState.PLAY),
                shape = RoundedCornerShape(buttonRadius),
                color = accent,
                contentColor = AerixSurface.onAccent,
                onClick = if (selected != null) actions.play else actions.instanceSelector
            ) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    Text("PLAY", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                        color = AerixSurface.onAccent)
                    Spacer(Modifier.width(AerixSpacing.xs))
                    Icon(painterResource(R.drawable.aerix_ic_play_arrow_filled), contentDescription = "Play",
                        tint = AerixSurface.onAccent, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun HomeTopTab(label: String, iconRes: Int, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else AerixSurface.panel.copy(alpha = 0.55f),
        border = BorderStroke(AerixSpacing.hairline, if (selected) accent.copy(alpha = 0.7f) else AerixSurface.borderSoft),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(painterResource(iconRes), contentDescription = label,
                tint = if (selected) accent else AerixSurface.textSecondary, modifier = Modifier.size(13.dp))
            Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                color = if (selected) accent else AerixSurface.textSecondary, letterSpacing = 0.6.sp)
        }
    }
}

@Composable
private fun HomeCornerChip(label: String, iconRes: Int, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = AerixSurface.canvas.copy(alpha = 0.55f),
        border = BorderStroke(AerixSpacing.hairline, AerixSurface.borderSoft),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(painterResource(iconRes), contentDescription = label,
                tint = AerixSurface.textSecondary, modifier = Modifier.size(13.dp))
            Text(label, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = AerixSurface.textSecondary)
        }
    }
}''')
    print('home screen reshaped into top tab bar + corner play panel')

    # ---- remove the "Performance" settings tab and the in-game "Booster" quick setting ----
    # Both drive big-core-affinity pinning, forced display-mode/refresh-rate switches and other
    # low-level tweaks (GameManager game-mode, sustained-performance window flag, native CPU affinity
    # pin) that this variant doesn't want exposed; just hide the entry points, no engine changes.
    settings_kt = f'{A}/screens/SettingsScreen.kt'
    sub1(settings_kt, '    SettingTabItem(AerixNav.TAB_PERFORMANCE, R.drawable.ic_px_speed, "Performance"),\n', '')
    sub1(settings_kt, '                AerixNav.TAB_PERFORMANCE -> PerformanceTabContent(activity)\n', '')

    gms = f'{main}/java/net/kdt/pojavlaunch/aerix/ui/game/GameMenuScreen.kt'
    sub1(gms, '''                    // The performance deck, right where the player is already flipping switches.
                    CompactMenuButton(
                        label = stringResource(R.string.aerix_ingame_menu_booster),
                        iconRes = R.drawable.ic_px_speed,
                        color = palette.accent,
                        compact = compact,
                        height = rowHeight,
                        onClick = onOpenBooster
                    )
''', '')
    print('Performance settings tab and in-game Booster button removed')
