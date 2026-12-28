package net.kdt.pojavlaunch.aerix.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import net.kdt.pojavlaunch.aerix.components.GlassPanel
import net.kdt.pojavlaunch.aerix.theme.AerixRadii
import net.kdt.pojavlaunch.aerix.theme.AerixSurface
import net.kdt.pojavlaunch.instances.Instances
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Rix Client: the in-game HUD / waypoint mod for Minecraft 1.21.11 Fabric, downloaded into the selected instance. */
private object RixClientDownloader {
    const val MC = "1.21.11"
    private const val RELEASE_API = "https://api.github.com/repos/sh4rps/Mojo-launcher/releases/tags/rixclient"
    private const val FALLBACK = "https://github.com/sh4rps/Mojo-launcher/releases/download/rixclient/RixClient-1.0.0.jar"

    private fun get(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 60000
        c.setRequestProperty("User-Agent", "RixLauncher")
        c.instanceFollowRedirects = true
        if (c.responseCode !in 200..299) throw RuntimeException("HTTP ${c.responseCode} for ${url.substringBefore('?')}")
        return c.inputStream.use { it.readBytes() }
    }

    private fun rixJarUrl(): Pair<String, String> {
        runCatching {
            val assets = JSONObject(String(get(RELEASE_API))).getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name").endsWith(".jar")) return a.getString("browser_download_url") to a.getString("name")
            }
        }
        return FALLBACK to FALLBACK.substringAfterLast('/')
    }

    private fun fabricApiUrl(): Pair<String, String> {
        val q = "https://api.modrinth.com/v2/project/fabric-api/version?game_versions=" +
            URLEncoder.encode("[\"$MC\"]", "UTF-8") + "&loaders=" + URLEncoder.encode("[\"fabric\"]", "UTF-8")
        val arr = JSONArray(String(get(q)))
        if (arr.length() == 0) throw RuntimeException("Fabric API for $MC not found on Modrinth")
        val files = arr.getJSONObject(0).getJSONArray("files")
        var f = files.getJSONObject(0)
        for (i in 0 until files.length()) if (files.getJSONObject(i).optBoolean("primary")) f = files.getJSONObject(i)
        return f.getString("url") to f.getString("filename")
    }

    /** Returns a human readable result; throws on failure. */
    fun install(onStep: (String) -> Unit): String {
        val inst = Instances.loadSelectedInstance() ?: throw RuntimeException("No instance selected. Select a Fabric $MC instance on Home first.")
        val id = inst.versionId.orEmpty()
        if (!id.lowercase().contains("fabric") || !id.contains(MC))
            throw RuntimeException("Selected instance is \"$id\". Rix Client needs a Fabric $MC instance (fabric-loader-…-$MC).")
        val mods = File(inst.gameDirectory.apply { mkdirs() }, "mods").apply { mkdirs() }
        onStep("Downloading Rix Client…")
        val (url, name) = rixJarUrl()
        val jar = get(url)
        mods.listFiles()?.filter { it.name.startsWith("RixClient", true) && it.name != name }?.forEach { it.delete() }
        File(mods, name).writeBytes(jar)
        val hasApi = mods.listFiles()?.any { it.name.startsWith("fabric-api", true) } == true
        var apiNote = "Fabric API already there"
        if (!hasApi) {
            onStep("Downloading Fabric API…")
            val (au, an) = fabricApiUrl()
            File(mods, an).writeBytes(get(au))
            apiNote = "Fabric API added ($an)"
        }
        return "Installed $name into \"${inst.name}\". $apiNote."
    }
}

@Composable
fun RixClientScreen(activity: FragmentActivity, onBack: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val accent = AerixSurface.accent
    val inst = remember(busy) { runCatching { Instances.loadSelectedInstance() }.getOrNull() }

    AerixPage(title = "Rix Client", subtitle = "Minecraft ${RixClientDownloader.MC} · Fabric", trailing = { ClientOwnerBackButton(onBack) }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassPanel(modifier = Modifier.fillMaxWidth(), radius = AerixRadii.card, color = AerixSurface.panelRaised) {
                Text("Selected instance", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                Text(inst?.name ?: "none", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(inst?.versionId ?: "Select an instance on Home first", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (busy) "Please wait…" else "Download Rix Client",
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(AerixRadii.card))
                        .background(accent.copy(alpha = 0.22f)).border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(AerixRadii.card))
                        .clickable(enabled = !busy) {
                            busy = true; error = false; status = "Starting…"
                            Thread {
                                try {
                                    val r = RixClientDownloader.install { s -> status = s }
                                    status = r; error = false
                                } catch (t: Throwable) { status = t.message ?: t.toString(); error = true }
                                busy = false
                            }.start()
                        }.padding(vertical = 12.dp),
                    color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                if (status.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(status, color = if (error) Color(0xFFFF8A8A) else Color(0xFF8AFFA8), fontSize = 12.sp)
                }
            }
            GlassPanel(modifier = Modifier.fillMaxWidth(), radius = AerixRadii.card, color = AerixSurface.panelRaised) {
                Text("How to use in game", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Right Shift: Rix Client menu (all HUDs on/off + settings)\nH: drag & drop HUD editor (move, resize, layouts, reset)\nB: waypoints (create, rename, colours, on/off)\nC: zoom · Left Alt: free look\n1st Person Camera Render: Renderer tab / in-game Quick Settings (first-person + front view render only what the camera sees)",
                    color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "HUDs: Armor Status, Armor Bar, CPS, Combo, Coordinates, Direction, FPS, Ping, Potion Effects, Reach, Item Counter, Item Info, Pack Display, Scoreboard, Time, Boss Bar, Keystrokes, Speed Meter, Player Model, Saturation, TPS, Team Tracker, TNT Timer, Playtime, System Resources, Attack Indicator, Custom Crosshair + waypoint system and HUD layouts.",
                    color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp
                )
            }
        }
    }
}
