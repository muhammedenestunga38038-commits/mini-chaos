package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Hides only held item stacks during the cinematic player render.
 * Player arms and sleeve layers intentionally remain visible.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CinematicItemVisibility {
    private record HeldState(ItemStack mainHand, ItemStack offHand) {}
    private static final Map<Player, HeldState> HIDDEN = new IdentityHashMap<>();

    @SubscribeEvent
    public static void hideHeldItems(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (!CinematicVfx.effects().containsKey(player.getId()) || HIDDEN.containsKey(player)) return;

        HIDDEN.put(player, new HeldState(player.getMainHandItem(), player.getOffhandItem()));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        // Do not change PlayerModel arm/sleeve visibility: the character keeps both arms.
    }

    @SubscribeEvent
    public static void restoreHeldItems(RenderPlayerEvent.Post event) {
        restore(event.getEntity());
    }

    @SubscribeEvent
    public static void safetyRestore(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || HIDDEN.isEmpty()) return;
        for (Player player : HIDDEN.keySet().toArray(Player[]::new)) restore(player);
    }

    private static void restore(Player player) {
        HeldState state = HIDDEN.remove(player);
        if (state == null || player.isRemoved()) return;
        player.setItemInHand(InteractionHand.MAIN_HAND, state.mainHand());
        player.setItemInHand(InteractionHand.OFF_HAND, state.offHand());
    }

    private CinematicItemVisibility() {}
}
