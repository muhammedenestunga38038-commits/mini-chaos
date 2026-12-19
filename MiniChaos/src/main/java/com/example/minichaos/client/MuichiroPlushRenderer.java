package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.block.MuichiroPlushBlock;
import com.example.minichaos.block.MuichiroPlushBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * Rebuilt from a new pixel-space layout with a positive-Y world transform. Smooth ellipsoid
 * volumes, curved textile patches and independent rig pivots keep the plush seated and readable
 * from front, side and rear views without the old negative-scale/large-offset correction.
 */
public final class MuichiroPlushRenderer implements BlockEntityRenderer<MuichiroPlushBlockEntity> {
    private static final ResourceLocation WHITE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/entity/muichiro_plush_white.png");
    private static final ResourceLocation UNIFORM_FRONT = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/uniform_front.png");
    private static final ResourceLocation UNIFORM_SIDE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/uniform_side.png");
    private static final ResourceLocation FACE_OPEN = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/face_open.png");
    private static final ResourceLocation FACE_BLINK = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/face_blink.png");
    private static final ResourceLocation FACE_SMILE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/face_smile.png");
    private static final ResourceLocation FACE_BLINK_SMILE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/face_blink_smile.png");

    private static float meshScale = 0.78F;
    private static int patchColumns = 32;
    private static int patchRows = 24;
    private static final Map<Long, SphereSamples> SAMPLE_CACHE = new HashMap<>();

    private static final class SphereSamples {
        final double[] sinLatitude, cosLatitude, sinLongitude, cosLongitude;
        SphereSamples(int rings, int sides) {
            sinLatitude = new double[rings + 1];
            cosLatitude = new double[rings + 1];
            sinLongitude = new double[sides + 1];
            cosLongitude = new double[sides + 1];
            for (int i = 0; i <= rings; i++) {
                double a = -Math.PI * 0.5D + Math.PI * i / rings;
                sinLatitude[i] = Math.sin(a);
                cosLatitude[i] = Math.cos(a);
            }
            for (int i = 0; i <= sides; i++) {
                double a = Math.PI * 2.0D * i / sides;
                sinLongitude[i] = Math.sin(a);
                cosLongitude[i] = Math.cos(a);
            }
        }
    }

    private final MuichiroPlushModel rig;

    public MuichiroPlushRenderer(BlockEntityRendererProvider.Context context) {
        this(new MuichiroPlushModel(context.bakeLayer(MuichiroPlushModel.LAYER)));
    }

    public MuichiroPlushRenderer(MuichiroPlushModel rig) {
        this.rig = rig;
    }

