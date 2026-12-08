package dev.rix.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

/** Your own skin (only you see it). Loaded from config/rixclient/skin.png, a Minecraft name, or any PNG path. */
public final class SkinManager {
    private SkinManager() { }
    private static final Identifier ID = Identifier.of("rixclient", "custom_skin");
    public static volatile String status = "";
    private static AssetInfo.TextureAsset asset;
    private static boolean inited;

    public static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("rixclient").resolve("skin.png"); }
    public static boolean active() { return asset != null && Cfg.b("skin.on", true); }
    public static PlayerSkinType model() { return Cfg.b("skin.slim", false) ? PlayerSkinType.SLIM : PlayerSkinType.WIDE; }

    public static SkinTextures apply(SkinTextures s) {
        if (!active()) return s;
        return new SkinTextures(asset, s.cape(), s.elytra(), model(), s.secure());
    }

    public static void initOnce() {
        if (inited) return;
        inited = true;
        if (Files.exists(file())) {
            try { load(Files.readAllBytes(file())); } catch (Throwable t) { status = "Saved skin could not be loaded: " + t.getMessage(); }
        }
    }

    /** Must run on the render thread. */
    private static void load(byte[] bytes) throws IOException {
        NativeImage src = NativeImage.read(bytes);
        int w = src.getWidth(), h = src.getHeight();
        if (w != 64 || (h != 64 && h != 32)) { src.close(); throw new IOException("skin must be a 64x64 PNG (is " + w + "x" + h + ")"); }
        NativeImageBackedTexture t = new NativeImageBackedTexture("rixclient_skin", 64, 64, true);
        NativeImage dst = t.getImage();
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) dst.setColorArgb(x, y, 0);
        for (int y = 0; y < h; y++) for (int x = 0; x < 64; x++) dst.setColorArgb(x, y, src.getColorArgb(x, y));
        if (h == 32) {   // old 64x32 skin: mirror right leg / right arm to the left side
            for (int y = 16; y < 32; y++) for (int x = 0; x < 16; x++) dst.setColorArgb(16 + (15 - x), 48 + (y - 16), src.getColorArgb(x, y));
            for (int y = 16; y < 32; y++) for (int x = 40; x < 56; x++) dst.setColorArgb(32 + (15 - (x - 40)), 48 + (y - 16), src.getColorArgb(x, y));
        }
        src.close();
        t.upload();
        MinecraftClient.getInstance().getTextureManager().registerTexture(ID, t);
        asset = new AssetInfo.TextureAssetInfo(ID, ID);
    }

    /** Load a PNG from anywhere on the device and keep it. */
    public static void fromFile(String path) {
        try {
            byte[] b = Files.readAllBytes(Path.of(path.trim()));
            load(b);
            Files.createDirectories(file().getParent());
            Files.write(file(), b);
            Cfg.set("skin.on", true); Cfg.save();
            status = "Skin loaded.";
        } catch (Throwable t) { status = "Failed: " + t.getMessage(); }
    }

    public static void reset() {
        asset = null;
        try { Files.deleteIfExists(file()); } catch (Exception ignored) { }
        status = "Back to your normal skin.";
    }

    private static String get(HttpClient c, String url) throws Exception {
        HttpResponse<String> r = c.send(HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "RixClient").build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode());
        return r.body();
    }

    /** Download the skin of any Minecraft account by name. */
    public static void fromName(String name) {
        name = name.trim();
        if (name.isEmpty()) { status = "Type a name first."; return; }
        status = "Downloading...";
        final String n = name;
        Thread th = new Thread(() -> {
            try {
                HttpClient c = HttpClient.newHttpClient();
                JsonObject o = JsonParser.parseString(get(c, "https://api.mojang.com/users/profiles/minecraft/" + URLEncoder.encode(n, StandardCharsets.UTF_8))).getAsJsonObject();
                String id = o.get("id").getAsString();
                JsonObject prof = JsonParser.parseString(get(c, "https://sessionserver.mojang.com/session/minecraft/profile/" + id)).getAsJsonObject();
                JsonArray props = prof.getAsJsonArray("properties");
                String url = null; boolean slim = false;
                for (JsonElement e : props) {
                    JsonObject p = e.getAsJsonObject();
                    if (!"textures".equals(p.get("name").getAsString())) continue;
                    JsonObject tex = JsonParser.parseString(new String(Base64.getDecoder().decode(p.get("value").getAsString()), StandardCharsets.UTF_8)).getAsJsonObject();
                    JsonObject skin = tex.getAsJsonObject("textures").getAsJsonObject("SKIN");
                    url = skin.get("url").getAsString();
                    if (skin.has("metadata") && skin.getAsJsonObject("metadata").has("model")) slim = "slim".equals(skin.getAsJsonObject("metadata").get("model").getAsString());
                }
                if (url == null) throw new IOException("that account has no skin");
                HttpResponse<byte[]> r = c.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofByteArray());
                final byte[] bytes = r.body(); final boolean s = slim;
                MinecraftClient.getInstance().execute(() -> {
                    try {
                        load(bytes);
                        Files.createDirectories(file().getParent());
                        Files.write(file(), bytes);
                        Cfg.set("skin.on", true); Cfg.set("skin.slim", s); Cfg.save();
                        status = "Skin of " + n + " loaded.";
                    } catch (Throwable t) { status = "Failed: " + t.getMessage(); }
                });
            } catch (Throwable t) { status = "Failed: " + (t.getMessage() == null ? t.toString() : t.getMessage()); }
        }, "RixClient-skin");
        th.setDaemon(true);
        th.start();
    }
}
