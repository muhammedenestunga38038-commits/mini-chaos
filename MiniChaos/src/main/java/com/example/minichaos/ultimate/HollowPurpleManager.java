package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.ability.HollowPurpleTimeline;
import com.example.minichaos.network.HollowPurpleFxPacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.registry.ModSounds;
import com.example.minichaos.registry.MiniChaosConfig;
import com.example.minichaos.ability.AbilityTargeting;
import com.example.minichaos.ability.AbilityDamage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import java.util.Map;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Eight-phase Hollow Purple cast (see HollowPurpleTimeline). The server owns sphere movement, damage and terrain changes;
 * clients render only the synchronized visual presentation.
 */
@Mod.EventBusSubscriber(modid=MiniChaos.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class HollowPurpleManager {
    // Hollow Purple is simulated as a moving 3D sphere, not a corridor-shaped laser.
    private static final double PROJECTILE_RANGE = 66.0D;
    private static final double PROJECTILE_RADIUS = 2.42D;
    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();

    private static final class State {
        final Vec3 origin; final float yaw,pitch; final ResourceKey<Level> dimension;
        final Vec3 forward, right, up;
        final int activation = com.example.minichaos.ability.Activations.next();
        int elapsed; int stage;
        double projectileDistance = 3.0D;
        boolean projectileStopped;
        int impactAge = -1;
        boolean finalImpactSoundPlayed;
        boolean impactDamageApplied;
        final Set<UUID> hitTargets = new HashSet<>();
        State(ServerPlayer p){
            origin=p.position(); yaw=p.getYRot(); pitch=p.getXRot(); dimension=p.level().dimension();
            double yawRadians=Math.toRadians(yaw), pitchRadians=Math.toRadians(pitch);
            forward=new Vec3(-Math.sin(yawRadians)*Math.cos(pitchRadians),-Math.sin(pitchRadians),Math.cos(yawRadians)*Math.cos(pitchRadians)).normalize();
            right=new Vec3(Math.cos(yawRadians),0,Math.sin(yawRadians)).normalize();
            up=forward.cross(right).normalize();
        }
    }
    public static boolean begin(ServerPlayer p){
        if(!com.example.minichaos.ability.AbilitySelectionManager.isHoldingGlove(p)||ACTIVE.containsKey(p.getUUID())||AtomicManager.isActive(p.getUUID())||UnlimitedBladeWorksManager.isActive(p.getUUID()))return false;
        State s=new State(p);ACTIVE.put(p.getUUID(),s);
        p.displayClientMessage(net.minecraft.network.chat.Component.literal("§b✦ HOLLOW PURPLE — CONVERGENCE"),true);
        play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_CHARGE.get(),1.25F,0.96F);sync(p,s);return true;
    }
    public static boolean isActive(UUID id){return ACTIVE.containsKey(id);}
    @SubscribeEvent public static void onPlayerTick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||e.player.level().isClientSide||!(e.player instanceof ServerPlayer p))return;
        State s=ACTIVE.get(p.getUUID());if(s==null)return;
        if(!p.isAlive()||p.isRemoved()||!p.level().dimension().equals(s.dimension)||!com.example.minichaos.ability.AbilitySelectionManager.isHoldingGlove(p)){finish(p,s);return;}
        p.setPos(s.origin.x,s.origin.y,s.origin.z);p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.setSprinting(false);p.setYRot(s.yaw);p.setXRot(s.pitch);p.yRotO=s.yaw;p.xRotO=s.pitch;p.hurtMarked=true;
        s.elapsed++;
        ServerLevel level = (ServerLevel) p.level();
        int phase = HollowPurpleTimeline.phase(s.elapsed);
        boolean phaseChanged = phase != s.stage;
        s.stage = phase;
        // One cue per visible event.
        if (s.elapsed == HollowPurpleTimeline.BLUE_START) play(level, s.origin, ModSounds.HOLLOW_BLUE.get(), 1.1F, 0.96F);
        if (s.elapsed == HollowPurpleTimeline.RED_START) play(level, s.origin, ModSounds.HOLLOW_RED.get(), 1.15F, 0.92F);
        if (s.elapsed == HollowPurpleTimeline.CONVERGE_START) play(level, s.origin, ModSounds.HOLLOW_MERGE.get(), 1.28F, 0.88F);
        if (s.elapsed == HollowPurpleTimeline.CONVERGE_START + 40) play(level, s.origin, ModSounds.HOLLOW_PULSE.get(), 0.92F, 1.08F);
        if (s.elapsed == HollowPurpleTimeline.FUSION_START) play(level, s.origin, ModSounds.HOLLOW_PEAK.get(), 1.45F, 1.0F);
        if (s.elapsed == HollowPurpleTimeline.ANTICIPATION_START + 2) play(level, s.origin, ModSounds.HOLLOW_PULSE.get(), 1.0F, 0.7F);
        if (s.elapsed == HollowPurpleTimeline.RELEASE) play(level, s.origin, ModSounds.HOLLOW_FIRE.get(), 1.55F, 0.92F);
        boolean flying = false;
        if (s.elapsed >= HollowPurpleTimeline.RELEASE) {
            int travel = s.elapsed - HollowPurpleTimeline.RELEASE;
            if (!s.projectileStopped) {
                flying = true;
                double desired = HollowPurpleTimeline.distance(travel);
                boolean hitWall = advanceProjectile(level, p, s, s.projectileDistance,
                        Math.max(s.projectileDistance, desired));
                if (hitWall || travel >= HollowPurpleTimeline.TRAVEL_TICKS) {
                    if (!hitWall) s.projectileDistance = PROJECTILE_RANGE;
                    s.projectileStopped = true;
                    s.impactAge = 0;
                }
            } else if (s.impactAge >= 0) {
                s.impactAge++;
            }
            // End-of-range crater (radius 10), opening with the visual burst.
            if (MiniChaosConfig.HOLLOW_TERRAIN_ENABLED.get() && s.projectileDistance >= PROJECTILE_RANGE - 0.01D
                    && s.impactAge >= 7 && s.impactAge <= 14) {
                Vec3 centre = s.origin.add(0.0D, 1.48D, 0.0D).add(s.forward.scale(1.82D + s.projectileDistance));
                carve(level, p, centre, centre, (s.impactAge - 6) * 1.25D);
            }
            if (s.projectileStopped && !s.impactDamageApplied) applyImpactBurstDamage(level, p, s);
            Vec3 impactPoint = s.origin.add(0.0D, 1.48D, 0.0D).add(s.forward.scale(1.82D + s.projectileDistance));
            if (s.projectileStopped && !s.finalImpactSoundPlayed) {
                play(level, impactPoint, ModSounds.HOLLOW_IMPACT.get(), 1.38F, 0.84F);
                play(level, impactPoint, ModSounds.HOLLOW_SHOCKWAVE.get(), 0.92F, 0.96F);
                s.finalImpactSoundPlayed = true;
            }
            if (s.impactAge == 50) play(level, impactPoint, ModSounds.HOLLOW_FADE.get(), 0.95F, 0.9F);
        }
        if (s.elapsed % 4 == 0) { // hostiles near the caster or along the flight path are held
            Vec3 end = s.origin.add(0.0D, 1.48D, 0.0D).add(s.forward.scale(PROJECTILE_RANGE + 2.0D));
            Vec3 along = end.subtract(s.origin);
            AABB zone = new AABB(s.origin, end).inflate(24.0D);
            for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                    zone, com.example.minichaos.ability.Stasis::isHostile)) {
                Vec3 at = mob.position().subtract(s.origin);
                double t = net.minecraft.util.Mth.clamp(at.dot(along) / along.lengthSqr(), 0.0D, 1.0D);
                if (at.lengthSqr() <= 24.0D * 24.0D || at.distanceToSqr(along.scale(t)) <= 7.0D * 7.0D) {
                    com.example.minichaos.ability.Stasis.freeze(mob, 6);
                }
            }
        }
        if(s.elapsed>=HollowPurpleTimeline.TOTAL){finish(p,s);return;}
        if (flying || phaseChanged || s.elapsed % 5 == 0) sync(p,s);
    }

    /**
     * Sweep the actual spherical projectile centre from its previous to its new position.
     * Block collision is resolved separately from entity AABBs, and the closest visible
     * contact point must also have a clear line to the target's real bounding box.
     */
    private static boolean advanceProjectile(ServerLevel level, ServerPlayer owner, State state,
                                             double previousDistance, double nextDistance) {
        Vec3 projectileStart = state.origin.add(0.0D, 1.48D, 0.0D).add(state.forward.scale(1.82D));
        Vec3 previous = projectileStart.add(state.forward.scale(previousDistance));
        Vec3 next = projectileStart.add(state.forward.scale(nextDistance));
        // Ordinary terrain is carved, never an obstacle: the launch height (1.48) is lower than the
        // radius (2.42), so block collision on the shell would stop the mass against the ground.
        // Only an unbreakable block on the core line stops it.
        double wallDistance = unbreakableDistance(level, previous, next);
        boolean wallBlocksPath = wallDistance <= previous.distanceTo(next);
        Vec3 reached = wallBlocksPath ? previous.add(state.forward.scale(wallDistance)) : next;
        if (MiniChaosConfig.HOLLOW_TERRAIN_ENABLED.get()) carve(level, owner, previous, reached, PROJECTILE_RADIUS);

        AABB sweptBounds = new AABB(previous, next).inflate(PROJECTILE_RADIUS + 1.0D);
        List<ProjectileContact> contacts = new ArrayList<>();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, sweptBounds,
                entity -> !state.hitTargets.contains(entity.getUUID()) && AbilityTargeting.canDamage(owner, entity))) {
            AABB targetBox = target.getBoundingBox();
            Vec3 contact = targetBox.inflate(PROJECTILE_RADIUS).clip(previous, next).orElse(null);
            if (contact == null) continue;
            double along = previous.distanceTo(contact);
            if (along > wallDistance + 1.0E-4D) continue;

            Vec3 nearest = new Vec3(
                    net.minecraft.util.Mth.clamp(contact.x, targetBox.minX, targetBox.maxX),
                    net.minecraft.util.Mth.clamp(contact.y, targetBox.minY, targetBox.maxY),
                    net.minecraft.util.Mth.clamp(contact.z, targetBox.minZ, targetBox.maxZ));
            if (contact.distanceToSqr(nearest) > PROJECTILE_RADIUS * PROJECTILE_RADIUS + 0.01D) continue;
            BlockHitResult sight = level.clip(new ClipContext(contact, nearest,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
            if (sight.getType() != HitResult.Type.MISS
                    && contact.distanceToSqr(sight.getLocation()) + 1.0E-4D < contact.distanceToSqr(nearest)) continue;
            contacts.add(new ProjectileContact(target, contact, along));
        }
        contacts.sort(Comparator.comparingDouble(contact -> contact.along));
        for (ProjectileContact contact : contacts) {
            LivingEntity target = contact.target;
            if (!AbilityDamage.hurt(level, owner, target, MiniChaosConfig.HOLLOW_DAMAGE.get().floatValue())) continue;
            state.hitTargets.add(target.getUUID());
            target.setDeltaMovement(target.getDeltaMovement().add(state.forward.scale(1.05D)).add(0.0D, 0.24D, 0.0D));
            target.hurtMarked = true;
            play(level, contact.point, ModSounds.HOLLOW_PULSE.get(), 0.45F, 1.28F);
        }

        if (wallBlocksPath) {
            state.projectileDistance = previousDistance + wallDistance;
            return true;
        }
        state.projectileDistance = nextDistance;
        return false;
    }

    private static double unbreakableDistance(ServerLevel level, Vec3 from, Vec3 to) {
        double length = from.distanceTo(to);
        if (length < 1.0E-6D) return Double.MAX_VALUE;
        Vec3 direction = to.subtract(from).scale(1.0D / length);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (double d = 0.0D; d <= length; d += 0.25D) {
            Vec3 p = from.add(direction.scale(d));
            pos.set(p.x, p.y, p.z);
            if (level.hasChunkAt(pos) && level.getBlockState(pos).getDestroySpeed(level, pos) < 0.0F) {
                return Math.max(0.0D, d - 0.5D);
            }
        }
        return Double.MAX_VALUE;
    }

    /** Removes every breakable block whose centre lies within the radius of the segment (a capsule). */
    private static void carve(ServerLevel level, ServerPlayer owner, Vec3 from, Vec3 to, double radius) {
        BlockPos min = BlockPos.containing(Math.min(from.x, to.x) - radius, Math.min(from.y, to.y) - radius,
                Math.min(from.z, to.z) - radius);
        BlockPos max = BlockPos.containing(Math.max(from.x, to.x) + radius, Math.max(from.y, to.y) + radius,
                Math.max(from.z, to.z) + radius);
        Vec3 along = to.subtract(from);
        double lengthSqr = along.lengthSqr();
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            Vec3 centre = Vec3.atCenterOf(pos);
            double t = lengthSqr < 1.0E-9D ? 0.0D
                    : net.minecraft.util.Mth.clamp(centre.subtract(from).dot(along) / lengthSqr, 0.0D, 1.0D);
            if (centre.distanceToSqr(from.add(along.scale(t))) > radius * radius) continue;
            if (pos.getY() < level.getMinBuildHeight() || pos.getY() >= level.getMaxBuildHeight()
                    || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) continue;
            BlockState block = level.getBlockState(pos);
            if (block.isAir() || block.hasBlockEntity() || block.getDestroySpeed(level, pos) < 0.0F
                    || !level.mayInteract(owner, pos)) continue;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static final class ProjectileContact {
        final LivingEntity target;
        final Vec3 point;
        final double along;
        ProjectileContact(LivingEntity target, Vec3 point, double along) {
            this.target = target; this.point = point; this.along = along;
        }
    }

    /** One terminal burst matching the expanding impact halo; a target can only be hit once per cast. */
    private static void applyImpactBurstDamage(ServerLevel level, ServerPlayer owner, State state) {
        state.impactDamageApplied = true;
        Vec3 launch = state.origin.add(0.0D, 1.48D, 0.0D).add(state.forward.scale(1.82D));
        Vec3 centre = launch.add(state.forward.scale(state.projectileDistance));
        double radius = 8.6D;
        AABB bounds = new AABB(centre, centre).inflate(radius);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, bounds,
                entity -> !state.hitTargets.contains(entity.getUUID())
                        && AbilityTargeting.canDamage(owner, entity))) {
            AABB box = target.getBoundingBox();
            Vec3 nearest = new Vec3(
                    net.minecraft.util.Mth.clamp(centre.x, box.minX, box.maxX),
                    net.minecraft.util.Mth.clamp(centre.y, box.minY, box.maxY),
                    net.minecraft.util.Mth.clamp(centre.z, box.minZ, box.maxZ));
            if (nearest.distanceToSqr(centre) > radius * radius) continue;
            BlockHitResult sight = level.clip(new ClipContext(centre, nearest,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
            if (sight.getType() != HitResult.Type.MISS
                    && sight.getLocation().distanceToSqr(centre) + 1.0E-4D < centre.distanceToSqr(nearest)) continue;
            if (!AbilityDamage.hurt(level, owner, target, MiniChaosConfig.HOLLOW_DAMAGE.get().floatValue())) continue;
            state.hitTargets.add(target.getUUID());
            Vec3 away = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D).subtract(centre);
            if (away.lengthSqr() < 1.0E-5D) away = state.forward;
            target.setDeltaMovement(target.getDeltaMovement().add(away.normalize().scale(0.72D))
                    .add(0.0D, 0.18D, 0.0D));
            target.hurtMarked = true;
        }
    }

    private static void sync(ServerPlayer p,State s){
        HollowPurpleFxPacket packet=new HollowPurpleFxPacket(p.getId(),s.stage,s.origin.x,s.origin.y,s.origin.z,
                s.yaw,s.pitch,s.elapsed,s.projectileDistance,s.projectileStopped,s.impactAge,s.activation);
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),packet);
    }
    private static void finish(ServerPlayer p,State s){if(ACTIVE.remove(p.getUUID(),s)){ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),new HollowPurpleFxPacket(p.getId(),-1,s.origin.x,s.origin.y,s.origin.z,s.yaw,s.pitch,s.elapsed,
                    s.projectileDistance,s.projectileStopped,s.impactAge,s.activation));}}
    private static void play(ServerLevel l,Vec3 p,net.minecraft.sounds.SoundEvent sound,float volume,float pitch){l.playSound(null,p.x,p.y,p.z,sound,net.minecraft.sounds.SoundSource.PLAYERS,volume,pitch);}
    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) {
            State state = ACTIVE.get(player.getUUID());
            if (state != null) finish(player, state);
        } else {
            ACTIVE.remove(e.getEntity().getUUID());
        }
    }
    @SubscribeEvent public static void onDeath(net.minecraftforge.event.entity.living.LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p){State s=ACTIVE.get(p.getUUID());if(s!=null)finish(p,s);}}
    private HollowPurpleManager(){}
}
