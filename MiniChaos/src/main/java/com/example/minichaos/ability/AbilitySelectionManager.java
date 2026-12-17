package com.example.minichaos.ability;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.AbilityMenuStatePacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.ultimate.MeteorRainManager;
import com.example.minichaos.ultimate.UltimateManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** All ability selection, activation and custom cooldown decisions are server-authoritative. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AbilitySelectionManager {
    public static final int METEOR_RAIN = 0;
    public static final int SPEED = 1;
    public static final int JUMP = 2;
    public static final int LEVITATION = 3;
    public static final int MAGIC_BURST = 4;
    public static final int FIREWORKS = 5;
    public static final int CELESTIAL_JUDGMENT = 6;
    public static final int ABILITY_COUNT = 7;

    private static final int[] COOLDOWN_TICKS = {600, 60, 60, 60, 60, 60, 900};
    private static final Map<UUID, Integer> SELECTED = new ConcurrentHashMap<>();
    private static final Map<UUID, long[]> COOLDOWNS = new ConcurrentHashMap<>();

    public static boolean isHoldingOrb(ServerPlayer player) {
        return player.getMainHandItem().is(ModItems.CHAOS_ORB.get());
    }

    public static void requestState(ServerPlayer player) {
        if (isHoldingOrb(player)) sendState(player);
    }

    public static void select(ServerPlayer player, int abilityId) {
        if (!isHoldingOrb(player) || abilityId < -1 || abilityId >= ABILITY_COUNT) return;
        if (abilityId == -1) {
            SELECTED.remove(player.getUUID());
        } else {
            SELECTED.put(player.getUUID(), abilityId);
            player.displayClientMessage(Component.translatable(nameMessageKey(abilityId))
                    .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
        sendState(player);
    }

    public static void activateSelected(ServerPlayer player) {
        if (!isHoldingOrb(player)) {
            clearSelection(player);
            return;
        }
        Integer selected = SELECTED.remove(player.getUUID());
        if (selected == null || selected < 0 || selected >= ABILITY_COUNT) {
            sendState(player);
            return;
        }

        if (selected == CELESTIAL_JUDGMENT) {
            if (player.getCooldowns().isOnCooldown(ModItems.CHAOS_ORB.get())) {
                player.displayClientMessage(Component.translatable("message.mini_chaos.ability.cooldown"), true);
            } else {
                UltimateManager.begin(player);
            }
            sendState(player);
            return;
        }

        long now = player.level().getGameTime();
        long[] readyAt = COOLDOWNS.computeIfAbsent(player.getUUID(), ignored -> new long[ABILITY_COUNT]);
        long remaining = readyAt[selected] - now;
        if (remaining > 0) {
            player.displayClientMessage(Component.translatable("message.mini_chaos.ability.cooldown_seconds",
                    (remaining + 19) / 20), true);
            sendState(player);
            return;
        }

        boolean activated = switch (selected) {
            case METEOR_RAIN -> MeteorRainManager.start(player);
            case SPEED -> { applySpeed(player); yield true; }
            case JUMP -> { applyJump(player); yield true; }
            case LEVITATION -> { applyLevitation(player); yield true; }
            case MAGIC_BURST -> { applyMagicBurst(player); yield true; }
            case FIREWORKS -> { applyFireworks(player); yield true; }
            default -> false;
        };
        if (activated) readyAt[selected] = now + COOLDOWN_TICKS[selected];
        sendState(player);
    }

    private static String nameMessageKey(int id) {
        return "message.mini_chaos.ability.selected." + switch (id) {
            case METEOR_RAIN -> "meteor";
            case SPEED -> "speed";
            case JUMP -> "jump";
            case LEVITATION -> "levitation";
            case MAGIC_BURST -> "magic";
            case FIREWORKS -> "fireworks";
            default -> "celestial";
        };
    }

    private static void sendState(ServerPlayer player) {
        int[] remaining = new int[ABILITY_COUNT];
        long now = player.level().getGameTime();
        long[] readyAt = COOLDOWNS.get(player.getUUID());
        if (readyAt != null) {
            for (int i = 0; i < ABILITY_COUNT - 1; i++) {
                remaining[i] = (int) Math.max(0, Math.min(Integer.MAX_VALUE, readyAt[i] - now));
            }
        }
        if (player.getCooldowns().isOnCooldown(ModItems.CHAOS_ORB.get())) {
            remaining[CELESTIAL_JUDGMENT] = Math.round(
                    player.getCooldowns().getCooldownPercent(ModItems.CHAOS_ORB.get(), 0.0F) * COOLDOWN_TICKS[CELESTIAL_JUDGMENT]);
        }
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new AbilityMenuStatePacket(SELECTED.getOrDefault(player.getUUID(), -1), remaining));
    }

    private static void clearSelection(ServerPlayer player) {
        if (SELECTED.remove(player.getUUID()) != null) sendState(player);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide
                || !(event.player instanceof ServerPlayer player)) return;
        if (SELECTED.containsKey(player.getUUID()) && !isHoldingOrb(player)) clearSelection(player);
        MeteorRainManager.tick(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        SELECTED.remove(id);
        COOLDOWNS.remove(id);
        MeteorRainManager.clear(id);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        UUID id = event.getEntity().getUUID();
        SELECTED.remove(id);
        MeteorRainManager.clear(id);
    }

    private static void applySpeed(Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0));
        announce(player, "speed");
        burst((ServerLevel) player.level(), player, ParticleTypes.ELECTRIC_SPARK, 18, 0.8);
    }

    private static void applyJump(Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.JUMP, 200, 0));
        announce(player, "jump");
        burst((ServerLevel) player.level(), player, ParticleTypes.HAPPY_VILLAGER, 18, 0.8);
    }

    private static void applyLevitation(Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 60, 0));
        announce(player, "levitation");
        burst((ServerLevel) player.level(), player, ParticleTypes.PORTAL, 24, 1.0);
    }

    private static void applyMagicBurst(Player player) {
        ServerLevel level = (ServerLevel) player.level();
        Vec3 pos = player.position().add(0, 0.9, 0);
        level.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y, pos.z, 65, 1.15, 0.9, 1.15, 0.35);
        level.sendParticles(ParticleTypes.WITCH, pos.x, pos.y, pos.z, 35, 0.9, 0.75, 0.9, 0.08);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 18, 0.7, 0.7, 0.7, 0.025);
        announce(player, "magic_burst");
    }

    private static void applyFireworks(Player player) {
        ServerLevel level = (ServerLevel) player.level();
        Vec3 center = player.position().add(0, 0.8, 0);
        for (int ring = 0; ring < 3; ring++) {
            double radius = 0.65 + ring * 0.45;
            for (int i = 0; i < 12; i++) {
                double angle = (Math.PI * 2.0 * i) / 12.0 + ring * 0.22;
                double x = center.x + Math.cos(angle) * radius;
                double z = center.z + Math.sin(angle) * radius;
                double y = center.y + 0.35 * Math.sin(angle * 2.0) + ring * 0.25;
                level.sendParticles(ParticleTypes.FIREWORK, x, y, z, 3, 0.08, 0.08, 0.08, 0.02);
                level.sendParticles(ParticleTypes.END_ROD, x, y, z, 1, 0.03, 0.03, 0.03, 0.01);
            }
        }
        announce(player, "fireworks");
    }

    private static void announce(Player player, String key) {
        player.displayClientMessage(Component.translatable("message.mini_chaos.ability." + key)
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    private static void burst(ServerLevel level, Player player,
                              net.minecraft.core.particles.SimpleParticleType particle,
                              int count, double spread) {
        Vec3 pos = player.position().add(0, player.getBbHeight() * 0.55, 0);
        level.sendParticles(particle, pos.x, pos.y, pos.z, count, spread, spread, spread, 0.04);
    }

    private AbilitySelectionManager() {}
}
