#!/usr/bin/env python3
"""RixLauncher2: electric-neon launcher UI (wallpaper-accent lighting) + remove data collection.
usage: electric_privacy.py <aerix-source-dir> <rix-dir>"""
import os, re, sys

src, rix = os.path.abspath(sys.argv[1]), os.path.abspath(sys.argv[2])
app = f'{src}/app_pojavlauncher'
main = f'{app}/src/main'
pkg = f'{main}/java/net/kdt/pojavlaunch/aerix'
A = f'{pkg}/ui'
B = f'{pkg}/bridge'
T = f'{pkg}/theme'
C = f'{pkg}/components'

def rd(p): return open(p, encoding='utf-8').read()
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

def resub(p, pattern, new, count=1, must=True):
    s = rd(p)
    s2, n = re.subn(pattern, lambda m: new, s, count=count, flags=re.S)
    if n == 0 and must:
        raise SystemExit(f'PATCH FAILED: regex missing in {p}: {pattern[:90]!r}')
    if n > 0:
        wr(p, s2)
    return n

# =====================================================================================
# 1. ELECTRIC THEME COLOURS (deep navy glass + bright electric cyan-blue, no dark red)
# =====================================================================================
surf = f'{T}/AerixSurface.kt'
for old, new in [
    ('Color(0xFF07131D)', 'Color(0xFF040A1C)'),                    # canvas
    ('glass(Color(0x66343839))', 'glass(Color(0x8C0B163A))'),      # panel
    ('glass(Color(0x80515858))', 'glass(Color(0xB3152454))'),      # panelRaised
    ('glass(Color(0x604A5050))', 'glass(Color(0x800A1430))'),      # panelTrack
    ('glass(Color(0x3D596362))', 'glass(Color(0x66224EA8))'),      # panelGlassTint
    ('Color(0x78F2F7F5)', 'Color(0xCC33C8FF)'),                    # border
    ('Color(0x48F2F7F5)', 'Color(0x6633C8FF)'),                    # borderSoft
    ('Color(0xDDF5FFFA)', 'Color(0xFFE8FBFF)'),                    # borderHighlight
    ('Color(0xFF7A8582)', 'Color(0xFF2E62C9)'),                    # glassTint
    ('Color(0xFF91E9FF)', 'Color(0xFF4FD8FF)'),                    # glassBlue
    ('Color(0xFFB7A9FF)', 'Color(0xFF7F8CFF)'),                    # glassViolet
    ('Color(0xFFF3A9D9)', 'Color(0xFFFF7AD9)'),                    # glassRose
    ('Color(0xFF37DCEC)', 'Color(0xFF2CE1FF)'),                    # auroraCyan
    ('Color(0xFF7A71F5)', 'Color(0xFF5B7BFF)'),                    # auroraViolet
    ('Color(0x66000610)', 'Color(0x99000A2E)'),                    # glassShadow
    ('Color(0xFF8DEFE0)', 'Color(0xFF19B5FF)'),                    # accentDefault
    ('Color(0x668DEFE0)', 'Color(0x9919B5FF)'),                    # accentGlow
    ('Color(0x5539C8C1)', 'Color(0x5519B5FF)'),                    # accentContainerDefault
    ('Color(0xFF06201D)', 'Color(0xFF031024)'),                    # onAccentDefault
    ('Color(0xFFC1B5FF)', 'Color(0xFF6FE4FF)'),                    # accentSecondary
    ('Color(0xFFC8D1CF)', 'Color(0xFFC7DAFF)'),                    # textSecondary
    ('Color(0xFF7D909D)', 'Color(0xFF8BA6D9)'),                    # textMuted
]:
    sub(surf, old, new, must=False)

# the current RixLauncher2 build defaults to a dark-red theme: replace it with electric blue
for old, new in [
    ('Color(0xFF160808)', 'Color(0xFF040A1C)'),
    ('val accentDefault = Color(0xFFE53935)', 'val accentDefault = Color(0xFF19B5FF)'),
    ('Color(0x66E53935)', 'Color(0x9919B5FF)'),
    ('Color(0x55B71C1C)', 'Color(0x5519B5FF)'),
    ('val onAccentDefault: Color get() = AerixSolidTheme.current()?.onAccent ?: Color(0xFFFFFFFF)',
     'val onAccentDefault: Color get() = AerixSolidTheme.current()?.onAccent ?: Color(0xFF031024)'),
]:
    sub(surf, old, new, must=False)
