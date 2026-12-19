package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.AtomicFxPacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.registry.ModSounds;
import com.example.minichaos.registry.MiniChaosConfig;
import com.example.minichaos.ability.AbilityTargeting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.CompletionException;

/**
 * Cosmic Atomic: staged charge, detonation and afterglow. The legacy ability ID is retained.
 * Entity damage and large-area, batched terrain destruction are server-authoritative.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AtomicManager {
    // 10 s charge + 10 s expanding release + 5 s afterglow = a 25 s cinematic.
    private static final int CHARGE_TICKS = 200;
    private static final int DETONATION_TICKS = 200;
    private static final int FADE_TICKS = 100;

    // Large, shallow roughly 70-block-wide crater. Blocks are removed in small server batches.
    public static final double EFFECT_RADIUS = 48.0D;
    private static final int TERRAIN_RADIUS = 38;
    private static final int TERRAIN_VERTICAL_RADIUS = 14;
    private static final double TERRAIN_VERTICAL_STRETCH = 2.2D;
    private static final int MAX_TERRAIN_POSITIONS = 80_000;
    private static final int TERRAIN_BLOCKS_PER_TICK = 650;
    private static final float MAX_BLOCK_HARDNESS = 50.0F;
    // The 100k-position crater is prepared off-thread during the long cinematic charge.
    // This avoids doing a large sort during class loading or on the detonation tick.
    private static final AtomicReference<CompletableFuture<List<BlockPos>>> TERRAIN_OFFSETS =
            new AtomicReference<>();

    private static final class State {
        final Vec3 origin;
        final float yaw, pitch;
        final ResourceKey<Level> dimension;
        final Vec3 forward;
        int stage, ticks;
        BlockPos terrainBase;
        int terrainCursor;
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
                || HollowPurpleManager.isActive(player.getUUID())
                || GateOfBabylonManager.isActive(player.getUUID())) return false;
        State s = new State(player);
        ACTIVE.put(player.getUUID(), s);
        if (MiniChaosConfig.ATOMIC_TERRAIN_ENABLED.get()) preloadTerrainOffsets();
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("§5✦ COSMIC ATOMIC — CHARGING"), true);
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
            if (s.ticks == 8) player.swing(InteractionHand.OFF_HAND);
            if (s.ticks == 25) player.swing(InteractionHand.MAIN_HAND);
            if (s.ticks == 48) player.swing(InteractionHand.OFF_HAND);
            if (s.ticks == 85) player.swing(InteractionHand.MAIN_HAND);
            if (s.ticks == 135) player.swing(InteractionHand.OFF_HAND);
            if (s.ticks == 175) player.swing(InteractionHand.MAIN_HAND);
            if (s.ticks == 178) play((ServerLevel) player.level(), s.origin, ModSounds.ATOMIC_CHARGE_PEAK.get(), 2.0F, 0.76F);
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
        if (s.stage == 1 && s.terrainBase != null) {
            processTerrainBatch((ServerLevel) player.level(), s);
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
        Vec3 center = s.origin.add(s.forward.scale(8.0D)).add(0, 1.0D, 0);
        AABB bounds = new AABB(center, center).inflate(EFFECT_RADIUS);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, bounds,
                e -> AbilityTargeting.canDamage(owner, e))) {
            double distance = target.position().add(0, target.getBbHeight() * 0.5, 0).distanceTo(center);
            if (distance > EFFECT_RADIUS) continue;
            // The configured value is the actual hit amount, not a centre-point multiplier.
            target.hurt(level.damageSources().playerAttack(owner), MiniChaosConfig.ATOMIC_DAMAGE.get().floatValue());
            Vec3 away = target.position().subtract(center);
            if (away.lengthSqr() < 1.0E-6D) away = s.forward;
            Vec3 push = away.normalize().scale(1.85D).add(0, 0.72D, 0);
            target.setDeltaMovement(target.getDeltaMovement().add(push));
            target.hurtMarked = true;
        }
        // Preserve the cinematic crater by default, but let server owners disable terrain edits.
        if (MiniChaosConfig.ATOMIC_TERRAIN_ENABLED.get()) {
            preloadTerrainOffsets();
            s.terrainBase = BlockPos.containing(center);
            s.terrainCursor = 0;
        }
    }

    /** Start a single shared background build; immutable BlockPos values are safe to publish. */
    private static void preloadTerrainOffsets() {
        synchronized (TERRAIN_OFFSETS) {
            if (TERRAIN_OFFSETS.get() == null) {
                TERRAIN_OFFSETS.set(CompletableFuture.supplyAsync(AtomicManager::buildTerrainOffsets));
            }
        }
    }

    /** Build one shared, distance-sorted ellipsoid so each cast does not allocate/sort it again. */
    private static List<BlockPos> buildTerrainOffsets() {
        List<BlockPos> offsets = new ArrayList<>(100_000);
        double radiusSq = TERRAIN_RADIUS * (double) TERRAIN_RADIUS;
        for (int dx = -TERRAIN_RADIUS; dx <= TERRAIN_RADIUS; dx++) {
            for (int dy = -TERRAIN_VERTICAL_RADIUS; dy <= TERRAIN_VERTICAL_RADIUS; dy++) {
                for (int dz = -TERRAIN_RADIUS; dz <= TERRAIN_RADIUS; dz++) {
                    double y = dy * TERRAIN_VERTICAL_STRETCH;
                    double distanceSq = dx * (double) dx + dz * (double) dz + y * y;
                    if (distanceSq <= radiusSq) offsets.add(new BlockPos(dx, dy, dz));
                }
            }
        }
        offsets.sort(Comparator.comparingDouble(pos -> {
            double y = pos.getY() * TERRAIN_VERTICAL_STRETCH;
            return pos.getX() * (double) pos.getX() + pos.getZ() * (double) pos.getZ() + y * y;
        }));
        return List.copyOf(offsets);
    }

    /**
     * Gradually removes the 76-block-wide shallow crater. No item entities are spawned:
     * dropping tens of thousands of blocks would overwhelm the world with entities.
     * Block entities, unbreakable blocks and very hard blocks remain protected.
     */
    private static void processTerrainBatch(ServerLevel level, State s) {
        if (s.terrainBase == null || s.terrainCursor >= MAX_TERRAIN_POSITIONS) return;
        CompletableFuture<List<BlockPos>> future = TERRAIN_OFFSETS.get();
        if (future == null || !future.isDone()) return;
        final List<BlockPos> offsets;
        try {
            offsets = future.join();
        } catch (CompletionException failedBuild) {
            // A failed optional crater cache must not interrupt the ultimate or its damage.
            s.terrainBase = null;
            return;
        }
        if (s.terrainCursor >= offsets.size()) return;
        int processed = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        final int baseX = s.terrainBase.getX(), baseY = s.terrainBase.getY(), baseZ = s.terrainBase.getZ();
        while (processed < TERRAIN_BLOCKS_PER_TICK
                && s.terrainCursor < MAX_TERRAIN_POSITIONS
                && s.terrainCursor < offsets.size()) {
            BlockPos offset = offsets.get(s.terrainCursor++);
            processed++;
            pos.set(baseX + offset.getX(), baseY + offset.getY(), baseZ + offset.getZ());
            if (pos.getY() < level.getMinBuildHeight() || pos.getY() >= level.getMaxBuildHeight()) continue;
            if (!level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.hasBlockEntity() || level.getBlockEntity(pos) != null) continue;
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness < 0.0F || hardness > MAX_BLOCK_HARDNESS) continue;
            // Direct state replacement: no drops, no loot calculation, no mobGriefing dependency.
            // UPDATE_CLIENTS synchronizes the removal without a costly neighbor-update cascade.
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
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
                    net.minecraft.network.chat.Component.literal("§5✦ COSMIC ATOMIC"), true);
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
