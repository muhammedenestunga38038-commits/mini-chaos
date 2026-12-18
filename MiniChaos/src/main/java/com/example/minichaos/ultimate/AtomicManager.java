package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.AtomicFxPacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.registry.ModSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * I AM ATOMIC: extended staged charge, detonation and afterglow.
 * Entity damage and limited terrain destruction are server-authoritative.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AtomicManager {
    // 8 s charge + 6 s release + 5 s afterglow = a 19 s cinematic.
    private static final int CHARGE_TICKS = 160;
    private static final int DETONATION_TICKS = 120;
    private static final int FADE_TICKS = 100;

    // Gameplay tuning. Terrain destruction is capped to avoid runaway server load.
    public static final double EFFECT_RADIUS = 18.0D;
    public static final float DAMAGE = 48.0F;
    private static final int TERRAIN_RADIUS = 10;
    private static final int MAX_DESTROYED_BLOCKS = 520;
    private static final float MAX_BLOCK_HARDNESS = 18.0F;

    private static final class State {
        final Vec3 origin;
        final float yaw, pitch;
        final ResourceKey<Level> dimension;
        final Vec3 forward;
        int stage, ticks;
        State(ServerPlayer p) {
            origin = p.position(); yaw = p.getYRot(); pitch = p.getXRot();
            dimension = p.level().dimension();
            double y = Math.toRadians(yaw);
            forward = new Vec3(-Math.sin(y), 0, Math.cos(y));
        }
    }
    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();

    public static boolean begin(ServerPlayer player) {
        if (!player.getMainHandItem().is(ModItems.CHAOS_ORB.get())
                || ACTIVE.containsKey(player.getUUID())
                || UltimateManager.isActive(player.getUUID())
                || MeteorRainManager.isActive(player.getUUID())
                || EclipseHowlManager.isActive(player.getUUID())) return false;
        State s = new State(player);
        ACTIVE.put(player.getUUID(), s);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("§5✦ I AM ATOMIC — CHARGING"), true);
        play((ServerLevel) player.level(), s.origin, ModSounds.ATOMIC_INHALE.get(), 1.8F, 0.72F);
        sync(player, s);
        return true;
    }

    public static void tick(ServerPlayer player) {
        State s = ACTIVE.get(player.getUUID());
        if (s == null) return;
        if (!player.isAlive() || player.isRemoved() || !player.level().dimension().equals(s.dimension)
                || !player.getMainHandItem().is(ModItems.CHAOS_ORB.get())) {
            finish(player, s); return;
        }
        player.setPos(s.origin.x, s.origin.y, s.origin.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        player.setSprinting(false);
        player.setYRot(s.yaw); player.setXRot(s.pitch);
        player.yRotO = s.yaw; player.xRotO = s.pitch; player.hurtMarked = true;
        s.ticks++;

        if (s.stage == 0) {
            // Server-broadcast hand gestures punctuate the anime charge without hiding either arm.
            if (s.ticks == 10) player.swing(InteractionHand.OFF_HAND);
            if (s.ticks == 38) player.swing(InteractionHand.MAIN_HAND);
            if (s.ticks == 76) player.swing(InteractionHand.OFF_HAND);
            if (s.ticks == 78) play((ServerLevel) player.level(), s.origin, ModSounds.ATOMIC_CHARGE_PEAK.get(), 2.0F, 0.76F);
            if (s.ticks >= CHARGE_TICKS) {
                s.stage = 1; s.ticks = 0;
                sync(player, s);
            }
        } else if (s.stage == 1) {
            if (s.ticks == 1) player.swing(InteractionHand.MAIN_HAND);
            if (s.ticks == 12) player.swing(InteractionHand.OFF_HAND);
            if (s.ticks == 2) {
                play((ServerLevel) player.level(), s.origin, ModSounds.ATOMIC_RELEASE.get(), 2.8F, 0.62F);
                applyBlast((ServerLevel) player.level(), player, s);
            }
            if (s.ticks == 18) play((ServerLevel) player.level(), s.origin, ModSounds.ATOMIC_SHOCKWAVE.get(), 2.5F, 0.78F);
            if (s.ticks >= DETONATION_TICKS) {
                s.stage = 2; s.ticks = 0;
                play((ServerLevel) player.level(), s.origin, ModSounds.ATOMIC_FADE.get(), 0.85F, 1.05F);
                sync(player, s);
            }
        } else if (s.stage == 2 && s.ticks >= FADE_TICKS) {
            finish(player, s);
            return;
        }
        if (s.ticks % 5 == 0) sync(player, s);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide
                || !(event.player instanceof ServerPlayer player)) return;
        tick(player);
    }

    private static void applyBlast(ServerLevel level, ServerPlayer owner, State s) {
        Vec3 center = s.origin.add(s.forward.scale(3.0D)).add(0, 1.0D, 0);
        AABB bounds = new AABB(center, center).inflate(EFFECT_RADIUS);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, bounds,
                e -> e != owner && e.isAlive() && !e.isSpectator() && e.isPickable() && !e.isAlliedTo(owner))) {
            double distance = target.position().add(0, target.getBbHeight() * 0.5, 0).distanceTo(center);
            if (distance > EFFECT_RADIUS) continue;
            float falloff = (float)Math.max(0.40D, 1.0D - (distance / EFFECT_RADIUS) * 0.60D);
            target.hurt(level.damageSources().playerAttack(owner), DAMAGE * falloff);
            Vec3 away = target.position().subtract(center);
            if (away.lengthSqr() < 1.0E-6D) away = s.forward;
            Vec3 push = away.normalize().scale(1.85D).add(0, 0.72D, 0);
            target.setDeltaMovement(target.getDeltaMovement().add(push));
            target.hurtMarked = true;
        }
        destroyTerrain(level, owner, center);
    }

    /**
     * Breaks a forward-biased, flattened blast crater. Block entities and blocks with
     * negative or extreme hardness are skipped; mobGriefing is respected as an opt-out.
     */
    private static void destroyTerrain(ServerLevel level, ServerPlayer owner, Vec3 center) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;

        BlockPos base = BlockPos.containing(center);
        List<BlockPos> candidates = new ArrayList<>();
        int verticalRadius = 6;
        double radiusSq = TERRAIN_RADIUS * (double) TERRAIN_RADIUS;
        for (int dx = -TERRAIN_RADIUS; dx <= TERRAIN_RADIUS; dx++) {
            for (int dy = -verticalRadius; dy <= verticalRadius; dy++) {
                for (int dz = -TERRAIN_RADIUS; dz <= TERRAIN_RADIUS; dz++) {
                    double flattenedY = dy * 1.45D;
                    double distanceSq = dx * (double) dx + dz * (double) dz + flattenedY * flattenedY;
                    if (distanceSq <= radiusSq) {
                        candidates.add(base.offset(dx, dy, dz));
                    }
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(pos -> pos.distSqr(base)));

        int destroyed = 0;
        for (BlockPos pos : candidates) {
            if (destroyed >= MAX_DESTROYED_BLOCKS) break;
            if (!level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.hasBlockEntity() || level.getBlockEntity(pos) != null) continue;
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness < 0.0F || hardness > MAX_BLOCK_HARDNESS) continue;
            if (level.destroyBlock(pos, true, owner)) destroyed++;
        }
    }

    private static void sync(ServerPlayer player, State s) {
        AtomicFxPacket packet = new AtomicFxPacket(player.getId(), s.stage,
                s.origin.x, s.origin.y, s.origin.z, s.yaw, s.ticks);
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), packet);
    }
    private static void finish(ServerPlayer p, State s) {
        if (ACTIVE.remove(p.getUUID(), s)) {
            AtomicFxPacket packet = new AtomicFxPacket(p.getId(), -1,
                    s.origin.x, s.origin.y, s.origin.z, s.yaw, s.ticks);
            ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), packet);
            if (p.isAlive()) p.displayClientMessage(
                    net.minecraft.network.chat.Component.literal("§5✦ I AM ATOMIC"), true);
        }
    }
    private static void play(ServerLevel level, Vec3 at, net.minecraft.sounds.SoundEvent sound,
                             float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound,
                net.minecraft.sounds.SoundSource.PLAYERS, volume, pitch);
    }
    public static boolean isActive(UUID id) { return ACTIVE.containsKey(id); }
    public static void clear(UUID id) { ACTIVE.remove(id); }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = ACTIVE.get(player.getUUID());
            if (state != null) finish(player, state);
        } else clear(event.getEntity().getUUID());
    }
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = ACTIVE.get(player.getUUID());
            if (state != null) finish(player, state);
        }
    }

    @SubscribeEvent
    public static void onDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            State s = ACTIVE.get(p.getUUID());
            if (s != null) finish(p, s);
        }
    }
    private AtomicManager() {}
}
