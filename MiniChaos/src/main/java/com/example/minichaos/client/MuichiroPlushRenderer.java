package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.block.MuichiroPlushBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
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
    private static final ResourceLocation UNIFORM_FRONT = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/uniform_front.png");
    private static final ResourceLocation FLOWER_TEXTURE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/flower.png");
    private static final ResourceLocation HAIR_LOCK_LEFT = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/hair_lock_left.png");
    private static final ResourceLocation HAIR_LOCK_RIGHT = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/hair_lock_right.png");
    private static final ResourceLocation FACE_OPEN = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/face_open.png");
    private static final ResourceLocation FACE_BLINK = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/face_blink.png");
    private static final ResourceLocation FACE_SMILE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/face_smile.png");
    private static final ResourceLocation FACE_BLINK_SMILE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/face_blink_smile.png");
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
        poseStack.scale(1.85F/16.0F, -1.85F/16.0F, 1.85F/16.0F);
        var vertex = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        int light = Math.max(packedLight, LevelRenderer.getLightColor(entity.getLevel(), entity.getBlockPos()));

        // Apply the idle bob once to the independent root parts.
        model.root.translateAndRotate(poseStack);
        // Seated lower body and compact uniform.
        renderPart(model.leftLeg,poseStack,vertex,light,.12F,.14F,.22F);
        renderPart(model.rightLeg,poseStack,vertex,light,.12F,.14F,.22F);
        renderPart(model.lap,poseStack,vertex,light,.10F,.11F,.19F);
        renderPart(model.torso,poseStack,vertex,light,.075F,.085F,.15F);
        // A dedicated pixel-art cloth atlas gives the uniform its buttons, bow and chest emblem.
        renderTextureQuad(poseStack, buffers, UNIFORM_FRONT, light,
                -4.02F, -8.86F, 4.02F, -1.90F, -2.86F, false);
        renderPart(model.leftArm,poseStack,vertex,light,.10F,.11F,.19F);
        renderPart(model.rightArm,poseStack,vertex,light,.10F,.11F,.19F);
        renderPart(model.collar,poseStack,vertex,light,.025F,.03F,.065F);
        renderPart(model.hands,poseStack,vertex,light,.98F,.82F,.82F);

        // Apply the head pivot once, then draw its independent pieces with their own plush colours.
        model.head.translateAndRotate(poseStack);
        renderPart(model.hairBack,poseStack,vertex,light,.045F,.055F,.12F);
        renderPart(model.headBase,poseStack,vertex,light,.98F,.82F,.82F);
        renderPart(model.leftLock,poseStack,vertex,light,.055F,.065F,.14F);
        renderPart(model.rightLock,poseStack,vertex,light,.055F,.065F,.14F);
        renderPart(model.leftTip,poseStack,vertex,light,.12F,.70F,.78F);
        renderPart(model.rightTip,poseStack,vertex,light,.12F,.70F,.78F);
        renderPart(model.hairCap,poseStack,vertex,light,.045F,.052F,.105F);
        renderPart(model.bangs,poseStack,vertex,light,.07F,.075F,.14F);
        // Pixel-art lock highlights run down the outer hair curtains; the face layer masks their inner edge.
        renderTextureQuad(poseStack, buffers, HAIR_LOCK_LEFT, light,
                -7.08F, -6.62F, -5.52F, 6.05F, -3.08F, false);
        renderTextureQuad(poseStack, buffers, HAIR_LOCK_RIGHT, light,
                 5.52F, -6.62F,  7.08F, 6.05F, -3.08F, false);

        // Use explicit open/blink/smile sprite frames as a front decal, in front of every fringe cube.
        renderFaceTexture(poseStack, buffers, light, blink, smile);
        // Small turquoise flowers are proper pixel-art decals rather than plus-shaped cubes.
        renderTextureQuad(poseStack, buffers, FLOWER_TEXTURE, light,
                -5.92F, -5.15F, -4.72F, -3.95F, -5.72F, false);
        renderTextureQuad(poseStack, buffers, FLOWER_TEXTURE, light,
                 4.72F, -5.15F,  5.92F, -3.95F, -5.72F, false);
        poseStack.popPose();
    }

    private static void renderFaceTexture(PoseStack poseStack, MultiBufferSource buffers, int light,
                                          boolean blink, boolean smile) {
        ResourceLocation faceTexture = blink
                ? (smile ? FACE_BLINK_SMILE : FACE_BLINK)
                : (smile ? FACE_SMILE : FACE_OPEN);
        // The decal sits in front of the bangs so the face cannot disappear behind the hair mesh.
        renderTextureQuad(poseStack, buffers, faceTexture, light,
                -5.90F, -8.02F, 5.90F, 1.10F, -5.48F, false);
    }

    private static void renderTextureQuad(PoseStack poseStack, MultiBufferSource buffers,
                                          ResourceLocation texture, int light,
                                          float left, float top, float right, float bottom,
                                          float frontZ, boolean mirrorU) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f matrix = pose.pose();
        float u0 = mirrorU ? 1.0F : 0.0F;
        float u1 = mirrorU ? 0.0F : 1.0F;
        consumer.vertex(matrix, left, top, frontZ).color(255,255,255,255).uv(u0,0.0F)
                .overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(),0.0F,0.0F,-1.0F).endVertex();
        consumer.vertex(matrix, left, bottom, frontZ).color(255,255,255,255).uv(u0,1.0F)
                .overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(),0.0F,0.0F,-1.0F).endVertex();
        consumer.vertex(matrix, right, bottom, frontZ).color(255,255,255,255).uv(u1,1.0F)
                .overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(),0.0F,0.0F,-1.0F).endVertex();
        consumer.vertex(matrix, right, top, frontZ).color(255,255,255,255).uv(u1,0.0F)
                .overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(),0.0F,0.0F,-1.0F).endVertex();
    }

    private static void renderPart(net.minecraft.client.model.geom.ModelPart part, PoseStack pose,
                                   com.mojang.blaze3d.vertex.VertexConsumer vertex, int light,
                                   float red,float green,float blue) {
        if (part.visible) part.render(pose,vertex,light,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                red,green,blue,1.0F);
    }
}
