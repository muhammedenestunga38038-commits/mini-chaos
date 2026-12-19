package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.GateOfBabylonFxPacket;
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

/** 16-second golden-treasury showcase with four server-authoritative projectile volleys. */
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
        // Four paced volleys: each of the eight gates carries a paired weapon rack.
        int volley = state.elapsed < GateProjectileLayout.FIRST_VOLLEY_TICK ? -1
                : Math.min(GateProjectileLayout.VOLLEY_COUNT - 1,
                        (state.elapsed - GateProjectileLayout.FIRST_VOLLEY_TICK)
                                / GateProjectileLayout.VOLLEY_INTERVAL_TICKS);
        if (volley >= 0 && volley != state.lastVolley) {
            state.lastVolley = volley;
            state.hitTargetsThisVolley.clear();
            play((ServerLevel) player.level(), state.origin, ModSounds.BABYLON_GATE_VOLLEY.get(), 1.0F, 0.92F + volley * 0.035F);
        }
        if (volley >= 0) {
            int volleyAge = state.elapsed - (GateProjectileLayout.FIRST_VOLLEY_TICK
                    + volley * GateProjectileLayout.VOLLEY_INTERVAL_TICKS);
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

    /**
     * Server-side moving spear collision. Each tick checks the short segment currently
     * occupied by the twenty-four visible royal-weapon meshes; a target can be hit once per salvo.
     */
    private static void applyVolley(ServerLevel level, ServerPlayer owner, State state, int volley, int volleyAge) {
        double yaw = Math.toRadians(state.yaw);
        Vec3 forward = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw)).normalize();
        Vec3 right = new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw)).normalize();
        Vec3 queryStart = state.origin.subtract(forward.scale(4.0D));
        Vec3 queryEnd = state.origin.add(forward.scale(30.0D));
        AABB bounds = new AABB(queryStart, queryEnd).inflate(6.5D, 4.0D, 6.5D);

        // Shared layout values are used by both the server hit checks and client projectile renderer.
        double travel = GateProjectileLayout.travelDistance(volleyAge);

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, bounds,
                e -> AbilityTargeting.canDamage(owner, e))) {
            UUID targetId = target.getUUID();
            if (state.hitTargetsThisVolley.contains(targetId)) continue;

            Vec3 center = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            Vec3 relative = center.subtract(state.origin);
            double along = relative.dot(forward);
            double side = relative.dot(right);
            boolean intersected = false;

            for (int i = 0; i < GateProjectileLayout.PROJECTILE_COUNT; i++) {
                int portal = GateProjectileLayout.projectilePortal(i);
                double lane = GateProjectileLayout.portalX(portal) + GateProjectileLayout.projectileLaneOffset(i);
                double spearTip = -GateProjectileLayout.portalDepth(portal)
                        + GateProjectileLayout.PROJECTILE_START_OFFSET + travel;
                double spearTail = spearTip - GateProjectileLayout.projectileLength(volley, i);
                double halfWidth = GateProjectileLayout.projectileHalfWidth(volley, i);
                double verticalCenter = GateProjectileLayout.portalY(portal) * 0.72D;
                boolean alongSegment = along >= spearTail - target.getBbWidth() * 0.5D
                        && along <= spearTip + target.getBbWidth() * 0.5D;
                boolean lateralHit = Math.abs(side - lane) <= halfWidth + target.getBbWidth() * 0.5D;
                boolean verticalHit = Math.abs(relative.y - verticalCenter)
                        <= 0.35D + target.getBbHeight() * 0.5D;
                if (alongSegment && lateralHit && verticalHit) {
                    intersected = true;
                    break;
                }
            }

            if (!intersected) continue;
            state.hitTargetsThisVolley.add(targetId);
            // Split the requested 4,538 damage across four volleys: one complete cast totals 4,538.
            float damagePerVolley = (float) (MiniChaosConfig.GATE_VOLLEY_DAMAGE.get()
                    / GateProjectileLayout.VOLLEY_COUNT);
            target.hurt(level.damageSources().playerAttack(owner), damagePerVolley);
            target.setDeltaMovement(target.getDeltaMovement().add(forward.scale(0.42D)).add(0.0D, 0.12D, 0.0D));
            target.hurtMarked = true;
        }
    }

    private static void sync(ServerPlayer p, State s, boolean stop) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
                new GateOfBabylonFxPacket(p.getId(), s.origin.x, s.origin.y, s.origin.z, s.yaw, s.elapsed, stop));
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
