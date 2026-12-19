package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.ability.AbilityDamage;
import com.example.minichaos.ability.AbilityTargeting;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.UnlimitedBladeWorksFxPacket;
import com.example.minichaos.network.UnlimitedBladeWorksSwordPacket;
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
    private static final int VOLLEY_INTERVAL = 78;
    private static final int TOTAL_VOLLEYS = 5;
    private static final int SWORDS_PER_VOLLEY = 3;
    private static final double SWORD_SPEED = 2.55D;
    private static final int[] SWORD_DAMAGE_MILLI = {123333, 123333, 123333, 123333, 123333,
            123333, 123333, 123333, 123333, 123333, 123333, 123333, 123333, 123333, 123338};
    private static final double MAX_SWORD_RANGE = 132.0D;
    private static final int MAX_SWORD_AGE = 58;
    private static final double[][] VOLLEY_VERTICAL_BIAS = {
            {-0.34D, 0.02D, -0.22D},
            {-0.18D, -0.31D, 0.12D},
            {-0.42D, -0.04D, -0.16D},
            {-0.20D, 0.10D, -0.35D},
            {-0.30D, -0.12D, 0.06D}
    };
    private static final double[][] VOLLEY_LATERAL_BIAS = {
            {0.20D, -0.30D, 0.12D},
            {-0.26D, 0.18D, 0.32D},
            {0.28D, -0.14D, -0.24D},
            {-0.16D, 0.34D, -0.22D},
            {0.30D, -0.24D, 0.08D}
    };
    private static final AtomicInteger NEXT_PROJECTILE_ID = new AtomicInteger(1);
    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();

    private static final class SwordFlight {
        final int id;
        final int targetEntityId;
        Vec3 position;
        Vec3 velocity;
        final int damageMilli;
        int age;
        int launchDelay;
        int emergenceTicks;
        boolean spawned;

        SwordFlight(int id, int targetEntityId, Vec3 position, Vec3 velocity, int damageMilli, int launchDelay) {
            this.id = id;
            this.targetEntityId = targetEntityId;
            this.position = position;
            this.velocity = velocity;
            this.damageMilli = damageMilli;
            this.launchDelay = launchDelay;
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
        int launchedSwordCount;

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

        if (state.volleyIndex < TOTAL_VOLLEYS && state.elapsed >= VOLLEY_START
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

    /** Launches one coordinated three-sword salvo. Each sword has its own source, path and launch time. */
    private static void launchVolley(ServerLevel level, ServerPlayer owner, State state) {
        Vec3 forward = owner.getLookAngle().normalize();
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        if (right.lengthSqr() < 1.0E-5D) right = new Vec3(1.0D, 0.0D, 0.0D);
        right = right.normalize();
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);

        AABB targetArea = new AABB(owner.position(), owner.position()).inflate(64.0D, 36.0D, 64.0D);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, targetArea,
                target -> AbilityTargeting.canDamage(owner, target));
        targets.sort(Comparator.comparingDouble(target -> target.distanceToSqr(owner)));
        List<Vec3> monumentSources = findNearbySwordMonuments(level, owner, state);
        int salvo = state.volleyIndex;

        for (int slot = 0; slot < SWORDS_PER_VOLLEY; slot++) {
            LivingEntity target = targets.isEmpty() ? null
                    : targets.get((salvo * SWORDS_PER_VOLLEY + slot) % targets.size());
            // The three blades emerge from separated field positions and heights.
            Vec3 launch;
            if (monumentSources.size() >= SWORDS_PER_VOLLEY) {
                launch = monumentSources.get((salvo * SWORDS_PER_VOLLEY + slot) % monumentSources.size())
                        .add(0.0D, 0.35D + slot * 1.15D, 0.0D);
            } else {
                double side = (slot - 1) * 3.4D;
                launch = owner.getEyePosition().add(right.scale(side)).subtract(forward.scale(2.0D))
                        .add(0.0D, 1.2D + slot * 1.25D, 0.0D);
            }

            Vec3 aimPoint = target == null
                    ? owner.position().add(forward.scale(34.0D)).add(right.scale((slot - 1) * 4.0D))
                            .add(0.0D, 1.0D, 0.0D)
                    : target.getBoundingBox().getCenter();
            Vec3 direct = aimPoint.subtract(launch).normalize();
            if (direct.lengthSqr() < 1.0E-6D) direct = forward;

            // Each successive barrage changes its crossfire pattern. Every three-blade
            // salvo includes a low/descending approach, a near-level cross shot and a
            // second diagonal line; different monument launch positions make the blades
            // converge from distinct bearings rather than repeat the same animation.
            Vec3 varied = direct.add(up.scale(VOLLEY_VERTICAL_BIAS[salvo][slot]))
                    .add(right.scale(VOLLEY_LATERAL_BIAS[salvo][slot])).normalize();
            int speedBand = Math.floorMod(salvo * 2 + slot * 3, 5);
            double speed = SWORD_SPEED * (0.88D + speedBand * 0.075D);
            int globalIndex = state.launchedSwordCount++;
            int damageMilli = SWORD_DAMAGE_MILLI[Math.min(globalIndex, SWORD_DAMAGE_MILLI.length - 1)];
            int staggerTicks = 3 + Math.floorMod(salvo, 3);
            SwordFlight sword = new SwordFlight(NEXT_PROJECTILE_ID.getAndIncrement(),
                    target == null ? -1 : target.getId(), launch, varied.scale(speed), damageMilli,
                    slot * staggerTicks);
            state.swords.add(sword);
        }
        state.volleyIndex++;
        play(level, owner.position().add(0.0D, 1.2D, 0.0D),
                ModSounds.UBW_GEAR_RESONANCE.get(), 0.72F, 1.12F + (salvo % 3) * 0.075F);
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
        // Keep all usable monument positions. The five salvos cycle through this full
        // list, so attacks emerge from changing places across the 42-sword landscape.
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) order.add(i);
        order.sort(Comparator.comparingDouble(distances::get));
        List<Vec3> ordered = new ArrayList<>(candidates.size());
        for (int index : order) ordered.add(candidates.get(index));
        return ordered;
    }

    /** Advances every sword and resolves its swept path against real entity bounding boxes. */
    private static void tickSwordProjectiles(ServerLevel level, ServerPlayer owner, State state) {
        Iterator<SwordFlight> iterator = state.swords.iterator();
        while (iterator.hasNext()) {
            SwordFlight sword = iterator.next();
            if (sword.launchDelay > 0) {
                sword.launchDelay--;
                if (sword.launchDelay == 0) {
                    syncSword(owner, sword, false);
                    sword.spawned = true;
                }
                continue;
            }
            if (!sword.spawned) {
                syncSword(owner, sword, false);
                sword.spawned = true;
            }
            // The blade first lifts clear of the sword monument, then accelerates into
            // its assigned crossfire trajectory. This short emergence is server-timed.
            if (sword.emergenceTicks < 2) {
                sword.position = sword.position.add(0.0D, 0.34D, 0.0D);
                sword.emergenceTicks++;
                sword.age++;
                syncSword(owner, sword, false);
                continue;
            }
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
                // Fixed-point thousandths distribute the 1850-point budget exactly across 15 swords:
                // fourteen blades deal 123.333 and the final blade carries the 0.005 remainder.
                float damage = sword.damageMilli / 1000.0F;
                boolean applied = damage > 0.0F && AbilityDamage.hurt(level, owner, firstHit, damage);
                if (applied) {
                    Vec3 away = firstHit.position().subtract(previous);
                    if (away.lengthSqr() < 1.0E-5D) away = sword.velocity;
                    firstHit.setDeltaMovement(firstHit.getDeltaMovement().add(away.normalize().scale(0.34D))
                            .add(0.0D, 0.10D, 0.0D));
                    firstHit.hurtMarked = true;
                    play(level, firstHit.position(), ModSounds.UBW_GEAR_RESONANCE.get(), 0.40F, 1.52F);
                    // Freeze at the exact swept contact point. Only a confirmed damage event
                    // consumes the blade and creates the matching impact/fade presentation.
                    sword.position = firstHitPoint;
                    syncSword(owner, sword, true);
                    iterator.remove();
                    continue;
                }
                // Some entities can reject damage through immunity or another event handler.
                // Do not consume a sword on a rejected hit: advance a short distance beyond
                // this entity so it can still strike the next valid target on its path.
                sword.position = next;
                sword.age++;
                if (sword.age >= MAX_SWORD_AGE
                        || sword.position.distanceToSqr(state.origin) > MAX_SWORD_RANGE * MAX_SWORD_RANGE) {
                    syncSword(owner, sword, true);
                    iterator.remove();
                } else if (sword.age % 3 == 0) {
                    syncSword(owner, sword, false);
                }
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
        for (SwordFlight sword : state.swords) {
            if (sword.spawned) syncSword(player, sword, true);
        }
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
        for (SwordFlight sword : state.swords) {
            if (sword.spawned) syncSword(player, sword, true);
        }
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
