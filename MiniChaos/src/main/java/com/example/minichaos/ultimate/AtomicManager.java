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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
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

    // Keep the original entity-effect radius and every visual/cinematic value unchanged.
    public static final double ENTITY_EFFECT_RADIUS = 48.0D;
    // Requested physical terrain radius: 338 blocks from the blast centre.
    private static final int TERRAIN_RADIUS = 338;
    private static final int MAX_CRATER_DEPTH = 46;
    private static final int TERRAIN_BLOCKS_PER_TICK = 6_000;
    private static final float MAX_BLOCK_HARDNESS = 50.0F;
    // A sorted 2-D column map is much smaller than precomputing millions of 3-D block positions.
    // It is prepared during the long charge and shared by subsequent casts.
    private static final AtomicReference<CompletableFuture<List<BlockPos>>> TERRAIN_OFFSETS =
            new AtomicReference<>();
    private static final Map<UUID, TerrainJob> TERRAIN_JOBS = new ConcurrentHashMap<>();

    private static final class TerrainJob {
        final ServerLevel level;
        final BlockPos center;
        int columnCursor;
        int x, z, nextY, bottomY;
        boolean columnActive;
        TerrainJob(ServerLevel level, BlockPos center) {
            this.level = level;
            this.center = center.immutable();
        }
    }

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
        AABB bounds = new AABB(center, center).inflate(ENTITY_EFFECT_RADIUS);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, bounds,
                e -> AbilityTargeting.canDamage(owner, e))) {
            double distance = target.position().add(0, target.getBbHeight() * 0.5, 0).distanceTo(center);
            if (distance > ENTITY_EFFECT_RADIUS) continue;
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
            // The terrain job outlives the cinematic state, so the crater can finish
            // after the camera and player controls have already been restored.
            BlockPos terrainCenter = BlockPos.containing(center.x, s.origin.y, center.z);
            TERRAIN_JOBS.put(UUID.randomUUID(), new TerrainJob(level, terrainCenter));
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

    /** Build a radial list of every X/Z column inside the requested 338-block footprint. */
    private static List<BlockPos> buildTerrainOffsets() {
        List<BlockPos> columns = new ArrayList<>(360_000);
        double radiusSq = TERRAIN_RADIUS * (double) TERRAIN_RADIUS;
        for (int dx = -TERRAIN_RADIUS; dx <= TERRAIN_RADIUS; dx++) {
            for (int dz = -TERRAIN_RADIUS; dz <= TERRAIN_RADIUS; dz++) {
                double distanceSq = dx * (double) dx + dz * (double) dz;
                if (distanceSq <= radiusSq) columns.add(new BlockPos(dx, 0, dz));
            }
        }
        columns.sort(Comparator.comparingInt(pos -> pos.getX() * pos.getX() + pos.getZ() * pos.getZ()));
        return List.copyOf(columns);
    }

    /**
     * Process pending craters independently from the caster's 25-second cinematic.
     * Each column is cut from its real surface height with a smooth bowl profile.
     * Only already-loaded chunks are touched; this avoids silently force-loading
     * more than a thousand chunks in the middle of a combat ability.
     */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || TERRAIN_JOBS.isEmpty()) return;
        int jobBudget = Math.max(1, TERRAIN_BLOCKS_PER_TICK / TERRAIN_JOBS.size());
        for (Map.Entry<UUID, TerrainJob> entry : TERRAIN_JOBS.entrySet()) {
            TerrainJob job = entry.getValue();
            if (processTerrainBatch(job, jobBudget)) {
                TERRAIN_JOBS.remove(entry.getKey(), job);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        TERRAIN_JOBS.clear();
    }

    /** @return true once every column in the 338-block circle has been considered. */
    private static boolean processTerrainBatch(TerrainJob job, int budget) {
        CompletableFuture<List<BlockPos>> future = TERRAIN_OFFSETS.get();
        if (future == null || !future.isDone()) return false;
        final List<BlockPos> columns;
        try {
            columns = future.join();
        } catch (CompletionException failedBuild) {
            return true; // A failed optional crater cache never interrupts damage or visuals.
        }
        ServerLevel level = job.level;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int processed = 0;
        while (processed < budget) {
            if (!job.columnActive) {
                if (job.columnCursor >= columns.size()) return true;
                BlockPos offset = columns.get(job.columnCursor++);
                processed++; // Count empty or unloaded columns too, keeping server-tick work bounded.
                job.x = job.center.getX() + offset.getX();
                job.z = job.center.getZ() + offset.getZ();
                pos.set(job.x, level.getMinBuildHeight(), job.z);
                if (!level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos)) continue;

                int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, job.x, job.z) - 1;
                if (surfaceY < level.getMinBuildHeight()) continue;
                double radius = Math.sqrt(offset.getX() * (double) offset.getX()
                        + offset.getZ() * (double) offset.getZ());
                double radial = Math.max(0.0D, 1.0D - radius / TERRAIN_RADIUS);
                // Deep centre, broad sloped walls and a smooth taper at the 338-block rim.
                double subtleRim = 1.0D + 0.045D * Math.sin(job.x * 0.031D) * Math.cos(job.z * 0.027D);
                int depth = Math.max(1, Math.min(MAX_CRATER_DEPTH,
                        (int)Math.ceil(MAX_CRATER_DEPTH * Math.pow(radial, 1.42D) * subtleRim)));
                job.nextY = Math.min(surfaceY, level.getMaxBuildHeight() - 1);
                job.bottomY = Math.max(level.getMinBuildHeight(), surfaceY - depth + 1);
                job.columnActive = job.nextY >= job.bottomY;
                if (!job.columnActive) continue;
            }

            pos.set(job.x, job.nextY, job.z);
            job.nextY--;
            processed++;
            if (pos.getY() < level.getMinBuildHeight() || pos.getY() >= level.getMaxBuildHeight()
                    || !level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos)) {
                job.columnActive = false;
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.hasBlockEntity() || level.getBlockEntity(pos) != null) {
                if (job.nextY < job.bottomY) job.columnActive = false;
                continue;
            }
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness >= 0.0F && hardness <= MAX_BLOCK_HARDNESS) {
                // No item drops: the crater removes actual world blocks without spawning millions of entities.
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            if (job.nextY < job.bottomY) job.columnActive = false;
        }
        return job.columnCursor >= columns.size() && !job.columnActive;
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