_surf_text = rd(surf)
if 'Color(0xFF040A1C)' not in _surf_text or 'accentDefault = Color(0xFF19B5FF)' not in _surf_text:
    raise SystemExit('PATCH FAILED: electric surface colours not applied')

# default bundled wallpaper's own accent (for its normal dark/blue look)
sub(f'{pkg}/components/BundledClips.kt',
    'BundledClip("rix_wallpaper", "RixLauncher2", "Your own clip", Color(0xFFE53935),',
    'BundledClip("rix_wallpaper", "RixLauncher2", "Your own clip", Color(0xFF2AA9FF),',
    must=False)

# current lighting colour = accent saved from the current wallpaper (custom colour)
sub(surf,
    '    val accentDefault = Color(0xFF19B5FF)\n',
    '''    val accentDefault = Color(0xFF19B5FF)

    /**
     * RixLauncher2 electric lighting colour. It follows the current accent, which is saved from
     * the selected wallpaper (custom colour), so the neon rim, glow and lightning change colour
     * with the wallpaper while the electric style stays the same.
     */
    val electric: Color get() = AerixSolidTheme.current()?.accent ?: if (
        AerixPreferences.colorTheme == net.kdt.pojavlaunch.aerix.bridge.AerixColorTheme.CUSTOM
    ) Color(AerixPreferences.customColor) else accentDefault
''')

