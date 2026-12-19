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
    private static final int SWORDS_PER_VOLLEY = 5;
    // Five coordinated waves of five swords each create a denser barrage without
    // turning it into an instantaneous wall of projectiles.
    private static final int TOTAL_ATTACK_SWORDS = TOTAL_VOLLEYS * SWORDS_PER_VOLLEY;
    private static final int TOTAL_DAMAGE_MILLI = 1_850_000;
    private static final int DAMAGE_PER_SWORD_MILLI = TOTAL_DAMAGE_MILLI / TOTAL_ATTACK_SWORDS;
    private static final double SWORD_SPEED = 1.22D;
    private static final double SWORD_MODEL_LENGTH = 5.35D;
    // The projectile root is the visible blade tip. Sweep the complete 0.70-length blade
    // behind it, matching drawSwordGeometry rather than leaving the rear third unhittable.
    private static final double SWORD_COLLISION_LENGTH = SWORD_MODEL_LENGTH * 0.70D;
    private static final int SWORD_COLLISION_SAMPLES = 7;
    private static final double MAX_SWORD_RANGE = 150.0D;
    private static final int MAX_SWORD_AGE = 140;
    private static final double[] VERTICAL_BIAS = {-0.11D, -0.055D, 0.0D, 0.055D, 0.11D};
    private static final double[] LATERAL_BIAS = {-0.15D, -0.075D, 0.0D, 0.075D, 0.15D};
    private static final AtomicInteger NEXT_PROJECTILE_ID = new AtomicInteger(1);
    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();

    private static final class SwordFlight {
        final int id;
        int targetEntityId;
        Vec3 position;
        Vec3 velocity;
        final int damageMilli;
        final double speed;
        final int modelStyle;
        final int sourceMonumentIndex;
        int age;
        int launchDelay;
        int emergenceTicks;
        boolean spawned;

        SwordFlight(int id, int targetEntityId, Vec3 position, Vec3 velocity, int damageMilli,
                    double speed, int modelStyle, int sourceMonumentIndex, int launchDelay) {
            this.id = id;
            this.targetEntityId = targetEntityId;
            this.position = position;
            this.velocity = velocity;
            this.damageMilli = damageMilli;
            this.speed = speed;
            this.modelStyle = modelStyle;
            this.sourceMonumentIndex = sourceMonumentIndex;
            this.launchDelay = launchDelay;
        }
    }

    private record SwordOrigin(Vec3 position, int modelStyle, int monumentIndex) {}
    private record SwordContact(Vec3 point, double tickFraction) {}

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

        if (state.volleyIndex < TOTAL_VOLLEYS
                && state.elapsed >= VOLLEY_START + state.volleyIndex * VOLLEY_INTERVAL) {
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

    /** Launches one coordinated five-sword salvo from five distinct visible field swords. */
    private static void launchVolley(ServerLevel level, ServerPlayer owner, State state) {
        Vec3 forward = owner.getLookAngle().normalize();
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        if (right.lengthSqr() < 1.0E-5D) right = new Vec3(1.0D, 0.0D, 0.0D);
        right = right.normalize();
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);

        AABB targetArea = new AABB(owner.position(), owner.position()).inflate(72.0D, 40.0D, 72.0D);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, targetArea,
                target -> AbilityTargeting.canDamage(owner, target)
                        && (target instanceof net.minecraft.world.entity.monster.Enemy
                        || target instanceof ServerPlayer));
        // Prefer actual hostile mobs/valid enemy players. Only fall back to any other
        // damageable living entity when no hostile target is present in the Marble.
        if (targets.isEmpty()) {
            targets = level.getEntitiesOfClass(LivingEntity.class, targetArea,
                    target -> AbilityTargeting.canDamage(owner, target));
        }
        targets.sort(Comparator.comparingDouble(target -> target.distanceToSqr(owner)));
        List<SwordOrigin> monumentSources = findNearbySwordMonuments(level, owner, state);
        if (monumentSources.size() < SWORDS_PER_VOLLEY) return;

        int salvo = state.volleyIndex;
        for (int slot = 0; slot < SWORDS_PER_VOLLEY; slot++) {
            int globalIndex = state.launchedSwordCount++;
            LivingEntity target = targets.isEmpty() ? null
                    : targets.get((salvo * SWORDS_PER_VOLLEY + slot) % targets.size());

            // Step 17 is coprime to 42, so all 25 launch points are unique and
            // distributed around the complete decorative sword field.
            int sourceIndex = Math.floorMod(globalIndex * 17 + 3, monumentSources.size());
            SwordOrigin source = monumentSources.get(sourceIndex);
            Vec3 launch = source.position().add(0.0D, 1.42D, 0.0D);

            Vec3 aimPoint;
            if (target == null) {
                aimPoint = owner.position().add(forward.scale(34.0D))
                        .add(right.scale((slot - 2) * 2.5D)).add(0.0D, 1.0D, 0.0D);
            } else {
                // A short lead aims at the mob's predicted centre instead of where it
                // happened to stand when the salvo was created.
                aimPoint = target.getBoundingBox().getCenter()
                        .add(target.getDeltaMovement().scale(4.0D));
            }
            Vec3 direct = aimPoint.subtract(launch).normalize();
            if (direct.lengthSqr() < 1.0E-6D) direct = forward;

            // Small trajectory offsets produce different approach angles, while the
            // server's strong homing correction keeps every blade committed to its mob.
            double verticalBias = VERTICAL_BIAS[(slot + salvo) % VERTICAL_BIAS.length];
            double lateralBias = LATERAL_BIAS[(slot * 2 + salvo) % LATERAL_BIAS.length];
            Vec3 varied = direct.add(up.scale(verticalBias)).add(right.scale(lateralBias)).normalize();
            int speedBand = Math.floorMod(salvo * 3 + slot * 2, 5);
            double speed = SWORD_SPEED * (0.94D + speedBand * 0.035D);
            int staggerTicks = slot * 4 + (salvo & 1);
            SwordFlight sword = new SwordFlight(NEXT_PROJECTILE_ID.getAndIncrement(),
                    target == null ? -1 : target.getId(), launch, varied.scale(speed),
                    DAMAGE_PER_SWORD_MILLI, speed, source.modelStyle(), source.monumentIndex(), staggerTicks);
            state.swords.add(sword);
        }
        state.volleyIndex++;
        play(level, owner.position().add(0.0D, 1.2D, 0.0D),
                ModSounds.UBW_GEAR_RESONANCE.get(), 0.72F, 1.08F + (salvo % 3) * 0.06F);
    }

    /**
     * Picks already-loaded environmental sword monuments as launch points. The floor swords
     * remain visible scenery; attack swords rise from those same positions rather than appearing
     * as unrelated objects at the caster's hands.
     */
    private static List<SwordOrigin> findNearbySwordMonuments(ServerLevel level, ServerPlayer owner, State state) {
        List<SwordOrigin> sources = new ArrayList<>();
        // Match the renderer's exact golden-angle layout and local y offset. The source list
        // remains in monument index order; sorting it by distance previously made the
        // server select a different decorative sword than the player saw. All 42 sources
        // now remain eligible when their chunks are already loaded.
        for (int i = 0; i < 42; i++) {
            double angle = i * 2.399963229728653D;
            double radius = 13.0D + (i % 9) * 7.15D + (i % 4) * 1.2D;
            double localX = Math.cos(angle) * radius;
            double localZ = Math.sin(angle) * radius;
            int blockX = net.minecraft.util.Mth.floor(state.origin.x + localX);
            int blockZ = net.minecraft.util.Mth.floor(state.origin.z + localZ);
            BlockPos sample = new BlockPos(blockX, owner.blockPosition().getY(), blockZ);
            // When the distant virtual-field chunk is not loaded, the client renderer uses
            // its identical -0.15 local fallback height. Do not skip that decorative source
            // and do not force-load a chunk merely to launch an attack sword.
            double sourceY;
            if (level.hasChunkAt(sample)) {
                int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ);
                sourceY = surfaceY - 0.10D; // same heightmap offset as the client field cache
            } else {
                sourceY = state.origin.y - 0.15D;
            }
            Vec3 point = new Vec3(state.origin.x + localX, sourceY,
                    state.origin.z + localZ);
            // The actual monument may sit beyond 48 blocks; it is still part of the visible
            // Reality Marble and the 145-block projectile range is sized for these sources.
            sources.add(new SwordOrigin(point, i % 7, i));
        }
        return sources;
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

            Vec3 previousVelocity = sword.velocity;
            Entity targetEntity = sword.targetEntityId < 0 ? null : level.getEntity(sword.targetEntityId);
            LivingEntity target = targetEntity instanceof LivingEntity living
                    && AbilityTargeting.canDamage(owner, living) ? living
                    : findReplacementTarget(level, owner, previous);
            if (target != null) {
                sword.targetEntityId = target.getId();
                Vec3 predictedTarget = target.getBoundingBox().getCenter()
                        .add(target.getDeltaMovement().scale(3.0D));
                Vec3 toTarget = predictedTarget.subtract(previous);
                if (toTarget.lengthSqr() > 0.01D) {
                    Vec3 guided = previousVelocity.normalize().scale(0.30D)
                            .add(toTarget.normalize().scale(0.70D)).normalize();
                    // Retain the modest per-sword speed while steering decisively at the
                    // current/predicted hostile target. A lost/dead target is reacquired.
                    sword.velocity = guided.scale(sword.speed);
                }
            }

            Vec3 next = previous.add(sword.velocity);
            Vec3 previousBladeBase = previous.subtract(previousVelocity.normalize().scale(SWORD_COLLISION_LENGTH));
            Vec3 nextBladeBase = next.subtract(sword.velocity.normalize().scale(SWORD_COLLISION_LENGTH));
            // Sweep several longitudinal stations along the rendered blade. Checking only
            // the tip and pommel lets a middle section visually cross a wall or target in a
            // single fast tick without a matching gameplay collision.
            double blockFraction = Double.MAX_VALUE;
            Vec3 previousDirection = previousVelocity.normalize();
            Vec3 nextDirection = sword.velocity.normalize();
            Vec3 bladeSide = nextDirection.cross(new Vec3(0.0D, 1.0D, 0.0D));
            if (bladeSide.lengthSqr() < 1.0E-5D) bladeSide = nextDirection.cross(new Vec3(1.0D, 0.0D, 0.0D));
            bladeSide = bladeSide.normalize();
            // Sweep the blade centreline plus both visible edges. This closes the narrow
            // wall-gap where the centre ray cleared a corner but the rendered blade width
            // intersected the block. Every sample remains a non-loading block ray check.
            for (int sample = 0; sample < SWORD_COLLISION_SAMPLES; sample++) {
                double alongBlade = sample / (double) (SWORD_COLLISION_SAMPLES - 1);
                Vec3 stationStart = previous.subtract(previousDirection.scale(SWORD_COLLISION_LENGTH * alongBlade));
                Vec3 stationEnd = next.subtract(nextDirection.scale(SWORD_COLLISION_LENGTH * alongBlade));
                for (int sideSample = -1; sideSample <= 1; sideSample++) {
                    Vec3 sideOffset = bladeSide.scale(sideSample * 0.12D);
                    Vec3 rayStart = stationStart.add(sideOffset);
                    Vec3 rayEnd = stationEnd.add(sideOffset);
                    BlockHitResult stationBlock = level.clip(new ClipContext(rayStart, rayEnd,
                            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
                    if (stationBlock.getType() != HitResult.Type.MISS) {
                        blockFraction = Math.min(blockFraction,
                                fractionOnSegment(rayStart, rayEnd, stationBlock.getLocation()));
                    }
                }
            }
            AABB swept = boundsOf(previous, next, previousBladeBase, nextBladeBase).inflate(0.58D);
            LivingEntity firstHit = null;
            SwordContact firstContact = null;
            for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, swept,
                    entity -> AbilityTargeting.canDamage(owner, entity))) {
                AABB targetBox = candidate.getBoundingBox().inflate(0.36D);
                SwordContact contact = firstSwordContact(targetBox, previous, next,
                        previousVelocity, sword.velocity);
                if (contact == null || (firstContact != null
                        && contact.tickFraction() >= firstContact.tickFraction())) continue;
                // A separate segment ray prevents a sword blade or tip from registering through
                // a wall even when its centre/root trajectory is still in open space.
                BlockHitResult sight = level.clip(new ClipContext(previous, contact.point(),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
                if (sight.getType() != HitResult.Type.MISS
                        && sight.getLocation().distanceToSqr(previous) + 1.0E-4D
                        < contact.point().distanceToSqr(previous)) continue;
                if (contact.tickFraction() > blockFraction + 1.0E-4D) continue;
                firstHit = candidate;
                firstContact = contact;
            }

            if (firstHit != null && firstContact != null) {
                // Twenty-five exact 74.0 damage hits sum to exactly 1850.0. Damage is only
                // applied when this real projectile intersects a valid target.
                float damage = sword.damageMilli / 1000.0F;
                boolean applied = damage > 0.0F && AbilityDamage.hurt(level, owner, firstHit, damage);
                if (applied) {
                    Vec3 away = firstHit.position().subtract(previous);
                    if (away.lengthSqr() < 1.0E-5D) away = sword.velocity;
                    firstHit.setDeltaMovement(firstHit.getDeltaMovement().add(away.normalize().scale(0.34D))
                            .add(0.0D, 0.10D, 0.0D));
                    firstHit.hurtMarked = true;
                    play(level, firstContact.point(), ModSounds.UBW_GEAR_RESONANCE.get(), 0.40F, 1.52F);
                    sword.position = firstContact.point();
                    syncSword(owner, sword, true);
                    iterator.remove();
                    continue;
                }
                // If a target rejects this hit, do not consume the sword; continue its flight.
            }
            if (blockFraction != Double.MAX_VALUE) {
                // Stop at the earliest contact across the sampled blade stations. This prevents
                // the visible blade body from crossing a wall even if its tip remains clear.
                sword.position = previous.add(next.subtract(previous).scale(blockFraction));
                syncSword(owner, sword, true);
                iterator.remove();
                continue;
            }

            sword.position = next;
            sword.age++;
            if (sword.age >= MAX_SWORD_AGE || sword.position.distanceToSqr(state.origin) > MAX_SWORD_RANGE * MAX_SWORD_RANGE) {
                syncSword(owner, sword, true);
                iterator.remove();
            } else if (sword.age % 2 == 0) {
                // Frequent correction keeps visible blade length and its swept collision position aligned.
                syncSword(owner, sword, false);
            }
        }
    }

    private static LivingEntity findReplacementTarget(ServerLevel level, ServerPlayer owner, Vec3 from) {
        AABB area = new AABB(from, from).inflate(48.0D);
        List<LivingEntity> hostiles = level.getEntitiesOfClass(LivingEntity.class, area,
                candidate -> AbilityTargeting.canDamage(owner, candidate)
                        && (candidate instanceof net.minecraft.world.entity.monster.Enemy
                        || candidate instanceof ServerPlayer));
        List<LivingEntity> candidates = hostiles.isEmpty()
                ? level.getEntitiesOfClass(LivingEntity.class, area,
                    candidate -> AbilityTargeting.canDamage(owner, candidate))
                : hostiles;
        return candidates.stream().min(Comparator.comparingDouble(candidate ->
                candidate.getBoundingBox().getCenter().distanceToSqr(from))).orElse(null);
    }

    private static AABB boundsOf(Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        return new AABB(Math.min(Math.min(a.x, b.x), Math.min(c.x, d.x)),
                Math.min(Math.min(a.y, b.y), Math.min(c.y, d.y)),
                Math.min(Math.min(a.z, b.z), Math.min(c.z, d.z)),
                Math.max(Math.max(a.x, b.x), Math.max(c.x, d.x)),
                Math.max(Math.max(a.y, b.y), Math.max(c.y, d.y)),
                Math.max(Math.max(a.z, b.z), Math.max(c.z, d.z)));
    }

    private static double fractionOnSegment(Vec3 start, Vec3 end, Vec3 point) {
        Vec3 delta = end.subtract(start);
        double lengthSqr = delta.lengthSqr();
        if (lengthSqr < 1.0E-9D) return 0.0D;
        return Math.max(0.0D, Math.min(1.0D, point.subtract(start).dot(delta) / lengthSqr));
    }

    /**
     * The leading blade point is the projectile position and its visible blade trails behind it.
     * Test the point path, blade-base path and both blade segments so the hitbox follows the
     * same orientation as the rendered sword instead of sweeping through the hilt.
     */
    private static SwordContact firstSwordContact(AABB box, Vec3 previous, Vec3 next,
                                                   Vec3 previousVelocity, Vec3 nextVelocity) {
        SwordContact best = null;
        Vec3 previousDirection = previousVelocity.normalize();
        Vec3 nextDirection = nextVelocity.normalize();
        // Approximate the swept blade surface with seven corresponding points from tip
        // through the visible blade body. Every point follows its own tick-to-tick segment.
        for (int sample = 0; sample < SWORD_COLLISION_SAMPLES; sample++) {
            double alongBlade = sample / (double) (SWORD_COLLISION_SAMPLES - 1);
            Vec3 stationStart = previous.subtract(previousDirection.scale(SWORD_COLLISION_LENGTH * alongBlade));
            Vec3 stationEnd = next.subtract(nextDirection.scale(SWORD_COLLISION_LENGTH * alongBlade));
            best = chooseContact(best, box, stationStart, stationEnd, 0.0D, 1.0D);
        }
        return best;
    }

    private static SwordContact chooseContact(SwordContact current, AABB box,
                                               Vec3 start, Vec3 end,
                                               double tickStart, double tickEnd) {
        java.util.Optional<Vec3> hit = box.clip(start, end);
        if (hit.isEmpty()) return current;
        double local = fractionOnSegment(start, end, hit.get());
        double tickFraction = tickStart + (tickEnd - tickStart) * local;
        if (current == null || tickFraction < current.tickFraction())
            return new SwordContact(hit.get(), tickFraction);
        return current;
    }

    private static void syncSword(ServerPlayer owner, SwordFlight sword, boolean remove) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> owner),
                new UnlimitedBladeWorksSwordPacket(owner.getId(), sword.id, remove,
                        sword.position.x, sword.position.y, sword.position.z,
                        sword.velocity.x, sword.velocity.y, sword.velocity.z, sword.modelStyle,
                        sword.sourceMonumentIndex));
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
