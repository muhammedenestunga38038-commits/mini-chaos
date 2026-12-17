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
    // The impact scene contains three distinct detonations and a final damage release.
    private static final int IMPACT = 62;
    private static final int FINALE = 70;
    private static final int COOLDOWN = 900;

    private static final double BEAM_LENGTH = 36.0;
    private static final double BEAM_HALF_WIDTH = 7.8;
    private static final double BEAM_HALF_HEIGHT = 7.8;
    // Damage is accumulated through the four authored beats, then committed once per target.
    // A target that intersects every beat receives exactly 150 + 100 + 150 + 100 = 500 HP.
    private static final float BEAM_DAMAGE = 150.0F;
    private static final double FIRST_IMPACT_RADIUS = 8.5;
    private static final float FIRST_IMPACT_DAMAGE = 100.0F;
    private static final double MAJOR_BLAST_RADIUS = 14.5;
    private static final float MAJOR_BLAST_DAMAGE = 150.0F;
    private static final double SHOCKWAVE_RADIUS = 19.5;
    private static final float SHOCKWAVE_DAMAGE = 100.0F;
    private static final float MAX_TOTAL_DAMAGE = 500.0F;
    // All damage tuning is kept together here for straightforward balancing.


    private static final class PendingDamage {
        final LivingEntity target;
        final float amount;

        PendingDamage(LivingEntity target, float amount) {
            this.target = target;
            this.amount = amount;
        }
    }

    private static final class State {
        int stage;
        int ticks;
        int elapsed;
        final Vec3 lockedPosition;
        final float lockedYaw;
        final float lockedPitch;
        final Vec3 forward;
        final ResourceKey<Level> dimension;
        // Each stage adds to a per-target budget; hurt() is called only once at the end.
        final Map<UUID, PendingDamage> pendingDamage = new HashMap<>();
        boolean damageCommitted;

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
                    collectBeamDamage(level, player, state);
                }
                if (state.ticks >= BEAM) transition(player, state, 4);
            }
            case 4 -> {
                Vec3 impact = beamStart(state).add(state.forward.scale(BEAM_LENGTH));
                if (state.ticks == 1) {
                    play(level, impact, ModSounds.JUDGMENT_IMPACT.get(), 2.1F, 0.78F);
                    collectRadialDamage(level, player, state, FIRST_IMPACT_RADIUS, FIRST_IMPACT_DAMAGE);
                }
                if (state.ticks == 8) {
                    play(level, impact, ModSounds.COSMIC_EXPLOSION.get(), 2.65F, 0.66F);
                    collectRadialDamage(level, player, state, MAJOR_BLAST_RADIUS, MAJOR_BLAST_DAMAGE);
                }
                if (state.ticks == 23) {
                    play(level, impact, ModSounds.SHOCKWAVE.get(), 2.0F, 0.84F);
                    collectRadialDamage(level, player, state, SHOCKWAVE_RADIUS, SHOCKWAVE_DAMAGE);
                }
                // The four phase budgets are committed as one hit per target after the
                // final wave has reached them. This avoids hurt-resistance and double-hit bugs.
                if (state.ticks == 40) applyAccumulatedDamage(level, player, state);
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

    private static void collectBeamDamage(ServerLevel level, ServerPlayer owner, State state) {
        Vec3 start = beamStart(state);
        Vec3 end = start.add(state.forward.scale(BEAM_LENGTH));
        // Query only the beam corridor instead of scanning a large cube around its origin.
        AABB broadPhase = new AABB(start, end).inflate(BEAM_HALF_WIDTH + 2.0,
                BEAM_HALF_HEIGHT + 2.0, BEAM_HALF_WIDTH + 2.0);

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, broadPhase,
                e -> isValidTarget(e, owner))) {
            Vec3 targetCenter = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            Vec3 offset = targetCenter.subtract(start);
            double along = offset.dot(state.forward);
            if (along < 0.0 || along > BEAM_LENGTH) continue;

            Vec3 lateralVector = offset.subtract(state.forward.scale(along));
            if (lateralVector.length() > BEAM_HALF_WIDTH || Math.abs(offset.y) > BEAM_HALF_HEIGHT) continue;

            queueDamage(state, target, BEAM_DAMAGE);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 1, false, true, true));
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 90, 0, false, false, false));
            target.setDeltaMovement(target.getDeltaMovement().add(state.forward.scale(1.35).add(0.0, 0.42, 0.0)));
            target.hurtMarked = true;
        }
    }

    private static void collectRadialDamage(ServerLevel level, ServerPlayer owner, State state,
                                            double radius, float damage) {
        Vec3 impact = beamStart(state).add(state.forward.scale(BEAM_LENGTH));
        AABB area = new AABB(impact, impact).inflate(radius + 1.0);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area,
                e -> isValidTarget(e, owner))) {
            Vec3 center = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            double distance = center.distanceTo(impact);
            if (distance > radius) continue;
            float falloff = (float) (1.0 - 0.18 * (distance / radius));
            queueDamage(state, target, damage * Math.max(0.82F, falloff));

            // Visual/gameplay response begins with the wave; damage itself remains queued
            // until the final wave so each entity receives only one hurt() call.
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false, false));
            target.hurtMarked = true;
        }
    }

    private static boolean isValidTarget(LivingEntity target, ServerPlayer owner) {
        return target.isAlive() && target != owner && !target.isAlliedTo(owner);
    }

    private static void queueDamage(State state, LivingEntity target, float amount) {
        if (state.damageCommitted || amount <= 0.0F || !Float.isFinite(amount)) return;
        UUID id = target.getUUID();
        PendingDamage old = state.pendingDamage.get(id);
        float previous = old == null ? 0.0F : old.amount;
        float total = Math.min(MAX_TOTAL_DAMAGE, previous + amount);
        state.pendingDamage.put(id, new PendingDamage(target, total));
    }

    /** Applies each target's accumulated four-phase budget exactly once. */
    private static void applyAccumulatedDamage(ServerLevel level, ServerPlayer owner, State state) {
        if (state.damageCommitted) return;
        state.damageCommitted = true;
        Vec3 impact = beamStart(state).add(state.forward.scale(BEAM_LENGTH));

        for (PendingDamage pending : state.pendingDamage.values()) {
            LivingEntity target = pending.target;
            if (!target.isAlive() || target.isRemoved() || target.level() != level
                    || !isValidTarget(target, owner)) continue;

            float finalDamage = Math.min(MAX_TOTAL_DAMAGE, Math.max(0.0F, pending.amount));
            if (finalDamage <= 0.0F) continue;
            if (target.hurt(level.damageSources().indirectMagic(owner, owner), finalDamage)) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 90, 1, false, true, true));
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false, false));

                Vec3 away = target.position().subtract(impact);
                away = new Vec3(away.x, 0.0, away.z);
                if (away.lengthSqr() < 0.0001) away = state.forward;
                else away = away.normalize();
                double force = 3.1 + Math.min(1.8, finalDamage / 250.0);
                target.setDeltaMovement(target.getDeltaMovement().add(away.scale(force).add(0.0, 2.0, 0.0)));
                target.hurtMarked = true;
            }
        }
        state.pendingDamage.clear();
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
