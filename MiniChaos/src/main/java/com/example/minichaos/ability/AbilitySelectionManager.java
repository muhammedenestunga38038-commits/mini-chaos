package com.example.minichaos.ability;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.AbilityMenuStatePacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.ultimate.AtomicManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server-authoritative selector. Retired abilities are deliberately not selectable. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AbilitySelectionManager {
    public static final int I_AM_ATOMIC = 0;
    public static final int ABILITY_COUNT = 3; // one live ability + two future slots
    private static final int[] COOLDOWN_TICKS = {1800, 0, 0}; // 90 seconds
    private static final Map<UUID, Integer> SELECTED = new ConcurrentHashMap<>();
    private static final Map<UUID, long[]> COOLDOWNS = new ConcurrentHashMap<>();

    public static boolean isHoldingOrb(ServerPlayer player) {
        return player.getMainHandItem().is(ModItems.CHAOS_ORB.get());
    }
    public static void requestState(ServerPlayer player) { if (isHoldingOrb(player)) sendState(player); }

    public static void select(ServerPlayer player, int abilityId) {
        if (!isHoldingOrb(player)) return;
        if (abilityId == -1) {
            SELECTED.remove(player.getUUID());
            sendState(player);
            return;
        }
        if (abilityId != I_AM_ATOMIC) {
            SELECTED.remove(player.getUUID());
            sendState(player);
            return;
        }
        long remaining = remainingTicks(player, abilityId);
        if (remaining > 0) {
            SELECTED.remove(player.getUUID());
            player.displayClientMessage(Component.translatable(
                    "message.mini_chaos.ability.cooldown_seconds", (remaining + 19) / 20)
                    .withStyle(ChatFormatting.RED), true);
            sendState(player);
            return;
        }
        SELECTED.put(player.getUUID(), abilityId);
        player.displayClientMessage(Component.translatable("message.mini_chaos.ability.selected.atomic")
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        sendState(player);
    }

    public static void activateSelected(ServerPlayer player) {
        UUID id = player.getUUID();
        Integer selected = SELECTED.remove(id);
        if (!isHoldingOrb(player) || selected == null || selected != I_AM_ATOMIC) {
            sendState(player);
            return;
        }
        long now = player.level().getGameTime();
        long[] readyAt = COOLDOWNS.computeIfAbsent(id, ignored -> new long[ABILITY_COUNT]);
        long remaining = readyAt[I_AM_ATOMIC] - now;
        if (remaining > 0) {
            player.displayClientMessage(Component.translatable(
                    "message.mini_chaos.ability.cooldown_seconds", (remaining + 19) / 20)
                    .withStyle(ChatFormatting.RED), true);
            sendState(player);
            return;
        }
        if (AtomicManager.begin(player)) readyAt[I_AM_ATOMIC] = now + COOLDOWN_TICKS[I_AM_ATOMIC];
        sendState(player);
    }

    private static long remainingTicks(ServerPlayer player, int abilityId) {
        long[] readyAt = COOLDOWNS.get(player.getUUID());
        if (readyAt == null || abilityId < 0 || abilityId >= readyAt.length) return 0L;
        return Math.max(0L, readyAt[abilityId] - player.level().getGameTime());
    }
    private static void sendState(ServerPlayer player) {
        int[] remaining = new int[ABILITY_COUNT];
        for (int i = 0; i < ABILITY_COUNT; i++)
            remaining[i] = (int) Math.min(Integer.MAX_VALUE, remainingTicks(player, i));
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
        if (player.getCooldowns().isOnCooldown(ModItems.CHAOS_ORB.get()))
            player.getCooldowns().removeCooldown(ModItems.CHAOS_ORB.get());
        if (SELECTED.containsKey(player.getUUID()) && !isHoldingOrb(player)) clearSelection(player);
    }
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        SELECTED.remove(id); COOLDOWNS.remove(id);
    }
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        UUID id = event.getEntity().getUUID();
        SELECTED.remove(id);
    }
    private AbilitySelectionManager() {}
}
