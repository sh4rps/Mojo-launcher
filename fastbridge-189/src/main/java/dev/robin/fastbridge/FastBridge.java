package dev.robin.fastbridge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * G toggles. Hold forward (walk, sprint or jump) while holding blocks and look where you are going.
 * Whenever the floor ahead is missing the mod turns the player towards a block it can really hit, the turn is
 * sent to the server, the block is placed with the normal right-click packet (only if a ray from that exact
 * view hits the planned face), then your own view is put back. Your camera never visibly moves.
 * Placed blocks are watched: if the server removes one the mod pauses itself, so no ghost blocks pile up.
 */
@Mod(modid = "fastbridge", name = "Robin FastBridge", version = "1.0.0", acceptedMinecraftVersions = "[1.8.9]", clientSideOnly = true)
public class FastBridge {
    private final Minecraft mc = Minecraft.getMinecraft();
    private KeyBinding toggleKey, jumpKey;
    private boolean enabled = false;
    private boolean autoJump = true;
    private boolean jumpHeld = false;          // we are holding the jump key ourselves
    private int jumpDelay = 0;
    private final java.util.Random rnd = new java.util.Random();

    private int floorY = Integer.MIN_VALUE;   // y of the block under the feet when last on the ground
    private int cooldown = 0;                 // ticks to stay paused
    private int gap = 0;                      // extra ticks between placements (grows when a server rejects blocks)
    private int sinceLast = 99;
    private int goodPlacements = 0;
    private boolean held2;                    // movement keys are held off this tick (waiting for a block to be confirmed)
    private final List<int[]> pending = new ArrayList<int[]>(); // {x,y,z,age}

    // active plan for this tick
    private boolean active;
    private BlockPos planTarget, planNeighbor;
    private EnumFacing planFace;
    private float realYaw, realPitch, realPrevYaw, realPrevPitch;
    private boolean wasSprinting, wasHeld;

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        toggleKey = new KeyBinding("Toggle FastBridge", Keyboard.KEY_G, "Robin FastBridge");
        ClientRegistry.registerKeyBinding(toggleKey);
        jumpKey = new KeyBinding("Toggle FastBridge auto-jump", Keyboard.KEY_H, "Robin FastBridge");
        ClientRegistry.registerKeyBinding(jumpKey);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void say(String s) {
        if (mc.thePlayer != null) mc.thePlayer.addChatMessage(new ChatComponentText("§aFastBridge §f" + s));
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent ev) {
        EntityPlayerSP p = mc.thePlayer;
        if (ev.phase == TickEvent.Phase.START) {
            if (toggleKey.isPressed() && p != null) {
                enabled = !enabled;
                say(enabled ? "ON" : "OFF");
                pending.clear();
            }
            if (jumpKey.isPressed() && p != null) {
                autoJump = !autoJump;
                say("auto-jump " + (autoJump ? "ON" : "OFF"));
            }
            active = false;
            if (p == null || mc.theWorld == null) return;
            if (p.onGround) floorY = MathHelper.floor_double(p.posY - 0.01);
            watchPlaced();
            if (cooldown > 0) { cooldown--; return; }
            if (!enabled || mc.currentScreen != null || p.capabilities.isFlying || p.isRiding() || p.isInWater() || p.isInLava()) return;
            ItemStack held = p.getHeldItem();
            boolean blocks = held != null && held.getItem() instanceof ItemBlock && held.stackSize > 0;
            boolean moving = anyMoveKey();
            driveJump(p, blocks && moving);
            if (floorY == Integer.MIN_VALUE || !blocks || !moving) return;
            sinceLast++;
            // never step onto blocks the server has not confirmed yet: that is what drops you into the void
            if (p.onGround && !supported(p)) { setKeys(false); held2 = true; return; }
            if (sinceLast <= gap) return;
            if (!plan(p)) return;

            // remember the real view, turn the player, and hold the movement keys for this one tick
            realYaw = p.rotationYaw; realPitch = p.rotationPitch;
            realPrevYaw = p.prevRotationYaw; realPrevPitch = p.prevRotationPitch;
            wasSprinting = p.isSprinting();
            p.rotationYaw = planYaw; p.rotationPitch = planPitch;
            p.prevRotationYaw = planYaw; p.prevRotationPitch = planPitch;
            setKeys(false);
            wasHeld = true;
            active = true;
        } else {
            if (active) {
                // END: the rotation packet for this tick has already been sent -> place now
                active = false;
                try {
                    place(p);
                } finally {
                    p.rotationYaw = realYaw; p.rotationPitch = realPitch;
                    p.prevRotationYaw = realPrevYaw; p.prevRotationPitch = realPrevPitch;
                    if (wasSprinting && isKeyDown(mc.gameSettings.keyBindForward)) p.setSprinting(true);
                }
            }
            {
                if (held2 || wasHeld) { held2 = false; wasHeld = false; setKeys(true); }
                if (jumpHeld) KeyBinding.setKeyBindState(mc.gameSettings.keyBindJump.getKeyCode(), true);
            }
        }
    }

