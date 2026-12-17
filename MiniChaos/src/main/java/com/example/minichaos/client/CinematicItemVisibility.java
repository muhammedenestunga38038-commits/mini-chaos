package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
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

/** Hides first/third-person arms and held items only while the player is in the cinematic. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT)
public final class CinematicItemVisibility {
    private record HiddenRenderState(
            ItemStack mainHand,
            ItemStack offHand,
            ModelPart leftArm,
            boolean leftArmVisible,
            ModelPart rightArm,
            boolean rightArmVisible,
            ModelPart leftSleeve,
            boolean leftSleeveVisible,
            ModelPart rightSleeve,
            boolean rightSleeveVisible) {}

    // RenderPlayerEvent.Pre/Post run on the render thread. Identity keys avoid mixing player instances.
    private static final Map<Player, HiddenRenderState> TEMPORARILY_HIDDEN = new IdentityHashMap<>();

    @SubscribeEvent
    public static void hideFirstPersonHands(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && CinematicVfx.effects().containsKey(mc.player.getId())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void hideThirdPersonHeldItemsAndArms(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (!CinematicVfx.effects().containsKey(player.getId()) || TEMPORARILY_HIDDEN.containsKey(player)) return;

        PlayerModel<?> model = event.getRenderer().getModel();
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();

        TEMPORARILY_HIDDEN.put(player, new HiddenRenderState(
                main, off,
                model.leftArm, model.leftArm.visible,
                model.rightArm, model.rightArm.visible,
                model.leftSleeve, model.leftSleeve.visible,
                model.rightSleeve, model.rightSleeve.visible));

        // The stacks are replaced only for this render pass; they are restored in RenderPlayerEvent.Post.
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        model.leftArm.visible = false;
        model.rightArm.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
    }

    @SubscribeEvent
    public static void restoreThirdPersonHeldItemsAndArms(RenderPlayerEvent.Post event) {
        restore(event.getEntity());
    }

    /** Fallback if another renderer cancels between Pre and Post; never leave anything hidden. */
    @SubscribeEvent
    public static void safetyRestore(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || TEMPORARILY_HIDDEN.isEmpty()) return;
        for (Player player : TEMPORARILY_HIDDEN.keySet().toArray(Player[]::new)) {
            restore(player);
        }
    }

    private static void restore(Player player) {
        HiddenRenderState state = TEMPORARILY_HIDDEN.remove(player);
        if (state == null) return;

        // Restore the model even if the entity was removed while the renderer was interrupted.
        state.leftArm().visible = state.leftArmVisible();
        state.rightArm().visible = state.rightArmVisible();
        state.leftSleeve().visible = state.leftSleeveVisible();
        state.rightSleeve().visible = state.rightSleeveVisible();

        if (!player.isRemoved()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, state.mainHand());
            player.setItemInHand(InteractionHand.OFF_HAND, state.offHand());
        }
    }

    private CinematicItemVisibility() {}
}