# =====================================================================================
# 2. ELECTRIC LIGHTNING + GLOW COMPONENTS
# =====================================================================================
wr(f'{T}/RixElectric.kt', '''/*
 * RixLauncher2 electric lighting: neon rim, glow and live lightning arcs drawn in the current
 * wallpaper accent colour. The style never changes; only the colour follows the wallpaper.
 */

package net.kdt.pojavlaunch.aerix.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.min
import kotlin.random.Random

/** One shared flicker clock: draw lambdas read the tick, so only drawing repeats, not recomposition. */
internal object RixElectricClock {
    val tick = mutableIntStateOf(0)
    fun advance() { tick.intValue = tick.intValue + 1 }
}

/** Starts the shared lightning flicker clock once for the whole launcher. */
@Composable
fun RixElectricTicker() {
    val motion = ThemeMotion.rememberEnabled()
    LaunchedEffect(motion) {
        while (motion) {
            delay(130)
            RixElectricClock.advance()
        }
    }
}

private fun DrawScope.drawRixBolts(
    size: Size,
    color: Color,
    intensity: Float,
    boltCount: Int,
    beat: Int,
    stroke: Float
) {
    if (intensity <= 0f || size.minDimension <= 6f) return
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val clamped = intensity.coerceIn(0f, 1.4f)
    val core = lerp(color, Color.White, 0.78f)
    val glow = color.copy(alpha = 0.26f * clamped)
    val mid = color.copy(alpha = 0.70f * clamped)
    val count = boltCount.coerceIn(0, 6)
    val inset = min(w, h) * 0.05f + stroke * 2f
    for (i in 0 until count) {
        val rnd = Random(beat * 7919 + i * 104729 + (w.toInt() shl 4) + h.toInt())
        val edge = rnd.nextInt(4)
        val along = 0.10f + rnd.nextFloat() * 0.58f
        val len = min(w, h) * (0.35f + rnd.nextFloat() * 0.45f)
        val amp = min(w, h) * (0.045f + rnd.nextFloat() * 0.045f)
        val path = Path()
        val steps = 5
        for (s in 0..steps) {
            val t = s / steps.toFloat()
            val jitter = if (s == 0 || s == steps) 0f else (rnd.nextFloat() * 2f - 1f) * amp
            val px: Float
            val py: Float
            when (edge) {
                0 -> { px = w * along + len * t; py = inset + jitter }
                1 -> { px = w - inset - jitter; py = h * along + len * t }
                2 -> { px = w * along + len * t; py = h - inset + jitter }
                else -> { px = inset + jitter; py = h * along + len * t }
            }
            val cx = px.coerceIn(0f, w)
            val cy = py.coerceIn(0f, h)
            if (s == 0) path.moveTo(cx, cy) else path.lineTo(cx, cy)
        }
        drawPath(path, color = glow, style = Stroke(width = stroke * 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, color = mid, style = Stroke(width = stroke * 2.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, color = core, style = Stroke(width = stroke * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * Draws live lightning bolts along the inner edge of any glass element in the wallpaper accent.
 * Call it in a modifier chain after liquidGlass: `.rixLightning(shape = shape)`.
 */
@Composable
fun Modifier.rixLightning(
    shape: Shape,
    color: Color = Color.Unspecified,
    intensity: Float = 1f,
    boltCount: Int = 2
): Modifier {
    if (AerixSolidTheme.isSolid()) return this
    val c = if (color == Color.Unspecified) AerixSurface.electric else color
    val motion = ThemeMotion.rememberEnabled()
    return this.drawWithCache {
        val stroke = 1.3.dp.toPx()
        onDrawWithContent {
            drawContent()
            val beat = if (motion) RixElectricClock.tick.intValue else 0
            drawRixBolts(size, c, intensity, boltCount, beat, stroke)
        }
    }
}

/** Full-screen faint lightning near the display edges, drawn behind the launcher shell. */
@Composable
fun RixElectricField(modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    if (AerixSolidTheme.isSolid()) return
    val c = if (color == Color.Unspecified) AerixSurface.electric else color
    val motion = ThemeMotion.rememberEnabled()
    Canvas(modifier = modifier.fillMaxSize()) {
        val beat = if (motion) RixElectricClock.tick.intValue / 2 else 0
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val stroke = 1.4.dp.toPx()
        val core = lerp(c, Color.White, 0.70f)
        val glow = c.copy(alpha = 0.16f)
        for (i in 0 until 5) {
            val rnd = Random(beat * 6151 + i * 3571 + (w.toInt() shl 3))
            val sx: Float
            val sy: Float
            val ex: Float
            val ey: Float
            when (i % 4) {
                0 -> {
                    sx = 0f; sy = h * (0.08f + rnd.nextFloat() * 0.84f)
                    ex = w * (0.10f + rnd.nextFloat() * 0.10f); ey = sy + h * (rnd.nextFloat() - 0.5f) * 0.18f
                }
                1 -> {
                    sx = w; sy = h * (0.08f + rnd.nextFloat() * 0.84f)
                    ex = w * (0.80f + rnd.nextFloat() * 0.10f); ey = sy + h * (rnd.nextFloat() - 0.5f) * 0.18f
                }
                2 -> {
                    sx = w * (0.12f + rnd.nextFloat() * 0.76f); sy = 0f
                    ex = sx + w * (rnd.nextFloat() - 0.5f) * 0.14f; ey = h * (0.08f + rnd.nextFloat() * 0.08f)
                }
                else -> {
                    sx = w * (0.12f + rnd.nextFloat() * 0.76f); sy = h
                    ex = sx + w * (rnd.nextFloat() - 0.5f) * 0.14f; ey = h * (0.84f + rnd.nextFloat() * 0.08f)
                }
            }
            val dx = ex - sx
            val dy = ey - sy
            val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
            val p = Path()
            p.moveTo(sx.coerceIn(0f, w), sy.coerceIn(0f, h))
            val steps = 6
            for (s in 1..steps) {
                val t = s / steps.toFloat()
                val nx = sx + dx * t
                val ny = sy + dy * t
                val jitter = if (s == steps) 0f else (rnd.nextFloat() * 2f - 1f) * len * 0.10f
                val px = (nx - dy * jitter / len).coerceIn(0f, w)
                val py = (ny + dx * jitter / len).coerceIn(0f, h)
                p.lineTo(px, py)
            }
            drawPath(p, color = glow, style = Stroke(width = stroke * 3.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(p, color = core.copy(alpha = 0.55f), style = Stroke(width = stroke * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
''')

