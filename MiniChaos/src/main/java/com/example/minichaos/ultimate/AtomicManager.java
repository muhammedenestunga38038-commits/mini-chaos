package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.AtomicFxPacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.registry.ModSounds;
import com.example.minichaos.registry.MiniChaosConfig;
import com.example.minichaos.ability.AbilityTargeting;
import com.example.minichaos.ability.AbilityDamage;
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
    // During the 10-second release, deal the configured 6,500 total damage as 20
    // server-authoritative pulses (one every 10 ticks), rather than one instant hit.
    private static final int ATOMIC_DAMAGE_INTERVAL = 10;
    private static final int ATOMIC_DAMAGE_PULSES = DETONATION_TICKS / ATOMIC_DAMAGE_INTERVAL;
    private static final int FADE_TICKS = 100;

    // Keep the original entity-effect radius and every visual/cinematic value unchanged.
    public static final double ENTITY_EFFECT_RADIUS = 48.0D;
    // Requested physical terrain radius: 100 blocks (200-block diameter).
    private static final int TERRAIN_RADIUS = 100;
    private static final long TERRAIN_COLUMN_COUNT = 31_417L; // lattice points inside a 100-block disk
    private static final int MAX_CRATER_DEPTH = 46;
    // A modest global block budget prevents one detonation from stalling the server tick.
    private static final int TERRAIN_BLOCKS_PER_TICK = 256;
    // A sorted 2-D column map is much smaller than precomputing millions of 3-D block positions.
    // It is prepared during the long charge and shared by subsequent casts.
    private static final AtomicReference<CompletableFuture<List<BlockPos>>> TERRAIN_OFFSETS =
            new AtomicReference<>();
    private static final Map<UUID, TerrainJob> TERRAIN_JOBS = new ConcurrentHashMap<>();

    private static final class TerrainJob {
        final ServerLevel level;
        final BlockPos center;
        final UUID owner;
        final int radius;
        int removed;
        int columnCursor;
        int x, z, nextY, bottomY;
        boolean columnActive;
        final List<BlockPos> deferredOffsets = new ArrayList<>();
        List<BlockPos> retryOffsets = List.of();
        int retryCursor;
        boolean retryPass;
        long nextRetryTick;
        final long createdAtTick;
        TerrainJob(ServerLevel level, BlockPos center, UUID owner, int radius) {
            this.owner = owner;
            this.radius = radius;
            this.level = level;
            this.center = center.immutable();
            this.createdAtTick = level.getGameTime();
        }
    }

    private static final class State {
        final int activation = com.example.minichaos.ability.Activations.next();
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
        if (!com.example.minichaos.ability.AbilitySelectionManager.isHoldingGlove(player)
                || ACTIVE.containsKey(player.getUUID())
                || HollowPurpleManager.isActive(player.getUUID())
                || UnlimitedBladeWorksManager.isActive(player.getUUID())) return false;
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
                || !com.example.minichaos.ability.AbilitySelectionManager.isHoldingGlove(player)) {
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
                startAtomicTerrain((ServerLevel) player.level(), s, player.getUUID());
            }
            // A sustained damage field follows the visible 10-second release. Each pulse
            // applies one twentieth of the configured total damage to targets currently
            // inside the actual effect radius. This is real server-side damage, not VFX.
            if (s.ticks >= 2 && (s.ticks - 2) % ATOMIC_DAMAGE_INTERVAL == 0) {
                applyAtomicDamagePulse((ServerLevel) player.level(), player, s);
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

    /** Schedule the crater once; terrain work is deliberately independent of damage pulses. */
    private static void startAtomicTerrain(ServerLevel level, State s, UUID ownerId) {
        Vec3 center = s.origin.add(s.forward.scale(8.0D)).add(0, 1.0D, 0);
        if (MiniChaosConfig.ATOMIC_TERRAIN_ENABLED.get()) {
            preloadTerrainOffsets();
            BlockPos terrainCenter = BlockPos.containing(center.x, s.origin.y, center.z);
            TERRAIN_JOBS.put(UUID.randomUUID(), new TerrainJob(level, terrainCenter, ownerId,
                    MiniChaosConfig.ATOMIC_CRATER_RADIUS.get()));
        }
    }

    /**
     * One sustained Cosmic Atomic damage pulse. The configured damage remains the total
     * damage budget over the complete release, divided evenly across 20 half-second pulses.
     */
    private static void applyAtomicDamagePulse(ServerLevel level, ServerPlayer owner, State s) {
        Vec3 center = s.origin.add(s.forward.scale(8.0D)).add(0, 1.0D, 0);
        AABB bounds = new AABB(center, center).inflate(ENTITY_EFFECT_RADIUS);
        float pulseDamage = (float)(MiniChaosConfig.ATOMIC_DAMAGE.get() / ATOMIC_DAMAGE_PULSES);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, bounds,
                e -> AbilityTargeting.canDamage(owner, e))) {
            double distance = target.position().add(0, target.getBbHeight() * 0.5D, 0).distanceTo(center);
            if (distance > ENTITY_EFFECT_RADIUS) continue;
            AbilityDamage.hurt(level, owner, target, pulseDamage);
            // A restrained initial lift sells the impact without repeatedly launching targets.
            if (s.ticks == 2) {
                Vec3 away = target.position().subtract(center);
                if (away.lengthSqr() < 1.0E-6D) away = s.forward;
                target.setDeltaMovement(target.getDeltaMovement().add(away.normalize().scale(1.1D))
                        .add(0, 0.38D, 0));
                target.hurtMarked = true;
            }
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

    /** Build a radial list of every X/Z column inside the requested 100-block footprint. */
    private static List<BlockPos> buildTerrainOffsets() {
        List<BlockPos> columns = new ArrayList<>((int)TERRAIN_COLUMN_COUNT);
        double radiusSq = TERRAIN_RADIUS * (double) TERRAIN_RADIUS;
        for (int dx = -TERRAIN_RADIUS; dx <= TERRAIN_RADIUS; dx++) {
            for (int dz = -TERRAIN_RADIUS; dz <= TERRAIN_RADIUS; dz++) {
                double distanceSq = dx * (double) dx + dz * (double) dz;
                if (distanceSq <= radiusSq) columns.add(new BlockPos(dx, 0, dz));
            }
        }
        columns.sort(Comparator.comparingInt(pos -> pos.getX() * pos.getX() + pos.getZ() * pos.getZ()));
        if (columns.size() != TERRAIN_COLUMN_COUNT) {
            throw new IllegalStateException("Cosmic Atomic terrain disk mismatch: " + columns.size());
        }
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
        // One shared budget for the whole server tick. Dividing with max(1, ...) alone
        // would exceed the cap when many players detonate in the same tick.
        int remainingBudget = MiniChaosConfig.ATOMIC_BLOCKS_PER_TICK.get();
        // Both limits apply: positions per tick and wall-clock time, so a slow server is never stalled.
        terrainDeadline = System.nanoTime() + MiniChaosConfig.ATOMIC_TICK_MILLIS.get() * 1_000_000L;
        int remainingJobs = TERRAIN_JOBS.size();
        for (Map.Entry<UUID, TerrainJob> entry : TERRAIN_JOBS.entrySet()) {
            if (remainingBudget <= 0) break;
            TerrainJob job = entry.getValue();
            int jobBudget = Math.max(1, remainingBudget / Math.max(1, remainingJobs));
            if (processTerrainBatch(job, jobBudget)) {
                TERRAIN_JOBS.remove(entry.getKey(), job);
            }
            remainingBudget -= jobBudget;
            remainingJobs--;
        }
    }

    /** Drop queued craters when their world goes away. */
    @SubscribeEvent
    public static void onLevelUnload(net.minecraftforge.event.level.LevelEvent.Unload event) {
        TERRAIN_JOBS.values().removeIf(job -> job.level == event.getLevel());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        TERRAIN_JOBS.clear();
        // Drop the immutable cache between integrated/dedicated server lifetimes.
        TERRAIN_OFFSETS.set(null);
    }

    /** @return true once every loaded column inside the configured radius has been considered or its chunk retry window expires. */
    private static long terrainDeadline;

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
        long now = level.getGameTime();
        // Unloaded columns are deferred and retried for five minutes. This covers chunks that
        // become naturally loaded while the crater is processing without force-loading terrain.
        if (now - job.createdAtTick > 6_000L) return true;
        if (!job.retryPass && job.columnCursor >= columns.size()) {
            if (job.deferredOffsets.isEmpty()) return true;
            if (now < job.nextRetryTick) return false;
            job.retryOffsets = new ArrayList<>(job.deferredOffsets);
            job.deferredOffsets.clear();
            job.retryCursor = 0;
            job.retryPass = true;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int processed = 0;
        while (processed < budget && ((processed & 63) != 0 || System.nanoTime() < terrainDeadline)) {
            if (!job.columnActive) {
                BlockPos offset;
                if (job.retryPass) {
                    if (job.retryCursor >= job.retryOffsets.size()) {
                        job.retryPass = false;
                        job.retryOffsets = List.of();
                        job.retryCursor = 0;
                        if (job.deferredOffsets.isEmpty()) return true;
                        job.nextRetryTick = now + 20L;
                        return false;
                    }
                    offset = job.retryOffsets.get(job.retryCursor++);
                } else {
                    if (job.columnCursor >= columns.size()) {
                        if (job.deferredOffsets.isEmpty()) return true;
                        if (now < job.nextRetryTick) return false;
                        job.retryOffsets = new ArrayList<>(job.deferredOffsets);
                        job.deferredOffsets.clear();
                        job.retryCursor = 0;
                        job.retryPass = true;
                        continue;
                    }
                    offset = columns.get(job.columnCursor);
                    // Columns are sorted by distance: wait for the visible shockwave to reach this one.
                    // Same curve as the client shader (release tick = job age + 2, wave starts at 18).
                    double waveTicks = Math.max(0.0D, now - job.createdAtTick + 2.0D - 18.0D);
                    double waveRadius = 100.0D * (1.0D - Math.exp(-waveTicks / 55.0D));
                    double reach = Math.sqrt(offset.getX() * (double) offset.getX() + offset.getZ() * (double) offset.getZ());
                    if (reach > job.radius) {
                        job.columnCursor = columns.size(); // everything left is outside the radius
                        continue;
                    }
                    if (reach > waveRadius + 1.0D) return false;
                    job.columnCursor++;
                }
                processed++; // Count empty/unloaded columns to keep server-tick work bounded.
                job.x = job.center.getX() + offset.getX();
                job.z = job.center.getZ() + offset.getZ();
                pos.set(job.x, level.getMinBuildHeight(), job.z);
                if (!level.getWorldBorder().isWithinBounds(pos)) continue;
                if (!level.hasChunkAt(pos)) {
                    job.deferredOffsets.add(offset);
                    continue;
                }

                int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, job.x, job.z) - 1;
                if (surfaceY < level.getMinBuildHeight()) continue;
                double radius = Math.sqrt(offset.getX() * (double) offset.getX()
                        + offset.getZ() * (double) offset.getZ());
                double radial = Math.max(0.0D, 1.0D - radius / job.radius);
                // Deep central bowl, broad sloped walls and a clean taper at the 100-block rim.
                double subtleRim = 1.0D + 0.045D * Math.sin(job.x * 0.031D) * Math.cos(job.z * 0.027D);
                int depth = Math.max(1, Math.min(MAX_CRATER_DEPTH,
                        (int)Math.ceil(MAX_CRATER_DEPTH * job.radius / (double) TERRAIN_RADIUS * Math.pow(radial, 1.42D) * subtleRim)));
                job.nextY = Math.min(surfaceY, level.getMaxBuildHeight() - 1);
                job.bottomY = Math.max(level.getMinBuildHeight(), surfaceY - depth + 1);
                job.columnActive = job.nextY >= job.bottomY;
                if (!job.columnActive) continue;
            }

            pos.set(job.x, job.nextY, job.z);
            job.nextY--;
            processed++;
            if (pos.getY() < level.getMinBuildHeight() || pos.getY() >= level.getMaxBuildHeight()
                    || !level.getWorldBorder().isWithinBounds(pos)) {
                job.columnActive = false;
                continue;
            }
            if (!level.hasChunkAt(pos)) {
                // The chunk unloaded mid-column: retry this exact X/Z column later.
                job.deferredOffsets.add(new BlockPos(job.x - job.center.getX(), 0, job.z - job.center.getZ()));
                job.columnActive = false;
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                // Unbreakable blocks, containers and very hard materials shield what is below them.
                if (state.getDestroySpeed(level, pos) < 0.0F || state.hasBlockEntity()
                        || state.getBlock().getExplosionResistance() >= 1000.0F) {
                    job.columnActive = false;
                    continue;
                }
                net.minecraft.world.entity.player.Player owner = level.getPlayerByUUID(job.owner);
                if (owner != null && !level.mayInteract(owner, pos)) { // spawn protection
                    job.columnActive = false;
                    continue;
                }
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                if (++job.removed >= MiniChaosConfig.ATOMIC_MAX_BLOCKS.get()) return true;
            }
            if (job.nextY < job.bottomY) job.columnActive = false;
        }
        return false;
    }

    private static void sync(ServerPlayer player, State s) {
        AtomicFxPacket packet = new AtomicFxPacket(player.getId(), s.stage,
                s.origin.x, s.origin.y, s.origin.z, s.yaw, s.ticks, s.activation);
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), packet);
    }
    private static void finish(ServerPlayer p, State s) {
        if (ACTIVE.remove(p.getUUID(), s)) {
            AtomicFxPacket packet = new AtomicFxPacket(p.getId(), -1,
                    s.origin.x, s.origin.y, s.origin.z, s.yaw, s.ticks, s.activation);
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
