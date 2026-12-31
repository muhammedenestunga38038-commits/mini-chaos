package com.example.minichaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Inventory, hotbar, ground and frame view of the Chaos Glove.
 * Held views are drawn on the arm itself by {@link GauntletRig}.
 */
public final class ChaosGloveRenderer extends BlockEntityWithoutLevelRenderer {
    public ChaosGloveRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet models) {
        super(dispatcher, models);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        if (context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return;
        Minecraft mc = Minecraft.getInstance();
        float time = mc.level == null ? 0.0F : (mc.level.getGameTime() % 24000L) + mc.getFrameTime();
        pose.pushPose();
        pose.translate(0.5D, 0.5D, 0.5D);
        pose.mulPose(Axis.ZP.rotationDegrees(-40.0F));
        pose.mulPose(Axis.YP.rotationDegrees(context == ItemDisplayContext.GROUND ? time * 2.0F : 68.0F));
        float scale = context == ItemDisplayContext.GROUND ? 0.62F : 0.86F;
        pose.scale(scale, scale, scale);
        pose.translate(0.0D, 2.2D / 16.0D, 0.0D);
        GauntletModel.GAUNTLET.render(pose, buffers, light, false, GauntletRig.coreColor(mc.player), time);
        pose.popPose();
    }
}