# ---- liquidGlass: electric rim + accent-tinted glow instead of neutral white glass ----
wr(f'{C}/LiquidGlass.kt', '''/*
 * Aerix Launcher UI layer for PojavLauncher.
 * Ported from mirai-launcher- (Zalith Launcher 2 fork):
 *   MiraiLauncher/src/main/java/com/movtery/zalithlauncher/ui/components/LiquidGlass.kt
 * Zalith Launcher 2 Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package net.kdt.pojavlaunch.aerix.components

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.kdt.pojavlaunch.aerix.theme.AerixMetrics
import net.kdt.pojavlaunch.aerix.theme.AerixSpacing
import net.kdt.pojavlaunch.aerix.theme.AerixSolidTheme
import net.kdt.pojavlaunch.aerix.theme.AerixSurface

/**
 * Electric glass treatment shared by every RixLauncher2 panel, rail and button: the current
 * wallpaper accent drives a neon rim, an inner glow and a coloured outer shadow. The style stays
 * the same; only the colour changes with the wallpaper.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color = AerixSurface.glassTint,
    strength: Float = 1f,
    elevation: Dp = AerixMetrics.glassSurfaceElevation,
    clipContent: Boolean = true
): Modifier {
    // The solid dashboard themes draw flat panels: no sheen, no rim, no shadow, and a
    // deliberate matte fill so surfaces that never named a color still read as cards.
    val solid = AerixSolidTheme.current()
    if (solid != null) return this.background(solid.panel, shape)
    val intensity = strength.coerceIn(0f, 1f)
    val electric = AerixSurface.electric
    val glowColor = electric.copy(alpha = 0.85f)
    val shadowed = this.shadow(
        elevation = (elevation + 3.dp) * (0.5f + 0.5f * intensity),
        shape = shape,
        clip = false,
        ambientColor = glowColor,
        spotColor = glowColor
    )
    val glassModifier = if (clipContent) shadowed.clip(shape) else shadowed

    return glassModifier.drawWithCache {
        val width = size.width.coerceAtLeast(1f)
        val height = size.height.coerceAtLeast(1f)
        val bright = lerp(electric, Color.White, 0.58f)
        val sheen = Brush.linearGradient(
            colors = listOf(
                bright.copy(alpha = 0.16f * intensity),
                electric.copy(alpha = 0.06f * intensity),
                tint.copy(alpha = 0.05f * intensity),
                Color.Transparent
            ),
            start = Offset.Zero,
            end = Offset(width, height)
        )
        val rim = Brush.linearGradient(
            colors = listOf(
                bright,
                electric,
                electric.copy(alpha = 0.72f),
                bright
            ),
            start = Offset.Zero,
            end = Offset(width, height)
        )
        val outline = shape.createOutline(size, layoutDirection, this)
        val rimWidth = AerixSpacing.hairline.toPx() * (1f + 0.35f * intensity)

        onDrawWithContent {
            drawOutline(outline = outline, color = Color.Black.copy(alpha = 0.20f * intensity))
            drawOutline(outline = outline, brush = sheen)
            drawContent()
            if (rimWidth > 0f) {
                drawOutline(outline, color = electric.copy(alpha = 0.24f * intensity), style = Stroke(width = rimWidth * 5.5f))
                drawOutline(outline, color = electric.copy(alpha = 0.52f * intensity), style = Stroke(width = rimWidth * 2.6f))
                drawOutline(outline, brush = rim, style = Stroke(width = rimWidth))
            }
        }
    }
}
''')

# ---- wire lightning into shared components ----
ac = f'{C}/AerixComponents.kt'
sub(ac, 'import net.kdt.pojavlaunch.aerix.theme.AerixSurface\n',
       'import net.kdt.pojavlaunch.aerix.theme.AerixSurface\nimport net.kdt.pojavlaunch.aerix.theme.rixLightning\n')
sub(ac, '''    val base = modifier
        .liquidGlass(shape = shape, tint = tint, strength = strength)
        .background(panelColor, shape)''',
       '''    val base = modifier
        .liquidGlass(shape = shape, tint = tint, strength = strength)
        .rixLightning(shape = shape, intensity = strength, boltCount = 1)
        .background(panelColor, shape)''')
sub(ac, '''            .liquidGlass(shape = CircleShape, tint = accent, strength = 0.92f, elevation = AerixMetrics.glassSelectedElevation),''',
       '''            .liquidGlass(shape = CircleShape, tint = accent, strength = 0.92f, elevation = AerixMetrics.glassSelectedElevation)
            .rixLightning(shape = CircleShape, intensity = 1f, boltCount = 2),''')
