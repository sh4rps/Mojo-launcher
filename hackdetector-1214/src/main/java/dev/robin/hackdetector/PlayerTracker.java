package dev.robin.hackdetector;

import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Heuristic, client-side "is this player probably cheating" tracker.
 *
 * IMPORTANT (read this before trusting the tag): there is no reliable way for a client mod to prove
 * that a remote player is using a hacked client. A real anti-cheat needs the server to see raw input
 * packets; a client only ever sees smoothed position updates for other players. What this class does
 * instead is flag obviously superhuman movement (way faster than any legit speed effect/sprint-jump
 * combo could explain, or sustained unexplained flight). This WILL miss subtle/legit-looking cheats
 * (aimbot with human-like turn speed, subtle reach, etc.) and CAN false-positive on things like lag
 * spikes, elytra edge cases, or a server with custom movement rules. Treat the tag as "worth a second
 * look", not proof.
 */
public final class PlayerTracker {

    // Tunable thresholds. Deliberately generous to keep false positives low.
    private static final double BASE_MAX_SPEED_PER_TICK = 0.42; // sprint+jump is ~0.36 blocks/tick
    private static final double SAFETY_MULTIPLIER = 1.9;        // slack for latency/interpolation bursts
    private static final int SPEED_VIOLATIONS_TO_FLAG = 4;      // consecutive-ish offending ticks (score-based)
    private static final int FLIGHT_TICKS_TO_FLAG = 30;         // ~1.5s of unexplained "floating"
    private static final int FLAG_HOLD_TICKS = 100;             // ~5s: how long the tag stays up after the last violation
    private static final int STALE_AFTER_TICKS = 20 * 30;       // forget players not seen for 30s

    private static final Map<UUID, Entry> TRACKED = new HashMap<>();
    private static long tickCounter = 0;

    private static final class Entry {
        Vec3d lastPos;
        boolean hasLastPos;
        float speedScore;
        int flightTicks;
        long flaggedUntilTick = -1;
        long lastSeenTick;
    }

    private PlayerTracker() {}

    /** Call once per client tick for every other player in the world. */
    public static void update(PlayerEntity player) {
        Entry e = TRACKED.computeIfAbsent(player.getUuid(), id -> new Entry());
        e.lastSeenTick = tickCounter;

        Vec3d pos = player.getPos();
        if (!e.hasLastPos) {
            e.lastPos = pos;
            e.hasLastPos = true;
            return;
        }

        double dx = pos.x - e.lastPos.x;
        double dy = pos.y - e.lastPos.y;
        double dz = pos.z - e.lastPos.z;
        double horizontalSpeed = Math.sqrt(dx * dx + dz * dz);
        e.lastPos = pos;

        boolean exemptFromSpeedCheck = player.isFallFlying() // elytra
                || player.getVehicle() != null               // boats/horses/minecarts etc.
                || player.isSwimming()
                || player.isClimbing();

        if (!exemptFromSpeedCheck) {
            double maxSpeed = BASE_MAX_SPEED_PER_TICK;
            var speed = player.getStatusEffect(StatusEffects.SPEED);
            if (speed != null) {
                maxSpeed *= 1.0 + 0.2 * (speed.getAmplifier() + 1);
            }
            maxSpeed *= SAFETY_MULTIPLIER;

            if (horizontalSpeed > maxSpeed) {
                e.speedScore += 1.0F;
            } else {
                e.speedScore = Math.max(0.0F, e.speedScore - 0.5F);
            }
        } else {
            e.speedScore = Math.max(0.0F, e.speedScore - 0.5F);
        }

        boolean exemptFromFlightCheck = player.isFallFlying()
                || player.isTouchingWater()
                || player.isClimbing()
                || player.getVehicle() != null
                || player.hasStatusEffect(StatusEffects.LEVITATION)
                || player.getAbilities().flying; // spectator/creative fly - can't tell server-side intent from here,
                                                  // but a real player's own client always reports this honestly for
                                                  // themselves; for *other* players this field mirrors what the
                                                  // server told everyone, so it's safe to trust.

        if (!exemptFromFlightCheck && !player.isOnGround() && dy > -0.08) {
            e.flightTicks++;
        } else if (player.isOnGround()) {
            e.flightTicks = 0;
        } else {
            e.flightTicks = Math.max(0, e.flightTicks - 1);
        }

        boolean violated = e.speedScore >= SPEED_VIOLATIONS_TO_FLAG || e.flightTicks >= FLIGHT_TICKS_TO_FLAG;
        if (violated) {
            e.flaggedUntilTick = tickCounter + FLAG_HOLD_TICKS;
        }
    }

    public static boolean isFlagged(UUID playerId) {
        Entry e = TRACKED.get(playerId);
        return e != null && e.flaggedUntilTick >= tickCounter;
    }

    /** Call once per client tick, after updating all players. */
    public static void endTick() {
        tickCounter++;
        if (tickCounter % (20 * 10) == 0) {
            TRACKED.entrySet().removeIf(en -> tickCounter - en.getValue().lastSeenTick > STALE_AFTER_TICKS);
        }
    }

    public static void reset() {
        TRACKED.clear();
        tickCounter = 0;
    }
}
