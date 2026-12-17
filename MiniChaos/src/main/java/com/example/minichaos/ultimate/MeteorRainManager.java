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
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Three aim-directed meteor projectiles with server-authoritative damage and terrain scars. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MeteorRainManager {
    private static final int COUNT = 3;
    private static final int STAGGER_TICKS = 12;
    private static final int FALL_TICKS = 24;
    private static final double AIM_RANGE = 32.0D;
    private static final double LAUNCH_BACK = 9.0D;
    private static final double LAUNCH_HEIGHT = 19.0D;
    private static final double IMPACT_RADIUS = 6.2D;
    private static final float IMPACT_DAMAGE = 55.0F;
    private static final int CRATER_RADIUS = 4;
    private static final int MAX_CHANGED_BLOCKS = 58;

    private static final Map<UUID, Attack> ACTIVE = new ConcurrentHashMap<>();

    private static final class Attack {
        final Vec3[] targets = new Vec3[COUNT];
        final Vec3[] launches = new Vec3[COUNT];
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
        int age;

        Attack(ServerPlayer player, Vec3 aimPoint, Vec3 flatForward, Vec3 right) {
            dimension = player.level().dimension();
            double[] lateral = {-4.0D, 0.0D, 4.0D};
            double[] forwardOffset = {-1.3D, 1.0D, 3.0D};
            ServerLevel level = (ServerLevel) player.level();
            for (int i = 0; i < COUNT; i++) {
                Vec3 spreadPoint = aimPoint.add(right.scale(lateral[i])).add(flatForward.scale(forwardOffset[i]));
                int x = net.minecraft.util.Mth.floor(spreadPoint.x);
                int z = net.minecraft.util.Mth.floor(spreadPoint.z);
                int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                double y = Math.max(level.getMinBuildHeight() + 1, Math.min(level.getMaxBuildHeight() - 1, topY));
                targets[i] = new Vec3(x + 0.5D, y + 0.05D, z + 0.5D);
                // The meteor travels from behind and above the player-facing side toward the aim point.
                launches[i] = targets[i].subtract(flatForward.scale(LAUNCH_BACK + i * 1.4D))
                        .add(0.0D, LAUNCH_HEIGHT + i * 1.5D, 0.0D);
            }
        }
    }

    public static boolean start(ServerPlayer player) {
        if (ACTIVE.containsKey(player.getUUID())) return false;

        Vec3 look = player.getLookAngle().normalize();
        HitResult hit = player.pick(AIM_RANGE, 0.0F, false);
        Vec3 aimPoint = hit.getType() == HitResult.Type.MISS
                ? player.getEyePosition().add(look.scale(AIM_RANGE - 2.0D))
                : hit.getLocation();
        // If the player is aiming almost vertically, use yaw for stable left/right meteor spacing.
        Vec3 flatForward = new Vec3(look.x, 0.0D, look.z);
        if (flatForward.lengthSqr() < 1.0E-5D) {
            double yaw = Math.toRadians(player.getYRot());
            flatForward = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
        }
        flatForward = flatForward.normalize();
        Vec3 right = new Vec3(-flatForward.z, 0.0D, flatForward.x).normalize();

        Attack attack = new Attack(player, aimPoint, flatForward, right);
        ACTIVE.put(player.getUUID(), attack);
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
