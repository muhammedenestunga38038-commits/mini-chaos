package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.GateOfBabylonFxPacket;
import com.example.minichaos.network.GateImpactFxPacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.registry.ModSounds;
import com.example.minichaos.registry.MiniChaosConfig;
import com.example.minichaos.ability.AbilityTargeting;
import com.example.minichaos.ability.GateProjectileLayout;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import java.util.Map;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 16-second golden-treasury showcase with four server-authoritative animated weapon waves. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GateOfBabylonManager {
    private static final int DURATION_TICKS = 320;
    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();
    private static final class State {
        final Vec3 origin; final float yaw; final float pitch; final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
        int elapsed;
        int lastVolley = -1;
        final Set<UUID> hitTargetsThisVolley = new HashSet<>();
        State(ServerPlayer p) { origin = p.position(); yaw = p.getYRot(); pitch = p.getXRot(); dimension = p.level().dimension(); }
    }
    public static boolean isActive(UUID id) { return ACTIVE.containsKey(id); }
    public static boolean begin(ServerPlayer player) {
        if (!player.getMainHandItem().is(ModItems.CHAOS_ORB.get()) || ACTIVE.containsKey(player.getUUID())
                || AtomicManager.isActive(player.getUUID()) || HollowPurpleManager.isActive(player.getUUID())) return false;
        State state = new State(player); ACTIVE.put(player.getUUID(), state);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("§6✦ GATE OF BABYLON — GOLDEN TREASURY"), true);
        play((ServerLevel) player.level(), state.origin, ModSounds.BABYLON_GATE_OPEN.get(), 1.0F, 0.96F);
        sync(player, state, false);
        return true;
    }
    @SubscribeEvent public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide || !(event.player instanceof ServerPlayer player)) return;
        State state = ACTIVE.get(player.getUUID()); if (state == null) return;
        if (!player.isAlive() || player.isRemoved() || !player.level().dimension().equals(state.dimension)
                || !player.getMainHandItem().is(ModItems.CHAOS_ORB.get())) { finish(player, state); return; }
        // Keep the caster steady while the local cinematic camera performs its smooth rail.
        player.setPos(state.origin.x, state.origin.y, state.origin.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        player.setSprinting(false);
        player.setYRot(state.yaw); player.setXRot(state.pitch);
        player.yRotO = state.yaw; player.xRotO = state.pitch; player.hurtMarked = true;
        state.elapsed++;
        // Four paced waves: eight golden gates release eight animated weapons per wave (32 total).
        int volley = state.elapsed < GateProjectileLayout.FIRST_VOLLEY_TICK ? -1
                : Math.min(GateProjectileLayout.VOLLEY_COUNT - 1,
                        (state.elapsed - GateProjectileLayout.FIRST_VOLLEY_TICK)
                                / GateProjectileLayout.VOLLEY_INTERVAL_TICKS);
        if (volley >= 0 && volley != state.lastVolley) {
            state.lastVolley = volley;
            state.hitTargetsThisVolley.clear();
            play((ServerLevel) player.level(), state.origin, ModSounds.BABYLON_GATE_VOLLEY.get(), 1.0F, 0.92F + volley * 0.035F);
            play((ServerLevel) player.level(), state.origin, ModSounds.BABYLON_SWORD_RELEASE.get(), 1.08F, 0.94F + volley * 0.025F);
        }
        if (volley >= 0) {
            int volleyAge = state.elapsed - (GateProjectileLayout.FIRST_VOLLEY_TICK
                    + volley * GateProjectileLayout.VOLLEY_INTERVAL_TICKS);
            if (volleyAge == 12) {
                play((ServerLevel) player.level(), state.origin, ModSounds.BABYLON_SWORD_FLIGHT.get(), 0.88F, 1.02F);
            }
            if (volleyAge >= 0 && volleyAge <= GateProjectileLayout.PROJECTILE_TRAVEL_TICKS) {
                applyVolley((ServerLevel) player.level(), player, state, volley, volleyAge);
            }
        }
        if (state.elapsed % 5 == 0) sync(player, state, false);
        if (state.elapsed >= DURATION_TICKS) {
            play((ServerLevel) player.level(), state.origin, ModSounds.BABYLON_GATE_CLOSE.get(), 0.8F, 0.98F);
            finish(player, state);
        }
    }

    /** Server collision follows the same arcing, spinning blade flight as the client renderer. */
    private static void applyVolley(ServerLevel level, ServerPlayer owner, State state, int volley, int volleyAge) {
        double yaw = Math.toRadians(state.yaw), pitch = Math.toRadians(state.pitch);
        Vec3 forward = new Vec3(-Math.sin(yaw)*Math.cos(pitch), -Math.sin(pitch),
                Math.cos(yaw)*Math.cos(pitch)).normalize();
        Vec3 right = new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw)).normalize();
        Vec3 up = forward.cross(right).normalize();
        Vec3 queryEnd = state.origin.add(forward.scale(GateProjectileLayout.PROJECTILE_TRAVEL_DISTANCE + 4.0D));
        AABB bounds = new AABB(state.origin, queryEnd).inflate(11.0D, 8.0D, 11.0D);

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, bounds,
                e -> AbilityTargeting.canDamage(owner, e))) {
            UUID targetId = target.getUUID();
            if (state.hitTargetsThisVolley.contains(targetId)) continue;
            Vec3 center = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            boolean intersected = false;
            int hitProjectile = -1;
            for (int i = 0; i < GateProjectileLayout.PROJECTILE_COUNT; i++) {
                Vec3 previous = GateProjectileLayout.projectilePosition(state.origin, forward, right, up,
                        volley, i, Math.max(0.0D, volleyAge - 1.0D));
                Vec3 current = GateProjectileLayout.projectilePosition(state.origin, forward, right, up,
                        volley, i, volleyAge);
                Vec3 bladeTail = current.subtract(GateProjectileLayout.projectileDirection(
                        state.origin, forward, right, up, volley, i, volleyAge)
                        .scale(GateProjectileLayout.projectileLength(volley, i)));
                double bladeDistanceSq = distanceSquaredToSegment(center, bladeTail, current);
                double sweptDistanceSq = distanceSquaredToSegment(center, previous, current);
                double distanceSq = Math.min(bladeDistanceSq, sweptDistanceSq);
                double reach = GateProjectileLayout.projectileHalfWidth(volley, i)
                        + target.getBbWidth() * 0.5D + 0.22D;
                if (distanceSq <= reach * reach) {
                    intersected = true;
                    hitProjectile = i;
                    break;
                }
            }
            if (!intersected) continue;
            state.hitTargetsThisVolley.add(targetId);
            float damagePerVolley = (float)(MiniChaosConfig.GATE_VOLLEY_DAMAGE.get()
                    / GateProjectileLayout.VOLLEY_COUNT);
            target.hurt(level.damageSources().playerAttack(owner), damagePerVolley);
            Vec3 impactPoint = target.position().add(0.0D, target.getBbHeight() * 0.52D, 0.0D);
            int impactWeapon = GateProjectileLayout.weaponType(volley, Math.max(0, hitProjectile));
            ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> owner),
                    new GateImpactFxPacket(impactPoint.x, impactPoint.y, impactPoint.z, impactWeapon));
            target.setDeltaMovement(target.getDeltaMovement().add(forward.scale(0.42D)).add(0.0D, 0.12D, 0.0D));
            target.hurtMarked = true;
        }
    }

    private static double distanceSquaredToSegment(Vec3 point, Vec3 start, Vec3 end) {
        Vec3 segment = end.subtract(start);
        double lengthSq = segment.lengthSqr();
        if (lengthSq < 1.0E-8D) return point.distanceToSqr(start);
        double t = Math.max(0.0D, Math.min(1.0D, point.subtract(start).dot(segment) / lengthSq));
        return point.distanceToSqr(start.add(segment.scale(t)));
    }

    private static void sync(ServerPlayer p, State s, boolean stop) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
                new GateOfBabylonFxPacket(p.getId(), s.origin.x, s.origin.y, s.origin.z, s.yaw, s.pitch, s.elapsed, stop));
    }
    private static void finish(ServerPlayer p, State s) {
        if (ACTIVE.remove(p.getUUID(), s)) sync(p, s, true);
    }
    private static void play(ServerLevel level, Vec3 pos, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, net.minecraft.sounds.SoundSource.PLAYERS, volume, pitch);
    }
    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) {
            State state = ACTIVE.get(player.getUUID());
            if (state != null) finish(player, state);
        } else {
            ACTIVE.remove(e.getEntity().getUUID());
        }
    }
    @SubscribeEvent public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { State s = ACTIVE.get(p.getUUID()); if (s != null) finish(p, s); }
    }
    private GateOfBabylonManager() {}
}
