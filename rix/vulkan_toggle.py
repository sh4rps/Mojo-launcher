#!/usr/bin/env python3
"""Adds the "Vulkan Renderer" switch to the Render tab.

When the switch is ON every launch runs on Zink (OpenGL translated to Vulkan), whatever
renderer the instance picked. Only the renderer changes, so Sodium and the other mods keep
working. When the switch is OFF nothing changes: LTW stays the default for 1.17+ and the
instance renderer choice is used as before.

usage: vulkan_toggle.py <aerix-source-dir>
"""
import os, sys

src = os.path.abspath(sys.argv[1])
main = f'{src}/app_pojavlauncher/src/main/java/net/kdt/pojavlaunch'
settings = f'{main}/aerix/ui/screens/SettingsScreen.kt'
game_activity = f'{main}/game/GameActivity.java'


def rd(p):
    return open(p, encoding='utf-8').read()


def wr(p, s):
    open(p, 'w', encoding='utf-8').write(s)


def sub1(p, old, new):
    s = rd(p)
    assert old in s, ('pattern missing in ' + p + ': ' + old[:70].replace('\n', '\\n'))
    wr(p, s.replace(old, new, 1))


# 1. Render tab: state for the switch.
sub1(settings,
     '''    var resolutionMode by remember(revision) {
        mutableStateOf(
            LauncherPreferences.DEFAULT_PREF.getString("aerix_resolution_mode", "SCALE")
                ?: "SCALE"
        )
    }
''',
     '''    var resolutionMode by remember(revision) {
        mutableStateOf(
            LauncherPreferences.DEFAULT_PREF.getString("aerix_resolution_mode", "SCALE")
                ?: "SCALE"
        )
    }
    var vulkanRenderer by remember(revision) {
        mutableStateOf(LauncherPreferences.DEFAULT_PREF.getBoolean("rix_vulkan_renderer", false))
    }
''')

# 2. Render tab: the Vulkan Renderer switch, first in the switch cards group.
sub1(settings,
     '''            SettingsCardColumn(modifier = Modifier.fillMaxWidth()) {
                MiraiSwitchSettingsCard(
                    position = CardPosition.Top,
                    title = "Sustained Performance Mode",''',
     '''            SettingsCardColumn(modifier = Modifier.fillMaxWidth()) {
                MiraiSwitchSettingsCard(
                    position = CardPosition.Top,
                    title = "Vulkan Renderer",
                    summary = "Render every instance with Zink (Vulkan). Only rendering changes, so Sodium and other mods keep working. Turn it off to use LTW or the instance renderer.",
                    checked = vulkanRenderer,
                    onCheckedChange = { isOn ->
                        vulkanRenderer = isOn
                        PojavSettingsBridge.writeBoolean(activity, "rix_vulkan_renderer", isOn)
                    }
                )
                MiraiSwitchSettingsCard(
                    position = CardPosition.Middle,
                    title = "Sustained Performance Mode",''')

# 3. Launch path: force Zink while the switch is ON.
sub1(game_activity,
     '''        if (resolvedRenderer == null) resolvedRenderer = launchRenderer;
        boolean plugin = resolvedRenderer.startsWith("plugin:");''',
     '''        if (resolvedRenderer == null) resolvedRenderer = launchRenderer;
        // Rix: the "Vulkan Renderer" switch in the Render tab forces Zink (OpenGL on Vulkan) for
        // every launch, whatever renderer the instance picked. Only the renderer changes, so
        // Sodium and the other mods keep working. With the switch off, LTW stays the default.
        if (LauncherPreferences.DEFAULT_PREF.getBoolean("rix_vulkan_renderer", false)) {
            instanceRenderer = false;
            launchRenderer = Renderers.ZINK_RENDERER;
            resolvedRenderer = launchRenderer;
        }
        boolean plugin = resolvedRenderer.startsWith("plugin:");''')

assert 'rix_vulkan_renderer' in rd(settings) and 'vulkanRenderer' in rd(settings)
assert 'rix_vulkan_renderer' in rd(game_activity)
print('Vulkan Renderer switch added to the Render tab and to the launch path')
