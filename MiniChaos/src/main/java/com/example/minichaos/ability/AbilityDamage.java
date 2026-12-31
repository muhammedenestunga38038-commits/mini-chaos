package com.example.minichaos.ability;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Shared, server-authoritative damage helper for Mini Chaos ultimate abilities. */
public final class AbilityDamage {
    /**
     * Applies one ability hit after clearing Minecraft's short hurt-immunity window.
     * Team, PvP, spectator, owner and entity-validity rules remain centralized.
     */
    public static boolean hurt(ServerLevel level, ServerPlayer owner, LivingEntity target, float amount) {
        if (level == null || owner == null || target == null || !Float.isFinite(amount) || amount <= 0.0F
                || !AbilityTargeting.canDamage(owner, target)) {
            return false;
        }
        target.invulnerableTime = 0;
        return target.hurt(level.damageSources().playerAttack(owner), amount);
    }

    private AbilityDamage() {}
}
