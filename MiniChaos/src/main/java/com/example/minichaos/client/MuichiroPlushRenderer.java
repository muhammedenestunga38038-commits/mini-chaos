package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.block.MuichiroPlushBlock;
import com.example.minichaos.block.MuichiroPlushBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * Complete seated Muichiro chibi plush reconstruction.
 * Its silhouette, facial proportions and hair gradient follow the approved in-game reference;
 * world placement and held-item presentation use independent transforms.
 */
public final class MuichiroPlushRenderer implements BlockEntityRenderer<MuichiroPlushBlockEntity> {
    private static final ResourceLocation FLEECE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/entity/plush_fleece_rev29.png");
    private static final ResourceLocation FACE_OPEN = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/entity/muichiro_plush_face_open.png");
    private static final ResourceLocation FACE_BLINK = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/entity/muichiro_plush_face_blink.png");
    private static final ResourceLocation FACE_SMILE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/entity/muichiro_plush_face_smile.png");

    private static final float SKIN_R = 0.96F, SKIN_G = 0.79F, SKIN_B = 0.75F;
    private static final float HAIR_R = 0.055F, HAIR_G = 0.075F, HAIR_B = 0.145F;
    private static final float HAIR_HI_R = 0.085F, HAIR_HI_G = 0.12F, HAIR_HI_B = 0.22F;
    private static final float TEAL_DARK_R = 0.075F, TEAL_DARK_G = 0.28F, TEAL_DARK_B = 0.37F;
    private static final float MINT_R = 0.23F, MINT_G = 0.62F, MINT_B = 0.70F;
    private static final float MINT_LIGHT_R = 0.39F, MINT_LIGHT_G = 0.79F, MINT_LIGHT_B = 0.82F;
    private static final float UNIFORM_R = 0.045F, UNIFORM_G = 0.058F, UNIFORM_B = 0.105F;
    private static final double HEAD_RX = 6.10D, HEAD_RY = 5.70D, HEAD_RZ = 4.72D;

    private static final Map<Long, SphereSamples> SAMPLE_CACHE = new HashMap<>();
    private static final class SphereSamples {
        final double[] sinLat, cosLat, sinLon, cosLon;
        int ringsLen() { return sinLat.length - 1; }
        int sidesLen() { return sinLon.length - 1; }
        SphereSamples(int rings, int sides) {
            sinLat = new double[rings + 1]; cosLat = new double[rings + 1];
            sinLon = new double[sides + 1]; cosLon = new double[sides + 1];
            for (int i = 0; i <= rings; i++) {
                double a = -Math.PI * 0.5D + Math.PI * i / rings;
                sinLat[i] = Math.sin(a); cosLat[i] = Math.cos(a);
            }
            for (int i = 0; i <= sides; i++) {
                double a = Math.PI * 2.0D * i / sides;
                sinLon[i] = Math.sin(a); cosLon[i] = Math.cos(a);
            }
        }
    }

    private final MuichiroPlushModel rig;

    public MuichiroPlushRenderer(BlockEntityRendererProvider.Context context) {
        this(new MuichiroPlushModel(context.bakeLayer(MuichiroPlushModel.LAYER)));
    }

    public MuichiroPlushRenderer(MuichiroPlushModel model) { this.rig = model; }

