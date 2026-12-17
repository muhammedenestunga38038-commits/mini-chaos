package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Hides both first-person hands and third-person arms/sleeves while a player is
 * the subject of Celestial Judgment. Held stacks and model visibility are changed
 * only for the duration of a render and are restored immediately afterwards.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CinematicItemVisibility {
    private record RenderState(
            ItemStack mainHand,
            ItemStack offHand,
            PlayerModel<?> model,
            boolean leftArmVisible,
            boolean rightArmVisible,
            boolean leftSleeveVisible,
            boolean rightSleeveVisible
    ) {}

    private static final Map<Player, RenderState> HIDDEN = new IdentityHashMap<>();

    /**
     * First-person rendering does not fire RenderPlayerEvent. Forge fires one
     * RenderHandEvent per hand; cancelling it removes the arm and held item together.
     * The cinematic uses a local camera anchor, so this check must use the real local
     * player rather than Minecraft#getCameraEntity().
     */
    @SubscribeEvent
    public static void hideFirstPersonHands(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;

        if (CinematicVfx.effects().containsKey(minecraft.player.getId())) {
            event.setCanceled(true);
        }
    }

    /** Hide both arms, sleeve layers and held stacks in third-person player renders. */
    @SubscribeEvent
    public static void hideThirdPersonArmsAndItems(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (!CinematicVfx.effects().containsKey(player.getId()) || HIDDEN.containsKey(player)) return;

        PlayerModel<?> model = event.getRenderer().getModel();
        RenderState state = new RenderState(
                player.getMainHandItem(),
                player.getOffhandItem(),
                model,
                model.leftArm.visible,
                model.rightArm.visible,
                model.leftSleeve.visible,
                model.rightSleeve.visible
        );
        HIDDEN.put(player, state);

        // Temporarily remove both held item stacks from the render pass.
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        // Hide base arms and outer sleeve overlays so neither skin nor clothing hands show.
        model.leftArm.visible = false;
        model.rightArm.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
    }

    @SubscribeEvent
    public static void restoreThirdPersonArmsAndItems(RenderPlayerEvent.Post event) {
        restore(event.getEntity());
    }

    /** Failsafe for disconnects, cancelled render passes or other interrupted frames. */
    @SubscribeEvent
    public static void safetyRestore(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || HIDDEN.isEmpty()) return;
        for (Player player : HIDDEN.keySet().toArray(Player[]::new)) {
            restore(player);
        }
    }

    private static void restore(Player player) {
        RenderState state = HIDDEN.remove(player);
        if (state == null) return;

        // Model parts belong to the renderer and should be restored even if the entity
        // has just been removed (for example during a respawn/world transition).
        state.model().leftArm.visible = state.leftArmVisible();
        state.model().rightArm.visible = state.rightArmVisible();
        state.model().leftSleeve.visible = state.leftSleeveVisible();
        state.model().rightSleeve.visible = state.rightSleeveVisible();

        if (!player.isRemoved()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, state.mainHand());
            player.setItemInHand(InteractionHand.OFF_HAND, state.offHand());
        }
    }

    private CinematicItemVisibility() {}
}
