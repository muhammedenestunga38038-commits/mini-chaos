package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.UltimateFxPacket;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.registry.ModSounds;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server-authoritative, non-beam dragon roar attack: three pressure fronts and a final rupture. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EclipseHowlManager {
    public static final int INHALE = 6;
    public static final int FIRST_WAVE = 7;
    public static final int SECOND_WAVE = 8;
    public static final int FINAL_RUPTURE = 9;

    private static final int INHALE_TICKS = 52;
    private static final int FIRST_WAVE_TICKS = 30;
    private static final int SECOND_WAVE_TICKS = 34;
    private static final int FINAL_TICKS = 76;
    private static final int FINAL_WAVE_TRAVEL_TICKS = 48;

    private static final double FIRST_REACH = 18.0D;
    private static final double SECOND_REACH = 30.0D;
    private static final double FINAL_REACH = 42.0D;
    private static final float FIRST_DAMAGE = 35.0F;
    private static final float SECOND_DAMAGE = 45.0F;
    private static final float FINAL_DAMAGE = 80.0F;
    private static final float MAX_DAMAGE = FIRST_DAMAGE + SECOND_DAMAGE + FINAL_DAMAGE;
    private static final int MAX_TRACKED_TARGETS = 256;

    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();

    private static final class DamageBudget {
        final LivingEntity target;
        float amount;
        DamageBudget(LivingEntity target) { this.target = target; }
    }

    private static final class State {
        int stage = INHALE;
        int ticks;
        int elapsed;
        final Vec3 lockedPosition;
        final float lockedYaw;
        final float lockedPitch;
        final Vec3 forward;
        final Vec3 mouthOrigin;
        final double groundY;
        final ResourceKey<Level> dimension;
        final Map<UUID, DamageBudget> damage = new HashMap<>();
        // A target can be hit once by each distinct pressure front, but never repeatedly
        // while the same expanding front is crossing its bounding box.
        final Set<UUID> firstWaveHits = new HashSet<>();
        final Set<UUID> secondWaveHits = new HashSet<>();
        final Set<UUID> finalWaveHits = new HashSet<>();
        boolean damageApplied;

        State(ServerPlayer player) {
            lockedPosition = player.position();
            lockedYaw = player.getYRot();
            lockedPitch = player.getXRot();
            double yaw = Math.toRadians(lockedYaw);
            forward = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw)).normalize();
            // The dragon's mouth is behind the player; the roar travels forward past them.
            mouthOrigin = lockedPosition.subtract(forward.scale(5.0D)).add(0.0D, 1.55D, 0.0D);
            groundY = lockedPosition.y;
            dimension = player.level().dimension();
        }
    }

    public static boolean isActive(UUID playerId) { return ACTIVE.containsKey(playerId); }

    public static boolean begin(ServerPlayer player) {
        UUID id = player.getUUID();
        if (ACTIVE.containsKey(id) || !player.getMainHandItem().is(ModItems.CHAOS_ORB.get())
                || UltimateManager.isActive(id) || MeteorRainManager.isActive(id)) return false;

        State state = new State(player);
        ACTIVE.put(id, state);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("§5✦ ECLIPSE HOWL — VOID INHALE"), true);
        play((ServerLevel) player.level(), state.mouthOrigin, ModSounds.ECLIPSE_HOWL_INHALE.get(), 1.7F, 0.72F);
        sync(player, state, INHALE);
        return true;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide
                || !(event.player instanceof ServerPlayer player)) return;
        tick(player);
    }

    public static void tick(ServerPlayer player) {
        State state = ACTIVE.get(player.getUUID());
        if (state == null) return;
        if (!player.isAlive() || player.isRemoved() || !player.level().dimension().equals(state.dimension)
                || (state.stage == INHALE && !player.getMainHandItem().is(ModItems.CHAOS_ORB.get()))) {
            cancel(player, state);
            return;
        }

        // Keep the caster planted while the three pressure fronts pass through the arena.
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
            case INHALE -> {
                if (state.ticks == 18) play(level, state.mouthOrigin, ModSounds.DRAGON_ROAR.get(), 1.25F, 0.68F);
                if (state.ticks == 38) play(level, state.mouthOrigin, ModSounds.ECLIPSE_HOWL_PEAK.get(), 1.55F, 0.74F);
                if (state.ticks >= INHALE_TICKS) transition(player, state, FIRST_WAVE);
            }
            case FIRST_WAVE -> {
                if (state.ticks == 1) play(level, state.mouthOrigin, ModSounds.ECLIPSE_HOWL_FIRST.get(), 2.25F, 0.92F);
                double previousFront = FIRST_REACH * (state.ticks - 1) / (double) FIRST_WAVE_TICKS;
                double currentFront = FIRST_REACH * Math.min(1.0D, state.ticks / (double) FIRST_WAVE_TICKS);
                collectWaveBand(level, player, state, previousFront, currentFront,
                        0.0D, FIRST_REACH, 2.8D, 7.0D, FIRST_DAMAGE, state.firstWaveHits);
                if (state.ticks >= FIRST_WAVE_TICKS) transition(player, state, SECOND_WAVE);
            }
            case SECOND_WAVE -> {
                if (state.ticks == 1) play(level, state.mouthOrigin, ModSounds.ECLIPSE_HOWL_SECOND.get(), 2.65F, 0.78F);
                double previousFront = FIRST_REACH + (SECOND_REACH - FIRST_REACH)
                        * (state.ticks - 1) / (double) SECOND_WAVE_TICKS;
                double currentFront = FIRST_REACH + (SECOND_REACH - FIRST_REACH)
                        * Math.min(1.0D, state.ticks / (double) SECOND_WAVE_TICKS);
                collectWaveBand(level, player, state, previousFront, currentFront,
                        FIRST_REACH, SECOND_REACH, 7.0D, 11.0D, SECOND_DAMAGE, state.secondWaveHits);
                if (state.ticks >= SECOND_WAVE_TICKS) transition(player, state, FINAL_RUPTURE);
            }
            case FINAL_RUPTURE -> {
                if (state.ticks == 1) play(level, state.mouthOrigin, ModSounds.ECLIPSE_HOWL_FINAL.get(), 3.0F, 0.66F);
                double previousFront = SECOND_REACH + (FINAL_REACH - SECOND_REACH)
                        * Math.min(1.0D, (state.ticks - 1) / (double) FINAL_WAVE_TRAVEL_TICKS);
                double currentFront = SECOND_REACH + (FINAL_REACH - SECOND_REACH)
                        * Math.min(1.0D, state.ticks / (double) FINAL_WAVE_TRAVEL_TICKS);
                collectWaveBand(level, player, state, previousFront, currentFront,
                        SECOND_REACH, FINAL_REACH, 11.0D, 15.0D, FINAL_DAMAGE, state.finalWaveHits);
                if (state.ticks == 38) play(level, state.mouthOrigin, ModSounds.SHOCKWAVE.get(), 2.15F, 0.58F);
                if (state.ticks == 54) applyDamage(level, player, state);
                if (state.ticks >= FINAL_TICKS) {
                    ACTIVE.remove(player.getUUID());
                    sync(player, state, -1);
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal("§5✦ ECLIPSE HOWL COMPLETE"), true);
                }
            }
            default -> cancel(player, state);
        }
    }

    /**
     * Tests only the thin band crossed by the expanding pressure front this tick.
     * Gameplay collision therefore follows the visible travelling ring instead of
     * damaging the whole corridor as soon as the wave starts.
     */
    private static void collectWaveBand(ServerLevel level, ServerPlayer owner, State state,
                                        double previousFront, double currentFront,
                                        double sectionStart, double sectionEnd,
                                        double startWidth, double endWidth, float damage,
                                        Set<UUID> hitThisWave) {
        if (currentFront <= previousFront) return;
        Vec3 start = state.mouthOrigin;
        // Query only around the moving front, not the entire 42-block corridor every tick.
        // This keeps entity lookup cost small when several players use the attack nearby.
        double queryStartDistance = Math.max(sectionStart, previousFront - 1.0D);
        double queryEndDistance = Math.min(sectionEnd, currentFront + 1.0D);
        Vec3 queryStart = start.add(state.forward.scale(queryStartDistance));
        Vec3 queryEnd = start.add(state.forward.scale(queryEndDistance));
        AABB search = new AABB(queryStart, queryEnd).inflate(endWidth + 1.0D, 6.0D, endWidth + 1.0D);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, search,
                entity -> entity.isAlive() && entity != owner && !entity.isAlliedTo(owner))) {
            UUID targetId = target.getUUID();
            if (hitThisWave.contains(targetId)) continue;
            if (!state.damage.containsKey(targetId) && state.damage.size() >= MAX_TRACKED_TARGETS) continue;

            Vec3 center = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            Vec3 offset = center.subtract(start);
            double along = offset.dot(state.forward);
            double edgeTolerance = Math.max(0.58D, target.getBbWidth() * 0.62D);
            if (along < Math.max(sectionStart, previousFront - edgeTolerance)
                    || along > Math.min(sectionEnd, currentFront + edgeTolerance)) continue;
            double lateral = offset.subtract(state.forward.scale(along)).length();
            double sectionProgress = (along - sectionStart) / Math.max(0.001D, sectionEnd - sectionStart);
            double allowedWidth = startWidth + (endWidth - startWidth)
                    * Math.max(0.0D, Math.min(1.0D, sectionProgress));
            if (lateral > allowedWidth + target.getBbWidth() * 0.5D || Math.abs(offset.y) > 6.0D) continue;

            hitThisWave.add(targetId);
            DamageBudget budget = state.damage.computeIfAbsent(targetId, ignored -> new DamageBudget(target));
            budget.amount = Math.min(MAX_DAMAGE, budget.amount + damage);
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, true, true));
        }
    }

    private static void applyDamage(ServerLevel level, ServerPlayer owner, State state) {
        if (state.damageApplied) return;
        state.damageApplied = true;
        for (DamageBudget budget : state.damage.values()) {
            LivingEntity target = budget.target;
            if (!target.isAlive() || target.isRemoved() || target.level() != level || target == owner
                    || target.isAlliedTo(owner)) continue;
            float finalDamage = Math.min(MAX_DAMAGE, Math.max(0.0F, budget.amount));
            if (finalDamage <= 0.0F) continue;
            if (target.hurt(level.damageSources().indirectMagic(owner, owner), finalDamage)) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2, false, true, true));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 1, false, true, true));
                Vec3 away = target.position().subtract(state.mouthOrigin);
                away = new Vec3(away.x, 0.0D, away.z);
                if (away.lengthSqr() < 1.0E-5D) away = state.forward;
                else away = away.normalize();
                target.setDeltaMovement(target.getDeltaMovement().add(away.scale(4.2D).add(0.0D, 2.35D, 0.0D)));
                target.hurtMarked = true;
            }
        }
        state.damage.clear();
    }

    private static void transition(ServerPlayer player, State state, int nextStage) {
        state.stage = nextStage;
        state.ticks = 0;
        sync(player, state, nextStage);
    }

    private static void cancel(ServerPlayer player, State state) {
        ACTIVE.remove(player.getUUID());
        sync(player, state, -1);
    }

    private static void sync(ServerPlayer player, State state, int stage) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new UltimateFxPacket(player.getId(), stage,
                        state.lockedPosition.x, state.lockedPosition.y, state.lockedPosition.z,
                        state.groundY, state.lockedYaw, state.elapsed));
    }

    private static void play(ServerLevel level, Vec3 pos, net.minecraft.sounds.SoundEvent sound,
                             float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = ACTIVE.remove(player.getUUID());
            if (state != null) sync(player, state, -1);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = ACTIVE.remove(player.getUUID());
            if (state != null) sync(player, state, -1);
        } else {
            ACTIVE.remove(event.getEntity().getUUID());
        }
    }

    private EclipseHowlManager() {}
}
