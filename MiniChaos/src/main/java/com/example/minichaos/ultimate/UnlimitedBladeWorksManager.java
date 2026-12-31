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
    public static final int OPENING_TICKS = 30;   // quick, impactful unfolding
    public static final int CLOSING_START = 520;
    private static final int VOLLEY_START = OPENING_TICKS + 8;
    private static final int VOLLEY_INTERVAL = 90;
    private static final int TOTAL_VOLLEYS = 5;
    private static final int HOLD_TICKS = 14;            // materialise, hang, align
    private static final double TARGET_RANGE = 48.0D;
    private static final int SWORDS_PER_VOLLEY = 3; // 5 salvos x 3; total damage budget unchanged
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
        int flightTicks;
        Vec3 aim; // unit direction shown while suspended and flown after launch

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

    private record SwordContact(Vec3 point, double tickFraction) {}

    private static final class State {
        final int activation = com.example.minichaos.ability.Activations.next();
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
        if (!com.example.minichaos.ability.AbilitySelectionManager.isHoldingGlove(player) || ACTIVE.containsKey(id)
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
                || !com.example.minichaos.ability.AbilitySelectionManager.isHoldingGlove(player)) {
            finish(player, state);
            return;
        }

        state.elapsed++;
        ServerLevel level = (ServerLevel) player.level();
        if (state.elapsed == 18) {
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
        // Hostile mobs inside the Marble are held; the hold lapses by itself once they are out.
        if (state.elapsed % 4 == 0 && state.elapsed < CLOSING_START) {
            AABB field = new AABB(state.origin, state.origin).inflate(TARGET_RANGE);
            for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                    field, com.example.minichaos.ability.Stasis::isHostile)) {
                if (mob.position().distanceToSqr(state.origin) <= TARGET_RANGE * TARGET_RANGE) {
                    com.example.minichaos.ability.Stasis.freeze(mob, 6);
                }
            }
        }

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
    /** Living things the caster can actually see: nothing underground or behind walls. */
    private static List<LivingEntity> visibleTargets(ServerLevel level, ServerPlayer owner) {
        AABB area = new AABB(owner.position(), owner.position()).inflate(TARGET_RANGE);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, area,
                target -> isValidTarget(owner, target));
        targets.sort(Comparator.comparingDouble(target -> target.distanceToSqr(owner)));
        return targets;
    }

    private static boolean isValidTarget(ServerPlayer owner, LivingEntity target) {
        if (!AbilityTargeting.canDamage(owner, target)
                || target instanceof net.minecraft.world.entity.decoration.ArmorStand
                || target.distanceToSqr(owner) > TARGET_RANGE * TARGET_RANGE) return false;
        if (!(com.example.minichaos.ability.Stasis.isHostile(target)
                || target instanceof com.example.minichaos.entity.DoomyEntity)) return false;
        if (target instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isOwnedBy(owner)) return false;
        return owner.hasLineOfSight(target); // cheap block ray from eyes to eyes
    }

    private static Vec3 predicted(LivingEntity target, double lead) {
        Vec3 motion = target.getDeltaMovement();
        return target.getBoundingBox().getCenter().add(motion.x * lead, 0.0D, motion.z * lead);
    }

    /** Each salvo opens its gates in a different formation, so the angles of attack change. */
    private static Vec3 gatePosition(ServerLevel level, ServerPlayer owner, Vec3 flat, Vec3 right, int salvo, int slot) {
        double r, u, f;
        switch (salvo % 5) {
            case 0 -> { double a = Math.toRadians((slot - 1) * 38.0D); r = Math.sin(a) * 5.5D; f = -Math.cos(a) * 5.5D; u = 3.4D + (slot == 1 ? 1.4D : 0.0D); }
            case 1 -> { r = (slot - 1) * 7.0D; f = slot == 1 ? -5.0D : 0.0D; u = 3.0D + (slot == 1 ? 3.0D : 0.0D); }
            case 2 -> { r = (slot - 1) * 3.6D; f = -2.0D; u = 9.0D; }
            case 3 -> { r = (slot - 1) * 9.0D; f = slot == 1 ? -4.0D : 8.0D; u = slot == 1 ? 7.0D : 3.0D; }
            default -> { double a = Math.toRadians(slot * 120.0D + 60.0D); r = Math.sin(a) * 8.0D; f = Math.cos(a) * 8.0D; u = 5.5D; }
        }
        Vec3 gate = owner.position().add(right.scale(r)).add(flat.scale(f)).add(0.0D, u, 0.0D);
        // Never open a gate inside terrain.
        for (int i = 0; i < 8 && !level.getBlockState(net.minecraft.core.BlockPos.containing(gate))
                .getCollisionShape(level, net.minecraft.core.BlockPos.containing(gate)).isEmpty(); i++) {
            gate = gate.add(0.0D, 1.0D, 0.0D);
        }
        return gate;
    }

    private static void launchVolley(ServerLevel level, ServerPlayer owner, State state) {
        Vec3 look = owner.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0D, look.z);
        flat = flat.lengthSqr() < 1.0E-5D ? new Vec3(0.0D, 0.0D, 1.0D) : flat.normalize();
        Vec3 right = new Vec3(-flat.z, 0.0D, flat.x);
        int salvo = state.volleyIndex++;
        List<LivingEntity> targets = visibleTargets(level, owner);
        if (targets.isEmpty()) { // nothing to strike: the salvo is simply not called
            state.launchedSwordCount += SWORDS_PER_VOLLEY;
            return;
        }
        for (int slot = 0; slot < SWORDS_PER_VOLLEY; slot++) {
            int index = state.launchedSwordCount++;
            // Round robin across everyone visible, so the barrage is shared out.
            LivingEntity target = targets.get(index % targets.size());
            Vec3 gate = gatePosition(level, owner, flat, right, salvo, slot);
            Vec3 aim = predicted(target, 4.0D).subtract(gate).normalize();
            double speed = SWORD_SPEED * (1.0D + (index % 4) * 0.05D);
            SwordFlight sword = new SwordFlight(NEXT_PROJECTILE_ID.getAndIncrement(), target.getId(), gate,
                    aim.scale(speed), DAMAGE_PER_SWORD_MILLI, speed, index % 7, index % 42, 1 + slot * 3);
            // Start slightly off target, then visibly swing onto it while suspended.
            sword.aim = aim.add(right.scale((slot % 2 == 0 ? 0.35D : -0.35D))).add(0.0D, 0.18D, 0.0D).normalize();
            state.swords.add(sword);
        }
        play(level, owner.position().add(0.0D, 1.2D, 0.0D),
                ModSounds.UBW_GEAR_RESONANCE.get(), 0.72F, 1.08F + (salvo % 3) * 0.06F);
    }

    private static void tickSwordProjectiles(ServerLevel level, ServerPlayer owner, State state) {
        Iterator<SwordFlight> iterator = state.swords.iterator();
        while (iterator.hasNext()) {
            SwordFlight sword = iterator.next();
            if (sword.launchDelay > 0) {
                sword.launchDelay--;
                if (sword.launchDelay == 0) {
                    syncSword(owner, sword, false);
                    sword.spawned = true;
                    play(level, sword.position, ModSounds.UBW_PORTAL_OPEN.get(), 0.35F, 1.0F);
                }
                continue;
            }
            if (!sword.spawned) {
                syncSword(owner, sword, false);
                sword.spawned = true;
            }
            if (sword.emergenceTicks < HOLD_TICKS) {
                sword.emergenceTicks++;
                Entity held = level.getEntity(sword.targetEntityId);
                LivingEntity target = held instanceof LivingEntity living && isValidTarget(owner, living) ? living : null;
                if (target == null) { // died or hid before launch: pick another visible one
                    List<LivingEntity> others = visibleTargets(level, owner);
                    if (!others.isEmpty()) target = others.get(sword.id % others.size());
                }
                if (target != null) {
                    sword.targetEntityId = target.getId();
                    Vec3 desired = predicted(target, 4.0D).subtract(sword.position).normalize();
                    sword.aim = sword.aim.add(desired.subtract(sword.aim).scale(0.22D)).normalize();
                    if (sword.emergenceTicks >= HOLD_TICKS - 1) sword.aim = desired;
                }
                if (sword.emergenceTicks <= 5) sword.position = sword.position.add(sword.aim.scale(0.12D)); // materialise
                // A tiny velocity orients the blade on clients without letting it drift ahead.
                sword.velocity = sword.aim.scale(0.01D);
                syncSword(owner, sword, false);
                if (sword.emergenceTicks == HOLD_TICKS) {
                    play(level, sword.position, ModSounds.UBW_SWORD_LAUNCH.get(), 0.45F, 0.95F + (sword.id % 3) * 0.05F);
                }
                continue;
            }
            Vec3 previous = sword.position;
            sword.flightTicks++;
            Vec3 previousVelocity = sword.aim.scale(Math.max(0.01D, sword.velocity.length()));
            // Gentle correction only just after launch and only for small errors: no U-turns, no chasing.
            Entity chased = level.getEntity(sword.targetEntityId);
            if (sword.flightTicks <= 8 && chased instanceof LivingEntity living && living.isAlive()) {
                Vec3 desired = predicted(living, 2.0D).subtract(previous).normalize();
                double cos = sword.aim.dot(desired);
                if (cos > 0.906D) { // within 25 degrees
                    double angle = Math.acos(Math.min(1.0D, cos));
                    double turn = angle < 1.0E-4D ? 1.0D : Math.min(1.0D, Math.toRadians(3.5D) / angle);
                    sword.aim = sword.aim.add(desired.subtract(sword.aim).scale(turn)).normalize();
                }
            }
            sword.velocity = sword.aim.scale(Math.min(sword.speed, 0.6D + sword.flightTicks * 0.8D));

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
                // Thirty equal hits share the fixed damage budget.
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
                    play(level, sword.position, ModSounds.UBW_SWORD_IMPACT.get(), 0.5F, 0.9F + (sword.id % 4) * 0.06F);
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
                play(level, sword.position, ModSounds.UBW_SWORD_IMPACT.get(), 0.5F, 0.9F + (sword.id % 4) * 0.06F);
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
                        state.yaw, state.pitch, state.elapsed, stop, state.activation));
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
                        state.yaw, state.pitch, state.elapsed, true, state.activation));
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
