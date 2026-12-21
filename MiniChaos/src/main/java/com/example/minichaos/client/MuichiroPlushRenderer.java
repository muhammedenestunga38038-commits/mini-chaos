package com.example.minichaos.client;

import com.example.minichaos.block.MuichiroPlushBlock;
import com.example.minichaos.block.MuichiroPlushBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** Renders the external, UV-mapped articulated OBJ mesh in world and item contexts. */
public final class MuichiroPlushRenderer implements BlockEntityRenderer<MuichiroPlushBlockEntity> {
    private static final float WORLD_SCALE = 0.82F;

    public MuichiroPlushRenderer(BlockEntityRendererProvider.Context context) {
        this();
    }

    public MuichiroPlushRenderer() { }

    @Override
    public void render(MuichiroPlushBlockEntity entity, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (entity.getLevel() == null) return;
        MuichiroPlushModel model = MuichiroPlushModel.get();
        if (!model.isLoaded()) return;
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (camera.distanceToSqr(Vec3.atCenterOf(entity.getBlockPos())) > 96.0D * 96.0D) return;

        long tick = entity.getLevel().getGameTime();
        int phase = Math.floorMod(entity.getBlockPos().hashCode(), 173);
        float age = tick + partialTick + phase;
        int cycle = Math.floorMod((int) (tick + phase), 240);
        boolean blink = (cycle >= 92 && cycle < 98) || (cycle >= 211 && cycle < 216);
        boolean smile = (cycle >= 108 && cycle < 116) || (cycle >= 224 && cycle < 231);

        Direction facing = entity.getBlockState().hasProperty(MuichiroPlushBlock.FACING)
                ? entity.getBlockState().getValue(MuichiroPlushBlock.FACING) : Direction.NORTH;
        float yaw = switch (facing) {
            case NORTH -> 0.0F;
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
        int light = Math.max(packedLight,
                LevelRenderer.getLightColor(entity.getLevel(), entity.getBlockPos()));

        pose.pushPose();
        try {
            // OBJ local origin is the plush's feet plane. The positive minimum Y keeps the base just above the block top.
            // The widened cheeks/shorter limbs remain inside the matching selection silhouette.
            pose.translate(0.5D, 0.0D, 0.5D);
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.scale(WORLD_SCALE, WORLD_SCALE, WORLD_SCALE);
            model.render(pose, buffers, light, blink, smile, age);
        } finally {
            pose.popPose();
        }
    }

    /** Distinct face-forward framing for first/third-person hands, GUI and display pedestals. */
    public void renderItem(PoseStack pose, MultiBufferSource buffers, int light,
                           int overlay, ItemDisplayContext context) {
        MuichiroPlushModel model = MuichiroPlushModel.get();
        if (!model.isLoaded()) return;
        long tick = Minecraft.getInstance().level == null
                ? System.currentTimeMillis() / 50L : Minecraft.getInstance().level.getGameTime();
        int cycle = Math.floorMod((int) tick, 240);
        boolean blink = (cycle >= 92 && cycle < 98) || (cycle >= 211 && cycle < 216);
        boolean smile = (cycle >= 108 && cycle < 116) || (cycle >= 224 && cycle < 231);
        pose.pushPose();
        try {
            // Item renderers start at the corner of the item cube, so centre the plush first.
            // Per-context posing lives in models/item/muichiro_plush.json.
            pose.translate(0.5D, 0.0D, 0.5D);
            pose.scale(0.92F, 0.92F, 0.92F);
            model.render(pose, buffers, light, blink, smile, tick);
        } finally {
            pose.popPose();
        }
    }
}
