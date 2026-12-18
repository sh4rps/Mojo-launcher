package dev.robin.hackdetector;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Hack Detector (client-side, heuristic).
 *
 * Flags players whose movement looks superhuman (impossible speed accounting for Speed potions/sprint,
 * or sustained unexplained "flight") and draws a yellow "HACKER" tag above their head. Works the same
 * way in Singleplayer and Multiplayer because both just populate the client World's player list.
 *
 * This is a heuristic, not a certainty - see PlayerTracker's class doc for the honest limitations.
 */
public class HackDetectorClient implements ClientModInitializer {

    private static final int TAG_COLOR = 0xFFFF55; // Minecraft "yellow" formatting color
    private static final Text TAG_TEXT = Text.literal("HACKER");

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world == null || client.player == null) {
                PlayerTracker.reset();
                return;
            }

            List<PlayerEntity> players = new ArrayList<>(client.world.getPlayers());
            for (PlayerEntity player : players) {
                if (player == client.player) continue; // never flag yourself
                PlayerTracker.update(player);
            }
            PlayerTracker.endTick();
        });

        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.world == null || client.player == null) return;

            MatrixStack matrices = context.matrices();
            VertexConsumerProvider consumers = context.consumers();
            if (matrices == null || consumers == null) return;

            Camera camera = client.gameRenderer.getCamera();
            Vec3d camPos = camera.getCameraPos();
            TextRenderer textRenderer = client.textRenderer;

            for (PlayerEntity player : client.world.getPlayers()) {
                if (player == client.player) continue;
                if (!PlayerTracker.isFlagged(player.getUuid())) continue;
                if (player.isInvisibleTo(client.player)) continue;

                double distSq = player.squaredDistanceTo(camPos.x, camPos.y, camPos.z);
                if (distSq > 64.0 * 64.0) continue; // don't bother rendering far-away tags

                double x = player.getX() - camPos.x;
                double y = player.getY() - camPos.y + player.getHeight() + 0.5;
                double z = player.getZ() - camPos.z;

                matrices.push();
                matrices.translate(x, y, z);
                matrices.multiply(camera.getRotation());
                matrices.scale(0.025F, -0.025F, 0.025F);

                Matrix4f matrix = matrices.peek().getPositionMatrix();
                float textWidth = -textRenderer.getWidth(TAG_TEXT) / 2.0F;
                int light = 0xF000F0; // full bright, same packing Minecraft uses for nameplates
                int background = (int) (MinecraftClient.getInstance().options.getTextBackgroundOpacity(0.25F) * 255.0F) << 24;

                textRenderer.draw(TAG_TEXT, textWidth, 0, TAG_COLOR, false, matrix, consumers,
                        TextRenderer.TextLayerType.SEE_THROUGH, background, light);
                textRenderer.draw(TAG_TEXT, textWidth, 0, TAG_COLOR, false, matrix, consumers,
                        TextRenderer.TextLayerType.NORMAL, background, light);

                matrices.pop();
            }
        });
    }
}
