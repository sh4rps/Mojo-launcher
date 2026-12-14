package dev.robin.mcconsole;

import android.app.Activity;
import android.os.Bundle;
import android.text.method.ScrollingMovementMethod;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import org.geysermc.mcprotocollib.network.ClientSession;
import org.geysermc.mcprotocollib.network.Session;
import org.geysermc.mcprotocollib.network.event.session.ConnectedEvent;
import org.geysermc.mcprotocollib.network.event.session.DisconnectedEvent;
import org.geysermc.mcprotocollib.network.event.session.SessionAdapter;
import org.geysermc.mcprotocollib.network.factory.ClientNetworkSessionFactory;
import org.geysermc.mcprotocollib.network.packet.Packet;
import org.geysermc.mcprotocollib.protocol.MinecraftProtocol;
import org.geysermc.mcprotocollib.protocol.data.game.PlayerListEntry;
import org.geysermc.mcprotocollib.protocol.data.game.PlayerListEntryAction;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundPlayerChatPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundPlayerInfoRemovePacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundPlayerInfoUpdatePacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundSystemChatPacket;
import org.geysermc.mcprotocollib.protocol.packet.login.clientbound.ClientboundLoginDisconnectPacket;

import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class MainActivity extends Activity {

    private EditText ipField, portField, nameField;
    private Button startStopBtn;
    private TextView console;
    private ScrollView scrollView;

    private ClientSession session;
    private boolean running = false;
    private final Map<UUID, String> playerNames = new HashMap<>();
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);

        ipField = new EditText(this);
        ipField.setHint("Server IP (e.g. play.example.com)");
        root.addView(ipField);

        portField = new EditText(this);
        portField.setHint("Port (default 25565)");
        portField.setText("25565");
        root.addView(portField);

        nameField = new EditText(this);
        nameField.setHint("Bot username (any name, offline-mode servers only)");
        nameField.setText("McConsoleBot");
        root.addView(nameField);

        startStopBtn = new Button(this);
        startStopBtn.setText("Start");
        startStopBtn.setOnClickListener(v -> {
            if (!running) startSession(); else stopSession();
        });
        root.addView(startStopBtn);

        TextView label = new TextView(this);
        label.setText("Console:");
        label.setPadding(0, dp(12), 0, dp(4));
        root.addView(label);

        console = new TextView(this);
        console.setTextIsSelectable(true);
        console.setMovementMethod(new ScrollingMovementMethod());
        console.setGravity(Gravity.TOP | Gravity.START);
        console.setPadding(dp(8), dp(8), dp(8), dp(8));

        scrollView = new ScrollView(this);
        scrollView.addView(console);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(scrollView, lp);

        setContentView(root);
        log("Ready. Server IP daalo aur Start dabao.");
        log("Note: whispers (private /msg) kisi bystander bot ko nahi dikhte - Minecraft protocol unhe sirf sender/receiver ko bhejta hai. Join/leave aur public chat yahan dikhega.");
    }

    private int dp(int v) {
        float d = getResources().getDisplayMetrics().density;
        return (int) (v * d);
    }

    private void log(String msg) {
        String line = "[" + timeFmt.format(new java.util.Date()) + "] " + msg + "\n";
        runOnUiThread(() -> {
            console.append(line);
            scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));
        });
    }

    private void startSession() {
        String host = ipField.getText().toString().trim();
        if (host.isEmpty()) { log("Server IP daalo pehle."); return; }
        int port;
        try {
            String p = portField.getText().toString().trim();
            port = p.isEmpty() ? 25565 : Integer.parseInt(p);
        } catch (NumberFormatException e) {
            log("Port galat hai."); return;
        }
        String username = nameField.getText().toString().trim();
        if (username.isEmpty()) username = "McConsoleBot";
        final String user = username;

        playerNames.clear();
        log("Connecting to " + host + ":" + port + " as " + user + " ...");
        running = true;
        startStopBtn.setText("Stop");

        new Thread(() -> {
            try {
                MinecraftProtocol protocol = new MinecraftProtocol(user);
                session = ClientNetworkSessionFactory.factory()
                        .setAddress(host, port)
                        .setProtocol(protocol)
                        .create();
                session.addListener(new SessionAdapter() {
                    @Override public void connected(ConnectedEvent event) {
                        log("Connected - login ho raha hai...");
                    }

                    @Override public void disconnected(DisconnectedEvent event) {
                        String reason = event.getReason() != null
                                ? PlainTextComponentSerializer.plainText().serialize(event.getReason())
                                : "";
                        log("Disconnected. " + reason);
                        running = false;
                        runOnUiThread(() -> startStopBtn.setText("Start"));
                    }

                    @Override public void packetReceived(Session s, Packet packet) {
                        handlePacket(packet);
                    }
                });
                session.connect();
            } catch (Exception e) {
                log("Error: " + e.getMessage());
                running = false;
                runOnUiThread(() -> startStopBtn.setText("Start"));
            }
        }).start();
    }

    private void handlePacket(Packet packet) {
        try {
            if (packet instanceof ClientboundSystemChatPacket) {
                ClientboundSystemChatPacket p = (ClientboundSystemChatPacket) packet;
                String text = PlainTextComponentSerializer.plainText().serialize(p.getContent());
                if (!text.trim().isEmpty()) log(text);

            } else if (packet instanceof ClientboundPlayerChatPacket) {
                ClientboundPlayerChatPacket p = (ClientboundPlayerChatPacket) packet;
                String sender = playerNames.getOrDefault(p.getSender(), p.getSender().toString());
                log("<" + sender + "> " + p.getContent());

            } else if (packet instanceof ClientboundPlayerInfoUpdatePacket) {
                ClientboundPlayerInfoUpdatePacket p = (ClientboundPlayerInfoUpdatePacket) packet;
                boolean isAdd = p.getActions().contains(PlayerListEntryAction.ADD_PLAYER);
                for (PlayerListEntry e : p.getEntries()) {
                    String name = (e.getProfile() != null && e.getProfile().getName() != null)
                            ? e.getProfile().getName() : e.getProfileId().toString();
                    playerNames.put(e.getProfileId(), name);
                    if (isAdd) log(name + " joined the server");
                }

            } else if (packet instanceof ClientboundPlayerInfoRemovePacket) {
                ClientboundPlayerInfoRemovePacket p = (ClientboundPlayerInfoRemovePacket) packet;
                for (UUID id : p.getProfileIds()) {
                    String name = playerNames.getOrDefault(id, id.toString());
                    log(name + " left the server");
                    playerNames.remove(id);
                }

            } else if (packet instanceof ClientboundLoginDisconnectPacket) {
                ClientboundLoginDisconnectPacket p = (ClientboundLoginDisconnectPacket) packet;
                log("Login rejected: " + PlainTextComponentSerializer.plainText().serialize(p.getReason()));
            }
        } catch (Exception ex) {
            log("(packet handling error: " + ex.getMessage() + ")");
        }
    }

    private void stopSession() {
        running = false;
        startStopBtn.setText("Start");
        if (session != null) {
            try { session.disconnect("Stopped by user"); } catch (Exception ignored) {}
            session = null;
        }
        log("Stopped.");
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (session != null) {
            try { session.disconnect("App closed"); } catch (Exception ignored) {}
        }
    }
}
