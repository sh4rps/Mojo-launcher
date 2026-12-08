package dev.robin.safewalk;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

/** V toggles. At a block edge you sneak automatically and keep sneaking until YOU place a block there; then sneak is released. */
@Mod(modid = "safewalk", name = "Robin SafeWalk", version = "1.1.0", acceptedMinecraftVersions = "[1.8.9]", clientSideOnly = true)
public class SafeWalk {
    private final Minecraft mc = Minecraft.getMinecraft();
    private KeyBinding toggleKey;
    private boolean enabled = false;
    private boolean holding = false;     // auto-sneak is being held
    private BlockPos pendingPlace = null; // block position we expect to become solid after a right-click
    private int pendingTicks = 0;
    private int cooldown = 0;

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        toggleKey = new KeyBinding("Toggle SafeWalk", Keyboard.KEY_V, "Robin SafeWalk");
        ClientRegistry.registerKeyBinding(toggleKey);
        MinecraftForge.EVENT_BUS.register(this);
    }

    /** The player right-clicked a block face while holding a block: remember where the new block should appear. */
    @SubscribeEvent
    public void onInteract(PlayerInteractEvent ev) {
        if (!holding || ev.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK || ev.pos == null || ev.face == null) return;
        if (!ev.world.isRemote) return;
        ItemStack held = ev.entityPlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemBlock)) return;
        pendingPlace = ev.pos.offset(ev.face);
        pendingTicks = 10;
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent ev) {
        if (ev.phase != TickEvent.Phase.START) return;
        EntityPlayerSP p = mc.thePlayer;
        if (toggleKey.isPressed() && p != null) {
            enabled = !enabled;
            p.addChatMessage(new ChatComponentText("\u00a7aSafeWalk " + (enabled ? "ON" : "OFF")));
            if (!enabled) release();
        }
        if (p == null || mc.theWorld == null || mc.currentScreen != null) { if (holding) release(); return; }
        if (cooldown > 0) cooldown--;
        if (!enabled) return;

        if (holding) {
            // keep sneaking until the player's own block placement shows up in the world
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), true);
            if (pendingPlace != null) {
                if (!mc.theWorld.isAirBlock(pendingPlace)) { release(); cooldown = 6; }
                else if (--pendingTicks <= 0) pendingPlace = null;
            }
            return;
        }
        if (cooldown > 0) return;
        boolean edge = p.onGround && !p.capabilities.isFlying && atEdge(p);
        if (edge) {
            holding = true;
            pendingPlace = null;
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), true);
        }
    }

    /** Give the sneak key back to the real keyboard state. */
    private void release() {
        int code = mc.gameSettings.keyBindSneak.getKeyCode();
        KeyBinding.setKeyBindState(code, code > 0 && Keyboard.isKeyDown(code));
        holding = false;
        pendingPlace = null;
    }

    /** True when the next step would leave the player with no support under the feet (same idea as vanilla sneaking). */
    private boolean atEdge(EntityPlayerSP p) {
        AxisAlignedBB bb = p.getEntityBoundingBox().offset(p.motionX * 2.0, -0.6, p.motionZ * 2.0);
        return mc.theWorld.getCollidingBoundingBoxes(p, bb).isEmpty();
    }
}
