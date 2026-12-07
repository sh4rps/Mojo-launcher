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
s1 = re.sub(r'\n\s*OwnerCard\(\s*photo = R\.drawable\.client_owner_sahil,.*?modifier = Modifier\.weight\(1f\)\s*\)\n', '\n', s0, count=1, flags=re.S)
print('aerix client removed' if s1 != s0 else 'WARN aerix client not found'); wr(p, s1)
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