    private boolean anyMoveKey() {
        return isKeyDown(mc.gameSettings.keyBindForward) || isKeyDown(mc.gameSettings.keyBindBack)
                || isKeyDown(mc.gameSettings.keyBindLeft) || isKeyDown(mc.gameSettings.keyBindRight);
    }

    /** Jump by ourselves while bridging: small random pause after landing, sometimes one hop is skipped. */
    private void driveJump(EntityPlayerSP p, boolean wanted) {
        int code = mc.gameSettings.keyBindJump.getKeyCode();
        boolean real = isKeyDown(mc.gameSettings.keyBindJump);
        if (!autoJump || !wanted) {
            if (jumpHeld) { jumpHeld = false; KeyBinding.setKeyBindState(code, real); }
            jumpDelay = 0;
            return;
        }
        if (p.onGround) {
            if (jumpDelay == 0 && !jumpHeld) jumpDelay = rnd.nextInt(10) == 0 ? 3 + rnd.nextInt(3) : rnd.nextInt(3);
            else if (jumpDelay > 0) jumpDelay--;
            if (jumpDelay == 0 && !jumpHeld) { jumpHeld = true; KeyBinding.setKeyBindState(code, true); }
        } else if (jumpHeld) {
            jumpHeld = false;
            KeyBinding.setKeyBindState(code, real);
        }
    }

    private boolean isKeyDown(KeyBinding kb) {
        int c = kb.getKeyCode();
        return c > 0 ? Keyboard.isKeyDown(c) : false;
    }

    /** false: hold movement keys off; true: give them back to the real keyboard state. */
    private void setKeys(boolean restore) {
        KeyBinding[] ks = {mc.gameSettings.keyBindForward, mc.gameSettings.keyBindBack, mc.gameSettings.keyBindLeft, mc.gameSettings.keyBindRight};
        for (KeyBinding k : ks) KeyBinding.setKeyBindState(k.getKeyCode(), restore && isKeyDown(k));
    }

    private int confirmTicks() {
        try {
            net.minecraft.client.network.NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
            int ping = info == null ? 0 : info.getResponseTime();
            return Math.max(2, ping / 50 + 2);
        } catch (Throwable t) { return 3; }
    }

    private boolean isPending(int x, int y, int z) {
        int need = confirmTicks();
        for (int[] b : pending) if (b[0] == x && b[1] == y && b[2] == z && b[3] < need) return true;
        return false;
    }

    /** A block counts only when it is solid and the server has had time to reject it. */
    private boolean confirmedSolid(BlockPos pos) {
        if (!mc.theWorld.getBlockState(pos).getBlock().getMaterial().isSolid()) return false;
        return !isPending(pos.getX(), pos.getY(), pos.getZ());
    }

