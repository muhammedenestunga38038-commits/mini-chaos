package com.example.minichaos.ultimate;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.ability.AbilityDamage;
import com.example.minichaos.ability.AbilityTargeting;
import com.example.minichaos.ability.Activations;
import com.example.minichaos.ability.TengaiTimeline;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.TengaiFxPacket;
import com.example.minichaos.registry.MiniChaosConfig;
import com.example.minichaos.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server authority for the meteor: target, one damage instant and a budgeted crater. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TengaiShinseiManager {
    public static final double DAMAGE_RADIUS = 34.0D;
    private static final double MIN_DISTANCE = 40.0D; // keeps the caster outside the crater
    private static final int BLOCKS_PER_TICK = 4000;
    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();

    private static final class State {
        final int activation = Activations.next();
        ServerLevel level;
        Vec3 target;
        float yaw;
        int elapsed;
        int radius;
        int cursor;
        List<int[]> columns; // {dx, dz, distance*16} sorted outward
        boolean damaged;
    }

    public static boolean isActive(UUID id) {
        return ACTIVE.containsKey(id);
    }

    public static boolean begin(ServerPlayer player) {
        if (ACTIVE.containsKey(player.getUUID())) return false;
        ServerLevel level = (ServerLevel) player.level();
        double yaw = Math.toRadians(player.getYRot());
        Vec3 flat = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
        HitResult hit = player.pick(128.0D, 1.0F, false);
        Vec3 aim = hit.getType() == HitResult.Type.MISS ? player.position().add(flat.scale(56.0D)) : hit.getLocation();
        Vec3 away = new Vec3(aim.x - player.getX(), 0.0D, aim.z - player.getZ());
        if (away.length() < MIN_DISTANCE) {
            aim = player.position().add((away.lengthSqr() < 1.0D ? flat : away.normalize()).scale(MIN_DISTANCE));
        }
        BlockPos column = BlockPos.containing(aim);
        if (!level.hasChunkAt(column)) return false;
        State state = new State();
        state.level = level;
        state.target = new Vec3(aim.x,
                level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()), aim.z);
        state.yaw = player.getYRot();
        ACTIVE.put(player.getUUID(), state);
        sound(state, ModSounds.TENGAI_OMEN.get(), 4.0F, 1.0F);
        sync(player, state, false);
        return true;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        State state = ACTIVE.get(player.getUUID());
        if (state == null) return;
        if (!player.isAlive() || player.level() != state.level) {
            finish(player, state);
            return;
        }
        state.elapsed++;
        if (state.elapsed == TengaiTimeline.REVEAL) sound(state, ModSounds.TENGAI_REVEAL.get(), 6.0F, 1.0F);
        if (state.elapsed == TengaiTimeline.DESCENT) sound(state, ModSounds.TENGAI_DESCENT.get(), 6.0F, 1.0F);
        if (state.elapsed == TengaiTimeline.IMPACT) {
            sound(state, ModSounds.TENGAI_IMPACT.get(), 8.0F, 1.0F);
            impactDamage(player, state);
            prepareCrater(state);
        }
        if (state.elapsed == TengaiTimeline.AFTERMATH) sound(state, ModSounds.TENGAI_AFTERMATH.get(), 4.0F, 1.0F);
        if (state.elapsed > TengaiTimeline.IMPACT) carve(player, state);
        // The crater finishes even if it outlasts the visuals on a slow server.
        boolean craterDone = state.columns == null || state.cursor >= state.columns.size();
        if (state.elapsed >= TengaiTimeline.TOTAL && craterDone) {
            finish(player, state);
            return;
        }
        if (state.elapsed % 5 == 0 || state.elapsed == TengaiTimeline.IMPACT) sync(player, state, false);
    }

    /** Exactly one hit per target, on the impact tick. */
    private static void impactDamage(ServerPlayer owner, State state) {
        if (state.damaged) return;
        state.damaged = true;
        float damage = MiniChaosConfig.TENGAI_DAMAGE.get().floatValue();
        AABB area = new AABB(state.target, state.target).inflate(DAMAGE_RADIUS);
        for (LivingEntity target : state.level.getEntitiesOfClass(LivingEntity.class, area,
                e -> AbilityTargeting.canDamage(owner, e))) {
            if (target.getBoundingBox().getCenter().distanceTo(state.target) > DAMAGE_RADIUS) continue;
            AbilityDamage.hurt(state.level, owner, target, damage);
        }
    }

    private static void prepareCrater(State state) {
        state.radius = MiniChaosConfig.TENGAI_CRATER_RADIUS.get();
        state.columns = new ArrayList<>();
        for (int x = -state.radius; x <= state.radius; x++) {
            for (int z = -state.radius; z <= state.radius; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= state.radius) state.columns.add(new int[]{x, z, (int) (d * 16)});
            }
        }
        state.columns.sort(Comparator.comparingInt(c -> c[2]));
    }

    /** Bowl-shaped crater, opening outward with the shockwave (2 blocks per tick). */
    private static void carve(ServerPlayer owner, State state) {
        if (state.columns == null) return;
        ServerLevel level = state.level;
        BlockPos centre = BlockPos.containing(state.target);
        double front = (state.elapsed - TengaiTimeline.IMPACT) * 2.0D;
        int budget = BLOCKS_PER_TICK;
        long deadline = System.nanoTime() + 9_000_000L; // never more than 9 ms of a server tick
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        while (budget > 0 && state.cursor < state.columns.size() && System.nanoTime() < deadline) {
            int[] column = state.columns.get(state.cursor);
            double distance = column[2] / 16.0D;
            if (distance > front) return;
            state.cursor++;
            double k = distance / state.radius;
            int depth = (int) Math.round(state.radius * 0.45D * (1.0D - k * k));
            int x = centre.getX() + column[0], z = centre.getZ() + column[1];
            pos.set(x, centre.getY(), z);
            if (depth <= 0 || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) continue;
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            int bottom = Math.max(level.getMinBuildHeight(), centre.getY() - depth);
            for (int y = Math.min(top, centre.getY() + state.radius); y >= bottom; y--) {
                pos.set(x, y, z);
                BlockState block = level.getBlockState(pos);
                budget--;
                if (block.isAir()) continue;
                if (block.hasBlockEntity() || block.getDestroySpeed(level, pos) < 0.0F
                        || !level.mayInteract(owner, pos)) break;
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void sound(State state, SoundEvent sound, float volume, float pitch) {
        state.level.playSound(null, state.target.x, state.target.y + 4, state.target.z, sound, SoundSource.PLAYERS,
                volume, pitch);
    }

    private static void sync(ServerPlayer owner, State state, boolean stop) {
        TengaiFxPacket packet = new TengaiFxPacket(owner.getId(), state.target.x, state.target.y, state.target.z,
                state.yaw, state.elapsed, state.activation, stop);
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> owner), packet);
        for (ServerPlayer viewer : state.level.players()) {
            if (viewer != owner && viewer.position().distanceToSqr(state.target) < 320.0D * 320.0D) {
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), packet);
            }
        }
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

    private TengaiShinseiManager() {}
}
