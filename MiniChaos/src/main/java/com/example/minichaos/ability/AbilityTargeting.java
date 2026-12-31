package com.example.minichaos.ability;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Shared target rules so all active abilities respect teams and the server PvP setting. */
public final class AbilityTargeting {
    public static boolean canDamage(ServerPlayer owner, LivingEntity target) {
        if (target instanceof net.minecraft.world.entity.player.Player other
                && (other.isCreative() || other.isSpectator())) return false;
        if (target == owner || !target.isAlive() || target.isSpectator()
                || !target.isPickable() || target.isAlliedTo(owner)) {
            return false;
        }
        if (target instanceof ServerPlayer && owner.getServer() != null
                && !owner.getServer().isPvpAllowed()) {
            return false;
        }
        return true;
    }

    private AbilityTargeting() {}
}
