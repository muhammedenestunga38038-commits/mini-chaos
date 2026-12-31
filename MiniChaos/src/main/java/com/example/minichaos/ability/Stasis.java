package com.example.minichaos.ability;

import com.example.minichaos.MiniChaos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Holds hostile mobs in place while an ability keeps refreshing them. Nothing is saved to the
 * entity, so a hold can never become permanent: it lapses a few ticks after the last refresh.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Stasis {
    private static final UUID SLOW_ID = UUID.fromString("8c1f6f2a-3b7e-4a55-9d0c-6f1a2b9e7c41");
    private static final Map<UUID, Hold> HELD = new HashMap<>(); // server thread only

    private static final class Hold {
        Mob mob;
        long until;
        double x, z;
    }

    public static boolean isHostile(net.minecraft.world.entity.Entity entity) {
        return entity instanceof Enemy;
    }

    public static void freeze(Mob mob, int ticks) {
        Hold hold = HELD.get(mob.getUUID());
        if (hold == null || hold.mob != mob) {
            hold = new Hold();
            hold.mob = mob;
            hold.x = mob.getX();
            hold.z = mob.getZ();
            HELD.put(mob.getUUID(), hold);
            AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null && speed.getModifier(SLOW_ID) == null) {
                speed.addTransientModifier(new AttributeModifier(SLOW_ID, "Mini Chaos stasis", -1.0D,
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
        }
        hold.until = mob.level().getGameTime() + ticks;
    }

    private static void release(Mob mob) {
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SLOW_ID);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || HELD.isEmpty()) return;
        for (Iterator<Hold> it = HELD.values().iterator(); it.hasNext(); ) {
            Hold hold = it.next();
            Mob mob = hold.mob;
            if (mob.isRemoved() || !mob.isAlive() || mob.level().getGameTime() > hold.until) {
                release(mob);
                it.remove();
                continue;
            }
            mob.getNavigation().stop();
            mob.setTarget(null);
            mob.setJumping(false);
            mob.setDeltaMovement(0.0D, Math.min(0.0D, mob.getDeltaMovement().y), 0.0D);
            double dx = mob.getX() - hold.x, dz = mob.getZ() - hold.z;
            if (dx * dx + dz * dz > 0.01D) mob.teleportTo(hold.x, mob.getY(), hold.z);
            if (mob instanceof Creeper creeper) creeper.setSwellDir(-1);
        }
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        net.minecraft.world.entity.Entity attacker = event.getSource().getEntity();
        if (attacker != null && HELD.containsKey(attacker.getUUID())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onTeleport(EntityTeleportEvent.EnderEntity event) {
        if (HELD.containsKey(event.getEntity().getUUID())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        for (Hold hold : HELD.values()) release(hold.mob);
        HELD.clear();
    }

    private Stasis() {}
}