    /** Is any part of the player's next position over a confirmed block? */
    private boolean supported(EntityPlayerSP p) {
        double cx = p.posX + p.motionX, cz = p.posZ + p.motionZ;
        double[] o = {-0.25, 0.25};
        for (double a : o) for (double b : o) {
            BlockPos q = new BlockPos(MathHelper.floor_double(cx + a), floorY, MathHelper.floor_double(cz + b));
            if (confirmedSolid(q)) return true;
        }
        return false;
    }

    /** If the server removed a block we placed, back off (place slower) instead of chaining more ghost blocks. */
    private void watchPlaced() {
        int need = confirmTicks();
        Iterator<int[]> it = pending.iterator();
        boolean rejected = false;
        while (it.hasNext()) {
            int[] b = it.next();
            b[3]++;
            if (b[3] >= 1 && mc.theWorld.isAirBlock(new BlockPos(b[0], b[1], b[2]))) { rejected = true; it.remove(); continue; }
            if (b[3] > need + 4) { it.remove(); goodPlacements++; }
        }
        if (rejected) {
            gap = Math.min(gap + 1, 4); goodPlacements = 0;
            say("server rejected a block, placing slower (gap " + gap + ")");
        } else if (goodPlacements >= 40 && gap > 0) { gap--; goodPlacements = 0; }
    }

    // ---- planning ----
    private float planYaw, planPitch;

    private boolean plan(EntityPlayerSP p) {
        // travel direction = the keys you hold relative to where you look, so looking back/left/right is fine
        double fwd = (isKeyDown(mc.gameSettings.keyBindForward) ? 1 : 0) - (isKeyDown(mc.gameSettings.keyBindBack) ? 1 : 0);
        double str = (isKeyDown(mc.gameSettings.keyBindLeft) ? 1 : 0) - (isKeyDown(mc.gameSettings.keyBindRight) ? 1 : 0);
        double yr = Math.toRadians(p.rotationYaw);
        double vx = -Math.sin(yr) * fwd + Math.cos(yr) * str, vz = Math.cos(yr) * fwd + Math.sin(yr) * str;
        double len = Math.sqrt(vx * vx + vz * vz);
        if (len < 0.01) { vx = p.motionX; vz = p.motionZ; len = Math.sqrt(vx * vx + vz * vz); }
        if (len < 0.01) return false;
        double dx = vx / len, dz = vz / len;
        double jump = (p.onGround && (jumpHeld || isKeyDown(mc.gameSettings.keyBindJump))) ? 0.42 : p.motionY;
        // where the player will be after this tick (input is held off, so it is plain momentum)
        double px = p.posX + p.motionX, py = p.posY + jump, pz = p.posZ + p.motionZ;
        if (py < floorY + 0.5) return false;           // already dropping below the floor level
        Vec3 eye = new Vec3(px, py + p.getEyeHeight(), pz);

        BlockPos[] targets = {
                new BlockPos(MathHelper.floor_double(px), floorY, MathHelper.floor_double(pz)),
                new BlockPos(MathHelper.floor_double(px + dx * 0.9), floorY, MathHelper.floor_double(pz + dz * 0.9)),
                new BlockPos(MathHelper.floor_double(px + dx * 1.8), floorY, MathHelper.floor_double(pz + dz * 1.8))
        };
        for (BlockPos t : targets) {
            if (!mc.theWorld.getBlockState(t).getBlock().getMaterial().isReplaceable()) continue;
            if (search(p, eye, t)) return true;
        }
        return false;
    }

