#!/usr/bin/env python3
"""RixLauncher2: FastClient-style desktop-window home and static electric lighting (no animation).
Runs after electric_privacy.py. usage: fastclient_ui.py <aerix-source-dir> <rix-dir>"""
import os, re, sys

src, rix = os.path.abspath(sys.argv[1]), os.path.abspath(sys.argv[2])
app = f'{src}/app_pojavlauncher'
main = f'{app}/src/main'
pkg = f'{main}/java/net/kdt/pojavlaunch/aerix'
A = f'{pkg}/ui'
T = f'{pkg}/theme'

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

# 1. Static electric lighting: same rim/glow/arcs, no ticker, no flicker animation.
wr(f'{T}/RixElectric.kt', '''
/*
 * RixLauncher2 electric lighting: static neon rim, glow and lightning arcs drawn in the current
 * wallpaper accent colour. The style never changes and nothing animates; only the colour follows
 * the wallpaper.
 */

package net.kdt.pojavlaunch.aerix.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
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
import kotlin.math.hypot
import kotlin.math.min
import kotlin.random.Random

private fun DrawScope.drawRixBolts(
    size: Size,
    color: Color,
    intensity: Float,
    boltCount: Int,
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
        val rnd = Random(i * 104729 + (w.toInt() shl 4) + h.toInt())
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
 * Draws static lightning arcs along the inner edge of any glass element in the wallpaper accent.
 * Call it in a modifier chain after liquidGlass: `.rixLightning(shape = shape)`. There is no
 * animation; the arcs are fixed in place.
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
    return this.drawWithCache {
        val stroke = 1.3.dp.toPx()
        onDrawWithContent {
            drawContent()
            drawRixBolts(size, c, intensity, boltCount, stroke)
        }
    }
}

/** Full-screen static faint lightning near the display edges, drawn behind the launcher shell. */
@Composable
fun RixElectricField(modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    if (AerixSolidTheme.isSolid()) return
    val c = if (color == Color.Unspecified) AerixSurface.electric else color
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val stroke = 1.4.dp.toPx()
        val core = lerp(c, Color.White, 0.70f)
        val glow = c.copy(alpha = 0.16f)
        for (i in 0 until 5) {
            val rnd = Random(i * 3571 + (w.toInt() shl 3))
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
# Remove the old flicker ticker call if electric_privacy.py inserted it.
sub(f'{T}/AerixTheme.kt', '    RixElectricTicker()\n', '', must=False)

# 2. FastClient-style desktop window home (left sidebar, stage, right column).
wr(f'{A}/screens/FastClientHome.kt', '''
/*
 * RixLauncher2 home: a desktop-client style window over the wallpaper. Left labeled sidebar,
 * centre character stage with profile + Play, and a right column with Friends, Servers and News.
 * The electric rim is static; its colour follows the current wallpaper accent.
 */

package net.kdt.pojavlaunch.aerix.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import net.kdt.pojavlaunch.BuildConfig
import net.kdt.pojavlaunch.R
import net.kdt.pojavlaunch.aerix.bridge.AerixAccount
import net.kdt.pojavlaunch.aerix.bridge.AerixInstance
import net.kdt.pojavlaunch.aerix.bridge.GameDownloadTarget
import net.kdt.pojavlaunch.aerix.bridge.PojavAccountBridge
import net.kdt.pojavlaunch.aerix.bridge.PojavInstanceBridge
import net.kdt.pojavlaunch.aerix.bridge.PojavLaunchBridge
import net.kdt.pojavlaunch.aerix.components.AerixImageWell
import net.kdt.pojavlaunch.aerix.components.AerixSkinPreview3D
import net.kdt.pojavlaunch.aerix.components.liquidGlass
import net.kdt.pojavlaunch.aerix.servers.SavedServer
import net.kdt.pojavlaunch.aerix.servers.SavedServers
import net.kdt.pojavlaunch.aerix.theme.AerixSurface
import net.kdt.pojavlaunch.aerix.theme.rixLightning
import net.kdt.pojavlaunch.aerix.ui.LauncherSection

@Composable
fun FastClientHome(activity: FragmentActivity, navigate: (LauncherSection) -> Unit) {
    LaunchedEffect(Unit) { PojavAccountBridge.ensureLoaded() }
    val account = PojavAccountBridge.current
    val selected = PojavInstanceBridge.selected
    val accent = AerixSurface.electric
    val context = LocalContext.current
    val servers = remember { runCatching { SavedServers.load(context) }.getOrDefault(emptyList<SavedServer>()) }
    val version = runCatching { BuildConfig.VERSION_NAME }.getOrDefault("2.5")
    var dollAzimuth by remember(account?.username) { mutableFloatStateOf(28f) }
    val mcVersion = selected?.let { GameDownloadTarget.minecraftVersionIn(it.versionId) ?: it.versionId }
    val subtitle = if (selected != null) "RixLauncher2 · ${selected.name} · $mcVersion" else "RixLauncher2 · Choose an instance"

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
                .liquidGlass(shape = windowShape, tint = accent, strength = 0.9f, elevation = 0.dp)
                .rixLightning(shape = windowShape, intensity = 0.8f, boltCount = 3),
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
                        FastClientStage(
                            account = account,
                            selected = selected,
                            accent = accent,
                            subtitle = subtitle,
                            compact = compact,
                            azimuth = dollAzimuth,
                            onAzimuth = { dollAzimuth = it },
                            onPlay = {
                                if (selected != null) PojavLaunchBridge.play(activity) else navigate(LauncherSection.INSTANCE_SELECTOR)
                            },
                            onInstance = { navigate(LauncherSection.INSTANCE_SELECTOR) },
                            onTools = { navigate(LauncherSection.QUICK_TOOLS) },
                            onEdit = {
                                if (selected != null) PojavInstanceBridge.edit(activity, selected) else navigate(LauncherSection.CREATE_INSTANCE)
                            },
                            onAccount = { navigate(LauncherSection.ACCOUNTS) }
                        )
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

@Composable
private fun FastClientTopBar(
    account: AerixAccount?,
    accent: Color,
    compact: Boolean,
    height: Dp,
    onBell: () -> Unit,
    onAccount: () -> Unit,
    onClient: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(height).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(if (compact) 20.dp else 24.dp),
            shape = RoundedCornerShape(6.dp),
            color = accent.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
            onClick = onClient
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_aerix_mark),
                    contentDescription = "Rix",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(if (compact) 15.dp else 18.dp)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "RIXLAUNCHER2",
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = if (compact) 10.sp else 12.sp,
            letterSpacing = 1.1.sp
        )
        Spacer(Modifier.weight(1f))
        Surface(
            shape = CircleShape,
            color = AerixSurface.panel.copy(alpha = 0.70f),
            border = BorderStroke(1.dp, AerixSurface.borderSoft),
            onClick = onBell
        ) {
            Icon(
                painter = painterResource(R.drawable.aerix_ic_bell),
                contentDescription = "Notifications",
                tint = AerixSurface.textSecondary,
                modifier = Modifier.padding(if (compact) 5.dp else 7.dp).size(if (compact) 12.dp else 14.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = AerixSurface.panel.copy(alpha = 0.70f),
            border = BorderStroke(1.dp, AerixSurface.borderSoft),
            onClick = onAccount
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AerixImageWell(
                    image = account?.face,
                    fallback = R.drawable.aerix_head_steve,
                    size = if (compact) 16.dp else 19.dp,
                    radius = 9.dp
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = account?.username ?: "Add Account",
                    color = AerixSurface.textPrimary,
                    fontSize = if (compact) 8.sp else 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 76.dp)
                )
                Icon(
                    painter = painterResource(R.drawable.aerix_ic_arrow_drop_down_rounded),
                    contentDescription = null,
                    tint = AerixSurface.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = CircleShape,
            color = accent.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
            onClick = onClient
        ) {
            Icon(
                painter = painterResource(R.drawable.aerix_ic_client_crystal),
                contentDescription = "Clients",
                tint = accent,
                modifier = Modifier.padding(if (compact) 5.dp else 6.dp).size(if (compact) 12.dp else 14.dp)
            )
        }
    }
}

@Composable
private fun FastClientSidebar(
    accent: Color,
    version: String,
    width: Dp,
    compact: Boolean,
    onHome: () -> Unit,
    onAccounts: () -> Unit,
    onExplore: () -> Unit,
    onChat: () -> Unit,
    onLooks: () -> Unit,
    onServers: () -> Unit,
    onStore: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 3.dp)
    ) {
        FastSideItem("PLAY", R.drawable.aerix_ic_home_filled, selected = true, accent = accent, compact = compact, onClick = onHome)
        FastSideItem("PROFILES", R.drawable.aerix_ic_person_outlined, selected = false, accent = accent, compact = compact, onClick = onAccounts)
        FastSideItem("EXPLORE", R.drawable.aerix_ic_public, selected = false, accent = accent, compact = compact, onClick = onExplore)
        FastSideItem("CHAT", R.drawable.aerix_ic_chat, selected = false, accent = accent, compact = compact, onClick = onChat)
        FastSideItem("LOOKS", R.drawable.aerix_ic_style_outlined, selected = false, accent = accent, compact = compact, onClick = onLooks)
        FastSideItem("SERVERS", R.drawable.aerix_ic_sports_esports_outlined, selected = false, accent = accent, compact = compact, onClick = onServers)
        FastSideItem("STORE", R.drawable.aerix_ic_archive_filled, selected = false, accent = accent, compact = compact, onClick = onStore)
        Spacer(Modifier.height(if (compact) 2.dp else 6.dp))
        FastSideItem("SETTINGS", R.drawable.aerix_ic_settings_filled, selected = false, accent = accent, compact = compact, onClick = onSettings)
        Spacer(Modifier.height(2.dp))
        Text(
            text = "v$version",
            color = AerixSurface.textMuted,
            fontSize = 7.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun FastSideItem(
    label: String,
    iconRes: Int,
    selected: Boolean,
    accent: Color,
    compact: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    Surface(
        modifier = Modifier.fillMaxWidth().height(if (compact) 34.dp else 44.dp),
        shape = shape,
        color = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.55f)) else null,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = if (selected) accent else AerixSurface.textSecondary,
                modifier = Modifier.size(if (compact) 14.dp else 16.dp)
            )
            Text(
                text = label,
                color = if (selected) accent else AerixSurface.textSecondary,
                fontSize = if (compact) 6.sp else 7.sp,
                lineHeight = if (compact) 7.sp else 8.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FastClientStage(
    account: AerixAccount?,
    selected: AerixInstance?,
    accent: Color,
    subtitle: String,
    compact: Boolean,
    azimuth: Float,
    onAzimuth: (Float) -> Unit,
    onPlay: () -> Unit,
    onInstance: () -> Unit,
    onTools: () -> Unit,
    onEdit: () -> Unit,
    onAccount: () -> Unit
) {
    val currentAzimuth by rememberUpdatedState(azimuth)
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val glow = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.04f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.46f),
                        radius = size.minDimension * 0.72f
                    )
                    onDrawBehind { drawRect(glow) }
                },
            contentAlignment = Alignment.Center
        ) {
            AerixSkinPreview3D(
                account = account,
                azimuth = azimuth.toInt().mod(360),
                interactionEnabled = false,
                useClientCape = true,
                showOfficialCape = true,
                animationName = "NewIdle",
                cameraDistance = 48,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = 10.dp,
                        end = 10.dp,
                        top = if (compact) 30.dp else 42.dp,
                        bottom = if (compact) 78.dp else 96.dp
                    )
                    .pointerInput(account?.username) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            onAzimuth((currentAzimuth - dragAmount * 0.45f).mod(360f))
                        }
                    }
            )
        }
        Surface(
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            shape = CircleShape,
            color = AerixSurface.panel.copy(alpha = 0.75f),
            border = BorderStroke(1.dp, AerixSurface.borderSoft),
            onClick = onEdit
        ) {
            Icon(
                painter = painterResource(R.drawable.aerix_ic_edit_outlined),
                contentDescription = "Edit instance",
                tint = AerixSurface.textSecondary,
                modifier = Modifier.padding(7.dp).size(13.dp)
            )
        }
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 8.dp, bottom = if (compact) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Row(
                modifier = Modifier.clickable(onClick = onInstance),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = account?.username ?: "Add Account",
                    color = Color.White,
                    fontSize = if (compact) 16.sp else 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    painter = painterResource(R.drawable.aerix_ic_arrow_drop_down_rounded),
                    contentDescription = "Choose instance",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = subtitle,
                color = AerixSurface.textSecondary,
                fontSize = if (compact) 9.sp else 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onInstance)
            )
            Spacer(Modifier.height(if (compact) 5.dp else 8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .height(if (compact) 34.dp else 40.dp)
                        .widthIn(min = if (compact) 108.dp else 126.dp)
                        .rixLightning(shape = RoundedCornerShape(8.dp), intensity = 1.0f, boltCount = 2),
                    shape = RoundedCornerShape(8.dp),
                    color = accent,
                    contentColor = AerixSurface.onAccent,
                    border = BorderStroke(1.dp, AerixSurface.borderHighlight),
                    onClick = onPlay
                ) {
                    Row(
                        modifier = Modifier.fillMaxHeight().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.aerix_ic_play_arrow_filled),
                            contentDescription = "Play",
                            tint = AerixSurface.onAccent,
                            modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Play",
                            color = AerixSurface.onAccent,
                            fontSize = if (compact) 12.sp else 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AerixSurface.panel.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, AerixSurface.borderSoft),
                    onClick = onTools
                ) {
                    Icon(
                        painter = painterResource(R.drawable.aerix_ic_build_outlined),
                        contentDescription = "Quick tools",
                        tint = AerixSurface.textSecondary,
                        modifier = Modifier.padding(if (compact) 8.dp else 10.dp).size(if (compact) 14.dp else 16.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AerixSurface.panel.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, AerixSurface.borderSoft),
                    onClick = onAccount
                ) {
                    Icon(
                        painter = painterResource(R.drawable.aerix_ic_person_outlined),
                        contentDescription = "Accounts",
                        tint = AerixSurface.textSecondary,
                        modifier = Modifier.padding(if (compact) 8.dp else 10.dp).size(if (compact) 14.dp else 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FastClientRightPanel(
    accent: Color,
    servers: List<SavedServer>,
    version: String,
    compact: Boolean,
    width: Dp,
    onFriends: () -> Unit,
    onServers: () -> Unit,
    onNews: () -> Unit,
    onExplore: () -> Unit,
    onStore: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(end = 6.dp, top = 2.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        FastRightCard(title = "FRIENDS", accent = accent) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.aerix_ic_group_outlined),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Stay connected", color = Color.White, fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Social services are disabled. Your data stays on this device.",
                        color = AerixSurface.textSecondary,
                        fontSize = if (compact) 7.sp else 8.sp,
                        lineHeight = if (compact) 9.sp else 10.sp
                    )
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth().height(if (compact) 24.dp else 28.dp),
                shape = RoundedCornerShape(6.dp),
                color = accent,
                contentColor = AerixSurface.onAccent,
                onClick = onFriends
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("Open Friends", color = AerixSurface.onAccent, fontSize = if (compact) 8.sp else 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        FastRightCard(title = "SERVERS", accent = accent) {
            if (servers.isEmpty()) {
                FastServerRow(title = "No saved servers", subtitle = "Tap to add or browse", accent = accent, onClick = onServers)
                FastServerRow(title = "Explore", subtitle = "Modpacks, clients and more", accent = accent, onClick = onExplore)
                FastServerRow(title = "Store", subtitle = "Our modpacks", accent = accent, onClick = onStore)
            } else {
                servers.take(3).forEach { server ->
                    FastServerRow(title = server.name, subtitle = server.address, accent = accent, onClick = onServers)
                }
                if (servers.size < 3) {
                    FastServerRow(title = "All servers", subtitle = "Add or manage servers", accent = accent, onClick = onServers)
                }
            }
        }
        FastRightCard(title = "LATEST NEWS", accent = accent, trailing = "Changelog" to onNews) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = AerixSurface.panelRaised.copy(alpha = 0.80f),
                border = BorderStroke(1.dp, AerixSurface.borderSoft),
                onClick = onNews
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 44.dp else 58.dp)
                        .drawWithCache {
                            val brush = Brush.linearGradient(
                                colors = listOf(accent.copy(alpha = 0.35f), Color(0xFF0A1730), Color(0xFF040A18)),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            )
                            onDrawBehind { drawRect(brush) }
                        }
                ) {
                    Column(modifier = Modifier.align(Alignment.BottomStart).padding(if (compact) 6.dp else 8.dp)) {
                        Text(
                            text = "RixLauncher2",
                            color = Color.White,
                            fontSize = if (compact) 12.sp else 14.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "v$version · Electric UI · Offline",
                            color = Color.White.copy(alpha = 0.86f),
                            fontSize = if (compact) 7.sp else 8.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FastRightCard(
    title: String,
    accent: Color,
    trailing: Pair<String, () -> Unit>? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = AerixSurface.panel.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, AerixSurface.borderSoft)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(if (title == "FRIENDS") 8.dp else 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.9.sp,
                    modifier = Modifier.weight(1f)
                )
                if (trailing != null) {
                    Text(
                        text = trailing.first,
                        color = AerixSurface.textSecondary,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable(onClick = trailing.second)
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun FastServerRow(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = AerixSurface.panelRaised.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
        ) {
            Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = title.take(1).uppercase(),
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = AerixSurface.textSecondary,
                fontSize = 7.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            painter = painterResource(R.drawable.aerix_ic_chevron_right),
            contentDescription = null,
            tint = AerixSurface.textMuted,
            modifier = Modifier.size(14.dp)
        )
    }
}
''')

# HomeScreen now delegates to the desktop-window home.
resub(f'{A}/screens/HomeScreen.kt',
    r'@Composable\nfun HomeScreen\(activity: FragmentActivity, navigate: \(LauncherSection\) -> Unit\) \{.*?\n\}\n\n/\*\*\n \* Home as it was before',
    '@Composable\nfun HomeScreen(activity: FragmentActivity, navigate: (LauncherSection) -> Unit) {\n    FastClientHome(activity, navigate)\n}\n\n/**\n * Home as it was before')

# Launcher shell: the Home window carries its own sidebar and right panel.
ls_screen = f'{A}/AerixLauncherScreen.kt'
sub(ls_screen, 'if (section != LauncherSection.SOCIALS) {\n                    AerixNavigationRail(',
               'if (section != LauncherSection.SOCIALS && section != LauncherSection.HOME) {\n                    AerixNavigationRail(')
old_util = '''
                // Keep Home's utility shortcuts pinned to the launcher shell so they remain
                // available while any destination from this rail is open.
                AerixHomeUtilityRail(
                    selectedSection = section,
                    onNavigate = navigate,
                    onOpenProfile = {
                        SocialsNavigation.requestMyProfile()
                        navigate(LauncherSection.SOCIALS)
                    },
                    onQuickTools = { navigate(LauncherSection.QUICK_TOOLS) },
                    onInstances = { navigate(LauncherSection.INSTANCE_SELECTOR) }
                )'''
new_util = '''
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
                }'''
sub(ls_screen, old_util, new_util)
print('RixLauncher2 FastClient-style home + static lighting done')
