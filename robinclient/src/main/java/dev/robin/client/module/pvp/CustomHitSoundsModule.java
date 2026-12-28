package dev.robin.client.module.pvp;

import dev.robin.client.module.Category;
import dev.robin.client.module.Module;
import dev.robin.client.module.Setting;
import dev.robin.client.util.AttackListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvents;

import java.util.Random;

public class CustomHitSoundsModule extends Module implements AttackListener {
    public final Setting<Float> pitch = add(Setting.floatRange("Pitch", "Base pitch of the hit sound", 1.0f, 0.5f, 2.0f, 0.05f));
    public final Setting<Boolean> randomizePitch = add(Setting.bool("Randomize Pitch", "Slightly randomize pitch per hit", true));
    public final Setting<Float> volume = add(Setting.floatRange("Volume", "Hit sound volume", 1.0f, 0f, 2.0f, 0.05f));

    private final Random random = new Random();

    public CustomHitSoundsModule() { super("Custom Hit Sounds", "Play a custom-pitched sound when you hit something", Category.PVP); }

    @Override
    public void onAttack(PlayerEntity attacker, Entity target) {
        if (!isEnabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (attacker != client.player || client.world == null) return;
        float p = pitch.getValue();
        if (randomizePitch.getValue()) p += (random.nextFloat() - 0.5f) * 0.2f;
        client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, p, volume.getValue()));
    }
}
