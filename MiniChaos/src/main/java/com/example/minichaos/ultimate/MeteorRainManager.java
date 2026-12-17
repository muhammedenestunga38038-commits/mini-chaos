package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Three sequential meteor drops with independent trails, sounds and area impacts. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MeteorRainManager {
    private static final int COUNT = 3;
    private static final int STAGGER_TICKS = 14;
    private static final int FALL_TICKS = 24;
    private static final double FALL_HEIGHT = 24.0;
    private static final double IMPACT_RADIUS = 4.4;
    private static final float IMPACT_DAMAGE = 15.0F;

    private static final Map<UUID, Attack> ACTIVE = new ConcurrentHashMap<>();

    private static final class Attack {
        final Vec3[] targets = new Vec3[COUNT];
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
        int age;
        Attack(ServerPlayer player, Vec3 base, Vec3 right) {
            dimension = player.level().dimension();
            double[] lateral = {-3.6, 0.0, 3.6};
            double[] forwardOffset = {-1.5, 1.4, -0.5};
            ServerLevel level = (ServerLevel) player.level();
            for (int i = 0; i < COUNT; i++) {
                Vec3 point = base.add(right.scale(lateral[i])).add(player.getLookAngle().normalize().scale(forwardOffset[i]));
                int x = net.minecraft.util.Mth.floor(point.x);
                int z = net.minecraft.util.Mth.floor(point.z);
                int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                targets[i] = new Vec3(x + 0.5, Math.max(level.getMinBuildHeight() + 1, topY + 0.15), z + 0.5);
            }
        }
    }

    public static boolean start(ServerPlayer player) {
        if (ACTIVE.containsKey(player.getUUID())) return false;
        Vec3 look = player.getLookAngle().normalize();
        HitResult hit = player.pick(24.0D, 0.0F, false);
        Vec3 base = hit.getType() == HitResult.Type.MISS
                ? player.position().add(look.scale(18.0)) : hit.getLocation();
        Vec3 flatForward = new Vec3(look.x, 0.0, look.z);
        if (flatForward.lengthSqr() < 1.0E-5) flatForward = new Vec3(0, 0, 1);
        flatForward = flatForward.normalize();
        Vec3 right = new Vec3(-flatForward.z, 0.0, flatForward.x).normalize();
        ACTIVE.put(player.getUUID(), new Attack(player, base, right));
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                "message.mini_chaos.ability.meteor_rain"), true);
        return true;
    }

    public static void tick(ServerPlayer player) {
        Attack attack = ACTIVE.get(player.getUUID());
        if (attack == null) return;
        if (!player.isAlive() || player.isRemoved() || !player.level().dimension().equals(attack.dimension)) {
            ACTIVE.remove(player.getUUID());
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        attack.age++;
        for (int i = 0; i < COUNT; i++) {
            int localTick = attack.age - i * STAGGER_TICKS;
            if (localTick < 0 || localTick > FALL_TICKS) continue;
            Vec3 target = attack.targets[i];
            if (localTick == 1) {
                Vec3 top = target.add(0.0, FALL_HEIGHT, 0.0);
                level.playSound(null, top.x, top.y, top.z, ModSounds.METEOR_FALL.get(),
                        SoundSource.PLAYERS, 1.35F, 0.82F + i * 0.04F);
            }
            if (localTick < FALL_TICKS) {
                double progress = localTick / (double) FALL_TICKS;
                Vec3 pos = target.add(0.0, FALL_HEIGHT * (1.0 - progress), 0.0);
                level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 7, 0.18, 0.18, 0.18, 0.015);
                level.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 3, 0.12, 0.12, 0.12, 0.01);
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 2, 0.10, 0.10, 0.10, 0.01);
                if (localTick % 4 == 0) {
                    level.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y, pos.z, 4, 0.20, 0.20, 0.20, 0.02);
                }
            } else {
                impact(level, player, target, i);
            }
        }
        if (attack.age >= (COUNT - 1) * STAGGER_TICKS + FALL_TICKS + 2) ACTIVE.remove(player.getUUID());
    }

    private static void impact(ServerLevel level, ServerPlayer owner, Vec3 target, int index) {
        level.playSound(null, target.x, target.y, target.z, ModSounds.METEOR_IMPACT.get(),
                SoundSource.PLAYERS, 1.8F, 0.78F + index * 0.05F);
        level.sendParticles(ParticleTypes.EXPLOSION, target.x, target.y, target.z, 2, 0.25, 0.20, 0.25, 0.0);
        level.sendParticles(ParticleTypes.FLAME, target.x, target.y, target.z, 34, 1.5, 0.35, 1.5, 0.08);
        level.sendParticles(ParticleTypes.END_ROD, target.x, target.y + 0.2, target.z, 26, 1.1, 0.9, 1.1, 0.04);
        level.sendParticles(ParticleTypes.PORTAL, target.x, target.y, target.z, 44, 1.3, 0.8, 1.3, 0.12);

        AABB bounds = new AABB(target, target).inflate(IMPACT_RADIUS, 3.0, IMPACT_RADIUS);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, bounds,
                e -> e.isAlive() && e != owner && !e.isAlliedTo(owner))) {
            Vec3 center = entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
            double distance = center.distanceTo(target);
            if (distance > IMPACT_RADIUS) continue;
            float damage = (float) (IMPACT_DAMAGE * (1.0 - 0.22 * distance / IMPACT_RADIUS));
            if (entity.hurt(level.damageSources().indirectMagic(owner, owner), damage)) {
                entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1, false, true, true));
                Vec3 knock = entity.position().subtract(target);
                if (knock.lengthSqr() < 1.0E-5) knock = new Vec3(0, 0, 1);
                knock = new Vec3(knock.x, 0, knock.z).normalize();
                entity.setDeltaMovement(entity.getDeltaMovement().add(knock.scale(1.35).add(0, 0.85, 0)));
                entity.hurtMarked = true;
            }
        }
    }

    public static void clear(UUID playerId) {
        ACTIVE.remove(playerId);
    }

    private MeteorRainManager() {}
}
