package com.example.minichaos.ultimate;

import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.UltimateFxPacket;
import com.example.minichaos.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber
public final class UltimateManager {
    // 0 awakening, 1 manifestation, 2 vortex, 3 implosion, 4 detonation, 5 aftermath.
    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();
    private static final int AWAKENING = 60, MANIFESTATION = 30, VORTEX = 100,
            IMPLOSION = 20, AFTERMATH = 50, COOLDOWN = 900;
    private static final double RADIUS = 9.0;

    private static final class State {
        int stage = 0;
        int ticks = 0;
        final Vec3 center;
        State(Vec3 center) { this.center = center; }
    }

    public static void begin(ServerPlayer player) {
        if (ACTIVE.containsKey(player.getUUID())
                || player.getCooldowns().isOnCooldown(ModItems.CHAOS_ORB.get())) return;
        if (!player.getMainHandItem().is(ModItems.CHAOS_ORB.get())) return;

        Vec3 center = player.position().add(player.getLookAngle().scale(4.0)).add(0, 1.0, 0);
        State state = new State(center);
        ACTIVE.put(player.getUUID(), state);
        player.getCooldowns().addCooldown(ModItems.CHAOS_ORB.get(), COOLDOWN);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("§d✦ CHAOS BREAKER — AWAKENING"), true);
        ServerLevel level = (ServerLevel) player.level();
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.4F, 0.65F);
        burst(level, center, ParticleTypes.PORTAL, 70, 1.2, 0.08);
        sync(player, state, 0);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        State s = ACTIVE.get(player.getUUID());
        if (s == null) return;

        if (!player.isAlive() || player.isRemoved()
                || !player.getMainHandItem().is(ModItems.CHAOS_ORB.get())) {
            ACTIVE.remove(player.getUUID());
            sync(player, s, -1);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("§7Chaos Breaker cancelled"), true);
            return;
        }

        ServerLevel level = (ServerLevel) player.level();
        s.ticks++;
        switch (s.stage) {
            case 0 -> {
                if (s.ticks % 5 == 0) burst(level, player.position().add(0, 1, 0), ParticleTypes.END_ROD, 8, 0.7, 0.025);
                if (s.ticks >= AWAKENING) transition(player, s, 1);
            }
            case 1 -> {
                if (s.ticks == 1) {
                    level.playSound(null, player.blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 1.5F, 0.8F);
                    burst(level, s.center, ParticleTypes.REVERSE_PORTAL, 90, 1.7, 0.12);
                }
                if (s.ticks >= MANIFESTATION) transition(player, s, 2);
            }
            case 2 -> {
                pullEnemies(level, player, s.center, false);
                if (s.ticks % 4 == 0) {
                    burst(level, s.center, ParticleTypes.ELECTRIC_SPARK, 18, 2.2, 0.03);
                    burst(level, s.center, ParticleTypes.PORTAL, 12, 1.8, 0.08);
                }
                if (s.ticks >= VORTEX) transition(player, s, 3);
            }
            case 3 -> {
                pullEnemies(level, player, s.center, true);
                if (s.ticks % 2 == 0) burst(level, s.center, ParticleTypes.END_ROD, 22, 1.2, 0.02);
                if (s.ticks >= IMPLOSION) transition(player, s, 4);
            }
            case 4 -> {
                detonate(level, player, s.center);
                level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 3.0F, 0.72F);
                level.playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.5F, 1.15F);
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, s.center.x, s.center.y, s.center.z, 1, 0, 0, 0, 0);
                burst(level, s.center, ParticleTypes.FLASH, 1, 0, 0);
                burst(level, s.center, ParticleTypes.END_ROD, 150, 3.0, 0.18);
                burst(level, s.center, ParticleTypes.PORTAL, 180, 3.5, 0.22);
                transition(player, s, 5);
            }
            case 5 -> {
                if (s.ticks % 6 == 0) burst(level, s.center, ParticleTypes.REVERSE_PORTAL, 10, 2.0, 0.02);
                if (s.ticks >= AFTERMATH) {
                    ACTIVE.remove(player.getUUID());
                    sync(player, s, -1);
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal("§d✦ CHAOS BREAKER COMPLETE"), true);
                }
            }
        }
    }

    private static void transition(ServerPlayer player, State s, int stage) {
        s.stage = stage;
        s.ticks = 0;
        sync(player, s, stage);
        ServerLevel level = (ServerLevel) player.level();
        if (stage == 3) level.playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 2.0F, 0.55F);
        if (stage == 4) level.playSound(null, player.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 2.2F, 0.9F);
    }

    private static void pullEnemies(ServerLevel level, ServerPlayer owner, Vec3 center, boolean collapse) {
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                new AABB(center, center).inflate(RADIUS),
                e -> e.isAlive() && e != owner && !e.isAlliedTo(owner))) {
            Vec3 delta = center.subtract(target.position().add(0, target.getBbHeight() * 0.5, 0));
            double distance = Math.max(0.75, delta.length());
            double strength = collapse ? 0.20 : Math.min(0.16, 0.035 + 0.75 / distance);
            Vec3 impulse = delta.normalize().scale(strength);
            target.setDeltaMovement(target.getDeltaMovement().scale(collapse ? 0.55 : 0.78).add(impulse));
            target.hurtMarked = true;
        }
    }

    private static void detonate(ServerLevel level, ServerPlayer owner, Vec3 center) {
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                new AABB(center, center).inflate(RADIUS),
                e -> e.isAlive() && e != owner && !e.isAlliedTo(owner))) {
            double distance = target.position().add(0, target.getBbHeight() * 0.5, 0).distanceTo(center);
            if (distance <= RADIUS) {
                float damage = (float) (18.0 * (1.0 - 0.25 * distance / RADIUS));
                target.hurt(level.damageSources().indirectMagic(owner, owner), damage);
                Vec3 knock = target.position().subtract(center).normalize().scale(1.35).add(0, 0.75, 0);
                target.setDeltaMovement(target.getDeltaMovement().add(knock));
                target.hurtMarked = true;
            }
        }
    }

    private static void burst(ServerLevel level, Vec3 pos, net.minecraft.core.particles.ParticleOptions type,
                              int count, double spread, double speed) {
        level.sendParticles(type, pos.x, pos.y, pos.z, count, spread, spread, spread, speed);
    }

    private static void sync(ServerPlayer player, State s, int stage) {
        ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(),
                new UltimateFxPacket(player.getId(), stage, s.center.x, s.center.y, s.center.z));
    }

    private UltimateManager() {}
}