sub(ac, '''            .liquidGlass(shape = CircleShape, strength = 0.6f, elevation = AerixMetrics.glassSubtleElevation),''',
       '''            .liquidGlass(shape = CircleShape, strength = 0.6f, elevation = AerixMetrics.glassSubtleElevation)
            .rixLightning(shape = CircleShape, intensity = 0.7f, boltCount = 1),''')
sub(ac, '''            .liquidGlass(shape = CircleShape, strength = 0.6f)
            .background(AerixSurface.panel, CircleShape)''',
       '''            .liquidGlass(shape = CircleShape, strength = 0.6f)
            .rixLightning(shape = CircleShape, intensity = 0.75f, boltCount = 2)
            .background(AerixSurface.panel, CircleShape)''')
sub(ac, '''            .liquidGlass(shape = shape, tint = accent, strength = 0.7f)
            .background(AerixSurface.panel, shape)''',
       '''            .liquidGlass(shape = shape, tint = accent, strength = 0.7f)
            .rixLightning(shape = shape, intensity = 0.7f, boltCount = 1)
            .background(AerixSurface.panel, shape)''')

ms = f'{C}/MiraiSettingsComponents.kt'
sub(ms, 'import net.kdt.pojavlaunch.aerix.theme.AerixThemeManager\n',
       'import net.kdt.pojavlaunch.aerix.theme.AerixThemeManager\nimport net.kdt.pojavlaunch.aerix.theme.rixLightning\n')
sub(ms, '''                elevation = AerixMetrics.glassSelectedElevation
            )
            .selectableGroup()''',
       '''                elevation = AerixMetrics.glassSelectedElevation
            )
            .rixLightning(shape = CircleShape, intensity = 0.8f, boltCount = 2)
            .selectableGroup()''')

nr = f'{A}/AerixNavigationRail.kt'
sub(nr, 'import net.kdt.pojavlaunch.aerix.theme.AerixThemeManager\n',
       'import net.kdt.pojavlaunch.aerix.theme.AerixThemeManager\nimport net.kdt.pojavlaunch.aerix.theme.rixLightning\n')
sub(nr, '.liquidGlass(shape = CircleShape, tint = AerixSurface.glassTint, strength = 0.94f, elevation = AerixMetrics.glassRailElevation),',
       '.liquidGlass(shape = CircleShape, tint = AerixSurface.glassTint, strength = 0.94f, elevation = AerixMetrics.glassRailElevation)\n            .rixLightning(shape = CircleShape, intensity = 1f, boltCount = 4),',
       count=0)

hs = f'{A}/screens/HomeScreen.kt'
sub(hs, 'import net.kdt.pojavlaunch.aerix.theme.AerixThemeManager\n',
       'import net.kdt.pojavlaunch.aerix.theme.AerixThemeManager\nimport net.kdt.pojavlaunch.aerix.theme.rixLightning\n')
sub(hs, '''        modifier = modifier.liquidGlass(shape = shape, tint = accent, strength = 0.82f, elevation = AerixMetrics.glassSubtleElevation),''',
       '''        modifier = modifier.liquidGlass(shape = shape, tint = accent, strength = 0.82f, elevation = AerixMetrics.glassSubtleElevation)
            .rixLightning(shape = shape, intensity = 0.85f, boltCount = 2),''')
sub(hs, '''        modifier = modifier.liquidGlass(shape = RoundedCornerShape(AerixRadii.card), strength = 0.75f),''',
       '''        modifier = modifier.liquidGlass(shape = RoundedCornerShape(AerixRadii.card), strength = 0.75f)
            .rixLightning(shape = RoundedCornerShape(AerixRadii.card), intensity = 0.9f, boltCount = 2),''')
sub(hs, '''                        .padding(bottom = AerixSpacing.smPlus)
                        .height(42.dp),
                    shape = RoundedCornerShape(AerixRadii.panel),
                    color = accent,
                    contentColor = AerixSurface.onAccent,''',
       '''                        .padding(bottom = AerixSpacing.smPlus)
                        .rixLightning(shape = RoundedCornerShape(AerixRadii.panel), intensity = 1.1f, boltCount = 3)
                        .height(42.dp),
                    shape = RoundedCornerShape(AerixRadii.panel),
                    color = accent,
                    contentColor = AerixSurface.onAccent,
                    border = BorderStroke(1.5.dp, AerixSurface.borderHighlight),''')

