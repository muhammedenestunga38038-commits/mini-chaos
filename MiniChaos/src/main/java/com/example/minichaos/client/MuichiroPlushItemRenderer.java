package com.example.minichaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Item renderer uses the same OBJ mesh but its own context-specific transforms. */
public final class MuichiroPlushItemRenderer extends BlockEntityWithoutLevelRenderer {
    private final MuichiroPlushRenderer plush;

    public MuichiroPlushItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet models) {
        super(dispatcher, models);
        this.plush = new MuichiroPlushRenderer();
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack pose,
                             MultiBufferSource buffers, int packedLight, int packedOverlay) {
        plush.renderItem(pose, buffers, packedLight, packedOverlay, displayContext);
    }
}