    @Override
    public void render(MuichiroPlushBlockEntity entity, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (entity.getLevel() == null) return;
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (camera.distanceToSqr(Vec3.atCenterOf(entity.getBlockPos())) > 80.0D * 80.0D) return;

        long tick = entity.getLevel().getGameTime();
        int phase = Math.floorMod(entity.getBlockPos().hashCode(), 173);
        float age = tick + partialTick + phase;
        int cycle = Math.floorMod((int) (tick + phase), 240);
        rig.animate(age, (cycle >= 92 && cycle < 98) || (cycle >= 211 && cycle < 216),
                (cycle >= 108 && cycle < 116) || (cycle >= 224 && cycle < 231));

        Direction facing = entity.getBlockState().hasProperty(MuichiroPlushBlock.FACING)
                ? entity.getBlockState().getValue(MuichiroPlushBlock.FACING) : Direction.NORTH;
        // The block faces the placing player (the normal HorizontalDirectionalBlock rule).
        // The reference face mesh itself is wound toward local -Z, so keep this orientation.
        float yaw = switch (facing) {
            case NORTH -> 0.0F;
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
        int worldLight = Math.max(packedLight,
                LevelRenderer.getLightColor(entity.getLevel(), entity.getBlockPos()));
        int light = Math.max(worldLight, 0xA000A0);

        pose.pushPose();
        pose.translate(0.5D, 0.012D, 0.5D);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        applyPivot(pose, rig.root);
        drawLowerBody(pose, buffers, light);
        drawUniform(pose, buffers, light, age);
        drawArms(pose, buffers, light);
        drawHead(pose, buffers, light, age);
        pose.popPose();
    }

    /** Independent item transforms: a face-forward display in GUI and hand contexts. */
    public void renderItem(PoseStack pose, MultiBufferSource buffers, int light,
                           int overlay, ItemDisplayContext context) {
        long tick = Minecraft.getInstance().level == null
                ? System.currentTimeMillis() / 50L : Minecraft.getInstance().level.getGameTime();
        int cycle = Math.floorMod((int) tick, 240);
        rig.animate(tick, (cycle >= 92 && cycle < 98) || (cycle >= 211 && cycle < 216),
                (cycle >= 108 && cycle < 116) || (cycle >= 224 && cycle < 231));

        pose.pushPose();
        float scale;
        switch (context) {
            case GUI -> {
                scale = 0.047F;
                pose.translate(0.0D, -0.435D, 0.0D);
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            }
            case FIXED -> {
                scale = 0.043F;
                pose.translate(0.0D, -0.405D, 0.0D);
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            }
            case GROUND -> {
                scale = 0.034F;
                pose.translate(0.0D, -0.305D, 0.0D);
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            }
            case FIRST_PERSON_RIGHT_HAND -> {
                scale = 0.041F;
                pose.translate(-0.015D, -0.395D, 0.095D);
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));
                pose.mulPose(Axis.XP.rotationDegrees(-4.0F));
            }
            case FIRST_PERSON_LEFT_HAND -> {
                scale = 0.041F;
                pose.translate(0.015D, -0.395D, 0.095D);
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));
                pose.mulPose(Axis.XP.rotationDegrees(-4.0F));
            }
            case THIRD_PERSON_RIGHT_HAND -> {
                scale = 0.037F;
                pose.translate(-0.012D, -0.385D, 0.075D);
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));
                pose.mulPose(Axis.XP.rotationDegrees(2.0F));
            }
            case THIRD_PERSON_LEFT_HAND -> {
                scale = 0.037F;
                pose.translate(0.012D, -0.385D, 0.075D);
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));
                pose.mulPose(Axis.XP.rotationDegrees(2.0F));
            }
            case HEAD -> {
                scale = 0.037F;
                pose.translate(0.0D, -0.385D, 0.0D);
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            }
            default -> {
                scale = 0.041F;
                pose.translate(0.0D, -0.405D, 0.0D);
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            }
        }
        pose.scale(scale, scale, scale);
        applyPivot(pose, rig.root);
        drawLowerBody(pose, buffers, light);
        drawUniform(pose, buffers, light, tick);
        drawArms(pose, buffers, light);
        drawHead(pose, buffers, light, tick);
        pose.popPose();
    }

    private void drawLowerBody(PoseStack p, MultiBufferSource b, int light) {
        // Seated thighs and rounded boots: soles sit just above the support surface.
        for (int side : new int[]{-1, 1}) {
            ellipsoid(p, b, light, side * 1.62F, 2.22F, -0.40F,
                    1.78F, 1.36F, 1.76F, UNIFORM_R, UNIFORM_G, UNIFORM_B, 24, 32);
            ellipsoid(p, b, light, side * 1.68F, 0.92F, -2.12F,
                    1.52F, 0.82F, 1.42F, 0.035F, 0.045F, 0.085F, 24, 32);
            ellipsoid(p, b, light, side * 1.68F, 0.22F, -2.22F,
                    1.42F, 0.16F, 1.22F, 0.12F, 0.14F, 0.19F, 18, 26);
            stitch(p, b, light, new Vec3(side * 2.55D, 1.15D, -2.45D),
                    new Vec3(side * 2.46D, 0.82D, -2.62D), 0.025F, 0.26F, 0.30F, 0.38F);
        }
        ellipsoid(p, b, light, 0.0F, 3.15F, 0.24F,
                3.18F, 1.48F, 2.55F, 0.055F, 0.07F, 0.13F, 26, 34);
    }

    private void drawUniform(PoseStack p, MultiBufferSource b, int light, float age) {
        float breath = (float) Math.sin(age * 0.075F) * 0.045F;
        // Compact uniform chest, soft shoulders and rounded waist: the head remains dominant.
        ellipsoid(p, b, light, 0.0F, 6.25F, 0.12F,
                3.30F, 3.12F + breath, 2.48F, UNIFORM_R, UNIFORM_G, UNIFORM_B, 32, 40);
        ellipsoid(p, b, light, 0.0F, 8.12F, 0.10F,
                2.82F, 1.05F, 2.18F, 0.055F, 0.071F, 0.13F, 24, 32);
        // High collar with the narrow pale insert seen in the approved design.
        ellipsoid(p, b, light, 0.0F, 9.05F, -1.55F,
                2.18F, 0.58F, 1.12F, 0.11F, 0.13F, 0.19F, 22, 28);
        ellipsoid(p, b, light, 0.0F, 8.92F, -2.17F,
                0.34F, 0.63F, 0.23F, 0.72F, 0.73F, 0.78F, 16, 20);
        // Two warm gold buttons, deliberately large enough to read at Minecraft scale.
        for (int i = 0; i < 2; i++) {
            float y = 7.22F - i * 1.42F;
            ellipsoid(p, b, light, 0.0F, y, -2.42F, 0.31F, 0.31F, 0.11F,
                    0.60F, 0.37F, 0.12F, 16, 20);
            ellipsoid(p, b, light, 0.0F, y, -2.515F, 0.19F, 0.19F, 0.055F,
                    0.96F, 0.74F, 0.31F, 14, 18);
        }
        // Pale belt and a small square buckle across the lap.
        ellipsoid(p, b, light, 0.0F, 4.18F, -1.80F,
                2.72F, 0.27F, 0.34F, 0.55F, 0.57F, 0.62F, 18, 24);
        ellipsoid(p, b, light, 0.0F, 4.18F, -2.13F,
                0.34F, 0.32F, 0.10F, 0.78F, 0.78F, 0.70F, 14, 18);
        stitch(p, b, light, new Vec3(-2.35D, 5.0D, -2.20D),
                new Vec3(2.35D, 5.0D, -2.20D), 0.018F, 0.20F, 0.25F, 0.34F);
    }

    private void drawArms(PoseStack p, MultiBufferSource b, int light) {
        p.pushPose();
        applyPivot(p, rig.leftArm);
        ellipsoid(p, b, light, -0.55F, -0.58F, -0.34F,
                1.10F, 1.72F, 1.03F, 0.055F, 0.07F, 0.13F, 22, 28);
        ellipsoid(p, b, light, -0.70F, -1.60F, -0.65F,
                0.92F, 0.34F, 0.80F, 0.20F, 0.28F, 0.39F, 16, 22);
        ellipsoid(p, b, light, -0.70F, -2.03F, -0.95F,
                0.78F, 0.58F, 0.70F, SKIN_R, SKIN_G, SKIN_B, 18, 24);
        p.popPose();

        p.pushPose();
        applyPivot(p, rig.rightArm);
        ellipsoid(p, b, light, 0.55F, -0.58F, -0.34F,
                1.10F, 1.72F, 1.03F, 0.055F, 0.07F, 0.13F, 22, 28);
        ellipsoid(p, b, light, 0.70F, -1.60F, -0.65F,
                0.92F, 0.34F, 0.80F, 0.20F, 0.28F, 0.39F, 16, 22);
        ellipsoid(p, b, light, 0.70F, -2.03F, -0.95F,
                0.78F, 0.58F, 0.70F, SKIN_R, SKIN_G, SKIN_B, 18, 24);
        p.popPose();
    }

    private void drawHead(PoseStack p, MultiBufferSource b, int light, float age) {
        p.pushPose();
        applyPivot(p, rig.head);
        // Big rounded chibi head and the reference-matched face decal.
        ellipsoid(p, b, light, 0.0F, 0.0F, 0.0F,
                (float) HEAD_RX, (float) HEAD_RY, (float) HEAD_RZ,
                0.97F, 0.82F, 0.77F, 42, 54);
        for (int side : new int[]{-1, 1}) {
            ellipsoid(p, b, light, side * 5.83F, -0.10F, -0.12F,
                    0.68F, 0.92F, 0.64F, 0.91F, 0.73F, 0.70F, 18, 24);
        }
        drawReferenceFace(p, b, light);
        drawHair(p, b, light, age);
        p.popPose();
    }

    private void drawReferenceFace(PoseStack p, MultiBufferSource buffers, int light) {
        ResourceLocation texture = rig.blink() ? FACE_BLINK : (rig.smile() ? FACE_SMILE : FACE_OPEN);
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(texture));
        Matrix4f matrix = p.last().pose();
        Matrix3f normalMatrix = p.last().normal();
        int columns = 28, rows = 20;
        double left = -4.88D, right = 4.88D;
        double top = 2.72D, bottom = -2.72D;
        // The reference crop occupies v=0.207..0.791 of the 512x512 face sheet.
        float texV0 = 0.2070F, texV1 = 0.7910F;
        for (int row = 0; row < rows; row++) {
            double v0 = row / (double) rows, v1 = (row + 1) / (double) rows;
            double y0 = top + (bottom - top) * v0;
            double y1 = top + (bottom - top) * v1;
            for (int col = 0; col < columns; col++) {
                double u0 = col / (double) columns, u1 = (col + 1) / (double) columns;
                double x0 = left + (right - left) * u0;
                double x1 = left + (right - left) * u1;
                Vec3 a = facePoint(x0, y0), d = facePoint(x1, y0);
                Vec3 c = facePoint(x1, y1), bb = facePoint(x0, y1);
                float tv0 = texV0 + (texV1 - texV0) * (float) v0;
                float tv1 = texV0 + (texV1 - texV0) * (float) v1;
                // entityTranslucent uses QUADS: emit exactly four correctly wound vertices.
                faceVertex(out, matrix, normalMatrix, a, (float) u0, tv0, light);
                faceVertex(out, matrix, normalMatrix, d, (float) u1, tv0, light);
                faceVertex(out, matrix, normalMatrix, c, (float) u1, tv1, light);
                faceVertex(out, matrix, normalMatrix, bb, (float) u0, tv1, light);
            }
        }
    }

    private void drawHair(PoseStack p, MultiBufferSource b, int light, float age) {
        float sway = (float) Math.sin(age * 0.028F) * 0.055F;
        // Rounded crown sits behind the face instead of forming a floating hat shape.
        ellipsoid(p, b, light, 0.0F, 4.15F, 0.85F,
                6.03F, 2.28F, 4.55F, HAIR_R, HAIR_G, HAIR_B, 34, 46);
        ellipsoid(p, b, light, 0.0F, 1.55F, 3.28F,
                5.52F, 3.58F, 2.18F, 0.045F, 0.064F, 0.13F, 32, 42);
        // Soft top locks give the cap a layered hairstyle rather than a single hemisphere.
        for (int i = -2; i <= 2; i++) {
            float x = i * 1.90F;
            oriented(p, b, light, x, 4.82F, -1.65F, 1.42F, 2.10F, 1.20F,
                    i * 0.035F + sway * 0.35F, HAIR_R, HAIR_G, HAIR_B, 20, 26);
        }
        // Long side locks are separate pivot groups; dark roots fade through teal into mint tips.
        p.pushPose();
        applyPivot(p, rig.leftHair);
        gradientLock(p, b, light, -0.18F + sway, -0.80F, -0.055F, 0.90F, -0.20F);
        gradientLock(p, b, light, 0.46F + sway, 0.45F, -0.035F, 0.78F, 0.18F);
        gradientLock(p, b, light, -0.72F + sway, 1.50F, -0.015F, 0.72F, 0.46F);
        p.popPose();
        p.pushPose();
        applyPivot(p, rig.rightHair);
        gradientLock(p, b, light, 0.18F - sway, -0.80F, -0.055F, 0.90F, -0.20F);
        gradientLock(p, b, light, -0.46F - sway, 0.45F, -0.035F, 0.78F, 0.18F);
        gradientLock(p, b, light, 0.72F - sway, 1.50F, -0.015F, 0.72F, 0.46F);
        p.popPose();
        // Rear locks ensure the silhouette remains recognisable from the back and sides.
        p.pushPose();
        applyPivot(p, rig.rearHair);
        for (int i = -3; i <= 3; i++) {
            float x = i * 1.43F;
            float phase = (float) Math.sin(age * 0.026F + i * 0.55F) * 0.08F;
            gradientRearLock(p, b, light, x + phase, i);
        }
        p.popPose();
        // Two turquoise flower clips sit symmetrically beside the fringe.
        p.pushPose();
        applyPivot(p, rig.frontHair);
        flower(p, b, light, -4.95F, -0.70F, 1.10F, age);
        flower(p, b, light, 4.95F, -0.70F, 1.10F, age + 6.0F);
        p.popPose();
    }

    private void gradientLock(PoseStack p, MultiBufferSource b, int light,
                              float x, float z, float lean, float width, float offset) {
        oriented(p, b, light, x, -1.70F + offset, z, width, 2.65F, 0.96F,
                lean, HAIR_R, HAIR_G, HAIR_B, 22, 28);
        oriented(p, b, light, x + lean * 0.35F, -4.22F + offset, z - 0.05F,
                width * 0.92F, 1.62F, 0.88F, lean * 1.18F,
                TEAL_DARK_R, TEAL_DARK_G, TEAL_DARK_B, 20, 26);
        oriented(p, b, light, x + lean * 0.72F, -5.72F + offset, z - 0.10F,
                width * 0.78F, 1.05F, 0.74F, lean * 1.35F,
                MINT_R, MINT_G, MINT_B, 18, 24);
        oriented(p, b, light, x + lean, -6.62F + offset, z - 0.12F,
                width * 0.58F, 0.58F, 0.60F, lean * 1.45F,
                MINT_LIGHT_R, MINT_LIGHT_G, MINT_LIGHT_B, 16, 22);
    }

    private void gradientRearLock(PoseStack p, MultiBufferSource b, int light, float x, int index) {
        oriented(p, b, light, x, -2.25F, 0.10F, 0.86F, 2.55F, 0.95F,
                x * 0.018F, HAIR_R, HAIR_G, HAIR_B, 20, 26);
        oriented(p, b, light, x + x * 0.012F, -4.72F, 0.04F,
                0.78F, 1.48F, 0.86F, x * 0.021F,
                TEAL_DARK_R, TEAL_DARK_G, TEAL_DARK_B, 18, 24);
        oriented(p, b, light, x + x * 0.018F, -6.12F, -0.02F,
                0.66F, 0.92F, 0.73F, x * 0.026F,
                MINT_R, MINT_G, MINT_B, 16, 22);
        oriented(p, b, light, x + x * 0.022F, -6.88F, -0.04F,
                0.48F, 0.44F, 0.55F, x * 0.03F,
                MINT_LIGHT_R, MINT_LIGHT_G, MINT_LIGHT_B, 14, 18);
    }

    private static void flower(PoseStack p, MultiBufferSource b, int light,
                               float x, float y, float z, float age) {
        float pulse = 1.0F + 0.025F * (float) Math.sin(age * 0.045F);
        for (int i = 0; i < 5; i++) {
            double a = i * Math.PI * 2.0D / 5.0D;
            ellipsoid(p, b, light, x + (float) Math.cos(a) * 0.22F * pulse,
                    y + (float) Math.sin(a) * 0.22F * pulse, z,
                    0.18F, 0.22F, 0.10F, 0.28F, 0.69F, 0.76F, 12, 16);
        }
        ellipsoid(p, b, light, x, y, z - 0.075F,
                0.12F, 0.12F, 0.07F, 0.94F, 0.87F, 0.60F, 10, 12);
    }

    /**
     * ModelPart pivots are authored in model pixels. The custom plush mesh is also authored
     * in model pixels and the caller has already applied its world/item scale. ModelPart's
     * translateAndRotate divides the pivot by 16, which would double-scale the pivot here;
     * translate in pixel units so the current world or held-item scale is applied exactly once.
     */
    private static void applyPivot(PoseStack pose, ModelPart part) {
        pose.translate(part.x, part.y, part.z);
        if (part.zRot != 0.0F) pose.mulPose(Axis.ZP.rotation(part.zRot));
        if (part.yRot != 0.0F) pose.mulPose(Axis.YP.rotation(part.yRot));
        if (part.xRot != 0.0F) pose.mulPose(Axis.XP.rotation(part.xRot));
    }

    private static Vec3 facePoint(double x, double y) {
        double inside = Math.max(0.075D, 1.0D - (x * x) / (HEAD_RX * HEAD_RX)
                - (y * y) / (HEAD_RY * HEAD_RY));
        return new Vec3(x, y, -HEAD_RZ * Math.sqrt(inside) - 0.075D);
    }

    private static void faceVertex(VertexConsumer out, Matrix4f matrix, Matrix3f normalMatrix,
                                   Vec3 point, float u, float v, int light) {
        double nx = point.x / (HEAD_RX * HEAD_RX);
        double ny = point.y / (HEAD_RY * HEAD_RY);
        double nz = point.z / (HEAD_RZ * HEAD_RZ);
        double n = Math.sqrt(nx * nx + ny * ny + nz * nz);
        out.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(1F, 1F, 1F, 1F).uv(u, v).overlayCoords(0)
                .uv2(light).normal(normalMatrix, (float) (nx / n), (float) (ny / n), (float) (nz / n)).endVertex();
    }

    private static void oriented(PoseStack p, MultiBufferSource b, int light,
                                 float x, float y, float z, float rx, float ry, float rz,
                                 float angle, float r, float g, float bl, int rings, int sides) {
        p.pushPose();
        p.translate(x, y, z);
        p.mulPose(Axis.ZP.rotation(angle));
        ellipsoid(p, b, light, 0, 0, 0, rx, ry, rz, r, g, bl, rings, sides);
        p.popPose();
    }

    private static void stitch(PoseStack p, MultiBufferSource b, int light, Vec3 a, Vec3 c,
                               float width, float r, float g, float bl) {
        Vec3 d = c.subtract(a);
        if (d.lengthSqr() < 1.0E-7D) return;
        Vec3 side = d.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1.0E-6D) side = d.cross(new Vec3(1, 0, 0));
        side = side.normalize().scale(width);
        VertexConsumer out = b.getBuffer(RenderType.entityCutoutNoCull(FLEECE));
        Matrix4f m = p.last().pose();
        Vec3 v0 = a.add(side), v1 = a.subtract(side), v2 = c.add(side), v3 = c.subtract(side);
        vertex(out, m, v0, r, g, bl, light); vertex(out, m, v1, r, g, bl, light);
        vertex(out, m, v2, r, g, bl, light); vertex(out, m, v1, r, g, bl, light);
        vertex(out, m, v3, r, g, bl, light); vertex(out, m, v2, r, g, bl, light);
    }

    private static void ellipsoid(PoseStack p, MultiBufferSource b, int light,
                                  float cx, float cy, float cz, float rx, float ry, float rz,
                                  float r, float g, float bl, int rings, int sides) {
        VertexConsumer out = b.getBuffer(RenderType.entityCutoutNoCull(FLEECE));
        PoseStack.Pose pose = p.last();
        Matrix4f matrix = pose.pose();
        rings = Math.max(8, rings); sides = Math.max(12, sides);
        SphereSamples samples = samples(rings, sides);
        for (int lat = 0; lat < rings; lat++) {
            for (int lon = 0; lon < sides; lon++) {
                meshVertex(out, pose, matrix, cx, cy, cz, rx, ry, rz, samples, lat, lon, r, g, bl, light);
                meshVertex(out, pose, matrix, cx, cy, cz, rx, ry, rz, samples, lat + 1, lon, r, g, bl, light);
                meshVertex(out, pose, matrix, cx, cy, cz, rx, ry, rz, samples, lat + 1, lon + 1, r, g, bl, light);
                meshVertex(out, pose, matrix, cx, cy, cz, rx, ry, rz, samples, lat, lon + 1, r, g, bl, light);
            }
        }
    }

    private static SphereSamples samples(int rings, int sides) {
        long key = ((long) rings << 32) | (sides & 0xffffffffL);
        return SAMPLE_CACHE.computeIfAbsent(key, k -> new SphereSamples(rings, sides));
    }

    private static void meshVertex(VertexConsumer out, PoseStack.Pose pose, Matrix4f matrix,
                                   float cx, float cy, float cz, float rx, float ry, float rz,
                                   SphereSamples s, int lat, int lon,
                                   float r, float g, float bl, int light) {
        int u = Math.min(lon, s.sinLon.length - 1);
        double cp = s.cosLat[lat], sp = s.sinLat[lat], ct = s.cosLon[u], st = s.sinLon[u];
        float x = cx + (float) (rx * cp * ct);
        float y = cy + (float) (ry * sp);
        float z = cz + (float) (rz * cp * st);
        double nx = cp * ct / rx, ny = sp / ry, nz = cp * st / rz;
        double n = Math.sqrt(nx * nx + ny * ny + nz * nz);
        float shade = (float) (0.94D + 0.06D * Math.sin(lat * 0.31D + lon * 0.17D));
        out.vertex(matrix, x, y, z).color(r * shade, g * shade, bl * shade, 1F)
                .uv((float) lon / s.sidesLen(), (float) lat / s.ringsLen())
                .overlayCoords(0).uv2(light)
                .normal(pose.normal(), (float) (nx / n), (float) (ny / n), (float) (nz / n)).endVertex();
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vec3 p,
                               float r, float g, float bl, int light) {
        out.vertex(m, (float) p.x, (float) p.y, (float) p.z)
                .color(r, g, bl, 1F).uv(0, 0).overlayCoords(0).uv2(light)
                .normal(0, 1, 0).endVertex();
    }
}
