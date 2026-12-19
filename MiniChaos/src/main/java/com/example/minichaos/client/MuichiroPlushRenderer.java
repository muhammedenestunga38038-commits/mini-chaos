package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.block.MuichiroPlushBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/** Animated, clean seated chibi plush renderer. All animation is client-side and time-based. */
public final class MuichiroPlushRenderer implements BlockEntityRenderer<MuichiroPlushBlockEntity> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/entity/muichiro_plush_white.png");
    private final MuichiroPlushModel model;

    public MuichiroPlushRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new MuichiroPlushModel(context.bakeLayer(MuichiroPlushModel.LAYER));
    }

    @Override
    public void render(MuichiroPlushBlockEntity entity, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (entity.getLevel() == null) return;
        long tick = entity.getLevel().getGameTime();
        int offset = Math.floorMod(entity.getBlockPos().hashCode(), 137);
        float age = tick + partialTick + offset;
        int cycle = Math.floorMod((int)(tick + offset), 180);
        boolean blink = cycle < 3 || (cycle >= 112 && cycle < 115);
        boolean smile = cycle >= 116 && cycle < 148;
        model.animate(age, blink, smile);

        BlockState state = entity.getBlockState();
        Direction facing = state.hasProperty(com.example.minichaos.block.MuichiroPlushBlock.FACING)
                ? state.getValue(com.example.minichaos.block.MuichiroPlushBlock.FACING) : Direction.NORTH;
        float rotation = switch (facing) {
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };

        poseStack.pushPose();
        poseStack.translate(.5D, .02D, .5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotation));
        poseStack.scale(1.0F/16.0F, -1.0F/16.0F, 1.0F/16.0F);
        var vertex = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        int light = Math.max(packedLight, LevelRenderer.getLightColor(entity.getLevel(), entity.getBlockPos()));

        // Apply the idle bob once to the independent root parts.
        model.root.translateAndRotate(poseStack);
        // Seated lower body and compact uniform.
        renderPart(model.leftLeg,poseStack,vertex,light,.12F,.14F,.22F);
        renderPart(model.rightLeg,poseStack,vertex,light,.12F,.14F,.22F);
        renderPart(model.lap,poseStack,vertex,light,.10F,.11F,.19F);
        renderPart(model.torso,poseStack,vertex,light,.075F,.085F,.15F);
        renderPart(model.leftArm,poseStack,vertex,light,.10F,.11F,.19F);
        renderPart(model.rightArm,poseStack,vertex,light,.10F,.11F,.19F);
        renderPart(model.collar,poseStack,vertex,light,.025F,.03F,.065F);
        renderPart(model.buttons,poseStack,vertex,light,.72F,.57F,.33F);
        renderPart(model.bow,poseStack,vertex,light,.20F,.78F,.82F);
        renderPart(model.chestMark,poseStack,vertex,light,.20F,.78F,.82F);
        renderPart(model.hands,poseStack,vertex,light,.98F,.82F,.82F);

        // Apply the head pivot once, then draw its independent pieces with their own plush colours.
        model.head.translateAndRotate(poseStack);
        renderPart(model.headBase,poseStack,vertex,light,.98F,.82F,.82F);
        renderPart(model.hairBack,poseStack,vertex,light,.055F,.065F,.12F);
        renderPart(model.leftLock,poseStack,vertex,light,.065F,.075F,.15F);
        renderPart(model.rightLock,poseStack,vertex,light,.065F,.075F,.15F);
        renderPart(model.leftTip,poseStack,vertex,light,.12F,.70F,.78F);
        renderPart(model.rightTip,poseStack,vertex,light,.12F,.70F,.78F);
        renderPart(model.hairCap,poseStack,vertex,light,.045F,.052F,.105F);
        renderPart(model.bangs,poseStack,vertex,light,.07F,.075F,.14F);

        renderPart(model.eyeOutlines,poseStack,vertex,light,.035F,.075F,.13F);
        renderPart(model.eyeSclera,poseStack,vertex,light,.85F,.96F,.98F);
        renderPart(model.eyeIris,poseStack,vertex,light,.18F,.72F,.84F);
        renderPart(model.eyePupils,poseStack,vertex,light,.035F,.17F,.25F);
        renderPart(model.eyeGlints,poseStack,vertex,light,1.0F,.99F,.97F);
        renderPart(model.eyesClosed,poseStack,vertex,light,.12F,.15F,.22F);
        renderPart(model.cheeks,poseStack,vertex,light,1.0F,.42F,.56F);
        renderPart(model.nose,poseStack,vertex,light,.86F,.58F,.62F);
        renderPart(model.mouthSmall,poseStack,vertex,light,.34F,.13F,.20F);
        renderPart(model.mouthSmile,poseStack,vertex,light,.34F,.13F,.20F);
        renderPart(model.flowers,poseStack,vertex,light,.20F,.82F,.84F);
        poseStack.popPose();
    }

    private static void renderPart(net.minecraft.client.model.geom.ModelPart part, PoseStack pose,
                                   com.mojang.blaze3d.vertex.VertexConsumer vertex, int light,
                                   float red,float green,float blue) {
        if (part.visible) part.render(pose,vertex,light,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                red,green,blue,1.0F);
    }
}
