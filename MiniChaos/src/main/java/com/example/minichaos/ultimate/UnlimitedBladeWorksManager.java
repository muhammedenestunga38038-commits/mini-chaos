package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.ability.AbilityDamage;
import com.example.minichaos.ability.AbilityTargeting;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.UnlimitedBladeWorksFxPacket;
import com.example.minichaos.network.UnlimitedBladeWorksSwordPacket;
import com.example.minichaos.registry.MiniChaosConfig;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Server-authoritative Unlimited Blade Works. The environmental sword field is client-side
 * decoration, while every launched sword below is a real server-simulated projectile with
 * swept AABB collision and one confirmed hit before it is removed.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class UnlimitedBladeWorksManager {
    public static final int TOTAL_TICKS = 600;
    public static final int OPENING_TICKS = 116;
    public static final int CLOSING_START = 520;
    private static final int VOLLEY_START = OPENING_TICKS + 8;
    private static final int VOLLEY_INTERVAL = 22;
    private static final int SWORDS_PER_VOLLEY = 3;
    private static final double SWORD_SPEED = 2.55D;
    private static final double MAX_SWORD_RANGE = 92.0D;
    private static final int MAX_SWORD_AGE = 48;
    private static final AtomicInteger NEXT_PROJECTILE_ID = new AtomicInteger(1);
    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();

    private static final class SwordFlight {
        final int id;
        final int targetEntityId;
        Vec3 position;
        Vec3 velocity;
        int age;

        SwordFlight(int id, int targetEntityId, Vec3 position, Vec3 velocity) {
            this.id = id;
            this.targetEntityId = targetEntityId;
            this.position = position;
            this.velocity = velocity;
        }
    }

    private static final class State {
        final Vec3 origin;
        final float yaw;
        final float pitch;
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
        final Set<Integer> resonatedPylons = new HashSet<>();
        final List<SwordFlight> swords = new ArrayList<>();
        int elapsed;
        int volleyIndex;

        State(ServerPlayer player) {
            origin = player.position();
            yaw = player.getYRot();
            pitch = player.getXRot();
            dimension = player.level().dimension();
        }
    }

    public static boolean begin(ServerPlayer player) {
        UUID id = player.getUUID();
        if (!player.getMainHandItem().is(ModItems.CHAOS_ORB.get()) || ACTIVE.containsKey(id)
                || AtomicManager.isActive(id) || HollowPurpleManager.isActive(id)) return false;
        if (!(player.level() instanceof ServerLevel level)) return false;

        State state = new State(player);
        ACTIVE.put(id, state);
        play(level, state.origin, ModSounds.UBW_REALITY_OPEN.get(), 1.0F, 0.92F);
        sync(player, state, false);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                "§6✦ UNLIMITED BLADE WORKS — REALITY MARBLE"), true);
        return true;
    }

    public static boolean isActive(UUID id) {
        return ACTIVE.containsKey(id);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide
                || !(event.player instanceof ServerPlayer player)) return;
        State state = ACTIVE.get(player.getUUID());
        if (state == null) return;

        if (!player.isAlive() || player.isRemoved()
                || !player.level().dimension().equals(state.dimension)
                || !player.getMainHandItem().is(ModItems.CHAOS_ORB.get())) {
            finish(player, state);
            return;
        }

        state.elapsed++;
        ServerLevel level = (ServerLevel) player.level();
        if (state.elapsed == 76) {
            play(level, state.origin, ModSounds.UBW_GEAR_RESONANCE.get(), 0.88F, 0.96F);
        }
        if (state.elapsed == OPENING_TICKS) {
            play(level, state.origin, ModSounds.UBW_FIELD_STABILIZE.get(), 0.92F, 1.0F);
        }
        if (state.elapsed == CLOSING_START) {
            play(level, state.origin, ModSounds.UBW_REALITY_CLOSE.get(), 0.92F, 0.88F);
        }

        if (state.elapsed >= VOLLEY_START && state.elapsed < CLOSING_START
                && (state.elapsed - VOLLEY_START) % VOLLEY_INTERVAL == 0) {
            launchVolley(level, player, state);
        }
        tickSwordProjectiles(level, player, state);

        // The four fixed field pylons remain environmental chimes only; they do not deal damage.
        double[][] pylons = {{-27.0D, -18.0D}, {29.0D, -23.0D}, {-33.0D, 25.0D}, {26.0D, 31.0D}};
        double px = player.getX() - state.origin.x;
        double pz = player.getZ() - state.origin.z;
        for (int i = 0; i < pylons.length; i++) {
            double dx = px - pylons[i][0];
            double dz = pz - pylons[i][1];
            if (dx * dx + dz * dz <= 3.6D * 3.6D && state.resonatedPylons.add(i)) {
                play(level, player.position(), ModSounds.UBW_GEAR_RESONANCE.get(), 0.46F, 1.08F + i * 0.055F);
            }
        }

        if (state.elapsed >= TOTAL_TICKS) {
            finish(player, state);
            return;
        }
        if (state.elapsed % 10 == 0) sync(player, state, false);
    }

    /** Launches three individually simulated swords, distributed over distinct nearby targets. */
    private static void launchVolley(ServerLevel level, ServerPlayer owner, State state) {
        Vec3 forward = owner.getLookAngle().normalize();
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        if (right.lengthSqr() < 1.0E-5D) right = new Vec3(1.0D, 0.0D, 0.0D);
        right = right.normalize();

        AABB targetArea = new AABB(owner.position(), owner.position()).inflate(64.0D, 36.0D, 64.0D);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, targetArea,
                target -> AbilityTargeting.canDamage(owner, target));
        targets.sort(Comparator.comparingDouble(target -> target.distanceToSqr(owner)));

        List<Vec3> monumentSources = findNearbySwordMonuments(level, owner, state);
        for (int slot = 0; slot < SWORDS_PER_VOLLEY; slot++) {
            LivingEntity target = targets.isEmpty() ? null
                    : targets.get((state.volleyIndex * SWORDS_PER_VOLLEY + slot) % targets.size());
            double lateral = (slot - 1) * 1.25D;
            Vec3 launch = monumentSources.isEmpty()
                    ? owner.getEyePosition().add(right.scale(lateral)).subtract(forward.scale(1.35D))
                        .add(0.0D, 0.65D + slot * 0.34D, 0.0D)
                    : monumentSources.get(slot % monumentSources.size()).add(0.0D, 0.12D + slot * 0.08D, 0.0D);
            Vec3 aim = target == null
                    ? forward.add(right.scale((slot - 1) * 0.075D)).normalize()
                    : target.getBoundingBox().getCenter().subtract(launch).normalize();
            if (aim.lengthSqr() < 1.0E-6D) aim = forward;

            SwordFlight sword = new SwordFlight(NEXT_PROJECTILE_ID.getAndIncrement(),
                    target == null ? -1 : target.getId(), launch, aim.scale(SWORD_SPEED));
            state.swords.add(sword);
            syncSword(owner, sword, false);
        }
        state.volleyIndex++;
        // One layered cue per volley, not one sound per individual sword.
        play(level, owner.position().add(0.0D, 1.2D, 0.0D),
                ModSounds.UBW_GEAR_RESONANCE.get(), 0.64F, 1.20F + (state.volleyIndex % 4) * 0.035F);
    }

    /**
     * Picks the nearest already-loaded environmental sword monuments as launch points. The
     * floor swords remain visible scenery; the attack swords now visibly rise from those same
     * locations instead of appearing as unrelated particles at the caster's hands.
     */
    private static List<Vec3> findNearbySwordMonuments(ServerLevel level, ServerPlayer owner, State state) {
        List<Vec3> candidates = new ArrayList<>();
        List<Double> distances = new ArrayList<>();
        // Indices 0..17 are present at every client VFX quality setting, so each
        // launch point always corresponds to a sword monument the player can see.
        for (int i = 0; i < 18; i++) {
            double angle = i * 2.399963229728653D;
            double radius = 13.0D + (i % 9) * 7.15D + (i % 4) * 1.2D;
            int blockX = net.minecraft.util.Mth.floor(state.origin.x + Math.cos(angle) * radius);
            int blockZ = net.minecraft.util.Mth.floor(state.origin.z + Math.sin(angle) * radius);
            BlockPos sample = new BlockPos(blockX, owner.blockPosition().getY(), blockZ);
            if (!level.hasChunkAt(sample)) continue;
            int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ);
            Vec3 point = new Vec3(blockX + 0.5D, surfaceY + 0.05D, blockZ + 0.5D);
            double distance = point.distanceToSqr(owner.position());
            if (distance > 48.0D * 48.0D) continue;
            candidates.add(point);
            distances.add(distance);
        }
        List<Vec3> ordered = new ArrayList<>();
        for (int n = 0; n < Math.min(SWORDS_PER_VOLLEY, candidates.size()); n++) {
            int best = 0;
            for (int i = 1; i < distances.size(); i++) {
                if (distances.get(i) < distances.get(best)) best = i;
            }
            ordered.add(candidates.remove(best));
            distances.remove(best);
        }
        return ordered;
    }

    /** Advances every sword and resolves its swept path against real entity bounding boxes. */
    private static void tickSwordProjectiles(ServerLevel level, ServerPlayer owner, State state) {
        Iterator<SwordFlight> iterator = state.swords.iterator();
        while (iterator.hasNext()) {
            SwordFlight sword = iterator.next();
            Vec3 previous = sword.position;

            Entity targetEntity = sword.targetEntityId < 0 ? null : level.getEntity(sword.targetEntityId);
            if (targetEntity instanceof LivingEntity target && AbilityTargeting.canDamage(owner, target)) {
                Vec3 toTarget = target.getBoundingBox().getCenter().subtract(previous);
                if (toTarget.lengthSqr() > 0.01D) {
                    Vec3 guided = sword.velocity.normalize().scale(0.78D)
                            .add(toTarget.normalize().scale(0.22D)).normalize();
                    sword.velocity = guided.scale(SWORD_SPEED);
                }
            }

            Vec3 next = previous.add(sword.velocity);
            BlockHitResult blockHit = level.clip(new ClipContext(previous, next,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
            double blockHitDistance = blockHit.getType() == HitResult.Type.MISS
                    ? Double.MAX_VALUE : previous.distanceToSqr(blockHit.getLocation());
            AABB swept = new AABB(previous, next).inflate(0.48D);
            LivingEntity firstHit = null;
            Vec3 firstHitPoint = null;
            double closestHit = Double.MAX_VALUE;
            for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, swept,
                    entity -> AbilityTargeting.canDamage(owner, entity))) {
                java.util.Optional<Vec3> intersection = candidate.getBoundingBox().inflate(0.34D).clip(previous, next);
                if (intersection.isEmpty()) continue;
                double along = previous.distanceToSqr(intersection.get());
                if (along < closestHit) {
                    closestHit = along;
                    firstHit = candidate;
                    firstHitPoint = intersection.get();
                }
            }

            double entityHitDistance = firstHitPoint == null ? Double.MAX_VALUE
                    : previous.distanceToSqr(firstHitPoint);
            if (firstHit != null && entityHitDistance <= blockHitDistance) {
                float damage = MiniChaosConfig.UBW_DAMAGE.get().floatValue();
                if (damage > 0.0F && AbilityDamage.hurt(level, owner, firstHit, damage)) {
                    Vec3 away = firstHit.position().subtract(previous);
                    if (away.lengthSqr() < 1.0E-5D) away = sword.velocity;
                    firstHit.setDeltaMovement(firstHit.getDeltaMovement().add(away.normalize().scale(0.34D))
                            .add(0.0D, 0.10D, 0.0D));
                    firstHit.hurtMarked = true;
                    play(level, firstHit.position(), ModSounds.UBW_GEAR_RESONANCE.get(), 0.40F, 1.52F);
                }
                // Freeze at the exact swept contact point so the client impact/fade is aligned
                // with the server hitbox rather than the previous tick's sword position.
                sword.position = firstHitPoint;
                // A sword is consumed by its first collision. It cannot silently pass through
                // the hitbox and cannot repeatedly damage the same entity on later ticks.
                syncSword(owner, sword, true);
                iterator.remove();
                continue;
            }
            if (blockHit.getType() != HitResult.Type.MISS) {
                sword.position = blockHit.getLocation();
                syncSword(owner, sword, true);
                iterator.remove();
                continue;
            }

            sword.position = next;
            sword.age++;
            if (sword.age >= MAX_SWORD_AGE || sword.position.distanceToSqr(state.origin) > MAX_SWORD_RANGE * MAX_SWORD_RANGE) {
                syncSword(owner, sword, true);
                iterator.remove();
            } else if (sword.age % 3 == 0) {
                // Small corrections keep client extrapolation aligned with homing server trajectories.
                syncSword(owner, sword, false);
            }
        }
    }

    private static void syncSword(ServerPlayer owner, SwordFlight sword, boolean remove) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> owner),
                new UnlimitedBladeWorksSwordPacket(owner.getId(), sword.id, remove,
                        sword.position.x, sword.position.y, sword.position.z,
                        sword.velocity.x, sword.velocity.y, sword.velocity.z));
    }

    private static void sync(ServerPlayer player, State state, boolean stop) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new UnlimitedBladeWorksFxPacket(player.getId(), state.origin.x, state.origin.y, state.origin.z,
                        state.yaw, state.pitch, state.elapsed, stop));
    }

    private static void finish(ServerPlayer player, State state) {
        if (!ACTIVE.remove(player.getUUID(), state)) return;
        for (SwordFlight sword : state.swords) syncSword(player, sword, true);
        state.swords.clear();
        sync(player, state, true);
    }

    private static void play(ServerLevel level, Vec3 pos, net.minecraft.sounds.SoundEvent sound,
                             float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound,
                net.minecraft.sounds.SoundSource.PLAYERS, volume, pitch);
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        State state = ACTIVE.remove(player.getUUID());
        if (state == null) return;
        for (SwordFlight sword : state.swords) syncSword(player, sword, true);
        ModNetwork.CHANNEL.send(PacketDistributor.DIMENSION.with(() -> state.dimension),
                new UnlimitedBladeWorksFxPacket(player.getId(), state.origin.x, state.origin.y, state.origin.z,
                        state.yaw, state.pitch, state.elapsed, true));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = ACTIVE.get(player.getUUID());
            if (state != null) finish(player, state);
        } else {
            ACTIVE.remove(event.getEntity().getUUID());
        }
    }

    @SubscribeEvent
    public static void onDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = ACTIVE.get(player.getUUID());
            if (state != null) finish(player, state);
        }
    }

    private UnlimitedBladeWorksManager() {}
}
