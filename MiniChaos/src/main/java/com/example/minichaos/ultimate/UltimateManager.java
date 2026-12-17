package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.UltimateFxPacket;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.registry.ModSounds;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;

/** Server-authoritative timeline and wide-area damage for Celestial Judgment. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class UltimateManager {
    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();

    // 5 seconds of charge, followed by emergence, charge-up, beam, impact and exit.
    private static final int AWAKENING = 100;
    private static final int ARRIVAL = 60;
    private static final int COSMIC_CHARGE = 60;
    private static final int BEAM = 44;
    private static final int IMPACT = 46;
    private static final int FINALE = 70;
    private static final int COOLDOWN = 900;

    private static final double BEAM_LENGTH = 36.0;
    private static final double BEAM_HALF_WIDTH = 7.8;
    private static final double BEAM_HALF_HEIGHT = 7.8;
    private static final float BEAM_DAMAGE = 42.0F;
    private static final double IMPACT_RADIUS = 17.0;
    private static final float IMPACT_MAX_DAMAGE = 68.0F;

    private static final class State {
        int stage;
        int ticks;
        int elapsed;
        final Vec3 lockedPosition;
        final float lockedYaw;
        final float lockedPitch;
        final Vec3 forward;
        final ResourceKey<Level> dimension;
        final Map<UUID, Float> damageApplied = new HashMap<>();

        State(ServerPlayer player) {
            this.lockedPosition = player.position();
            this.lockedYaw = player.getYRot();
            this.lockedPitch = player.getXRot();
            this.forward = horizontalForward(lockedYaw);
            this.dimension = player.level().dimension();
        }
    }

    public static void begin(ServerPlayer player) {
        UUID id = player.getUUID();
        if (ACTIVE.containsKey(id)
                || player.getCooldowns().isOnCooldown(ModItems.CHAOS_ORB.get())
                || !player.getMainHandItem().is(ModItems.CHAOS_ORB.get())) return;

        State state = new State(player);
        ACTIVE.put(id, state);
        player.getCooldowns().addCooldown(ModItems.CHAOS_ORB.get(), COOLDOWN);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("§5✦ CELESTIAL JUDGMENT — AWAKENING"), true);
        play((ServerLevel) player.level(), state.lockedPosition, ModSounds.GATE_OPEN.get(), 1.35F, 0.82F);
        sync(player, state, 0);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) return;
        if (!(event.player instanceof ServerPlayer player)) return;

        State state = ACTIVE.get(player.getUUID());
        if (state == null) return;

        if (!player.isAlive() || player.isRemoved() || !player.level().dimension().equals(state.dimension)
                || (state.stage == 0 && !player.getMainHandItem().is(ModItems.CHAOS_ORB.get()))) {
            cancel(player, state);
            return;
        }

        // Keep the owner in place and preserve the activation facing throughout the scene.
        player.setPos(state.lockedPosition.x, state.lockedPosition.y, state.lockedPosition.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        player.setSprinting(false);
        player.setYRot(state.lockedYaw);
        player.setXRot(state.lockedPitch);
        player.yRotO = state.lockedYaw;
        player.xRotO = state.lockedPitch;
        player.hurtMarked = true;

        ServerLevel level = (ServerLevel) player.level();
        state.ticks++;
        state.elapsed++;

        switch (state.stage) {
            case 0 -> {
                if (state.ticks >= AWAKENING) transition(player, state, 1);
            }
            case 1 -> {
                if (state.ticks == 1) {
                    play(level, state.lockedPosition, ModSounds.DRAGON_EMERGE.get(), 1.8F, 0.72F);
                    play(level, state.lockedPosition, ModSounds.WING_UNFURL.get(), 1.45F, 0.88F);
                }
                if (state.ticks == 24) play(level, state.lockedPosition, ModSounds.DRAGON_ROAR.get(), 2.0F, 0.78F);
                if (state.ticks == 42) play(level, state.lockedPosition, ModSounds.WING_FLAP.get(), 1.25F, 0.92F);
                if (state.ticks >= ARRIVAL) transition(player, state, 2);
            }
            case 2 -> {
                if (state.ticks == 1) play(level, state.lockedPosition, ModSounds.COSMIC_CHARGE.get(), 1.55F, 0.8F);
                if (state.ticks == 45) play(level, state.lockedPosition, ModSounds.CHARGE_PEAK.get(), 1.8F, 0.72F);
                if (state.ticks >= COSMIC_CHARGE) transition(player, state, 3);
            }
            case 3 -> {
                if (state.ticks == 1) {
                    play(level, beamStart(state), ModSounds.JUDGMENT_FIRE.get(), 2.2F, 0.76F);
                    applyBeam(level, player, state);
                }
                if (state.ticks >= BEAM) transition(player, state, 4);
            }
            case 4 -> {
                if (state.ticks == 1) {
                    Vec3 impact = beamStart(state).add(state.forward.scale(BEAM_LENGTH));
                    play(level, impact, ModSounds.JUDGMENT_IMPACT.get(), 2.0F, 0.82F);
                }
                if (state.ticks == 7) {
                    Vec3 impact = beamStart(state).add(state.forward.scale(BEAM_LENGTH));
                    play(level, impact, ModSounds.COSMIC_EXPLOSION.get(), 2.5F, 0.68F);
                }
                if (state.ticks == 20) {
                    Vec3 impact = beamStart(state).add(state.forward.scale(BEAM_LENGTH));
                    play(level, impact, ModSounds.SHOCKWAVE.get(), 1.8F, 0.88F);
                }
                // Damage is released as the expanding shockwave reaches its authored peak.
                if (state.ticks == 22) applyImpact(level, player, state);
                if (state.ticks >= IMPACT) transition(player, state, 5);
            }
            case 5 -> {
                if (state.ticks == 1) play(level, state.lockedPosition, ModSounds.DRAGON_DEPART.get(), 1.6F, 0.8F);
                if (state.ticks == 43) play(level, state.lockedPosition, ModSounds.GATE_CLOSE.get(), 1.35F, 0.9F);
                if (state.ticks >= FINALE) {
                    ACTIVE.remove(player.getUUID());
                    sync(player, state, -1);
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal("§5✦ CELESTIAL JUDGMENT COMPLETE"), true);
                }
            }
            default -> cancel(player, state);
        }
    }

    private static Vec3 beamStart(State state) {
        // The dragon stands behind and above the player; its muzzle aligns with the
        // visual beam origin. The 36-block corridor is also the server damage corridor.
        return state.lockedPosition.subtract(state.forward.scale(5.2)).add(0.0, 3.33, 0.0);
    }

    private static void applyBeam(ServerLevel level, ServerPlayer owner, State state) {
        Vec3 start = beamStart(state);
        AABB broadPhase = new AABB(start, start).inflate(BEAM_LENGTH + 3.0,
                BEAM_HALF_HEIGHT + 2.0, BEAM_LENGTH + 3.0);

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, broadPhase,
                e -> e.isAlive() && e != owner && !e.isAlliedTo(owner))) {
            Vec3 targetCenter = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            Vec3 offset = targetCenter.subtract(start);
            double along = offset.dot(state.forward);
            if (along < 0.0 || along > BEAM_LENGTH) continue;

            Vec3 lateralVector = offset.subtract(state.forward.scale(along));
            if (lateralVector.length() > BEAM_HALF_WIDTH || Math.abs(offset.y) > BEAM_HALF_HEIGHT) continue;
            float previousDamage = state.damageApplied.getOrDefault(target.getUUID(), 0.0F);
            if (BEAM_DAMAGE > previousDamage
                    && target.hurt(level.damageSources().indirectMagic(owner, owner), BEAM_DAMAGE)) {
                state.damageApplied.put(target.getUUID(), BEAM_DAMAGE);
            }
            Vec3 push = state.forward.scale(2.15).add(0.0, 0.95, 0.0);
            target.setDeltaMovement(target.getDeltaMovement().add(push));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 55, 1, false, true, true));
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 65, 0, false, false, false));
            target.hurtMarked = true;
        }
    }

    /** Large final detonation. Damage is authoritative and applied once at the impact phase. */
    private static void applyImpact(ServerLevel level, ServerPlayer owner, State state) {
        Vec3 impact = beamStart(state).add(state.forward.scale(BEAM_LENGTH));
        AABB area = new AABB(impact, impact).inflate(IMPACT_RADIUS, IMPACT_RADIUS, IMPACT_RADIUS);

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area,
                e -> e.isAlive() && e != owner && !e.isAlliedTo(owner))) {
            Vec3 center = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            double distance = center.distanceTo(impact);
            if (distance > IMPACT_RADIUS) continue;

            // Keep the detonation dangerous even at its edge, while rewarding direct hits.
            float falloff = (float) (1.0 - 0.30 * (distance / IMPACT_RADIUS));
            float intendedTotalDamage = IMPACT_MAX_DAMAGE * Math.max(0.70F, falloff);
            float previousDamage = state.damageApplied.getOrDefault(target.getUUID(), 0.0F);
            // The beam and explosion are separated by more than the hurt-resistance window,
            // so apply only the remaining amount needed to reach this Ultimate's damage cap.
            // This prevents a beam hit plus detonation from accidentally becoming two full hits.
            float remainingDamage = Math.max(0.0F, intendedTotalDamage - previousDamage);
            if (remainingDamage > 0.0F
                    && target.hurt(level.damageSources().indirectMagic(owner, owner), remainingDamage)) {
                state.damageApplied.put(target.getUUID(), intendedTotalDamage);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 1, false, true, true));
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, false, false, false));
            }

            Vec3 away = target.position().subtract(impact);
            away = new Vec3(away.x, 0.0, away.z);
            if (away.lengthSqr() < 0.0001) away = state.forward;
            else away = away.normalize();
            double force = 2.8 + (1.0 - distance / IMPACT_RADIUS) * 1.9;
            target.setDeltaMovement(target.getDeltaMovement().add(away.scale(force)
                    .add(0.0, 1.05 + (1.0 - distance / IMPACT_RADIUS) * 1.10, 0.0)));
            target.hurtMarked = true;
        }
    }

    private static void transition(ServerPlayer player, State state, int nextStage) {
        state.stage = nextStage;
        state.ticks = 0;
        sync(player, state, nextStage);
    }

    private static void cancel(ServerPlayer player, State state) {
        ACTIVE.remove(player.getUUID());
        sync(player, state, -1);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("§7Celestial Judgment cancelled"), true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = ACTIVE.remove(player.getUUID());
            if (state != null) sync(player, state, -1);
        }
    }

    private static Vec3 horizontalForward(float yaw) {
        double radians = Math.toRadians(yaw);
        return new Vec3(-Math.sin(radians), 0.0, Math.cos(radians)).normalize();
    }

    private static void play(ServerLevel level, Vec3 pos, net.minecraft.sounds.SoundEvent sound,
                             float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static void sync(ServerPlayer player, State state, int stage) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new UltimateFxPacket(player.getId(), stage,
                        state.lockedPosition.x, state.lockedPosition.y, state.lockedPosition.z,
                        state.lockedYaw, state.elapsed));
    }

    private UltimateManager() {}
}