# new reshaped home screen: electric lighting on the top tabs, corner chips, play panel and PLAY
sub(hs, '''            Surface(
                shape = RoundedCornerShape(999.dp),
                color = AerixSurface.canvas.copy(alpha = panelAlpha),
                border = BorderStroke(AerixSpacing.hairline, AerixSurface.borderSoft)
            ) {''',
       '''            Surface(
                modifier = Modifier
                    .liquidGlass(shape = RoundedCornerShape(999.dp), tint = accent, strength = 0.9f, elevation = 0.dp)
                    .rixLightning(shape = RoundedCornerShape(999.dp), intensity = 0.9f, boltCount = 2),
                shape = RoundedCornerShape(999.dp),
                color = AerixSurface.canvas.copy(alpha = panelAlpha),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
            ) {''')
sub(hs, '''            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(AerixRadii.cardSmall),
                color = AerixSurface.panel.copy(alpha = panelAlpha),
                border = BorderStroke(AerixSpacing.hairline, AerixSurface.borderSoft),
                onClick = actions.instanceSelector
            ) {''',
       '''            Surface(
                modifier = Modifier.fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(AerixRadii.cardSmall), tint = accent, strength = 0.85f)
                    .rixLightning(shape = RoundedCornerShape(AerixRadii.cardSmall), intensity = 0.9f, boltCount = 2),
                shape = RoundedCornerShape(AerixRadii.cardSmall),
                color = AerixSurface.panel.copy(alpha = panelAlpha),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                onClick = actions.instanceSelector
            ) {''')
sub(hs, '''            Surface(
                modifier = Modifier.fillMaxWidth().height(buttonHeight)
                    .guideAnchor(AerixGuideState.PLAY),
                shape = RoundedCornerShape(buttonRadius),
                color = accent,
                contentColor = AerixSurface.onAccent,
                onClick = if (selected != null) actions.play else actions.instanceSelector
            ) {''',
       '''            Surface(
                modifier = Modifier.fillMaxWidth().height(buttonHeight)
                    .rixLightning(shape = RoundedCornerShape(buttonRadius), intensity = 1.2f, boltCount = 3)
                    .guideAnchor(AerixGuideState.PLAY),
                shape = RoundedCornerShape(buttonRadius),
                color = accent,
                contentColor = AerixSurface.onAccent,
                border = BorderStroke(1.5.dp, AerixSurface.borderHighlight),
                onClick = if (selected != null) actions.play else actions.instanceSelector
            ) {''')
sub(hs, '''private fun HomeTopTab(label: String, iconRes: Int, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),''',
       '''private fun HomeTopTab(label: String, iconRes: Int, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .liquidGlass(shape = RoundedCornerShape(999.dp), tint = accent, strength = if (selected) 0.95f else 0.72f, elevation = 0.dp)
            .rixLightning(shape = RoundedCornerShape(999.dp), intensity = if (selected) 1.15f else 0.7f, boltCount = 2),
        shape = RoundedCornerShape(999.dp),''')
sub(hs, '''private fun HomeCornerChip(label: String, iconRes: Int, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),''',
       '''private fun HomeCornerChip(label: String, iconRes: Int, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .liquidGlass(shape = RoundedCornerShape(999.dp), tint = AerixSurface.accent, strength = 0.75f, elevation = 0.dp)
            .rixLightning(shape = RoundedCornerShape(999.dp), intensity = 0.75f, boltCount = 2),
        shape = RoundedCornerShape(999.dp),''')

# ticker + background lightning field
th = f'{T}/AerixTheme.kt'
sub(th, '    MaterialTheme(\n', '    RixElectricTicker()\n    MaterialTheme(\n')
ls = f'{A}/AerixLauncherScreen.kt'
sub(ls, 'import net.kdt.pojavlaunch.aerix.theme.AerixThemeManager\n',
       'import net.kdt.pojavlaunch.aerix.theme.AerixThemeManager\nimport net.kdt.pojavlaunch.aerix.theme.RixElectricField\n')
