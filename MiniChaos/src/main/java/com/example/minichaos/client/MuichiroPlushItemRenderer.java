package com.example.minichaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Independently transformed held/GUI plush renderer, separate from the world block renderer. */
public final class MuichiroPlushItemRenderer extends BlockEntityWithoutLevelRenderer {
    private final MuichiroPlushRenderer plush;

    public MuichiroPlushItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet models) {
        super(dispatcher, models);
        plush = new MuichiroPlushRenderer(new MuichiroPlushModel(models.bakeLayer(MuichiroPlushModel.LAYER)));
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack pose,
                             MultiBufferSource buffers, int packedLight, int packedOverlay) {
        plush.renderItem(pose, buffers, packedLight, packedOverlay, displayContext);
    }
}
