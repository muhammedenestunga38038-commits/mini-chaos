package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.ability.AbilityDamage;
import com.example.minichaos.ability.AbilitySelectionManager;
import com.example.minichaos.ability.AbilityTargeting;
import com.example.minichaos.ability.Activations;
import com.example.minichaos.ability.PhoenixTimeline;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.PhoenixFxPacket;
import com.example.minichaos.registry.MiniChaosConfig;
import com.example.minichaos.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server authority for the fifth ability: a stance, a burning dash and one landing burst. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PhoenixManager {
    private static final double PATH_RADIUS = 3.5D, BURST_RADIUS = 9.0D;
    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();

    private static final class State {
        final int activation = Activations.next();
        final Set<UUID> cut = new HashSet<>();
        ServerLevel level;
        Vec3 start, end, direction;
        float yaw;
        int elapsed;
        boolean blocked;
    }

    public static boolean isActive(UUID id) {
        return ACTIVE.containsKey(id);
    }

    public static boolean begin(ServerPlayer player) {
        if (ACTIVE.containsKey(player.getUUID()) || player.isPassenger()) return false;
        State state = new State();
        state.level = (ServerLevel) player.level();
        state.yaw = player.getYRot();
        double yaw = Math.toRadians(state.yaw);
        state.direction = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
        state.start = player.position();
        state.end = state.start;
        ACTIVE.put(player.getUUID(), state);
        sound(state, state.start, ModSounds.UBW_PORTAL_OPEN.get(), 1.0F, 0.7F);
        sync(player, state, false);
        return true;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        State state = ACTIVE.get(player.getUUID());
        if (state == null) return;
        if (!player.isAlive() || player.level() != state.level || !AbilitySelectionManager.isHoldingGlove(player)) {
            finish(player, state);
            return;
        }
        state.elapsed++;
        if (state.elapsed == PhoenixTimeline.STANCE) sound(state, player.position(), ModSounds.TENGAI_DESCENT.get(), 0.7F, 1.5F);
        if (state.elapsed < PhoenixTimeline.CHARGE) {
            hold(player, state.end);
        } else if (state.elapsed <= PhoenixTimeline.SLAM) {
            dash(player, state);
        }
        if (state.elapsed == PhoenixTimeline.CHARGE) sound(state, player.position(), ModSounds.HOLLOW_FIRE.get(), 1.4F, 0.75F);
        if (state.elapsed == PhoenixTimeline.SLAM) {
            sound(state, state.end, ModSounds.TENGAI_IMPACT.get(), 1.6F, 1.35F);
            strike(player, state, state.end, BURST_RADIUS, 0.6F, new HashSet<>());
        }
        if (state.elapsed >= PhoenixTimeline.TOTAL) {
            finish(player, state);
            return;
        }
        if (state.elapsed % 5 == 0 || (state.elapsed >= PhoenixTimeline.CHARGE && state.elapsed <= PhoenixTimeline.SLAM)) {
            sync(player, state, false);
        }
    }

    private static void hold(ServerPlayer player, Vec3 at) {
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        if (player.position().distanceToSqr(at) > 0.04D) player.teleportTo(at.x, at.y, at.z);
    }

    /** Accelerating dash that steps up single blocks and stops at walls; nothing is destroyed. */
    private static void dash(ServerPlayer player, State state) {
        float k = (state.elapsed - PhoenixTimeline.CHARGE) / (float) (PhoenixTimeline.SLAM - PhoenixTimeline.CHARGE);
        Vec3 from = state.end;
        if (!state.blocked) {
            Vec3 aim = state.start.add(state.direction.scale(PhoenixTimeline.RANGE * k * k));
            Vec3 next = new Vec3(aim.x, from.y, aim.z);
            AABB box = player.getBoundingBox().move(next.subtract(player.position()));
            if (!state.level.noCollision(player, box)) {
                if (state.level.noCollision(player, box.move(0.0D, 1.05D, 0.0D))) next = next.add(0.0D, 1.05D, 0.0D);
                else {
                    state.blocked = true;
                    next = from;
                }
            }
            state.end = next;
        }
        player.teleportTo(state.end.x, state.end.y, state.end.z);
        player.fallDistance = 0.0F;
        Vec3 middle = from.add(state.end).scale(0.5D);
        strike(player, state, middle, PATH_RADIUS + from.distanceTo(state.end) * 0.5D, 0.4F, state.cut);
    }

    /** Each target is hit at most once per part (path 40 %, landing burst 60 %). */
    private static void strike(ServerPlayer owner, State state, Vec3 centre, double radius, float share, Set<UUID> done) {
        float damage = MiniChaosConfig.PHOENIX_DAMAGE.get().floatValue() * share;
        AABB area = new AABB(centre, centre).inflate(radius, radius, radius).expandTowards(0.0D, 1.0D, 0.0D);
        for (LivingEntity target : state.level.getEntitiesOfClass(LivingEntity.class, area,
                e -> AbilityTargeting.canDamage(owner, e))) {
            if (target.getBoundingBox().getCenter().distanceTo(centre.add(0.0D, 1.0D, 0.0D)) > radius + 1.0D
                    || !done.add(target.getUUID())) continue;
            if (AbilityDamage.hurt(state.level, owner, target, damage)) target.setSecondsOnFire(5);
        }
    }

    private static void sound(State state, Vec3 at, SoundEvent sound, float volume, float pitch) {
        state.level.playSound(null, at.x, at.y + 1.0D, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static void sync(ServerPlayer owner, State state, boolean stop) {
        PhoenixFxPacket packet = new PhoenixFxPacket(owner.getId(), state.start.x, state.start.y, state.start.z,
                state.end.x, state.end.y, state.end.z, state.yaw, state.elapsed, state.activation, stop);
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> owner), packet);
    }

    private static void finish(ServerPlayer player, State state) {
        ACTIVE.remove(player.getUUID());
        sync(player, state, true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = ACTIVE.get(player.getUUID());
            if (state != null) finish(player, state);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        ACTIVE.clear();
    }

    private PhoenixManager() {}
}