    private boolean search(EntityPlayerSP p, Vec3 eye, BlockPos t) {
        double reach = mc.playerController.getBlockReachDistance() - 0.15;
        double best = Double.MAX_VALUE;
        boolean found = false;
        double[] offs = {0.2, 0.5, 0.8};
        for (EnumFacing d : EnumFacing.values()) {
            BlockPos n = t.offset(d);
            if (!confirmedSolid(n)) continue; // only build on blocks the server has accepted
            EnumFacing face = d.getOpposite(); // side of n that touches t
            for (double a : offs) for (double b : offs) {
                double hx = n.getX() + 0.5 + face.getFrontOffsetX() * 0.5;
                double hy = n.getY() + 0.5 + face.getFrontOffsetY() * 0.5;
                double hz = n.getZ() + 0.5 + face.getFrontOffsetZ() * 0.5;
                if (face.getFrontOffsetX() == 0) hx = n.getX() + a;
                if (face.getFrontOffsetY() == 0) hy = n.getY() + (face.getFrontOffsetX() == 0 && face.getFrontOffsetZ() != 0 ? b : a);
                if (face.getFrontOffsetZ() == 0) hz = n.getZ() + (face.getFrontOffsetX() == 0 ? a : b);
                double ex = hx - eye.xCoord, ey = hy - eye.yCoord, ez = hz - eye.zCoord;
                double dist = Math.sqrt(ex * ex + ey * ey + ez * ez);
                if (dist > reach) continue;
                float yaw = (float) (Math.toDegrees(Math.atan2(ez, ex)) - 90.0);
                float pitch = (float) -Math.toDegrees(Math.atan2(ey, Math.sqrt(ex * ex + ez * ez)));
                yaw = p.rotationYaw + gcd(MathHelper.wrapAngleTo180_float(yaw - p.rotationYaw));
                pitch = MathHelper.clamp_float(p.rotationPitch + gcd(pitch - p.rotationPitch), -90.0F, 90.0F);
                MovingObjectPosition m = trace(eye, yaw, pitch, reach);
                if (m == null || m.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) continue;
                if (!m.getBlockPos().equals(n) || m.sideHit != face) continue;
                double score = Math.abs(MathHelper.wrapAngleTo180_float(yaw - p.rotationYaw)) + Math.abs(pitch - p.rotationPitch);
                if (score < best) {
                    best = score; found = true;
                    planYaw = yaw; planPitch = pitch; planTarget = t; planNeighbor = n; planFace = face;
                }
            }
        }
        return found;
    }

    /** Round an angle change to the mouse-sensitivity step so the turn looks like a real mouse movement. */
    private float gcd(float delta) {
        float f = mc.gameSettings.mouseSensitivity * 0.6F + 0.2F;
        float step = f * f * f * 8.0F * 0.15F;
        if (step <= 0.0001F) return delta;
        return Math.round(delta / step) * step;
    }

    private MovingObjectPosition trace(Vec3 eye, float yaw, float pitch, double reach) {
        float cy = MathHelper.cos(-yaw * 0.017453292F - (float) Math.PI), sy = MathHelper.sin(-yaw * 0.017453292F - (float) Math.PI);
        float cp = -MathHelper.cos(-pitch * 0.017453292F), sp = MathHelper.sin(-pitch * 0.017453292F);
        Vec3 end = eye.addVector(sy * cp * reach, sp * reach, cy * cp * reach);
        return mc.theWorld.rayTraceBlocks(eye, end, false, false, false);
    }

    private void place(EntityPlayerSP p) {
        ItemStack held = p.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemBlock) || planNeighbor == null) return;
        // re-check with the real eye position after the move, using the view that was just sent
        double reach = mc.playerController.getBlockReachDistance();
        Vec3 eye = p.getPositionEyes(1.0F);
        MovingObjectPosition m = trace(eye, p.rotationYaw, p.rotationPitch, reach);
        if (m == null || m.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return;
        if (!m.getBlockPos().equals(planNeighbor) || m.sideHit != planFace) return;
        if (!mc.theWorld.getBlockState(planTarget).getBlock().getMaterial().isReplaceable()) return;
        if (mc.playerController.onPlayerRightClick(p, mc.theWorld, held, m.getBlockPos(), m.sideHit, m.hitVec)) {
            p.swingItem();
            sinceLast = 0;
            pending.add(new int[]{planTarget.getX(), planTarget.getY(), planTarget.getZ(), 0});
        }
    }
}
