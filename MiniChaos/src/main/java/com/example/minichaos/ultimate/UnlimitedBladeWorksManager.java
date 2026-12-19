package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.ability.AbilityDamage;
import com.example.minichaos.ability.AbilityTargeting;
import com.example.minichaos.registry.MiniChaosConfig;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.UnlimitedBladeWorksFxPacket;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server-authoritative Reality Marble lifetime and timed field-pulse damage. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class UnlimitedBladeWorksManager {
    public static final int TOTAL_TICKS = 600;       // 30 seconds
    public static final int OPENING_TICKS = 116;    // 5.8 seconds
    public static final int CLOSING_START = 520;   // 4 seconds of controlled dissolution
    // Four server-side resonance waves make the Reality Marble a playable ultimate.
    private static final int[] FIELD_PULSE_TICKS = {176, 276, 376, 476};

    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();

    private static final class State {
        final Vec3 origin;
        final float yaw;
        final float pitch;
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
        final Set<Integer> resonatedPylons = new HashSet<>();
        int elapsed;
        int nextDamagePulse;

        State(ServerPlayer player) {
            this.origin = player.position();
            this.yaw = player.getYRot();
            this.pitch = player.getXRot();
            this.dimension = player.level().dimension();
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

        // Deliberately do not pin position or rotation: the player can freely explore the field.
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

        // Each pulse is a non-projectile spatial resonance emitted by the Reality Marble.
        // It affects several nearby eligible entities around the field anchor, respects teams
        // and the server PvP rule, and is resolved once per pulse on the authoritative server.
        if (state.nextDamagePulse < FIELD_PULSE_TICKS.length
                && state.elapsed >= FIELD_PULSE_TICKS[state.nextDamagePulse]) {
            applyFieldPulse(level, player, state);
            state.nextDamagePulse++;
        }

        // Walking close to one of the four fixed resonance pylons activates its
        // one-shot ambient chime. No blocks are changed and no combat effect is applied.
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


    private static void applyFieldPulse(ServerLevel level, ServerPlayer owner, State state) {
        // Resonance expands from the Reality Marble's fixed activation anchor, matching
        // the expanding ground ring rendered for every tracking client.
        Vec3 center = state.origin.add(0.0D, 1.0D, 0.0D);
        double radius = MiniChaosConfig.UBW_PULSE_RADIUS.get();
        AABB bounds = new AABB(center, center).inflate(radius);
        float damage = MiniChaosConfig.UBW_DAMAGE.get().floatValue();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, bounds,
                entity -> AbilityTargeting.canDamage(owner, entity))) {
            Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            if (targetCenter.distanceToSqr(center) > radius * radius) continue;
            if (!AbilityDamage.hurt(level, owner, target, damage)) continue;
            Vec3 away = target.position().subtract(center);
            if (away.lengthSqr() < 1.0E-6D) away = new Vec3(0.0D, 0.0D, 1.0D);
            target.setDeltaMovement(target.getDeltaMovement().add(away.normalize().scale(0.38D))
                    .add(0.0D, 0.16D, 0.0D));
            target.hurtMarked = true;
        }
        play(level, center, ModSounds.UBW_GEAR_RESONANCE.get(), 0.82F, 0.76F);
    }

    private static void sync(ServerPlayer player, State state, boolean stop) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new UnlimitedBladeWorksFxPacket(player.getId(), state.origin.x, state.origin.y, state.origin.z,
                        state.yaw, state.pitch, state.elapsed, stop));
    }

    private static void finish(ServerPlayer player, State state) {
        if (ACTIVE.remove(player.getUUID(), state)) sync(player, state, true);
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
        // Notify clients in the old dimension too; the caster has already transferred.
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