    @Override
    public void render(MuichiroPlushBlockEntity entity, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (entity.getLevel() == null) return;
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double distanceSq = camera.distanceToSqr(Vec3.atCenterOf(entity.getBlockPos()));
        if (distanceSq > 80.0D * 80.0D) return;
        meshScale = distanceSq > 44.0D * 44.0D ? 0.58F : 0.82F;
        patchColumns = distanceSq > 44.0D * 44.0D ? 22 : 34;
        patchRows = distanceSq > 44.0D * 44.0D ? 16 : 26;

        long tick = entity.getLevel().getGameTime();
        int phase = Math.floorMod(entity.getBlockPos().hashCode(), 173);
        float age = tick + partialTick + phase;
        int cycle = Math.floorMod((int) (tick + phase), 240);
        boolean blink = (cycle >= 92 && cycle < 97) || (cycle >= 211 && cycle < 215);
        boolean smile = (cycle >= 108 && cycle < 116) || (cycle >= 224 && cycle < 231);
        rig.animate(age, blink, smile);

        BlockState state = entity.getBlockState();
        Direction facing = state.hasProperty(MuichiroPlushBlock.FACING)
                ? state.getValue(MuichiroPlushBlock.FACING) : Direction.NORTH;
        float rotation = switch (facing) {
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
        int light = Math.max(packedLight, LevelRenderer.getLightColor(entity.getLevel(), entity.getBlockPos()));
        float breathe = (float) Math.sin(age * 0.075F);

        pose.pushPose();
        // The mesh's padded feet begin just above the block-entity origin. The plush
        // block is placed in the air cell directly above its support, so this small
        // positive epsilon seats the feet on the supporting surface without sinking.
        pose.translate(0.5D, 0.012D, 0.5D);
        pose.mulPose(Axis.YP.rotationDegrees(rotation));
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        rig.root.translateAndRotate(pose);

        renderLowerBody(pose, buffers, light, breathe);
        renderTorso(pose, buffers, light, breathe);
        renderArms(pose, buffers, light);
        renderHead(pose, buffers, light, age);
        renderSideHair(pose, buffers, light);
        renderHangingHair(pose, buffers, light, age);
        pose.popPose();
    }

    /** Separate hand/GUI rendering; the block's world transform is never reused for items. */
    public void renderItem(PoseStack pose, MultiBufferSource buffers, int light,
                           int overlay, ItemDisplayContext context) {
        meshScale = 0.92F;
        patchColumns = 30;
        patchRows = 22;
        long tick = Minecraft.getInstance().level == null ? System.currentTimeMillis() / 50L
                : Minecraft.getInstance().level.getGameTime();
        int cycle = Math.floorMod((int) tick, 240);
        boolean blink = (cycle >= 92 && cycle < 97) || (cycle >= 211 && cycle < 215);
        boolean smile = (cycle >= 108 && cycle < 116) || (cycle >= 224 && cycle < 231);
        float age = tick;
        rig.animate(age, blink, smile);

        float scale;
        pose.pushPose();
        // Each display context gets its own transform. In particular, hand-held views do
        // not inherit the GUI/world pose: the face is tilted slightly toward the camera,
        // while the left/right variants counter-rotate to compensate for mirrored hands.
        switch (context) {
            case GUI -> {
                scale = 0.040F;
                pose.translate(0.0D, -0.44D, 0.0D);
                pose.mulPose(Axis.YP.rotationDegrees(-5.0F));
            }
            case FIXED -> {
                scale = 0.036F;
                pose.translate(0.0D, -0.42D, 0.0D);
            }
            case GROUND -> {
                scale = 0.025F;
                pose.translate(0.0D, -0.34D, 0.0D);
                pose.mulPose(Axis.XP.rotationDegrees(-3.0F));
            }
            case FIRST_PERSON_RIGHT_HAND -> {
                scale = 0.030F;
                pose.translate(-0.015D, -0.40D, 0.025D);
                pose.mulPose(Axis.XP.rotationDegrees(-6.0F));
                pose.mulPose(Axis.YP.rotationDegrees(-9.0F));
            }
            case FIRST_PERSON_LEFT_HAND -> {
                scale = 0.030F;
                pose.translate(0.015D, -0.40D, 0.025D);
                pose.mulPose(Axis.XP.rotationDegrees(-6.0F));
                pose.mulPose(Axis.YP.rotationDegrees(9.0F));
            }
            case THIRD_PERSON_RIGHT_HAND -> {
                scale = 0.028F;
                pose.translate(-0.01D, -0.42D, 0.02D);
                pose.mulPose(Axis.YP.rotationDegrees(-7.0F));
            }
            case THIRD_PERSON_LEFT_HAND -> {
                scale = 0.028F;
                pose.translate(0.01D, -0.42D, 0.02D);
                pose.mulPose(Axis.YP.rotationDegrees(7.0F));
            }
            case HEAD -> {
                scale = 0.030F;
                pose.translate(0.0D, -0.40D, 0.0D);
            }
            default -> {
                scale = 0.036F;
                pose.translate(0.0D, -0.42D, 0.0D);
            }
        }
        // Pixel-space mesh receives a context-specific scale; face/head proportions are
        // not flattened or stretched to fit the GUI or held-item frame.
        pose.scale(scale, scale, scale);
        rig.root.translateAndRotate(pose);
        float breathe = (float) Math.sin(age * 0.075F);
        renderLowerBody(pose, buffers, light, breathe);
        renderTorso(pose, buffers, light, breathe);
        renderArms(pose, buffers, light);
        renderHead(pose, buffers, light, age);
        renderSideHair(pose, buffers, light);
        renderHangingHair(pose, buffers, light, age);
        pose.popPose();
    }

    private void renderLowerBody(PoseStack pose, MultiBufferSource buffers, int light, float breathe) {
        // Rounded seated lap with two separately shaped bent legs and padded feet.
        // New compact seated silhouette: rounded lap, two clearly separated bent knees,
        // and small padded feet. The limbs no longer merge into one broad toy-like base.
        ellipsoid(pose, buffers, light, 0.0F, 2.62F, 0.18F, 4.28F, 1.86F, 3.18F,
                0.055F, 0.065F, 0.13F, 26, 34);
        orientedEllipsoid(pose, buffers, light, -2.48F, 1.82F, -2.08F,
                2.08F, 1.34F, 2.05F, -0.12F, 0.055F, 0.065F, 0.13F, 22, 30);
        orientedEllipsoid(pose, buffers, light, 2.48F, 1.82F, -2.08F,
                2.08F, 1.34F, 2.05F, 0.12F, 0.055F, 0.065F, 0.13F, 22, 30);
        ellipsoid(pose, buffers, light, -2.52F, 0.78F, -3.45F, 1.66F, 0.70F, 1.18F,
                0.035F, 0.045F, 0.095F, 18, 24);
        ellipsoid(pose, buffers, light, 2.52F, 0.78F, -3.45F, 1.66F, 0.70F, 1.18F,
                0.035F, 0.045F, 0.095F, 18, 24);
        ellipsoid(pose, buffers, light, 0.0F, 3.12F, 0.18F, 4.48F, 1.48F, 3.12F,
                0.055F, 0.065F, 0.12F, 24, 32);
    }

    private void renderTorso(PoseStack pose, MultiBufferSource buffers, int light, float breathe) {
        // Soft, compact uniform torso with a slightly tapered shoulder line. The new
        // silhouette is built from rounded cloth volumes rather than a rigid cube body.
        float bodyBreath = breathe * 0.045F;
        ellipsoid(pose, buffers, light, 0.0F, 7.28F, 0.10F, 3.82F, 3.78F + bodyBreath, 2.92F,
                0.025F, 0.032F, 0.075F, 30, 38);
        curvedTexture(pose, buffers, UNIFORM_FRONT, light,
                -3.22F, 10.40F, 3.22F, 4.42F, 0.0F, 7.28F, 3.82F, 3.78F, 2.92F);

        // Side and rear cloth panels wrap around the padded torso, avoiding a front-only decal.
        pose.pushPose();
        pose.translate(0.0D, 7.28D, 0.10D);
        pose.mulPose(Axis.YP.rotationDegrees(90.0F));
        curvedTexture(pose, buffers, UNIFORM_SIDE, light,
                -2.62F, 3.08F, 2.62F, -3.08F, 0.0F, 0.0F, 2.92F, 3.78F, 3.82F);
        pose.popPose();
        pose.pushPose();
        pose.translate(0.0D, 7.28D, 0.10D);
        pose.mulPose(Axis.YP.rotationDegrees(-90.0F));
        curvedTexture(pose, buffers, UNIFORM_SIDE, light,
                -2.62F, 3.08F, 2.62F, -3.08F, 0.0F, 0.0F, 2.92F, 3.78F, 3.82F);
        pose.popPose();
        pose.pushPose();
        pose.translate(0.0D, 7.28D, 0.10D);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        curvedTexture(pose, buffers, UNIFORM_SIDE, light,
                -3.22F, 4.42F, 3.22F, -4.42F, 0.0F, 0.0F, 3.82F, 3.78F, 2.92F);
        pose.popPose();

        // Muichiro's high dark collar, pale waist wrap and three separate brass buttons.
        ellipsoid(pose, buffers, light, 0.0F, 10.05F, -1.42F, 2.46F, 0.82F, 1.42F,
                0.012F, 0.018F, 0.045F, 22, 30);
        ellipsoid(pose, buffers, light, 0.0F, 4.72F, -2.58F, 3.54F, 0.43F, 0.34F,
                0.74F, 0.75F, 0.72F, 22, 34);
        ellipsoid(pose, buffers, light, 0.0F, 4.72F, -2.88F, 0.48F, 0.31F, 0.13F,
                0.50F, 0.52F, 0.55F, 14, 18);
        for (int i = 0; i < 3; i++) {
            float y = 8.98F - i * 1.42F;
            ellipsoid(pose, buffers, light, 0.0F, y, -2.84F, 0.24F, 0.24F, 0.12F,
                    0.37F, 0.25F, 0.09F, 14, 18);
            ellipsoid(pose, buffers, light, 0.0F, y + 0.015F, -2.95F, 0.16F, 0.16F, 0.07F,
                    0.90F, 0.70F, 0.30F, 14, 18);
            ellipsoid(pose, buffers, light, -0.04F, y + 0.06F, -3.01F, 0.042F, 0.042F, 0.022F,
                    1.0F, 0.90F, 0.60F, 10, 12);
        }

        // Fine paired embroidery stitches read as thread on cloth rather than a shiny toy seam.
        for (int stitch = 0; stitch < 5; stitch++) {
            double y = 9.28D - stitch * 0.20D;
            double x = 3.12D - stitch * 0.12D;
            double nx = x / 3.82D;
            double ny = (y - 7.28D) / 3.78D;
            double surfaceZ = 0.10D - 2.92D * Math.sqrt(Math.max(0.08D, 1.0D - nx * nx - ny * ny)) - 0.035D;
            segment(pose, buffers, light, new Vec3(-x, y, surfaceZ),
                    new Vec3(-x + 0.075D, y - 0.045D, surfaceZ - 0.015D), 0.018F, 0.36F, 0.48F, 0.52F);
            segment(pose, buffers, light, new Vec3(x, y, surfaceZ),
                    new Vec3(x - 0.075D, y - 0.045D, surfaceZ - 0.015D), 0.018F, 0.36F, 0.48F, 0.52F);
        }
    }

    private void renderArms(PoseStack pose, MultiBufferSource buffers, int light) {
        // Short, softly padded sleeves are independently posed from the shoulder pivots.
        pose.pushPose();
        rig.leftArm.translateAndRotate(pose);
        ellipsoid(pose, buffers, light, 1.08F, -0.92F, -0.34F, 1.30F, 2.34F, 1.35F,
                0.025F, 0.032F, 0.075F, 22, 30);
        ellipsoid(pose, buffers, light, 1.43F, -2.34F, -0.60F, 1.08F, 0.52F, 1.12F,
                0.10F, 0.14F, 0.21F, 18, 24);
        pose.popPose();

        pose.pushPose();
        rig.rightArm.translateAndRotate(pose);
        ellipsoid(pose, buffers, light, -1.08F, -0.92F, -0.34F, 1.30F, 2.34F, 1.35F,
                0.025F, 0.032F, 0.075F, 22, 30);
        ellipsoid(pose, buffers, light, -1.43F, -2.34F, -0.60F, 1.08F, 0.52F, 1.12F,
                0.10F, 0.14F, 0.21F, 18, 24);
        pose.popPose();

        // Small hands meet gently at the chest; their palms remain below the face and eyes.
        ellipsoid(pose, buffers, light, -0.43F, 7.34F, -3.20F, 0.72F, 0.62F, 0.63F,
                0.92F, 0.80F, 0.77F, 18, 24);
        ellipsoid(pose, buffers, light, 0.43F, 7.34F, -3.20F, 0.72F, 0.62F, 0.63F,
                0.96F, 0.85F, 0.81F, 18, 24);
        ellipsoid(pose, buffers, light, 0.0F, 7.08F, -3.55F, 0.31F, 0.31F, 0.20F,
                0.95F, 0.84F, 0.80F, 14, 18);
    }

    private void renderHead(PoseStack pose, MultiBufferSource buffers, int light, float age) {
        pose.pushPose();
        rig.head.translateAndRotate(pose);
        // Rounded fleece head and a rear-weighted hair mass. The old crown was a very
        // wide, front-projecting ellipsoid; from the front it read as a black top hat and
        // covered the forehead. Keep the hair behind the face and build a softer crown.
        ellipsoid(pose, buffers, light, 0.0F, 0.0F, 0.0F, 6.35F, 5.85F, 4.72F,
                0.96F, 0.87F, 0.82F, 40, 52);
        ellipsoid(pose, buffers, light, 0.0F, -0.12F, 1.54F, 6.12F, 5.52F, 3.10F,
                0.026F, 0.040F, 0.105F, 36, 48);
        // Replace the old flat crown/cap silhouette with a rounded, overlapping hair mass.
        // The crown sits inside the head contour; individual locks build the upper outline
        // so the plush cannot read as a cylindrical hat from the front or side.
        ellipsoid(pose, buffers, light, 0.0F, 4.12F, 0.78F, 5.38F, 1.68F, 3.18F,
                0.030F, 0.047F, 0.125F, 34, 46);
        orientedEllipsoid(pose, buffers, light, -3.42F, 4.48F, 0.18F,
                1.76F, 1.54F, 2.04F, -0.24F, 0.035F, 0.052F, 0.145F, 20, 26);
        orientedEllipsoid(pose, buffers, light, -1.38F, 5.03F, -0.02F,
                1.62F, 1.36F, 1.92F, -0.10F, 0.040F, 0.060F, 0.16F, 20, 26);
        orientedEllipsoid(pose, buffers, light, 1.24F, 5.02F, -0.02F,
                1.62F, 1.34F, 1.92F, 0.10F, 0.035F, 0.054F, 0.145F, 20, 26);
        orientedEllipsoid(pose, buffers, light, 3.48F, 4.44F, 0.18F,
                1.74F, 1.56F, 2.02F, 0.24F, 0.030F, 0.047F, 0.125F, 20, 26);
        // Two rear swept tufts create a softer crown-to-back transition and break the
        // continuous outline when viewed from above or three-quarter angles.
        orientedEllipsoid(pose, buffers, light, -2.08F, 3.70F, 2.52F,
                1.68F, 1.28F, 1.52F, -0.16F, 0.025F, 0.040F, 0.105F, 18, 24);
        orientedEllipsoid(pose, buffers, light, 2.02F, 3.72F, 2.50F,
                1.66F, 1.28F, 1.52F, 0.16F, 0.025F, 0.040F, 0.105F, 18, 24);

        // Sculpted facial features replace the old flat decal. Each eye is layered in
        // depth (socket, soft sclera, turquoise iris, pupil and catchlights), so the face
        // remains readable at oblique angles in both world and hand-held views.
        renderFace(pose, buffers, light, age);

        // Layered bangs frame, but do not cover, the expressive turquoise eyes.
        orientedEllipsoid(pose, buffers, light, -3.62F, 3.48F, -3.72F, 1.78F, 1.02F, 0.92F, -0.20F,
                0.035F, 0.050F, 0.13F, 18, 24);
        orientedEllipsoid(pose, buffers, light, -1.30F, 3.82F, -4.02F, 1.52F, 0.92F, 0.82F, -0.07F,
                0.040F, 0.058F, 0.15F, 18, 24);
        ellipsoid(pose, buffers, light, 1.10F, 3.72F, -4.02F, 1.48F, 0.88F, 0.82F,
                0.035F, 0.052F, 0.14F, 18, 24);
        orientedEllipsoid(pose, buffers, light, 3.55F, 3.38F, -3.70F, 1.72F, 1.06F, 0.96F, 0.18F,
                0.035F, 0.050F, 0.13F, 18, 24);

        // Small petal-shaped turquoise clips remain visible on both sides of the bangs.
        flower(pose, buffers, light, -5.15F, 2.60F, -4.18F, age);
        flower(pose, buffers, light, 5.15F, 2.60F, -4.18F, age + 13.0F);
        // Soft side strands give the silhouette shape when viewed from the profile.
        for (int side : new int[]{-1, 1}) {
            for (int i = 0; i < 3; i++) {
                float x = side * (5.65F + i * 0.20F);
                orientedEllipsoid(pose, buffers, light, x, -1.3F - i * 1.75F, 0.08F + i * 0.18F,
                        0.32F, 3.1F, 0.50F, side * (0.045F + i * 0.025F),
                        0.045F, 0.055F, 0.12F, 14, 18);
            }
        }
        pose.popPose();
    }

    private void renderFace(PoseStack pose, MultiBufferSource buffers, int light, float age) {
        for (int side : new int[]{-1, 1}) {
            float eyeX = side * 2.05F;
            float eyeY = -0.48F;
            float eyeZ = faceSurfaceZ(eyeX, eyeY) - 0.045F;
            ellipsoid(pose, buffers, light, eyeX, eyeY, eyeZ,
                    1.18F, 0.93F, 0.30F, 0.12F, 0.075F, 0.105F, 22, 28);
            if (rig.blink()) {
                // A soft curved closed-eye line gives a clean, symmetrical blink frame.
                segment(pose, buffers, light, new Vec3(eyeX - 0.82D, eyeY - 0.02D, eyeZ - 0.24D),
                        new Vec3(eyeX + 0.82D, eyeY - 0.02D, eyeZ - 0.24D),
                        0.095F, 0.10F, 0.085F, 0.13F);
            } else {
                ellipsoid(pose, buffers, light, eyeX, eyeY, eyeZ - 0.22F,
                        0.99F, 0.75F, 0.18F, 0.95F, 0.94F, 0.88F, 22, 28);
                ellipsoid(pose, buffers, light, eyeX + side * 0.04F, eyeY - 0.025F, eyeZ - 0.365F,
                        0.56F, 0.62F, 0.16F, 0.12F, 0.72F, 0.77F, 22, 28);
                ellipsoid(pose, buffers, light, eyeX + side * 0.05F, eyeY - 0.075F, eyeZ - 0.49F,
                        0.285F, 0.43F, 0.105F, 0.018F, 0.075F, 0.115F, 18, 22);
                ellipsoid(pose, buffers, light, eyeX - side * 0.18F, eyeY + 0.24F, eyeZ - 0.56F,
                        0.19F, 0.22F, 0.075F, 1.0F, 1.0F, 0.98F, 14, 18);
                ellipsoid(pose, buffers, light, eyeX + side * 0.18F, eyeY - 0.26F, eyeZ - 0.555F,
                        0.085F, 0.10F, 0.05F, 0.72F, 0.95F, 1.0F, 12, 16);
            }
            // Gentle dark brows sit under the bangs without obscuring the sleepy eyes.
            orientedEllipsoid(pose, buffers, light, eyeX, 0.76F, eyeZ + 0.05F,
                    0.66F, 0.105F, 0.13F, side * -0.045F,
                    0.035F, 0.052F, 0.095F, 14, 18);
            float cheekX = side * 3.72F;
            float cheekY = -2.00F;
            ellipsoid(pose, buffers, light, cheekX, cheekY, faceSurfaceZ(cheekX, cheekY) - 0.045F,
                    0.56F, 0.24F, 0.12F, 0.92F, 0.44F, 0.50F, 16, 22);
        }
        float noseZ = faceSurfaceZ(0.0F, -1.58F) - 0.055F;
        ellipsoid(pose, buffers, light, 0.0F, -1.58F, noseZ,
                0.16F, 0.12F, 0.085F, 0.89F, 0.69F, 0.63F, 12, 16);
        float mouthZ = faceSurfaceZ(0.0F, -2.34F) - 0.04F;
        if (rig.smile()) {
            segment(pose, buffers, light, new Vec3(-0.34D, -2.36D, mouthZ),
                    new Vec3(0.34D, -2.36D, mouthZ), 0.060F, 0.42F, 0.16F, 0.22F);
        } else {
            ellipsoid(pose, buffers, light, 0.0F, -2.36F, mouthZ,
                    0.22F, 0.105F, 0.075F, 0.40F, 0.15F, 0.20F, 12, 16);
        }
    }

    private static float faceSurfaceZ(float x, float y) {
        double inside = Math.max(0.08D, 1.0D - (x * x) / (6.35D * 6.35D) - (y * y) / (5.85D * 5.85D));
        return (float) (-4.72D * Math.sqrt(inside));
    }

    private void renderSideHair(PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        rig.leftHair.translateAndRotate(pose);
        ellipsoid(pose, buffers, light, -0.95F, -5.55F, 0.28F, 1.38F, 6.78F, 1.82F,
                0.025F, 0.035F, 0.09F, 24, 30);
        ellipsoid(pose, buffers, light, -0.95F, -8.75F, -0.10F, 1.32F, 2.48F, 1.62F,
                0.035F, 0.12F, 0.20F, 20, 26);
        ellipsoid(pose, buffers, light, -0.95F, -10.70F, -0.12F, 1.20F, 1.48F, 1.42F,
                0.055F, 0.34F, 0.43F, 18, 24);
        ellipsoid(pose, buffers, light, -0.95F, -11.65F, -0.12F, 1.08F, 0.72F, 1.26F,
                0.08F, 0.53F, 0.61F, 16, 22);
        pose.popPose();

        pose.pushPose();
        rig.rightHair.translateAndRotate(pose);
        ellipsoid(pose, buffers, light, 0.95F, -5.55F, 0.28F, 1.38F, 6.78F, 1.82F,
                0.025F, 0.035F, 0.09F, 24, 30);
        ellipsoid(pose, buffers, light, 0.95F, -8.75F, -0.10F, 1.32F, 2.48F, 1.62F,
                0.035F, 0.12F, 0.20F, 20, 26);
        ellipsoid(pose, buffers, light, 0.95F, -10.70F, -0.12F, 1.20F, 1.48F, 1.42F,
                0.055F, 0.34F, 0.43F, 18, 24);
        ellipsoid(pose, buffers, light, 0.95F, -11.65F, -0.12F, 1.08F, 0.72F, 1.26F,
                0.08F, 0.53F, 0.61F, 16, 22);
        pose.popPose();
    }

    private void renderHangingHair(PoseStack pose, MultiBufferSource buffers, int light, float age) {
        pose.pushPose();
        rig.rearHair.translateAndRotate(pose);
        for (int i = -2; i <= 2; i++) {
            float x = i * 2.05F;
            float sway = (float) Math.sin(age * 0.033F + i * 0.72F) * 0.10F;
            ellipsoid(pose, buffers, light, x + sway, -5.10F, 0.20F + Math.abs(i) * 0.12F,
                    1.12F, 6.45F - Math.abs(i) * 0.30F, 1.16F,
                    0.025F, 0.035F, 0.09F, 18, 24);
            ellipsoid(pose, buffers, light, x + sway, -9.20F, 0.10F,
                    1.02F, 2.10F, 1.10F, 0.035F, 0.18F, 0.25F, 16, 22);
            ellipsoid(pose, buffers, light, x + sway, -10.72F, 0.08F,
                    0.88F, 1.18F, 0.98F, 0.07F, 0.45F, 0.56F, 14, 18);
        }
        pose.popPose();
    }

    private static void flower(PoseStack pose, MultiBufferSource buffers, int light,
                               float x, float y, float z, float age) {
        float pulse = 1.0F + 0.035F * (float) Math.sin(age * 0.05F);
        for (int i = 0; i < 5; i++) {
            double angle = i * Math.PI * 2.0D / 5.0D;
            ellipsoid(pose, buffers, light,
                    x + (float) Math.cos(angle) * 0.18F * pulse,
                    y + (float) Math.sin(angle) * 0.18F * pulse, z,
                    0.14F, 0.19F, 0.10F, 0.08F, 0.52F, 0.62F, 10, 12);
        }
        ellipsoid(pose, buffers, light, x, y, z - 0.10F, 0.12F, 0.12F, 0.10F,
                0.95F, 0.98F, 1.0F, 10, 12);
    }

    private static void orientedEllipsoid(PoseStack pose, MultiBufferSource buffers, int light,
                                          float x, float y, float z, float rx, float ry, float rz,
                                          float angle, float red, float green, float blue,
                                          int rings, int sides) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.ZP.rotation(angle));
        ellipsoid(pose, buffers, light, 0.0F, 0.0F, 0.0F, rx, ry, rz,
                red, green, blue, rings, sides);
        pose.popPose();
    }

    private static void ellipsoid(PoseStack pose, MultiBufferSource buffers, int light,
                                  float cx, float cy, float cz, float rx, float ry, float rz,
                                  float red, float green, float blue, int rings, int sides) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        PoseStack.Pose current = pose.last();
        Matrix4f matrix = current.pose();
        int actualRings = Math.max(7, Math.min(rings, Math.round(rings * meshScale)));
        int actualSides = Math.max(10, Math.min(sides, Math.round(sides * meshScale)));
        SphereSamples sample = samples(actualRings, actualSides);
        for (int lat = 0; lat < actualRings; lat++) {
            for (int lon = 0; lon < actualSides; lon++) {
                meshVertex(out, current, matrix, cx, cy, cz, rx, ry, rz,
                        sample, lat, lon, red, green, blue, light);
                meshVertex(out, current, matrix, cx, cy, cz, rx, ry, rz,
                        sample, lat + 1, lon, red, green, blue, light);
                meshVertex(out, current, matrix, cx, cy, cz, rx, ry, rz,
                        sample, lat + 1, lon + 1, red, green, blue, light);
                meshVertex(out, current, matrix, cx, cy, cz, rx, ry, rz,
                        sample, lat, lon + 1, red, green, blue, light);
            }
        }
    }

    private static SphereSamples samples(int rings, int sides) {
        long key = ((long) rings << 32) | (sides & 0xffffffffL);
        return SAMPLE_CACHE.computeIfAbsent(key, ignored -> new SphereSamples(rings, sides));
    }

    private static void meshVertex(VertexConsumer out, PoseStack.Pose pose, Matrix4f matrix,
                                   float cx, float cy, float cz, float rx, float ry, float rz,
                                   SphereSamples sample, int lat, int lon,
                                   float red, float green, float blue, int light) {
        int wrappedLon = Math.min(lon, sample.sinLongitude.length - 1);
        double cosPhi = sample.cosLatitude[lat];
        double sinPhi = sample.sinLatitude[lat];
        double cosTheta = sample.cosLongitude[wrappedLon];
        double sinTheta = sample.sinLongitude[wrappedLon];
        float x = cx + (float) (rx * cosPhi * cosTheta);
        float y = cy + (float) (ry * sinPhi);
        float z = cz + (float) (rz * cosPhi * sinTheta);
        double nx = cosPhi * cosTheta / rx;
        double ny = sinPhi / ry;
        double nz = cosPhi * sinTheta / rz;
        double normalLength = Math.sqrt(nx * nx + ny * ny + nz * nz);
        out.vertex(matrix, x, y, z).color(red, green, blue, 1.0F)
                .uv((float) lon / Math.max(1, sample.sinLongitude.length - 1),
                        (float) lat / Math.max(1, sample.sinLatitude.length - 1))
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(), (float) (nx / normalLength), (float) (ny / normalLength),
                        (float) (nz / normalLength)).endVertex();
    }

    private static void curvedTexture(PoseStack pose, MultiBufferSource buffers, ResourceLocation texture,
                                      int light, float left, float top, float right, float bottom,
                                      float cx, float cy, float rx, float ry, float rz) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose current = pose.last();
        Matrix4f matrix = current.pose();
        for (int row = 0; row < patchRows; row++) {
            float v0 = row / (float) patchRows;
            float v1 = (row + 1) / (float) patchRows;
            float y0 = top + (bottom - top) * v0;
            float y1 = top + (bottom - top) * v1;
            for (int col = 0; col < patchColumns; col++) {
                float u0 = col / (float) patchColumns;
                float u1 = (col + 1) / (float) patchColumns;
                float x0 = left + (right - left) * u0;
                float x1 = left + (right - left) * u1;
                patchVertex(out, current, matrix, x0, y0, u0, v0, cx, cy, rx, ry, rz, light);
                patchVertex(out, current, matrix, x0, y1, u0, v1, cx, cy, rx, ry, rz, light);
                patchVertex(out, current, matrix, x1, y1, u1, v1, cx, cy, rx, ry, rz, light);
                patchVertex(out, current, matrix, x1, y0, u1, v0, cx, cy, rx, ry, rz, light);
            }
        }
    }

    private static void patchVertex(VertexConsumer out, PoseStack.Pose pose, Matrix4f matrix,
                                    float x, float y, float u, float v, float cx, float cy,
                                    float rx, float ry, float rz, int light) {
        double nx = (x - cx) / rx;
        double ny = (y - cy) / ry;
        double inside = Math.max(0.08D, 1.0D - nx * nx - ny * ny);
        float z = (float) (-rz * Math.sqrt(inside) - 0.055D);
        double normalX = (x - cx) / (rx * rx);
        double normalY = (y - cy) / (ry * ry);
        double normalZ = -Math.sqrt(inside) / rz;
        double length = Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
        out.vertex(matrix, x, y, z).color(1.0F, 1.0F, 1.0F, 1.0F).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(), (float) (normalX / length), (float) (normalY / length),
                        (float) (normalZ / length)).endVertex();
    }

    private static void segment(PoseStack pose, MultiBufferSource buffers, int light,
                                Vec3 from, Vec3 to, float width, float red, float green, float blue) {
        Vec3 delta = to.subtract(from);
        if (delta.lengthSqr() < 1.0E-7D) return;
        Vec3 side = delta.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (side.lengthSqr() < 1.0E-6D) side = delta.cross(new Vec3(1.0D, 0.0D, 0.0D));
        side = side.normalize().scale(width);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        Matrix4f m = pose.last().pose();
        Vec3 a = from.add(side), b = from.subtract(side), c = to.add(side), d = to.subtract(side);
        vertex(out, m, a, red, green, blue, light);
        vertex(out, m, b, red, green, blue, light);
        vertex(out, m, c, red, green, blue, light);
        vertex(out, m, b, red, green, blue, light);
        vertex(out, m, d, red, green, blue, light);
        vertex(out, m, c, red, green, blue, light);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 p,
                               float red, float green, float blue, int light) {
        out.vertex(matrix, (float) p.x, (float) p.y, (float) p.z).color(red, green, blue, 1.0F)
                .uv(0.0F, 0.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(0.0F, 1.0F, 0.0F).endVertex();
    }
}
