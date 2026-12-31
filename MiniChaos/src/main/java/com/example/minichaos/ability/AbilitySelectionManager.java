package com.example.minichaos.ability;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.AbilityMenuStatePacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.ultimate.AtomicManager;
import com.example.minichaos.ultimate.UnlimitedBladeWorksManager;
import com.example.minichaos.ultimate.HollowPurpleManager;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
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

/** Server-authoritative selector for the three selectable ultimate abilities. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AbilitySelectionManager {
    public static final int I_AM_ATOMIC = 0;
    public static final int HOLLOW_PURPLE = 1;
    public static final int UNLIMITED_BLADE_WORKS = 2;
    public static final int TENGAI_SHINSEI = 3;
    public static final int PHOENIX = 4;
    public static final int ABILITY_COUNT = 5;

    // Cooldowns are intentionally independent from the cinematic cast lengths.
    private static final int[] COOLDOWN_TICKS = {1800, 1200, 2400, 3600, 2000}; // 90s / 60s / 120s / 180s / 100s
    private static final String COOLDOWN_NBT = "mini_chaos_cooldowns_v1";

    public static int cooldownLength(int abilityId) {
        return abilityId >= 0 && abilityId < ABILITY_COUNT ? COOLDOWN_TICKS[abilityId] : 1;
    }

    private static final Map<UUID, Integer> SELECTED = new ConcurrentHashMap<>();

    /** The gauntlet may be worn on either hand. */
    public static boolean isHoldingGlove(net.minecraft.world.entity.LivingEntity player) {
        return player.getMainHandItem().is(ModItems.CHAOS_GLOVE.get()) || player.getOffhandItem().is(ModItems.CHAOS_GLOVE.get());
    }

    public static boolean isAnyAbilityActive(UUID id) {
        return AtomicManager.isActive(id)
                || HollowPurpleManager.isActive(id)
                || UnlimitedBladeWorksManager.isActive(id)
                || com.example.minichaos.ultimate.TengaiShinseiManager.isActive(id)
                || com.example.minichaos.ultimate.PhoenixManager.isActive(id);
    }

    public static void requestState(ServerPlayer player) {
        if (isHoldingGlove(player)) sendState(player);
    }

    public static void select(ServerPlayer player, int abilityId) {
        if (!isHoldingGlove(player)) return;
        if (abilityId == -1) {
            SELECTED.remove(player.getUUID());
            sendState(player);
            return;
        }
        if (abilityId < 0 || abilityId >= ABILITY_COUNT) {
            SELECTED.remove(player.getUUID());
            sendState(player);
            return;
        }
        if (isAnyAbilityActive(player.getUUID())) {
            SELECTED.remove(player.getUUID());
            player.displayClientMessage(Component.translatable("message.mini_chaos.ability.busy")
                    .withStyle(ChatFormatting.RED), true);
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
        String key = switch (abilityId) {
            case HOLLOW_PURPLE -> "message.mini_chaos.ability.selected.hollow_purple";
            case UNLIMITED_BLADE_WORKS -> "message.mini_chaos.ability.selected.unlimited_blade_works";
            case TENGAI_SHINSEI -> "message.mini_chaos.ability.selected.tengai_shinsei";
            case PHOENIX -> "message.mini_chaos.ability.selected.phoenix";
            default -> "message.mini_chaos.ability.selected.atomic";
        };
        ChatFormatting color = switch (abilityId) {
            case HOLLOW_PURPLE -> ChatFormatting.AQUA;
            case UNLIMITED_BLADE_WORKS -> ChatFormatting.GOLD;
            case TENGAI_SHINSEI -> ChatFormatting.RED;
            case PHOENIX -> ChatFormatting.GOLD;
            default -> ChatFormatting.LIGHT_PURPLE;
        };
        player.displayClientMessage(Component.translatable(key).withStyle(color), true);
        sendState(player);
    }

    public static void activateSelected(ServerPlayer player) {
        UUID id = player.getUUID();
        Integer selected = SELECTED.remove(id);
        if (!isHoldingGlove(player) || selected == null || selected < 0 || selected >= ABILITY_COUNT) {
            sendState(player);
            return;
        }
        if (isAnyAbilityActive(id)) {
            player.displayClientMessage(Component.translatable("message.mini_chaos.ability.busy")
                    .withStyle(ChatFormatting.RED), true);
            sendState(player);
            return;
        }

        long now = serverClock(player);
        long[] readyAt = readCooldowns(player);
        long remaining = readyAt[selected] - now;
        if (remaining > 0) {
            player.displayClientMessage(Component.translatable(
                    "message.mini_chaos.ability.cooldown_seconds", (remaining + 19) / 20)
                    .withStyle(ChatFormatting.RED), true);
            sendState(player);
            return;
        }

        boolean started = switch (selected) {
            case I_AM_ATOMIC -> AtomicManager.begin(player);
            case HOLLOW_PURPLE -> HollowPurpleManager.begin(player);
            case UNLIMITED_BLADE_WORKS -> UnlimitedBladeWorksManager.begin(player);
            case TENGAI_SHINSEI -> com.example.minichaos.ultimate.TengaiShinseiManager.begin(player);
            case PHOENIX -> com.example.minichaos.ultimate.PhoenixManager.begin(player);
            default -> false;
        };
        if (started) {
            readyAt[selected] = now + COOLDOWN_TICKS[selected];
            writeCooldowns(player, readyAt);
        } else {
            player.displayClientMessage(Component.translatable("message.mini_chaos.ability.busy")
                    .withStyle(ChatFormatting.RED), true);
        }
        sendState(player);
    }

    private static long serverClock(ServerPlayer player) {
        return player.getServer().overworld().getGameTime();
    }

    private static long[] readCooldowns(ServerPlayer player) {
        long[] stored = player.getPersistentData().getLongArray(COOLDOWN_NBT);
        long[] normalized = new long[ABILITY_COUNT];
        System.arraycopy(stored, 0, normalized, 0, Math.min(stored.length, normalized.length));
        return normalized;
    }

    private static void writeCooldowns(ServerPlayer player, long[] readyAt) {
        long[] normalized = new long[ABILITY_COUNT];
        System.arraycopy(readyAt, 0, normalized, 0, Math.min(readyAt.length, normalized.length));
        player.getPersistentData().putLongArray(COOLDOWN_NBT, normalized);
    }

    private static long remainingTicks(ServerPlayer player, int abilityId) {
        if (abilityId < 0 || abilityId >= ABILITY_COUNT) return 0L;
        return Math.max(0L, readCooldowns(player)[abilityId] - serverClock(player));
    }

    private static void sendState(ServerPlayer player) {
        int[] remaining = new int[ABILITY_COUNT];
        for (int i = 0; i < ABILITY_COUNT; i++) {
            remaining[i] = (int) Math.min(Integer.MAX_VALUE, remainingTicks(player, i));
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
        if (player.getCooldowns().isOnCooldown(ModItems.CHAOS_GLOVE.get())) {
            player.getCooldowns().removeCooldown(ModItems.CHAOS_GLOVE.get());
        }
        if (SELECTED.containsKey(player.getUUID()) && !isHoldingGlove(player)) clearSelection(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SELECTED.remove(event.getEntity().getUUID());
        // Persistent NBT cooldowns deliberately survive logout and reconnect.
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        CompoundTag oldData = event.getOriginal().getPersistentData();
        long[] cooldowns = oldData.getLongArray(COOLDOWN_NBT);
        if (cooldowns.length > 0) {
            event.getEntity().getPersistentData().putLongArray(COOLDOWN_NBT, cooldowns.clone());
        }
        SELECTED.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        SELECTED.remove(event.getEntity().getUUID());
        // Tell the client too, otherwise it keeps showing a selection the server dropped.
        if (event.getEntity() instanceof ServerPlayer player) sendState(player);
    }

    private AbilitySelectionManager() {}
}
