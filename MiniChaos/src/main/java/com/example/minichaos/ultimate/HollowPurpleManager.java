package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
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
import net.minecraftforge.event.server.ServerStoppingEvent;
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
 * 35-second Hollow Purple cinematic. The server owns sphere movement, damage and terrain changes;
 * clients render only the synchronized visual presentation.
 */
@Mod.EventBusSubscriber(modid=MiniChaos.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class HollowPurpleManager {
    private static final int TOTAL=700; // 35 seconds; six distinct visual phases
    // Blue, Red, convergence, formed orb, travelling orb, impact/aftermath.
    private static final int[] STAGE_END={90,180,280,420,560,700};
    // Hollow Purple is simulated as a moving 3D sphere, not a corridor-shaped laser.
    private static final double PROJECTILE_RANGE = 66.0D;
    private static final double PROJECTILE_RADIUS = 2.42D;
    // Slow enough for the entire 66-block sphere travel to read clearly on screen.
    private static final int PROJECTILE_TRAVEL_TICKS = 139;
    private static final int TERRAIN_BLOCKS_PER_SERVER_TICK = 256;
    private static final List<BlockPos> SPHERE_SWEEP_OFFSETS = buildSphereSweepOffsets();
    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();
    private static final Map<UUID, TerrainJob> TERRAIN_JOBS = new ConcurrentHashMap<>();

    private static final class TerrainJob {
        final ServerLevel level;
        final BlockPos origin;
        final Vec3 right, up, forward;
        final List<BlockPos> deferredOffsets = new ArrayList<>();
        List<BlockPos> retryOffsets = List.of();
        int cursor;
        int retryCursor;
        boolean retryPass;
        boolean finished;
        long nextRetryTick;
        final long createdAtTick;
        volatile double frontLimit = 3.0D;
        TerrainJob(ServerLevel level, BlockPos origin, State state) {
            this.level = level;
            this.origin = origin.immutable();
            this.right = state.right;
            this.up = state.up;
            this.forward = state.forward;
            this.createdAtTick = level.getGameTime();
        }
    }
    private static final class State {
        final Vec3 origin; final float yaw,pitch; final ResourceKey<Level> dimension;
        final Vec3 forward, right, up;
        int elapsed; int stage;
        double projectileDistance = 3.0D;
        boolean projectileStopped;
        int impactAge = -1;
        boolean terrainJobStarted;
        boolean finalImpactSoundPlayed;
        boolean impactDamageApplied;
        UUID terrainJobId;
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
        if(!p.getMainHandItem().is(ModItems.CHAOS_ORB.get())||ACTIVE.containsKey(p.getUUID())||AtomicManager.isActive(p.getUUID())||UnlimitedBladeWorksManager.isActive(p.getUUID()))return false;
        State s=new State(p);ACTIVE.put(p.getUUID(),s);
        p.displayClientMessage(net.minecraft.network.chat.Component.literal("§b✦ HOLLOW PURPLE — CONVERGENCE"),true);
        play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_CHARGE.get(),1.25F,0.96F);sync(p,s);return true;
    }
    public static boolean isActive(UUID id){return ACTIVE.containsKey(id);}
    @SubscribeEvent public static void onPlayerTick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||e.player.level().isClientSide||!(e.player instanceof ServerPlayer p))return;
        State s=ACTIVE.get(p.getUUID());if(s==null)return;
        if(!p.isAlive()||p.isRemoved()||!p.level().dimension().equals(s.dimension)||!p.getMainHandItem().is(ModItems.CHAOS_ORB.get())){finish(p,s);return;}
        p.setPos(s.origin.x,s.origin.y,s.origin.z);p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.setSprinting(false);p.setYRot(s.yaw);p.setXRot(s.pitch);p.yRotO=s.yaw;p.xRotO=s.pitch;p.hurtMarked=true;
        s.elapsed++;
        int next = s.elapsed < STAGE_END[0] ? 0
                : s.elapsed < STAGE_END[1] ? 1
                : s.elapsed < STAGE_END[2] ? 2
                : s.elapsed < STAGE_END[3] ? 3
                : s.elapsed < STAGE_END[4] ? 4 : 5;
        if(next!=s.stage){s.stage=next;
            if(next==1)play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_RED.get(),1.15F,0.92F);
            if(next==2)play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_MERGE.get(),1.28F,0.88F);
            if(next==3)play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_PEAK.get(),1.45F,1.0F);
            if(next==4)play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_FIRE.get(),1.55F,0.92F);
            if(next==5)play((ServerLevel)p.level(),s.origin,ModSounds.HOLLOW_FADE.get(),0.95F,0.9F);
            sync(p,s);
        }
        // Audio accents line up with the visible six-panel design rather than firing
        // all source sounds during one long, visually ambiguous formation phase.
        if (s.stage == 0 && s.elapsed == 12) play((ServerLevel)p.level(), s.origin, ModSounds.HOLLOW_BLUE.get(), 1.05F, 0.96F);
        if (s.stage == 1 && s.elapsed == STAGE_END[0] + 12) play((ServerLevel)p.level(), s.origin, ModSounds.HOLLOW_PULSE.get(), 0.82F, 0.98F);
        if (s.stage == 2 && s.elapsed == STAGE_END[1] + 48) play((ServerLevel)p.level(), s.origin, ModSounds.HOLLOW_PULSE.get(), 0.92F, 1.08F);
        // The sphere moves through the same 66-block range shown by the renderer. The
        // server checks only the newly travelled segment each tick, so targets cannot be
        // hit merely because they happen to lie somewhere along a future path.
        int projectionAge = s.elapsed - STAGE_END[3];
        if (s.stage == 4) {
            if (!s.projectileStopped) {
                double desiredDistance = 3.0D + (PROJECTILE_RANGE - 3.0D)
                        * smooth(projectionAge / (double) PROJECTILE_TRAVEL_TICKS);
                boolean hitWall = advanceProjectile((ServerLevel) p.level(), p, s,
                        s.projectileDistance, Math.max(s.projectileDistance, desiredDistance));
                if (hitWall) {
                    s.projectileStopped = true;
                    s.impactAge = 0;
                } else if (projectionAge >= PROJECTILE_TRAVEL_TICKS) {
                    s.projectileDistance = PROJECTILE_RANGE;
                    s.projectileStopped = true;
                    s.impactAge = 0;
                }
            } else if (s.impactAge >= 0) {
                // If a wall is reached early, impact begins at the real collision point
                // and continues through the remainder of the travel/aftermath presentation.
                s.impactAge++;
            }
            updateHollowTerrainFront((ServerLevel) p.level(), s, s.projectileDistance);
            if (s.projectileStopped && !s.impactDamageApplied) {
                applyImpactBurstDamage((ServerLevel) p.level(), p, s);
            }
            if (s.projectileStopped && !s.finalImpactSoundPlayed) {
                Vec3 projectileStart = s.origin.add(0.0D, 1.48D, 0.0D).add(s.forward.scale(1.82D));
                Vec3 impactPoint = projectileStart.add(s.forward.scale(s.projectileDistance));
                play((ServerLevel) p.level(), impactPoint, ModSounds.HOLLOW_IMPACT.get(), 1.38F, 0.84F);
                play((ServerLevel) p.level(), impactPoint, ModSounds.HOLLOW_SHOCKWAVE.get(), 0.92F, 0.96F);
                s.finalImpactSoundPlayed = true;
            }
        }
        if (s.stage == 5) {
            // Continue the same impact clock into the aftermath phase; do not reset it
            // when the six-stage timeline crosses from flight into the final scene.
            if (!s.projectileStopped) {
                s.projectileStopped = true;
                s.impactAge = 0;
                applyImpactBurstDamage((ServerLevel) p.level(), p, s);
            } else if (s.impactAge >= 0) {
                s.impactAge++;
            }
        }
        if(s.elapsed>=TOTAL){finish(p,s);return;}
        // Stage 4 is the moving projectile; syncing each tick avoids a visible position
        // correction when it collides with a wall or entity between ordinary timeline packets.
        if (s.stage == 4 || s.elapsed % 5 == 0) sync(p,s);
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
        // Treat the projectile as a swept sphere, not a point ray. The centre ray alone
        // allowed the outer 2.42-block shell to overlap a wall before the manager stopped it.
        // Radial samples approximate the sphere cross-section and move its centre back by
        // the remaining sphere chord, keeping the rendered orb just outside the obstacle.
        double wallDistance = Double.MAX_VALUE;
        BlockHitResult centreWall = level.clip(new ClipContext(previous, next,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        if (centreWall.getType() != HitResult.Type.MISS) {
            wallDistance = Math.max(0.0D, previous.distanceTo(centreWall.getLocation()) - PROJECTILE_RADIUS);
        }
        double sampleRadius = PROJECTILE_RADIUS * 0.84D;
        double remainingChord = Math.sqrt(Math.max(0.0D,
                PROJECTILE_RADIUS * PROJECTILE_RADIUS - sampleRadius * sampleRadius));
        for (int sample = 0; sample < 12; sample++) {
            double angle = Math.PI * 2.0D * sample / 12.0D;
            Vec3 offset = state.right.scale(Math.cos(angle) * sampleRadius)
                    .add(state.up.scale(Math.sin(angle) * sampleRadius));
            BlockHitResult radialWall = level.clip(new ClipContext(previous.add(offset), next.add(offset),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
            if (radialWall.getType() == HitResult.Type.MISS) continue;
            double sampledTravel = previous.add(offset).distanceTo(radialWall.getLocation());
            double candidateCentreTravel = Math.max(0.0D, sampledTravel - remainingChord);
            wallDistance = Math.min(wallDistance, candidateCentreTravel);
        }
        double segmentLength = previous.distanceTo(next);
        boolean wallBlocksPath = wallDistance <= segmentLength + 1.0E-4D;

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

    /** Starts a single ordered terrain job; its allowed forward depth follows the projectile front. */
    private static void updateHollowTerrainFront(ServerLevel level, State state, double frontDistance) {
        if (!MiniChaosConfig.HOLLOW_TERRAIN_ENABLED.get()) return;
        if (!state.terrainJobStarted) {
            state.terrainJobStarted = true;
            Vec3 projectileStart = state.origin.add(0.0D, 1.48D, 0.0D).add(state.forward.scale(1.82D));
            UUID id = UUID.randomUUID();
            state.terrainJobId = id;
            TERRAIN_JOBS.put(id, new TerrainJob(level, BlockPos.containing(projectileStart), state));
        }
        TerrainJob job = state.terrainJobId == null ? null : TERRAIN_JOBS.get(state.terrainJobId);
        if (job != null) {
            double terminalCap = frontDistance >= PROJECTILE_RANGE - 0.001D ? 10.0D : 0.0D;
            job.frontLimit = Math.min(PROJECTILE_RANGE + terminalCap, Math.max(job.frontLimit, frontDistance + terminalCap));
        }
    }

    /** Precomputed swept-sphere block envelope along local +Z; rotate it to the caster's facing during processing. */
    private static List<BlockPos> buildSphereSweepOffsets() {
        // A compact rounded corridor matching the visible sphere sweep envelope plus a modest terminal cap.
        java.util.Set<BlockPos> unique = new HashSet<>();
        int length=(int)PROJECTILE_RANGE;
        int width=(int)Math.ceil(PROJECTILE_RADIUS);
        int height=(int)Math.ceil(PROJECTILE_RADIUS);
        for(int z=0;z<=length;z++) {
            double endBulge = z > length - 9 ? 1.0D + .10D * (z - (length - 9)) / 9.0D : 1.0D;
            for(int y=-height;y<=height;y++) for(int x=-width;x<=width;x++) {
                double ellipse=(x*x)/(PROJECTILE_RADIUS*PROJECTILE_RADIUS*endBulge*endBulge)
                        +(y*y)/(PROJECTILE_RADIUS*PROJECTILE_RADIUS*endBulge*endBulge);
                if(ellipse<=1.0D) unique.add(new BlockPos(x,y,z));
            }
        }
        int capRadius=10;
        for(int z=length-capRadius;z<=length+capRadius;z++) {
            for(int y=-capRadius;y<=capRadius;y++) for(int x=-capRadius;x<=capRadius;x++) {
                int dz=z-length;
                if(x*x+y*y+dz*dz<=capRadius*capRadius) unique.add(new BlockPos(x,y,z));
            }
        }
        List<BlockPos> offsets=new ArrayList<>(unique);
        offsets.sort(Comparator.comparingInt((BlockPos pos) -> pos.getZ())
                .thenComparingInt(pos -> pos.getX() * pos.getX() + pos.getY() * pos.getY()));
        return List.copyOf(offsets);
    }

    /**
     * Terrain edits continue independently after the visual cast finishes. A shared tick budget
     * prevents multiple simultaneous projectile paths from multiplying server work without a bound.
     */
    @SubscribeEvent
    public static void processTerrainJobs(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || TERRAIN_JOBS.isEmpty()) return;
        int remainingBudget = TERRAIN_BLOCKS_PER_SERVER_TICK;
        int remainingJobs = TERRAIN_JOBS.size();
        for (Map.Entry<UUID, TerrainJob> entry : TERRAIN_JOBS.entrySet()) {
            if (remainingBudget <= 0) break;
            TerrainJob job = entry.getValue();
            int allowance = remainingBudget / Math.max(1, remainingJobs);
            if (allowance <= 0) break;
            int used = processTerrainBatch(job, allowance);
            remainingBudget -= used;
            remainingJobs--;
            if (job.finished) {
                TERRAIN_JOBS.remove(entry.getKey(), job);
            }
        }
    }

    /** Remove a bounded slice, retrying naturally loaded chunks for up to five minutes. */
    private static int processTerrainBatch(TerrainJob job, int budget) {
        long now = job.level.getGameTime();
        if (now - job.createdAtTick > 6_000L) {
            job.finished = true;
            return 0;
        }
        int processed = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        while (processed < budget) {
            BlockPos offset;
            if (job.retryPass) {
                if (job.retryCursor >= job.retryOffsets.size()) {
                    job.retryPass = false;
                    job.retryOffsets = List.of();
                    job.retryCursor = 0;
                    if (job.deferredOffsets.isEmpty()) {
                        job.finished = true;
                    } else {
                        job.nextRetryTick = now + 20L;
                    }
                    break;
                }
                offset = job.retryOffsets.get(job.retryCursor++);
            } else {
                if (job.cursor >= SPHERE_SWEEP_OFFSETS.size()) {
                    if (job.deferredOffsets.isEmpty()) {
                        job.finished = true;
                        break;
                    }
                    if (now < job.nextRetryTick) break;
                    job.retryOffsets = new ArrayList<>(job.deferredOffsets);
                    job.deferredOffsets.clear();
                    job.retryCursor = 0;
                    job.retryPass = true;
                    continue;
                }
                offset = SPHERE_SWEEP_OFFSETS.get(job.cursor++);
                if (offset.getZ() > Math.ceil(job.frontLimit)) {
                    job.cursor--;
                    break;
                }
            }
            processed++;
            Vec3 rotated = job.right.scale(offset.getX())
                    .add(job.up.scale(offset.getY())).add(job.forward.scale(offset.getZ()));
            pos.set(job.origin.getX() + (int)Math.round(rotated.x),
                    job.origin.getY() + (int)Math.round(rotated.y),
                    job.origin.getZ() + (int)Math.round(rotated.z));
            if (pos.getY() < job.level.getMinBuildHeight() || pos.getY() >= job.level.getMaxBuildHeight()
                    || !job.level.getWorldBorder().isWithinBounds(pos)) continue;
            if (!job.level.hasChunkAt(pos)) {
                job.deferredOffsets.add(offset);
                continue;
            }
            BlockState state = job.level.getBlockState(pos);
            if (!state.isAir() && !state.hasBlockEntity()
                    && state.getDestroySpeed(job.level, pos) >= 0.0F) {
                // Terrain removal follows the visible projectile front, skips block entities and
                // unbreakable blocks, and creates no drops or neighbor-update cascade.
                job.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return processed;
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        TERRAIN_JOBS.clear();
    }

    private static double smooth(double value) {
        double t = Math.max(0.0D, Math.min(1.0D, value));
        return t * t * (3.0D - 2.0D * t);
    }

    private static void sync(ServerPlayer p,State s){
        int stageStart = switch (s.stage) {
            case 0 -> 0;
            case 1 -> STAGE_END[0];
            case 2 -> STAGE_END[1];
            case 3 -> STAGE_END[2];
            case 4 -> STAGE_END[3];
            default -> STAGE_END[4];
        };
        HollowPurpleFxPacket packet=new HollowPurpleFxPacket(p.getId(),s.stage,s.origin.x,s.origin.y,s.origin.z,
                s.yaw,s.pitch,s.elapsed-stageStart,s.projectileDistance,s.projectileStopped,s.impactAge);
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),packet);
    }
    private static void finish(ServerPlayer p,State s){if(ACTIVE.remove(p.getUUID(),s)){ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),new HollowPurpleFxPacket(p.getId(),-1,s.origin.x,s.origin.y,s.origin.z,s.yaw,s.pitch,s.elapsed,
                    s.projectileDistance,s.projectileStopped,s.impactAge));}}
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