sub(ls, 'AerixBackground {\n      FestivalEffectsHost',
       'AerixBackground {\n      RixElectricField(modifier = Modifier.fillMaxSize())\n      FestivalEffectsHost')

# lighting colour follows every wallpaper, including imported clips
tm = f'{T}/AerixThemeManager.kt'
sub(tm, '''    fun applyClip(file: File) {
        AerixPreferences.saveSelectedWallpaper(clipId(file))
        wallpaperRevision++
    }''',
       '''    fun applyClip(file: File) {
        AerixPreferences.saveSelectedWallpaper(clipId(file))
        // RixLauncher2: sample the clip's own colour so the electric lighting matches the wallpaper.
        val accent = runCatching {
            val retriever = android.media.MediaMetadataRetriever()
            retriever.setDataSource(file.absolutePath)
            val frame = retriever.getFrameAtTime(0L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            runCatching { retriever.release() }
            val sample = frame ?: return@runCatching null
            val color = extractVibrantAccent(sample)
            sample.recycle()
            color
        }.getOrNull() ?: runCatching {
            val options = BitmapFactory.Options().apply { inSampleSize = 8 }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, options) ?: return@runCatching null
            val color = extractVibrantAccent(bmp)
            bmp.recycle()
            color
        }.getOrNull()
        if (accent != null) {
            AerixPreferences.saveCustomColor(accent.toArgb())
            AerixPreferences.saveColorTheme(AerixColorTheme.CUSTOM)
        }
        wallpaperRevision++
    }''')

# =====================================================================================
# 3. PRIVACY: NO DATA COLLECTION / NO REMOTE SOCIAL SERVICE / NO PRESENCE
# =====================================================================================
sb = f'{pkg}/social/SocialBackend.kt'
s = rd(sb)
# all remote calls now point at a disabled local address
assert 'const val PROJECT_URL = "https://lktupxfszfefsoyksfkg.supabase.co"' in s
s = s.replace('const val PROJECT_URL = "https://lktupxfszfefsoyksfkg.supabase.co"',
              'const val PROJECT_URL = "http://127.0.0.1:9" // RixLauncher2: remote social service disabled')
s = s.replace('const val PUBLISHABLE_KEY = "sb_publishable_mA8stbSVwAg4Il3xgHDH5g_9a7WwojI"',
              'const val PUBLISHABLE_KEY = "rix-offline" // RixLauncher2: disabled')
wr(sb, s)
# stored session data is wiped and never restored; attach starts no background work
resub(sb,
    r'@JvmStatic\s*\n\s*fun initPassive\(context: Context\) \{.*?\n    \}\s*\n\s*@JvmStatic\s*\n\s*fun attach\(context: Context\) \{.*?\n    \}',
    '''@JvmStatic
    fun initPassive(context: Context) {
        val app = context.applicationContext
        appContext = app
        SocialInboxJobService.cancel(app)
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // RixLauncher2: delete any saved social/account data and stay signed out (no collection).
        prefs.edit().clear().apply()
        signedIn = false
        refreshToken = null
        userId = null
        email = null
    }

    @JvmStatic
    fun attach(context: Context) {
        // RixLauncher2: social service disabled - no presence, websocket, messaging or sync starts.
        initPassive(context)
    }''')
# hard block at the HTTP layer: no social request can ever leave the device
resub(sb,
    r'private fun callRaw\(\s*\n\s*method: String,.*?\n    \}\s*\n\s*private fun call\(',
    '''private fun callRaw(
        method: String,
        url: String,
        body: String? = null,
        authenticated: Boolean = true,
        extraHeaders: Map<String, String> = emptyMap()
    ): RawHttpResult {
        // RixLauncher2: every remote social/account request is disabled. Nothing leaves this device.
        return RawHttpResult(-1, "Remote service disabled", null)
    }

    private fun call(''')

# realtime websocket disabled
rt = f'{pkg}/social/SocialRealtime.kt'
sub(rt, '''        userId: String
    ) {
        val wsBase = supabaseHttpUrl''',
       '''        userId: String
    ) {
        // RixLauncher2: realtime WebSocket (presence, chat) disabled.
        return
        val wsBase = supabaseHttpUrl''')

