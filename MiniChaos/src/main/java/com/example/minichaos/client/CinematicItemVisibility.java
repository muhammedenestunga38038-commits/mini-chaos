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

/** Hides the caster's hands and held items only in the caster's own cinematic view. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CinematicItemVisibility {
    private record RenderState(PlayerModel<?> model,
                               boolean leftArm, boolean rightArm,
                               boolean leftSleeve, boolean rightSleeve,
                               ItemStack mainHand, ItemStack offHand) {}

    private static final Map<Player, RenderState> RESTORE = new IdentityHashMap<>();

    /** First-person render path: cancel both hand passes, which also hides the held Orb. */
    @SubscribeEvent
    public static void hideFirstPersonHands(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Player local = mc.player;
        if (local != null && CinematicVfx.effects().containsKey(local.getId())) {
            event.setCanceled(true);
        }
    }

    /** Third-person fallback if the caster switches camera while the cinematic is active. */
    @SubscribeEvent
    public static void hideThirdPersonCaster(RenderPlayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = event.getEntity();
        if (player != mc.player || !CinematicVfx.effects().containsKey(player.getId())
                || RESTORE.containsKey(player)) {
            return;
        }

        PlayerModel<?> model = event.getRenderer().getModel();
        RESTORE.put(player, new RenderState(model,
                model.leftArm.visible, model.rightArm.visible,
                model.leftSleeve.visible, model.rightSleeve.visible,
                player.getMainHandItem(), player.getOffhandItem()));

        model.leftArm.visible = false;
        model.rightArm.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
        // ItemInHandLayer is independent of the arm model, so temporarily empty both local
        // render stacks. The exact original stacks are restored in RenderPlayerEvent.Post.
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
    }

    @SubscribeEvent
    public static void restoreAfterPlayerRender(RenderPlayerEvent.Post event) {
        restore(event.getEntity());
    }

    /** Safety net for cancelled renderer passes, death, world changes or disconnects. */
    @SubscribeEvent
    public static void failsafeRestore(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || RESTORE.isEmpty()) return;
        for (Player player : RESTORE.keySet().toArray(Player[]::new)) restore(player);
    }

    private static void restore(Player player) {
        RenderState state = RESTORE.remove(player);
        if (state == null) return;
        state.model().leftArm.visible = state.leftArm();
        state.model().rightArm.visible = state.rightArm();
        state.model().leftSleeve.visible = state.leftSleeve();
        state.model().rightSleeve.visible = state.rightSleeve();
        player.setItemInHand(InteractionHand.MAIN_HAND, state.mainHand());
        player.setItemInHand(InteractionHand.OFF_HAND, state.offHand());
    }

    private CinematicItemVisibility() {}
}
