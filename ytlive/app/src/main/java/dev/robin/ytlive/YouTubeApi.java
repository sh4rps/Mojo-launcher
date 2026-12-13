package dev.robin.ytlive;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Thin wrapper around the parts of the YouTube Data API v3 this app needs: creating a
 *  live broadcast + the underlying ingestion stream, binding them together, setting a
 *  thumbnail and transitioning the broadcast's status. Every call needs a valid OAuth
 *  access token (see OAuthDeviceFlow). */
public class YouTubeApi {
    public static class Result {
        public final String broadcastId, streamId, ingestionAddress, streamName, watchUrl;
        Result(String b, String s, String addr, String name, String watch) {
            broadcastId = b; streamId = s; ingestionAddress = addr; streamName = name; watchUrl = watch;
        }
    }

    public static String channelTitle(String token) throws Exception {
        JSONObject r = get("https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true", token);
        JSONArray items = r.getJSONArray("items");
        if (items.length() == 0) throw new IOException("No YouTube channel found on this account");
        return items.getJSONObject(0).getJSONObject("snippet").getString("title");
    }

    /** Creates the broadcast (title/description/schedule) and the ingestion stream (resolution/frame
     *  rate for the chosen quality + orientation), binds them, and returns everything StreamService needs. */
    public static Result createBroadcast(String token, String title, String scheduledIso, int qualityIdx, boolean vertical) throws Exception {
        String[] resByQuality = {"360p", "480p", "720p", "1080p"};
        String res = resByQuality[Math.max(0, Math.min(3, qualityIdx))];

        JSONObject broadcastBody = new JSONObject();
        JSONObject snippet = new JSONObject();
        snippet.put("title", title);
        snippet.put("scheduledStartTime", scheduledIso != null ? scheduledIso : isoNow());
        broadcastBody.put("snippet", snippet);
        JSONObject status = new JSONObject();
        status.put("privacyStatus", "public");
        status.put("selfDeclaredMadeForKids", false);
        broadcastBody.put("status", status);
        JSONObject contentDetails = new JSONObject();
        contentDetails.put("enableAutoStart", true);
        contentDetails.put("enableAutoStop", true);
        broadcastBody.put("contentDetails", contentDetails);
        JSONObject broadcast = post("https://www.googleapis.com/youtube/v3/liveBroadcasts?part=snippet,status,contentDetails", token, broadcastBody);
        String broadcastId = broadcast.getString("id");
        String watchUrl = "https://youtube.com/watch?v=" + broadcastId;

        JSONObject streamBody = new JSONObject();
        JSONObject sSnippet = new JSONObject();
        sSnippet.put("title", title + (vertical ? " (vertical)" : " (horizontal)"));
        streamBody.put("snippet", sSnippet);
        JSONObject cdn = new JSONObject();
        cdn.put("frameRate", "30fps");
        cdn.put("ingestionType", "rtmp");
        cdn.put("resolution", res);
        streamBody.put("cdn", cdn);
        JSONObject stream = post("https://www.googleapis.com/youtube/v3/liveStreams?part=snippet,cdn", token, streamBody);
        String streamId = stream.getString("id");
        JSONObject ingestionInfo = stream.getJSONObject("cdn").getJSONObject("ingestionInfo");
        String ingestionAddress = ingestionInfo.getString("ingestionAddress");
        String streamName = ingestionInfo.getString("streamName");

        patchBind("https://www.googleapis.com/youtube/v3/liveBroadcasts/bind?id=" + broadcastId + "&streamId=" + streamId + "&part=id,contentDetails", token);

        return new Result(broadcastId, streamId, ingestionAddress, streamName, watchUrl);
    }

    public static void setThumbnail(String token, String videoId, byte[] jpeg) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL("https://www.googleapis.com/upload/youtube/v3/thumbnails/set?videoId=" + videoId).openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setConnectTimeout(20000); c.setReadTimeout(30000);
        c.setRequestProperty("Authorization", "Bearer " + token);
        c.setRequestProperty("Content-Type", "image/jpeg");
        c.getOutputStream().write(jpeg);
        int code = c.getResponseCode();
        if (code >= 300) throw new IOException("Thumbnail upload failed: HTTP " + code + " " + readAll(code >= 400 ? c.getErrorStream() : c.getInputStream()));
        readAll(c.getInputStream());
    }

    /** "testing" (not yet visible) or "live" (goes public once YouTube sees ingested RTMP data). */
    public static void transition(String token, String broadcastId, String status) throws Exception {
        post("https://www.googleapis.com/youtube/v3/liveBroadcasts/transition?broadcastStatus=" + status + "&id=" + broadcastId + "&part=status", token, null);
    }

    public static void complete(String token, String broadcastId) throws Exception {
        try { transition(token, broadcastId, "complete"); } catch (Exception ignored) {}
    }

    private static String isoNow() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(new java.util.Date());
    }

    private static JSONObject get(String url, String token) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("GET");
        c.setConnectTimeout(20000); c.setReadTimeout(20000);
        c.setRequestProperty("Authorization", "Bearer " + token);
        return readJson(c);
    }

    private static JSONObject post(String url, String token, JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setConnectTimeout(20000); c.setReadTimeout(20000);
        c.setRequestProperty("Authorization", "Bearer " + token);
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        c.getOutputStream().write((body != null ? body.toString() : "{}").getBytes(StandardCharsets.UTF_8));
        return readJson(c);
    }

    private static void patchBind(String url, String token) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(20000); c.setReadTimeout(20000);
        c.setRequestProperty("Authorization", "Bearer " + token);
        c.setRequestProperty("Content-Length", "0");
        readJson(c);
    }

    private static JSONObject readJson(HttpURLConnection c) throws Exception {
        int code = c.getResponseCode();
        String resp = readAll(code >= 400 ? c.getErrorStream() : c.getInputStream());
        JSONObject j = resp.isEmpty() ? new JSONObject() : new JSONObject(resp);
        if (code >= 400) {
            String msg = resp;
            try { msg = j.getJSONObject("error").getString("message"); } catch (Exception ignored) {}
            throw new IOException("YouTube API error (HTTP " + code + "): " + msg);
        }
        return j;
    }

    private static String readAll(InputStream is) throws IOException {
        if (is == null) return "";
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096]; int n;
        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toString("UTF-8");
    }
}