# Aerix cloud account auth URL disabled
at = f'{main}/java/net/kdt/pojavlaunch/authenticator/AuthType.java'
sub(at, 'https://lktupxfszfefsoyksfkg.supabase.co/functions/v1/aerix-auth', 'http://127.0.0.1:9/disabled')

# Remaining Supabase string anywhere else in launcher code
for root, _, files in os.walk(f'{main}/java'):
    for f in files:
        if not f.endswith(('.kt', '.java')):
            continue
        p = os.path.join(root, f)
        t = rd(p)
        if 'lktupxfszfefsoyksfkg.supabase.co' in t:
            wr(p, t.replace('https://lktupxfszfefsoyksfkg.supabase.co', 'http://127.0.0.1:9'))
            print('disabled remote endpoint in', os.path.relpath(p, main))

# Discord Rich Presence off by default and cannot be turned on (no activity leaves the device)
prefs = f'{B}/AerixPreferences.kt'
sub(prefs, 'var discordPresenceEnabled by mutableStateOf(true)', 'var discordPresenceEnabled by mutableStateOf(false)')
sub(prefs, 'discordPresenceEnabled = p.getBoolean(KEY_DISCORD_PRESENCE, true)', 'discordPresenceEnabled = false // RixLauncher2: presence sharing removed')
sub(prefs, '''    fun saveDiscordPresenceEnabled(value: Boolean) {
        discordPresenceEnabled = value
        edit { putBoolean(KEY_DISCORD_PRESENCE, value) }
    }''',
       '''    fun saveDiscordPresenceEnabled(value: Boolean) {
        // RixLauncher2: presence sharing removed; always off.
        discordPresenceEnabled = false
        edit { putBoolean(KEY_DISCORD_PRESENCE, false) }
    }''')

# ---- hide social / cloud-account entry points from the UI ----
# Home quick tiles: socials tile -> Create instance
sub(hs, 'Triple(R.drawable.aerix_ic_people, stringResource(R.string.aerix_home_quick_socials) to socialSubtitle, accent to actions.socials),',
       'Triple(R.drawable.aerix_ic_add, "Create Instance".uppercase() to "Start a new Minecraft instance", accent to actions.create),')
# Home: no cloud account sign-in card
sub(hs, '        AerixAccountHomeCard(accent, actions.aerixAccount)\n', '')
sub(hs, '        item { AerixAccountHomeCard(accent, actions.aerixAccount) }\n', '')
# in-game menu: no Friends/social button
gms = f'{A}/game/GameMenuScreen.kt'
sub(gms, '''                    CompactMenuButton(
                        label = stringResource(R.string.aerix_home_quick_socials),
                        iconRes = R.drawable.aerix_ic_people,
                        color = palette.tiles[4],
                        compact = compact,
                        height = rowHeight,
                        badgeCount = net.kdt.pojavlaunch.aerix.social.SocialBackend.totalActionableBadge,
                        onClick = onOpenSocials
                    )
''', '')
# quick tools: no cloud account / social profile rows
qt = f'{A}/screens/QuickToolsScreen.kt'
sub(qt, '''            ToolRow("Rix account", "Sign in to your Rix community account", R.drawable.aerix_ic_person_outlined) {
                navigate(LauncherSection.AERIX_ACCOUNT)
            }
''', '')
sub(qt, '''            ToolRow("Social profile", "Friends, messages, parties and your Rix profile", R.drawable.aerix_ic_person_outlined) {
                SocialsNavigation.requestMyProfile()
                navigate(LauncherSection.SOCIALS)
            }
''', '')
# accounts screen: no Aerix cloud login pill
acc = f'{A}/screens/AccountsScreen.kt'
sub(acc, '''                MiraiTopAccountPill(
                    text = "Rix",
                    onClick = {
                        if (net.kdt.pojavlaunch.aerix.social.SocialBackend.signedIn) {
                            AuthType.AERIX.createAuth().createAccount(PojavAccountBridge, "")
                        } else {
                            Toast.makeText(activity, "Sign in to Rix Social and choose a game name first", Toast.LENGTH_LONG).show()
                            AerixNav.navigate(LauncherSection.SOCIALS)
                        }
                    }
                )
''', '')

print('RixLauncher2 electric theme + privacy hardening done')
