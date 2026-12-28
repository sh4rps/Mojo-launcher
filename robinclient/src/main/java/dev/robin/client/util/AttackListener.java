package dev.robin.client.util;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/** Implemented by any module that reacts to the local player hitting an entity. */
public interface AttackListener {
    void onAttack(PlayerEntity attacker, Entity target);
}
