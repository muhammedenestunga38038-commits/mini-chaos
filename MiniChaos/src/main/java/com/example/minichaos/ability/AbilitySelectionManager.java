package com.example.minichaos.ability;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.AbilityMenuStatePacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.ultimate.MeteorRainManager;
import com.example.minichaos.ultimate.EclipseHowlManager;
import com.example.minichaos.ultimate.UltimateManager;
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

/** Server-authoritative selector and cooldowns for Meteor Rain, Celestial Judgment and Eclipse Howl. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AbilitySelectionManager {
    public static final int METEOR_RAIN = 0;
    public static final int CELESTIAL_JUDGMENT = 1;
    public static final int ECLIPSE_HOWL = 2;
    public static final int ABILITY_COUNT = 3;

    private static final int[] COOLDOWN_TICKS = {600, 900, 1200};
    private static final Map<UUID, Integer> SELECTED = new ConcurrentHashMap<>();
    private static final Map<UUID, long[]> COOLDOWNS = new ConcurrentHashMap<>();

    public static boolean isHoldingOrb(ServerPlayer player) {
        return player.getMainHandItem().is(ModItems.CHAOS_ORB.get());
    }

    public static void requestState(ServerPlayer player) {
        if (isHoldingOrb(player)) sendState(player);
    }

    public static void select(ServerPlayer player, int abilityId) {
        if (!isHoldingOrb(player)) return;
        // The three previous menu powers have been retired from the public selector.
        // Only the clear-selection command is accepted until replacement abilities are added.
        if (abilityId != -1) return;
        if (abilityId == -1) {
            SELECTED.remove(player.getUUID());
            sendState(player);
            return;
        }

        long remaining = remainingTicks(player, abilityId);
        if (remaining > 0) {
            // Do not leave a previous power armed when the requested card is cooling down.
            SELECTED.remove(player.getUUID());
            player.displayClientMessage(Component.translatable("message.mini_chaos.ability.cooldown_seconds",
                    (remaining + 19) / 20).withStyle(ChatFormatting.RED), true);
            sendState(player);
            return;
        }

        SELECTED.put(player.getUUID(), abilityId);
        player.displayClientMessage(Component.translatable(nameMessageKey(abilityId))
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        sendState(player);
    }

    public static void activateSelected(ServerPlayer player) {
        UUID id = player.getUUID();
        // No retired ability can remain armed or be triggered by a stale left-click.
        SELECTED.remove(id);
        if (!isHoldingOrb(player)) {
            sendState(player);
            return;
        }

        Integer selected = null;
        if (selected == null || selected < 0 || selected >= ABILITY_COUNT) {
            sendState(player);
            return;
        }

        long now = player.level().getGameTime();
        long[] readyAt = COOLDOWNS.computeIfAbsent(id, ignored -> new long[ABILITY_COUNT]);
        long remaining = readyAt[selected] - now;
        if (remaining > 0) {
            // Do not leave a previous power armed when the requested card is cooling down.
            SELECTED.remove(player.getUUID());
            player.displayClientMessage(Component.translatable("message.mini_chaos.ability.cooldown_seconds",
                    (remaining + 19) / 20).withStyle(ChatFormatting.RED), true);
            sendState(player);
            return;
        }

        // No vanilla ItemCooldown is used here: it greys out the Orb and blocks right-click.
        // The custom server timer is shown only inside the ability menu.
        boolean activated = switch (selected) {
            case METEOR_RAIN -> MeteorRainManager.start(player);
            case CELESTIAL_JUDGMENT -> UltimateManager.begin(player);
            case ECLIPSE_HOWL -> EclipseHowlManager.begin(player);
            default -> false;
        };
        if (activated) readyAt[selected] = now + COOLDOWN_TICKS[selected];
        sendState(player);
    }

    private static long remainingTicks(ServerPlayer player, int abilityId) {
        long[] readyAt = COOLDOWNS.get(player.getUUID());
        if (readyAt == null || abilityId < 0 || abilityId >= readyAt.length) return 0L;
        return Math.max(0L, readyAt[abilityId] - player.level().getGameTime());
    }

    private static String nameMessageKey(int id) {
        String ability = switch (id) {
            case METEOR_RAIN -> "meteor";
            case CELESTIAL_JUDGMENT -> "celestial";
            case ECLIPSE_HOWL -> "howl";
            default -> "meteor";
        };
        return "message.mini_chaos.ability.selected." + ability;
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
        // Clear item-level cooldown data left by older Mini Chaos versions. This Orb now uses
        // a separate server timer so the hotbar icon never greys out and right-click stays usable.
        if (player.getCooldowns().isOnCooldown(ModItems.CHAOS_ORB.get())) {
            player.getCooldowns().removeCooldown(ModItems.CHAOS_ORB.get());
        }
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

    private AbilitySelectionManager() {}
}
