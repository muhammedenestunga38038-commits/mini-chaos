package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.MeteorVfxPacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModBlocks;
import com.example.minichaos.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Three sequential, server-authoritative meteor strikes.
 * The exact block/entity crosshair target is locked at cast time and never follows later camera motion.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MeteorRainManager {
    private static final int COUNT = 3;
    private static final int STAGGER_TICKS = 20;
    // Heavy, readable descent. Client and server use the exact same 76-tick window.
    private static final int FALL_TICKS = 76;
    private static final double AIM_RANGE = 48.0D;
    private static final double LAUNCH_BACK = 6.5D;
    private static final double LAUNCH_HEIGHT = 38.0D;
    private static final double IMPACT_RADIUS = 7.0D;
    private static final float IMPACT_DAMAGE = 60.0F;
    private static final int CRATER_RADIUS = 4;
    private static final int MAX_CHANGED_BLOCKS = 58;

    private static final Map<UUID, Attack> ACTIVE = new ConcurrentHashMap<>();

    private static final class Attack {
        final Vec3[] targets = new Vec3[COUNT];
        final Vec3[] launches = new Vec3[COUNT];
        final Vec3 lockedAimPoint;
        final Vec3 lockedForward;
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
        int age;

        Attack(ServerPlayer player, Vec3 lockedAimPoint, Vec3 flatForward, Vec3 right) {
            this.lockedAimPoint = lockedAimPoint;
            this.lockedForward = flatForward;
            dimension = player.level().dimension();
            // The middle meteor lands on the exact point selected at activation. The other
            // two create a compact left/right impact fan around that same locked point.
            double[] lateral = {0.0D, -2.35D, 2.35D};
            ServerLevel level = (ServerLevel) player.level();
            int centerY = findSurfaceY(level, net.minecraft.util.Mth.floor(lockedAimPoint.x),
                    net.minecraft.util.Mth.floor(lockedAimPoint.z), player.getBlockY());
            boolean targetIsGrounded = Math.abs(lockedAimPoint.y - centerY) <= 1.35D;
            for (int i = 0; i < COUNT; i++) {
                Vec3 spreadPoint = lockedAimPoint.add(right.scale(lateral[i]));
                int x = net.minecraft.util.Mth.floor(spreadPoint.x);
                int z = net.minecraft.util.Mth.floor(spreadPoint.z);
                int topY = findSurfaceY(level, x, z, centerY);
                // Ground targets follow the local surface height. Elevated block/entity hits
                // preserve the exact crosshair height so the meteor reaches the point aimed at.
                double targetY = targetIsGrounded ? topY + 0.03D : lockedAimPoint.y;
                double y = Math.max(level.getMinBuildHeight() + 1.0D,
                        Math.min(level.getMaxBuildHeight() - 1.0D, targetY));
                targets[i] = new Vec3(spreadPoint.x, y, spreadPoint.z);
                // Meteors descend from above and slightly behind each locked impact point.
                launches[i] = targets[i].subtract(flatForward.scale(LAUNCH_BACK + i * 0.7D))
                        .add(0.0D, LAUNCH_HEIGHT + i * 1.25D, 0.0D);
            }
        }

        private static int findSurfaceY(ServerLevel level, int x, int z, int playerY) {
            BlockPos probe = new BlockPos(x, playerY, z);
            if (!level.hasChunkAt(probe)) {
                return Math.max(level.getMinBuildHeight() + 2, Math.min(level.getMaxBuildHeight() - 2, playerY));
            }
            int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            int min = level.getMinBuildHeight() + 1;
            int max = level.getMaxBuildHeight() - 1;
            height = Math.max(min, Math.min(max, height));
            BlockPos below = new BlockPos(x, height - 1, z);
            if (!level.getBlockState(below).isAir() && level.getFluidState(below).isEmpty()) return height;

            // Defensive fallback for unusual/custom dimensions whose heightmap is empty.
            int scanTop = Math.min(max - 1, Math.max(playerY + 24, height));
            for (int y = scanTop; y >= min; y--) {
                BlockPos candidate = new BlockPos(x, y, z);
                if (level.hasChunkAt(candidate)) {
                    var state = level.getBlockState(candidate);
                    if (!state.isAir() && state.getCollisionShape(level, candidate).isEmpty() == false
                            && level.getFluidState(candidate).isEmpty()) return y + 1;
                }
            }
            return Math.max(min, Math.min(max, playerY));
        }
    }

    public static boolean isActive(UUID playerId) { return ACTIVE.containsKey(playerId); }

    public static boolean start(ServerPlayer player) {
        UUID id = player.getUUID();
        if (ACTIVE.containsKey(id) || EclipseHowlManager.isActive(id) || UltimateManager.isActive(id)) return false;

        ServerLevel level = (ServerLevel) player.level();
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getViewVector(1.0F).normalize();
        Vec3 horizontalLookVector = new Vec3(look.x, 0.0D, look.z);
        double horizontalLook = horizontalLookVector.length();

        // Capture the aim direction exactly once when the player activates Meteor Rain.
        // If the crosshair touches a block, preserve that precise X/Z hit point instead of
        // projecting it onto the player's forward line. This fixes sideways aim drift.
        Vec3 flatForward;
        if (horizontalLook < 0.15D) {
            double yaw = Math.toRadians(player.getYRot());
            flatForward = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw)).normalize();
        } else {
            flatForward = horizontalLookVector.scale(1.0D / horizontalLook);
        }
        Vec3 right = new Vec3(-flatForward.z, 0.0D, flatForward.x).normalize();

        Vec3 rayEnd = eye.add(look.scale(AIM_RANGE));
        BlockHitResult blockHit = level.clip(new ClipContext(eye, rayEnd,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));

        // Resolve living entities on the same server-side crosshair ray. The closest hit
        // between a block and an entity wins, matching what the player actually aimed at.
        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(AIM_RANGE)).inflate(1.0D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                player, eye, rayEnd, searchBox,
                candidate -> candidate != player && candidate.isPickable() && !candidate.isSpectator()
                        && candidate instanceof LivingEntity living && living.isAlive()
                        && !candidate.isAlliedTo(player),
                eye.distanceToSqr(rayEnd));

        Vec3 blockPoint = blockHit.getType() == HitResult.Type.MISS ? null : blockHit.getLocation();
        Vec3 aimAnchor;
        if (entityHit != null && (blockPoint == null
                || eye.distanceToSqr(entityHit.getLocation()) < eye.distanceToSqr(blockPoint))) {
            // Aim at the entity's ground column so the meteor lands at its feet rather than
            // exploding in mid-air at the eye-height intersection.
            aimAnchor = entityHit.getEntity().position().add(
                    0.0D, Math.min(0.65D, entityHit.getEntity().getBbHeight() * 0.32D), 0.0D);
        } else if (blockPoint != null) {
            aimAnchor = blockPoint;
        } else {
            // No point was actually under the crosshair. Do not silently invent a target
            // somewhere in front of the player: ask them to aim at a block or living target.
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.mini_chaos.meteor_aim_required"), true);
            return false;
        }

        // Validate all three locked impact columns before starting. This avoids aiming at
        // unloaded terrain and prevents a fallback strike at the player's own Y level.
        double[] lateral = {0.0D, -2.35D, 2.35D};
        for (double offset : lateral) {
            Vec3 point = aimAnchor.add(right.scale(offset));
            BlockPos probe = new BlockPos(net.minecraft.util.Mth.floor(point.x),
                    player.getBlockY(), net.minecraft.util.Mth.floor(point.z));
            if (!level.hasChunkAt(probe)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        "message.mini_chaos.meteor_target_unloaded"), true);
                return false;
            }
        }

        // All target coordinates are captured once at activation. Camera movement after
        // this point cannot turn, shift, or retarget any meteor.
        Attack attack = new Attack(player, aimAnchor, flatForward, right);
        ACTIVE.put(player.getUUID(), attack);
        level.playSound(null, aimAnchor.x, aimAnchor.y, aimAnchor.z, ModSounds.METEOR_LOCK.get(),
                SoundSource.PLAYERS, 1.15F, 0.92F);
        for (int i = 0; i < COUNT; i++) {
            Vec3 target = attack.targets[i];
            Vec3 launch = attack.launches[i];
            ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                    new MeteorVfxPacket(player.getId(), i, 0,
                            target.x, target.y, target.z,
                            launch.x, launch.y, launch.z, i * STAGGER_TICKS));
        }
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                "message.mini_chaos.ability.meteor_rain"), true);
        return true;
    }

    public static void tick(ServerPlayer player) {
        Attack attack = ACTIVE.get(player.getUUID());
        if (attack == null) return;
        if (!player.isAlive() || player.isRemoved() || !player.level().dimension().equals(attack.dimension)) {
            ACTIVE.remove(player.getUUID());
            ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                    new MeteorVfxPacket(player.getId(), 0, 2, 0, 0, 0, 0, 0, 0, 0));
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        attack.age++;
        for (int i = 0; i < COUNT; i++) {
            int localTick = attack.age - i * STAGGER_TICKS;
            if (localTick < 0 || localTick > FALL_TICKS) continue;
            Vec3 target = attack.targets[i];
            Vec3 launch = attack.launches[i];
            if (localTick == 1) {
                level.playSound(null, launch.x, launch.y, launch.z, ModSounds.METEOR_FALL.get(),
                        SoundSource.PLAYERS, 1.65F, 0.78F + i * 0.05F);
            }
            if (localTick == FALL_TICKS) impact(level, player, target, i);
        }
        if (attack.age >= (COUNT - 1) * STAGGER_TICKS + FALL_TICKS + 2) ACTIVE.remove(player.getUUID());
    }

    private static void impact(ServerLevel level, ServerPlayer owner, Vec3 target, int index) {
        level.playSound(null, target.x, target.y, target.z, ModSounds.METEOR_IMPACT.get(),
                SoundSource.PLAYERS, 2.25F, 0.72F + index * 0.045F);
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> owner),
                new MeteorVfxPacket(owner.getId(), index, 1,
                        target.x, target.y, target.z, 0, 0, 0, 0));

        AABB bounds = new AABB(target, target).inflate(IMPACT_RADIUS, 4.0D, IMPACT_RADIUS);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, bounds,
                e -> e.isAlive() && e != owner && !e.isAlliedTo(owner))) {
            Vec3 center = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
            double distance = center.distanceTo(target);
            if (distance > IMPACT_RADIUS) continue;
            float damage = (float) (IMPACT_DAMAGE * (1.0D - 0.30D * distance / IMPACT_RADIUS));
            if (entity.hurt(level.damageSources().indirectMagic(owner, owner), damage)) {
                entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 2, false, true, true));
                entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0, false, true, true));
                Vec3 knock = entity.position().subtract(target);
                if (knock.lengthSqr() < 1.0E-5D) knock = new Vec3(0, 0, 1);
                knock = new Vec3(knock.x, 0, knock.z).normalize();
                entity.setDeltaMovement(entity.getDeltaMovement().add(knock.scale(1.85D).add(0, 1.15D, 0)));
                entity.hurtMarked = true;
            }
        }
        carveCrater(level, BlockPos.containing(target.x, target.y - 0.1D, target.z));
    }

    /** Breaks a bounded impact patch and leaves the new Chaos-Scorched Stone in its place. */
    private static void carveCrater(ServerLevel level, BlockPos center) {
        // Server owners can disable all meteor terrain modification with /gamerule mobGriefing false.
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        int changed = 0;
        for (int dx = -CRATER_RADIUS; dx <= CRATER_RADIUS && changed < MAX_CHANGED_BLOCKS; dx++) {
            for (int dz = -CRATER_RADIUS; dz <= CRATER_RADIUS && changed < MAX_CHANGED_BLOCKS; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > CRATER_RADIUS + 0.15D) continue;
                int x = center.getX() + dx;
                int z = center.getZ() + dz;
                if (!level.hasChunkAt(new BlockPos(x, level.getMinBuildHeight(), z))) continue;
                int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                BlockPos surface = new BlockPos(x, surfaceY, z);
                BlockPos floor = surface.below();
                if (!canMeteorModify(level, surface)) continue;

                if (distance <= 1.25D && canMeteorModify(level, floor)) {
                    // Lower the inner floor by one block to create a visible impact bowl.
                    level.destroyBlock(surface, false);
                    level.destroyBlock(floor, false);
                    level.setBlock(floor, ModBlocks.CHAOS_SCORCHED_STONE.get().defaultBlockState(), Block.UPDATE_ALL);
                } else {
                    level.destroyBlock(surface, false);
                    level.setBlock(surface, ModBlocks.CHAOS_SCORCHED_STONE.get().defaultBlockState(), Block.UPDATE_ALL);
                }
                changed++;
            }
        }
    }

    private static boolean canMeteorModify(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos)) return false;
        if (level.getBlockEntity(pos) != null) return false; // Protect chests, machines, spawners, etc.
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) return false;
        if (state.is(Blocks.BEDROCK) || state.is(Blocks.BARRIER) || state.is(Blocks.END_PORTAL_FRAME)
                || state.is(Blocks.END_PORTAL) || state.is(Blocks.NETHER_PORTAL)
                || state.is(ModBlocks.CHAOS_SCORCHED_STONE.get())) return false;
        return state.getDestroySpeed(level, pos) >= 0.0F;
    }

    public static void clear(UUID playerId) { ACTIVE.remove(playerId); }
    private MeteorRainManager() {}
}
