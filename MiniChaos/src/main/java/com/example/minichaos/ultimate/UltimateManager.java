package com.example.minichaos.ultimate;

import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.UltimateFxPacket;
import com.example.minichaos.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber
public final class UltimateManager {
    // Stages: 0 charge, 1 manifestation, 2 gravity, 3 collapse, 4 explosion, 5 aftermath.
    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();
    private static final int CHARGE = 100, MANIFEST = 20, GRAVITY = 80, COLLAPSE = 15, AFTERMATH = 50;

    private static final class State {
        int stage = 0, ticks = 0;
        Vec3 center;
        State(Vec3 center) { this.center = center; }
    }

    public static void begin(ServerPlayer player) {
        if (ACTIVE.containsKey(player.getUUID()) || player.getCooldowns().isOnCooldown(ModItems.CHAOS_ORB.get())) return;
        player.getCooldowns().addCooldown(ModItems.CHAOS_ORB.get(), 900);
        ACTIVE.put(player.getUUID(), new State(player.position().add(player.getLookAngle().scale(3.0)).add(0, 1.0, 0)));
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("§d✦ CHAOS BREAKER — CHARGING"), true);
        sync(player, 0);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        State s = ACTIVE.get(player.getUUID());
        if (s == null) return;

        if (s.stage == 0 && !player.getMainHandItem().is(ModItems.CHAOS_ORB.get())) {
            ACTIVE.remove(player.getUUID());
            sync(player, -1);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("§7Chaos Breaker cancelled"), true);
            return;
        }

        s.ticks++;
        if (s.stage == 0 && s.ticks >= CHARGE) transition(player, s, 1);
        else if (s.stage == 1 && s.ticks >= MANIFEST) transition(player, s, 2);
        else if (s.stage == 2) {
            pullEnemies((ServerLevel) player.level(), player, s.center);
            if (s.ticks >= GRAVITY) transition(player, s, 3);
        } else if (s.stage == 3 && s.ticks >= COLLAPSE) {
            explode((ServerLevel) player.level(), player, s.center);
            transition(player, s, 5);
        } else if (s.stage == 5 && s.ticks >= AFTERMATH) {
            ACTIVE.remove(player.getUUID());
            sync(player, -1);
        }
    }

    private static void transition(ServerPlayer player, State s, int stage) {
        s.stage = stage; s.ticks = 0; sync(player, stage);
        if (stage == 1) s.center = player.position().add(player.getLookAngle().scale(3.0)).add(0, 1.0, 0);
    }

    private static void pullEnemies(ServerLevel level, ServerPlayer owner, Vec3 center) {
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(center, center).inflate(8.0),
                e -> e.isAlive() && e != owner && e != owner.getVehicle() && !e.isAlliedTo(owner))) {
            Vec3 delta = center.subtract(target.position().add(0, target.getBbHeight() * 0.5, 0));
            double distance = Math.max(1.0, delta.length());
            Vec3 impulse = delta.normalize().scale(Math.min(0.13, 0.035 + 0.7 / distance));
            target.setDeltaMovement(target.getDeltaMovement().scale(0.72).add(impulse));
            target.hurtMarked = true;
        }
    }

    private static void explode(ServerLevel level, ServerPlayer owner, Vec3 center) {
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(center, center).inflate(8.0),
                e -> e.isAlive() && e != owner && !e.isAlliedTo(owner))) {
            double distance = target.position().distanceTo(center);
            if (distance <= 8.0) {
                target.hurt(level.damageSources().indirectMagic(owner, owner), 12.0F);
                Vec3 knock = target.position().subtract(center).normalize().scale(1.15).add(0, 0.65, 0);
                target.setDeltaMovement(target.getDeltaMovement().add(knock));
                target.hurtMarked = true;
            }
        }
    }

    private static void sync(ServerPlayer player, int stage) {
        ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(),
                new UltimateFxPacket(player.getId(), stage,
                        player.getX(), player.getY() + 1.0, player.getZ()));
    }

    private UltimateManager() {}
}
