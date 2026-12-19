package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.block.MuichiroPlushBlockEntity;
import com.example.minichaos.registry.MiniChaosClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * Custom smooth-mesh chibi plush renderer. The character is built from shaded ellipsoids
 * and curved texture patches rather than a stack of Minecraft cubes or a flat skin plane.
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

    // Block-entity meshes are generated procedurally, so select a per-frame LOD before drawing.
    // The renderer runs on Minecraft's render thread; these values are shared by its helper methods.
    private static float activeMeshScale = 0.76F;
    private static int activeSurfaceColumns = 42;
    private static int activeSurfaceRows = 32;
    private static final Map<Long, SphereSamples> SPHERE_SAMPLES = new HashMap<>();

    private static final class SphereSamples {
        final double[] sinLat, cosLat, sinLon, cosLon;
        SphereSamples(int rings, int sides) {
            sinLat = new double[rings + 1];
            cosLat = new double[rings + 1];
            sinLon = new double[sides + 1];
            cosLon = new double[sides + 1];
            for (int lat = 0; lat <= rings; lat++) {
                double phi = -Math.PI * .5D + Math.PI * lat / rings;
                sinLat[lat] = Math.sin(phi);
                cosLat[lat] = Math.cos(phi);
            }
            for (int lon = 0; lon <= sides; lon++) {
                double theta = Math.PI * 2.0D * lon / sides;
                sinLon[lon] = Math.sin(theta);
                cosLon[lon] = Math.cos(theta);
            }
        }
    }

    private static SphereSamples samples(int rings, int sides) {
        long key = ((long) rings << 32) | (sides & 0xffffffffL);
        return SPHERE_SAMPLES.computeIfAbsent(key, ignored -> new SphereSamples(rings, sides));
    }

    private final MuichiroPlushModel animation;

    public MuichiroPlushRenderer(BlockEntityRendererProvider.Context context) {
        this.animation = new MuichiroPlushModel(context.bakeLayer(MuichiroPlushModel.LAYER));
    }

    @Override
    public void render(MuichiroPlushBlockEntity entity, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (entity.getLevel() == null) return;
        // Avoid rebuilding the very dense plush mesh when it is too far away to read.
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 blockCenter = Vec3.atCenterOf(entity.getBlockPos());
        double distanceSq = camera.distanceToSqr(blockCenter);
        if (distanceSq > 72.0D * 72.0D) return;
        updateMeshLod(distanceSq);

        long tick = entity.getLevel().getGameTime();
        int offset = Math.floorMod(entity.getBlockPos().hashCode(), 137);
        float age = tick + partialTick + offset;
        int cycle = Math.floorMod((int)(tick + offset), 240);
        boolean blink = (cycle >= 92 && cycle < 96) || (cycle >= 211 && cycle < 214);
        boolean smile = (cycle >= 108 && cycle < 114) || (cycle >= 224 && cycle < 230);
        animation.animate(age, blink, smile);

        BlockState state = entity.getBlockState();
        Direction facing = state.hasProperty(com.example.minichaos.block.MuichiroPlushBlock.FACING)
                ? state.getValue(com.example.minichaos.block.MuichiroPlushBlock.FACING) : Direction.NORTH;
        float rotation = switch (facing) {
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };
        int light = Math.max(packedLight, LevelRenderer.getLightColor(entity.getLevel(), entity.getBlockPos()));
        float breathe = (float)Math.sin(age * 0.075F);

        poseStack.pushPose();
        poseStack.translate(.5D, .035D, .5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotation));
        // Keep the plush inside its one-block footprint while preserving its full seated height.
        poseStack.scale(1.0F / 16.0F, -1.76F / 16.0F, 1.0F / 16.0F);
        // The long side locks reach the floor; this offset seats the legs and hair ends on the block top.
        poseStack.translate(0.0D, animation.root.y + breathe * .035D + 3.40D, 0.0D);

        // Seated lower body: rounded lap, two soft bent legs and plush feet.
        ellipsoid(poseStack,buffers,light,0,-2.55F,-.45F,4.95F,1.72F,3.55F, .105F,.12F,.20F,22,28);
        ellipsoid(poseStack,buffers,light,-2.68F,-1.50F,-1.72F,2.72F,1.60F,3.38F, .075F,.09F,.16F,18,24);
        ellipsoid(poseStack,buffers,light, 2.68F,-1.50F,-1.72F,2.72F,1.60F,3.38F, .075F,.09F,.16F,18,24);
        ellipsoid(poseStack,buffers,light,-2.72F,-1.62F,-4.12F,2.02F,1.12F,1.12F, .10F,.13F,.22F,16,22);
        ellipsoid(poseStack,buffers,light, 2.72F,-1.62F,-4.12F,2.02F,1.12F,1.12F, .10F,.13F,.22F,16,22);

        // Soft rounded torso with a raised black uniform collar.
        ellipsoid(poseStack,buffers,light,0,-5.42F,0.02F,4.30F,3.95F + breathe*.045F,3.12F,
                .035F,.045F,.095F,22,30);
        ellipsoid(poseStack,buffers,light,0,-8.06F,-.28F,2.80F,.88F,2.13F,
                .025F,.032F,.070F,18,24);
        curvedTexture(poseStack,buffers,UNIFORM_FRONT,light,
                -3.65F,-7.55F,3.65F,-2.62F, 0.0F,-5.42F,4.30F,3.95F,3.12F);
        // Tailored fabric continues around the sides and back; the plush is not a front-only prop.
        poseStack.pushPose();
        poseStack.translate(0.0D,-5.42D,0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
        curvedTexture(poseStack,buffers,UNIFORM_SIDE,light,
                -2.75F,-2.70F,2.75F,2.70F,0.0F,0.0F,3.12F,3.95F,4.30F);
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(0.0D,-5.42D,0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
        curvedTexture(poseStack,buffers,UNIFORM_SIDE,light,
                -2.75F,-2.70F,2.75F,2.70F,0.0F,0.0F,3.12F,3.95F,4.30F);
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(0.0D,-5.42D,0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        curvedTexture(poseStack,buffers,UNIFORM_SIDE,light,
                -3.65F,-2.62F,3.65F,2.62F,0.0F,0.0F,4.30F,3.95F,3.12F);
        poseStack.popPose();

        // Arms lean naturally inward so the palms meet at the chest.
        animatedArm(poseStack,buffers,light,-2.32F,-6.12F,-2.05F,1.28F,2.65F,1.38F,
                -.62F,animation.leftArm.xRot);
        animatedArm(poseStack,buffers,light,2.32F,-6.12F,-2.05F,1.28F,2.65F,1.38F,
                .62F,animation.rightArm.xRot);
        ellipsoid(poseStack,buffers,light,-.48F,-5.93F,-3.47F,.88F,.88F,.76F,
                .86F,.78F,.76F,16,20);
        ellipsoid(poseStack,buffers,light, .48F,-5.93F,-3.47F,.88F,.88F,.76F,
                .94F,.84F,.82F,16,20);

        // Three embroidered-looking brass buttons, matching the dark uniform on the plush references.
        for (int i=0;i<3;i++) {
            float by = -4.30F - i * 1.02F;
            ellipsoid(poseStack,buffers,light,0,by,-3.08F,.205F,.205F,.105F,
                    .38F,.27F,.105F,12,16);
            ellipsoid(poseStack,buffers,light,0,by,-3.16F,.145F,.145F,.065F,
                    .84F,.64F,.27F,12,16);
            ellipsoid(poseStack,buffers,light,-.045F,by+.045F,-3.22F,.035F,.035F,.022F,
                    .98F,.84F,.54F,8,10);
        }
        // Soft light-grey wrap belt follows the rounded torso, with a small stitched buckle.
        beltBand(poseStack,buffers,light,-6.98F,-5.42F,.02F,4.30F,3.95F,3.12F);
        ellipsoid(poseStack,buffers,light,0,-6.98F,-2.96F,.50F,.32F,.115F,
                .62F,.66F,.70F,16,20);
        ellipsoid(poseStack,buffers,light,0,-6.98F,-3.075F,.29F,.16F,.045F,
                .19F,.22F,.26F,14,18);
        // Tailored seams, cuff piping and soft fabric folds make the uniform read as clothing, not a plain blob.
        segment(poseStack,buffers,light,new Vec3(-3.25,-7.50,-2.68),new Vec3(-2.55,-8.32,-2.88),.045F,.12F,.16F,.25F);
        segment(poseStack,buffers,light,new Vec3(3.25,-7.50,-2.68),new Vec3(2.55,-8.32,-2.88),.045F,.12F,.16F,.25F);
        segment(poseStack,buffers,light,new Vec3(-3.05,-3.18,-2.67),new Vec3(-1.45,-2.88,-2.97),.035F,.18F,.23F,.32F);
        segment(poseStack,buffers,light,new Vec3(3.05,-3.18,-2.67),new Vec3(1.45,-2.88,-2.97),.035F,.18F,.23F,.32F);
        ellipsoid(poseStack,buffers,light,-2.45F,-7.38F,-2.34F,1.22F,.43F,.88F,.42F,.45F,.48F,18,24);
        ellipsoid(poseStack,buffers,light,2.45F,-7.38F,-2.34F,1.22F,.43F,.88F,.42F,.45F,.48F,18,24);
        ellipsoid(poseStack,buffers,light,-2.32F,-3.70F,-3.06F,.66F,.18F,.18F,.09F,.67F,.73F,14,18);
        ellipsoid(poseStack,buffers,light,2.32F,-3.70F,-3.06F,.66F,.18F,.18F,.09F,.67F,.73F,14,18);

        // The head has a true rounded volume; the facial art is wrapped over its front curvature.
        poseStack.pushPose();
        animation.head.translateAndRotate(poseStack);
        ellipsoid(poseStack,buffers,light,0,-3.72F,.03F,6.42F,6.05F,5.02F,
                .96F,.86F,.82F,42,56);
        // Soft ear contours sit partly beneath the side curtains, preserving the round anime face silhouette.
        ellipsoid(poseStack,buffers,light,-6.05F,-2.55F,-.70F,.78F,1.18F,.82F,.93F,.70F,.69F,22,30);
        ellipsoid(poseStack,buffers,light,6.05F,-2.55F,-.70F,.78F,1.18F,.82F,.93F,.70F,.69F,22,30);
        ellipsoid(poseStack,buffers,light,-6.20F,-2.55F,-1.22F,.34F,.66F,.22F,.98F,.61F,.62F,16,22);
        ellipsoid(poseStack,buffers,light,6.20F,-2.55F,-1.22F,.34F,.66F,.22F,.98F,.61F,.62F,16,22);
        // Long rear hair mass, crown and crown puffs create a consistent silhouette from every side.
        ellipsoid(poseStack,buffers,light,0,-4.05F,1.78F,6.82F,7.88F,3.18F,
                .035F,.045F,.105F,40,52);
        ellipsoid(poseStack,buffers,light,0,-8.10F,.10F,6.78F,2.62F,5.18F,
                .040F,.050F,.12F,36,48);
        ellipsoid(poseStack,buffers,light,-3.05F,-8.25F,-1.55F,2.45F,1.45F,3.20F,
                .045F,.055F,.13F,18,24);
        ellipsoid(poseStack,buffers,light, 3.05F,-8.25F,-1.55F,2.45F,1.45F,3.20F,
                .045F,.055F,.13F,18,24);

        // Separate rounded fringe locks frame the eyes instead of hiding the whole face.
        orientedEllipsoid(poseStack,buffers,light,-3.20F,-6.22F,-4.12F,1.88F,1.12F,1.16F,-.16F,
                .055F,.065F,.15F,18,24);
        ellipsoid(poseStack,buffers,light,-.95F,-6.48F,-4.35F,1.42F,.92F,1.04F,
                .055F,.065F,.15F,18,24);
        ellipsoid(poseStack,buffers,light,1.55F,-6.30F,-4.18F,1.52F,1.02F,1.10F,
                .055F,.065F,.15F,18,24);
        orientedEllipsoid(poseStack,buffers,light,3.55F,-6.08F,-3.90F,1.48F,1.04F,1.06F,.18F,
                .055F,.065F,.15F,18,24);

        // The long layered side curtains use rounded tapered-looking locks and teal terminal tufts.
        float lockSway = animation.leftLock.zRot;
        orientedEllipsoid(poseStack,buffers,light,-5.70F,-.65F,-.20F,1.38F,6.20F,2.12F,lockSway,
                .035F,.048F,.12F,20,26);
        orientedEllipsoid(poseStack,buffers,light,5.70F,-.65F,-.20F,1.38F,6.20F,2.12F,-lockSway,
                .035F,.048F,.12F,20,26);
        // Three overlapping color bands blend the navy locks into the turquoise tips.
        ellipsoid(poseStack,buffers,light,-5.68F,2.72F,-.14F,1.32F,2.35F,2.03F,
                .045F,.105F,.205F,18,24);
        ellipsoid(poseStack,buffers,light,5.68F,2.72F,-.14F,1.32F,2.35F,2.03F,
                .045F,.105F,.205F,18,24);
        ellipsoid(poseStack,buffers,light,-5.68F,3.85F,-.15F,1.31F,2.25F,2.04F,
                .055F,.245F,.355F,18,24);
        ellipsoid(poseStack,buffers,light,5.68F,3.85F,-.15F,1.31F,2.25F,2.04F,
                .055F,.245F,.355F,18,24);
        ellipsoid(poseStack,buffers,light,-5.68F,4.70F,-.16F,1.31F,2.12F,2.04F,
                .075F,.43F,.55F,18,24);
        ellipsoid(poseStack,buffers,light,5.68F,4.70F,-.16F,1.31F,2.12F,2.04F,
                .075F,.43F,.55F,18,24);
        // Narrow overlapping strands break the large hair masses into a softer anime silhouette.
        for (int strand=0; strand<5; strand++) {
            float y=-2.15F+strand*1.55F;
            float z=-1.82F-strand*.08F;
            orientedEllipsoid(poseStack,buffers,light,-6.12F,y,z,.34F,3.65F,.34F,
                    -.055F+strand*.035F,.055F,.070F,.16F,14,20);
            orientedEllipsoid(poseStack,buffers,light,6.12F,y,z,.34F,3.65F,.34F,
                    .055F-strand*.035F,.055F,.070F,.16F,14,20);
        }
        // Short turquoise strand glints sit on the outer lower locks.
        ellipsoid(poseStack,buffers,light,-6.42F,3.65F,-2.03F,.24F,2.18F,.15F,
                .12F,.66F,.75F,20,28);
        ellipsoid(poseStack,buffers,light,6.42F,3.65F,-2.03F,.24F,2.18F,.15F,
                .12F,.66F,.75F,20,28);

        // Rear cascade: individually curved locks break up the large back-hair mass from every angle.
        // The locks overlap in depth and finish in the same deep-turquoise gradient as the front fringe.
        for (int side = -1; side <= 1; side += 2) {
            for (int strand = 0; strand < 2; strand++) {
                float spread = 1.55F + strand * .58F;
                float x = side * spread;
                float z = 2.35F + (strand % 3) * .58F;
                float drift = (float)Math.sin(age * .031F + strand * .77F) * .045F;
                hairStrand(poseStack,buffers,light,
                        new Vec3(side * (spread * .72F),-8.55F,z-.25F),
                        new Vec3(x+drift,-5.65F,z+.70F),
                        new Vec3(x+drift*1.5F,.45F+strand*.10F,z+.92F),
                        new Vec3(side*(spread+.28F),5.35F-strand*.22F,z+.30F),
                        .285F+(strand%2)*.035F,.61F);
            }
        }
        // Soft, tailored lapels and raised seam piping give the black uniform a deliberate silhouette.
        orientedEllipsoid(poseStack,buffers,light,-1.75F,-7.62F,-2.66F,.48F,1.50F,.28F,-.22F,
                .055F,.070F,.12F,18,24);
        orientedEllipsoid(poseStack,buffers,light,1.75F,-7.62F,-2.66F,.48F,1.50F,.28F,.22F,
                .055F,.070F,.12F,18,24);
        segment(poseStack,buffers,light,new Vec3(-3.42F,-7.72F,-2.55F),new Vec3(-2.42F,-3.20F,-2.90F),
                .035F,.20F,.30F,.34F);
        segment(poseStack,buffers,light,new Vec3(3.42F,-7.72F,-2.55F),new Vec3(2.42F,-3.20F,-2.90F),
                .035F,.20F,.30F,.34F);
        // Fine double-stitching follows the front seams and the high collar.
        for (int stitch = 0; stitch < 8; stitch++) {
            float v = stitch / 7.0F;
            float y = -7.45F + v * 3.92F;
            float x = 2.92F - v * .78F;
            segment(poseStack,buffers,light,new Vec3(-x,y,-2.78F),new Vec3(-x+.075F,y+.055F,-2.83F),
                    .018F,.20F,.28F,.34F);
            segment(poseStack,buffers,light,new Vec3(x,y,-2.78F),new Vec3(x-.075F,y+.055F,-2.83F),
                    .018F,.20F,.28F,.34F);
        }
        // A subtle layered cuff edge gives the folded arms a finished tailored silhouette.
        segment(poseStack,buffers,light,new Vec3(-3.12F,-7.42F,-2.83F),new Vec3(-2.24F,-7.75F,-3.16F),
                .055F,.12F,.45F,.53F);
        segment(poseStack,buffers,light,new Vec3(3.12F,-7.42F,-2.83F),new Vec3(2.24F,-7.75F,-3.16F),
                .055F,.12F,.45F,.53F);
        // Tiny knuckle forms and palm seams make the clasped hands read as two joined hands.
        for (int finger=0; finger<3; finger++) {
            float fx=-.63F+finger*.63F;
            ellipsoid(poseStack,buffers,light,fx,-5.34F,-3.73F,.19F,.34F,.18F,
                    .92F,.80F,.79F,12,16);
        }

        // Individually sculpted tapered bangs: distinct strands overlap in depth and curve away from the eyes.
        float sway = animation.hairWave;
        for (int strand = 0; strand < 7; strand++) {
            float x = -4.35F + strand * 1.45F;
            float endX = x * .72F + (strand - 3) * .12F;
            float bend = (float)Math.sin(strand * 1.37F) * .24F + sway;
            hairStrand(poseStack,buffers,light,
                    new Vec3(x*.72F,-8.75F,-3.20F),
                    new Vec3(x*.92F+bend,-8.80F,-4.65F),
                    new Vec3(endX+bend*1.45F,-6.85F,-5.14F),
                    new Vec3(endX+bend,-5.62F+(strand%3)*.12F,-4.86F),
                    .42F + (strand%3)*.035F, .94F);
        }
        // Long rear and side strands are separate tube meshes with teal terminal gradients.
        for (int side = -1; side <= 1; side += 2) {
            for (int strand = 0; strand < 4; strand++) {
                float x = side * (4.72F + strand*.29F);
                float z = -1.35F + strand*.78F;
                float wave = sway * (side < 0 ? 1.0F : -1.0F) + (float)Math.sin(age*.037F+strand)*.055F;
                hairStrand(poseStack,buffers,light,
                        new Vec3(side*(4.05F+strand*.20F),-7.65F,z-1.1F),
                        new Vec3(x+wave,-5.3F,z-1.55F),
                        new Vec3(x+wave*1.8F,.25F+strand*.28F,z-.72F),
                        new Vec3(x+wave*2.2F,4.95F-strand*.30F,z-.15F),
                        .31F + strand*.025F, .58F);
            }
        }
        // Fine secondary locks catch cool highlights and separate the larger hair masses.
        for (int side = -1; side <= 1; side += 2) {
            for (int strand = 0; strand < 4; strand++) {
                float x = side * (5.05F + strand * .22F);
                float y = -4.25F + strand * 2.15F;
                float wave = sway * (side < 0 ? 1F : -1F);
                hairStrand(poseStack,buffers,light,
                        new Vec3(side*4.65F,-7.10F,-.55F+strand*.48F),
                        new Vec3(x+wave,-5.20F+strand*.16F,-2.12F+strand*.30F),
                        new Vec3(x+wave*1.5F,y,-2.38F+strand*.24F),
                        new Vec3(side*(5.25F+strand*.18F),1.20F+strand*.70F,-1.70F+strand*.32F),
                        .13F,.72F);
            }
        }
        // Crown ribbons follow the head curvature and catch light as the plush gently breathes.
        for (int strand = 0; strand < 5; strand++) {
            float x = -4.55F + strand*2.275F;
            hairStrand(poseStack,buffers,light,
                    new Vec3(x*.72F,-8.85F,-1.95F),
                    new Vec3(x*.82F,-10.05F,-2.75F),
                    new Vec3(x*.92F,-9.20F,-4.22F),
                    new Vec3(x,-7.12F,-4.66F),
                    .30F, .98F);
        }

        ResourceLocation face = blink ? (smile ? FACE_BLINK_SMILE : FACE_BLINK)
                : (smile ? FACE_SMILE : FACE_OPEN);
        curvedFace(poseStack,buffers,face,light);

        // Small five-petal turquoise clips are real rounded pieces, not plus-shaped pixels.
        flower(poseStack,buffers,light,-5.45F,-5.35F,-4.58F,age);
        flower(poseStack,buffers,light,5.45F,-5.35F,-4.58F,age+1.4F);
        poseStack.popPose();
        poseStack.popPose();
    }

    /** Smooth cubic-bezier hair lock tube with a rounded cross-section and a navy-to-teal tip gradient. */
    private static void hairStrand(PoseStack pose, MultiBufferSource buffers, int light,
                                   Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float radius, float tealStart) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        PoseStack.Pose current = pose.last();
        Matrix4f matrix = current.pose();
        final int segments = 18, sides = 10;
        for (int i = 0; i < segments; i++) {
            double u0 = i / (double)segments;
            double u1 = (i + 1) / (double)segments;
            Vec3 c0 = bezier(p0,p1,p2,p3,u0), c1 = bezier(p0,p1,p2,p3,u1);
            Vec3 tangent = bezier(p0,p1,p2,p3,Math.min(1.0,u0+.002))
                    .subtract(bezier(p0,p1,p2,p3,Math.max(0.0,u0-.002))).normalize();
            Vec3 axis = Math.abs(tangent.y) < .88 ? new Vec3(0,1,0).cross(tangent) : new Vec3(1,0,0).cross(tangent);
            axis = axis.normalize();
            Vec3 binormal = tangent.cross(axis).normalize();
            double r0 = radius * (1.0 - .72 * u0) * (.96 + .04*Math.sin(u0*Math.PI));
            double r1 = radius * (1.0 - .72 * u1) * (.96 + .04*Math.sin(u1*Math.PI));
            float[] color0 = hairColor((float)u0,tealStart);
            float[] color1 = hairColor((float)u1,tealStart);
            for (int side = 0; side < sides; side++) {
                double a0 = Math.PI * 2.0 * side / sides;
                double a1 = Math.PI * 2.0 * (side+1) / sides;
                Vec3 radial00 = axis.scale(Math.cos(a0) * .92D).add(binormal.scale(Math.sin(a0) * .52D));
                Vec3 radial01 = axis.scale(Math.cos(a1) * .92D).add(binormal.scale(Math.sin(a1) * .52D));
                Vec3 radial10 = radial00;
                Vec3 radial11 = radial01;
                Vec3 tangent1 = bezier(p0,p1,p2,p3,Math.min(1.0,u1+.002))
                        .subtract(bezier(p0,p1,p2,p3,Math.max(0.0,u1-.002))).normalize();
                Vec3 axis1 = (Math.abs(tangent1.y) < .88D
                        ? new Vec3(0,1,0).cross(tangent1) : new Vec3(1,0,0).cross(tangent1)).normalize();
                Vec3 binormal1 = tangent1.cross(axis1).normalize();
                radial10 = axis1.scale(Math.cos(a0) * .92D).add(binormal1.scale(Math.sin(a0) * .52D));
                radial11 = axis1.scale(Math.cos(a1) * .92D).add(binormal1.scale(Math.sin(a1) * .52D));
                Vec3 n00 = radial00.normalize(), n01 = radial01.normalize();
                Vec3 n10 = radial10.normalize(), n11 = radial11.normalize();
                Vec3 v00 = c0.add(radial00.scale(r0)), v01 = c0.add(radial01.scale(r0));
                Vec3 v10 = c1.add(radial10.scale(r1)), v11 = c1.add(radial11.scale(r1));
                hairVertex(out,current,matrix,v00,n00,color0,light,(float)u0,(float)(side/(double)sides));
                hairVertex(out,current,matrix,v10,n10,color1,light,(float)u1,(float)(side/(double)sides));
                hairVertex(out,current,matrix,v11,n11,color1,light,(float)u1,(float)((side+1)/(double)sides));
                hairVertex(out,current,matrix,v00,n00,color0,light,(float)u0,(float)(side/(double)sides));
                hairVertex(out,current,matrix,v11,n11,color1,light,(float)u1,(float)((side+1)/(double)sides));
                hairVertex(out,current,matrix,v01,n01,color0,light,(float)u0,(float)((side+1)/(double)sides));
            }
        }
    }

    private static Vec3 bezier(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double t) {
        double v = 1.0 - t;
        return a.scale(v*v*v).add(b.scale(3.0*v*v*t)).add(c.scale(3.0*v*t*t)).add(d.scale(t*t*t));
    }

    private static float[] hairColor(float t, float tealStart) {
        float blend = clampColor((t - tealStart) / Math.max(.001F, 1.0F - tealStart));
        blend = blend * blend * (3.0F - 2.0F * blend);
        float softShade = .012F + .012F * (float)Math.sin(t * Math.PI);
        return new float[]{.022F + .055F*blend + softShade, .030F + .49F*blend + softShade, .075F + .58F*blend + softShade};
    }

    private static void hairVertex(VertexConsumer out, PoseStack.Pose pose, Matrix4f matrix,
                                   Vec3 point, Vec3 normal, float[] color, int light, float u, float v) {
        out.vertex(matrix,(float)point.x,(float)point.y,(float)point.z)
                .color(color[0],color[1],color[2],1.0F).uv(u,v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(),(float)normal.x,(float)normal.y,(float)normal.z).endVertex();
    }

    private static void segment(PoseStack pose, MultiBufferSource buffers, int light, Vec3 a, Vec3 b,
                                float width, float red, float green, float blue) {
        Vec3 direction=b.subtract(a);
        if(direction.lengthSqr()<1.0E-8D)return;
        Vec3 side=direction.cross(new Vec3(0,1,0));
        if(side.lengthSqr()<1.0E-6D)side=direction.cross(new Vec3(1,0,0));
        side=side.normalize().scale(width);
        VertexConsumer out=buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        PoseStack.Pose current=pose.last(); Matrix4f matrix=current.pose();
        Vec3 n=direction.cross(side).normalize();
        texturedVertex(out,current,matrix,a.add(side),n,red,green,blue,light);
        texturedVertex(out,current,matrix,a.subtract(side),n,red,green,blue,light);
        texturedVertex(out,current,matrix,b.add(side),n,red,green,blue,light);
        texturedVertex(out,current,matrix,a.subtract(side),n,red,green,blue,light);
        texturedVertex(out,current,matrix,b.subtract(side),n,red,green,blue,light);
        texturedVertex(out,current,matrix,b.add(side),n,red,green,blue,light);
    }

    private static void texturedVertex(VertexConsumer out, PoseStack.Pose pose, Matrix4f matrix, Vec3 p, Vec3 n,
                                       float r,float g,float b,int light) {
        out.vertex(matrix,(float)p.x,(float)p.y,(float)p.z).color(r,g,b,1.0F).uv(0,0)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(),(float)n.x,(float)n.y,(float)n.z).endVertex();
    }

    private static void updateMeshLod(double distanceSq) {
        int quality;
        try { quality = MiniChaosClientConfig.VFX_QUALITY.get(); }
        catch (RuntimeException unavailable) { quality = 1; }
        quality = Math.max(0, Math.min(2, quality));
        int tier = distanceSq < 16.0D * 16.0D ? 0 : distanceSq < 36.0D * 36.0D ? 1 : 2;
        if (quality == 0) {
            activeSurfaceColumns = tier == 0 ? 28 : tier == 1 ? 20 : 14;
            activeSurfaceRows = tier == 0 ? 21 : tier == 1 ? 15 : 10;
            activeMeshScale = tier == 0 ? 0.62F : tier == 1 ? 0.48F : 0.36F;
        } else if (quality == 2) {
            activeSurfaceColumns = tier == 0 ? 60 : tier == 1 ? 44 : 28;
            activeSurfaceRows = tier == 0 ? 45 : tier == 1 ? 33 : 21;
            activeMeshScale = tier == 0 ? 0.96F : tier == 1 ? 0.76F : 0.54F;
        } else {
            activeSurfaceColumns = tier == 0 ? 36 : tier == 1 ? 24 : 16;
            activeSurfaceRows = tier == 0 ? 28 : tier == 1 ? 18 : 12;
            activeMeshScale = tier == 0 ? 0.78F : tier == 1 ? 0.61F : 0.43F;
        }
    }

    /** Thin textile band following the torso ellipsoid, rather than a flat floating rectangle. */
    private static void beltBand(PoseStack pose, MultiBufferSource buffers, int light,
                                 float centerY, float torsoY, float centerZ,
                                 float radiusX, float radiusY, float radiusZ) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        PoseStack.Pose current = pose.last();
        Matrix4f matrix = current.pose();
        final int steps = 48;
        final float halfHeight = .235F;
        for (int i = 0; i < steps; i++) {
            double a0 = Math.PI * 2.0D * i / steps;
            double a1 = Math.PI * 2.0D * (i + 1) / steps;
            Vec3 p0 = beltPoint(a0, centerY - halfHeight, torsoY, centerZ, radiusX, radiusY, radiusZ);
            Vec3 p1 = beltPoint(a1, centerY - halfHeight, torsoY, centerZ, radiusX, radiusY, radiusZ);
            Vec3 p2 = beltPoint(a1, centerY + halfHeight, torsoY, centerZ, radiusX, radiusY, radiusZ);
            Vec3 p3 = beltPoint(a0, centerY + halfHeight, torsoY, centerZ, radiusX, radiusY, radiusZ);
            beltVertex(out, current, matrix, p0, beltNormal(a0, centerY-halfHeight, torsoY, radiusX, radiusY, radiusZ), 0.0F, light);
            beltVertex(out, current, matrix, p1, beltNormal(a1, centerY-halfHeight, torsoY, radiusX, radiusY, radiusZ), 1.0F, light);
            beltVertex(out, current, matrix, p2, beltNormal(a1, centerY+halfHeight, torsoY, radiusX, radiusY, radiusZ), 1.0F, light);
            beltVertex(out, current, matrix, p0, beltNormal(a0, centerY-halfHeight, torsoY, radiusX, radiusY, radiusZ), 0.0F, light);
            beltVertex(out, current, matrix, p2, beltNormal(a1, centerY+halfHeight, torsoY, radiusX, radiusY, radiusZ), 1.0F, light);
            beltVertex(out, current, matrix, p3, beltNormal(a0, centerY+halfHeight, torsoY, radiusX, radiusY, radiusZ), 0.0F, light);
        }
    }

    private static Vec3 beltPoint(double angle, float y, float torsoY, float centerZ,
                                  float radiusX, float radiusY, float radiusZ) {
        double ny = (y - torsoY) / radiusY;
        double section = Math.sqrt(Math.max(.08D, 1.0D - ny * ny));
        return new Vec3(radiusX * section * Math.cos(angle), y,
                centerZ + radiusZ * section * Math.sin(angle));
    }

    private static Vec3 beltNormal(double angle, float y, float torsoY,
                                   float radiusX, float radiusY, float radiusZ) {
        double ny = (y - torsoY) / radiusY;
        return new Vec3(Math.cos(angle) / radiusX, ny / radiusY, Math.sin(angle) / radiusZ).normalize();
    }

    private static void beltVertex(VertexConsumer out, PoseStack.Pose pose, Matrix4f matrix,
                                   Vec3 point, Vec3 normal, float u, int light) {
        out.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(.90F, .91F, .88F, 1.0F).uv(u, 0.5F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z).endVertex();
    }

    private static void flower(PoseStack pose,MultiBufferSource buffers,int light,
                               float x,float y,float z,float age) {
        float pulse=1.0F+.010F*(float)Math.sin(age*.045F);
        for(int i=0;i<5;i++){
            double a=i*Math.PI*2.0/5.0;
            ellipsoid(pose,buffers,light,x+(float)Math.cos(a)*.18F* pulse,
                    y+(float)Math.sin(a)*.18F*pulse,z,.14F,.19F,.10F,.10F,.57F,.65F,10,12);
        }
        ellipsoid(pose,buffers,light,x,y,z-.10F,.12F,.12F,.10F,.92F,.94F,.98F,10,12);
    }

    private static void animatedArm(PoseStack pose,MultiBufferSource buffers,int light,
                                    float x,float y,float z,float rx,float ry,float rz,
                                    float zAngle,float xAngle) {
        pose.pushPose();
        pose.translate(x,y,z);
        pose.mulPose(Axis.XP.rotation(xAngle));
        pose.mulPose(Axis.ZP.rotation(zAngle));
        ellipsoid(pose,buffers,light,0,0,0,rx,ry,rz,.055F,.065F,.12F,18,24);
        pose.popPose();
    }

    private static void orientedEllipsoid(PoseStack pose,MultiBufferSource buffers,int light,
                                          float x,float y,float z,float rx,float ry,float rz,float angle,
                                          float red,float green,float blue,int rings,int sides) {
        pose.pushPose();
        pose.translate(x,y,z);
        pose.mulPose(Axis.ZP.rotation(angle));
        ellipsoid(pose,buffers,light,0,0,0,rx,ry,rz,red,green,blue,rings,sides);
        pose.popPose();
    }

    private static void ellipsoid(PoseStack pose,MultiBufferSource buffers,int light,
                                  float cx,float cy,float cz,float rx,float ry,float rz,
                                  float red,float green,float blue,int rings,int sides) {
        VertexConsumer out=buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        PoseStack.Pose current=pose.last();
        Matrix4f matrix=current.pose();
        int actualRings = Math.max(6, Math.min(rings, Math.round(rings * activeMeshScale)));
        int actualSides = Math.max(8, Math.min(sides, Math.round(sides * activeMeshScale)));
        float cr=clampColor(red),cg=clampColor(green),cb=clampColor(blue);
        // Reuse cached sine/cosine samples; the old renderer allocated four arrays per ellipsoid
        // on every frame, creating avoidable garbage-collection spikes.
        SphereSamples samples = samples(actualRings, actualSides);
        double[] sinLat = samples.sinLat, cosLat = samples.cosLat;
        double[] sinLon = samples.sinLon, cosLon = samples.cosLon;
        for(int lat=0;lat<actualRings;lat++){
            for(int lon=0;lon<actualSides;lon++){
                meshVertex(out,current,matrix,cx,cy,cz,rx,ry,rz,sinLat[lat],cosLat[lat],sinLon[lon],cosLon[lon],
                        (float)lon/actualSides,(float)lat/actualRings,cr,cg,cb,light);
                meshVertex(out,current,matrix,cx,cy,cz,rx,ry,rz,sinLat[lat+1],cosLat[lat+1],sinLon[lon],cosLon[lon],
                        (float)lon/actualSides,(float)(lat+1)/actualRings,cr,cg,cb,light);
                meshVertex(out,current,matrix,cx,cy,cz,rx,ry,rz,sinLat[lat+1],cosLat[lat+1],sinLon[lon+1],cosLon[lon+1],
                        (float)(lon+1)/actualSides,(float)(lat+1)/actualRings,cr,cg,cb,light);
                meshVertex(out,current,matrix,cx,cy,cz,rx,ry,rz,sinLat[lat],cosLat[lat],sinLon[lon+1],cosLon[lon+1],
                        (float)(lon+1)/actualSides,(float)lat/actualRings,cr,cg,cb,light);
            }
        }
    }

    private static void meshVertex(VertexConsumer out,PoseStack.Pose pose,Matrix4f matrix,
                                   float cx,float cy,float cz,float rx,float ry,float rz,
                                   double sinPhi,double cosPhi,double sinTheta,double cosTheta,
                                   float u,float v,float r,float g,float b,int light) {
        float x=cx+(float)(rx*cosPhi*cosTheta), y=cy+(float)(ry*sinPhi), z=cz+(float)(rz*cosPhi*sinTheta);
        double nx=cosPhi*cosTheta/rx, ny=sinPhi/ry, nz=cosPhi*sinTheta/rz;
        double n=Math.sqrt(nx*nx+ny*ny+nz*nz);
        out.vertex(matrix,x,y,z).color(r,g,b,1.0F)
                .uv(u,v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(),(float)(nx/n),(float)(ny/n),(float)(nz/n)).endVertex();
    }

    /** Curved facial atlas patch that follows the head's ellipsoid, including blink/smile frames. */
    private static void curvedFace(PoseStack pose,MultiBufferSource buffers,ResourceLocation texture,int light) {
        curvedTexture(pose,buffers,texture,light,-5.15F,-7.32F,5.15F,.12F,
                0.0F,-3.60F,6.45F,6.45F,5.05F);
    }

    /** Render a UV-mapped patch bent over an ellipsoid rather than floating as a flat billboard. */
    private static void curvedTexture(PoseStack pose,MultiBufferSource buffers,ResourceLocation texture,int light,
                                      float left,float top,float right,float bottom,
                                      float cx,float cy,float rx,float ry,float rz) {
        VertexConsumer out=buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose current=pose.last(); Matrix4f matrix=current.pose();
        final int cols=activeSurfaceColumns,rows=activeSurfaceRows;
        for(int iy=0;iy<rows;iy++){
            float v0=iy/(float)rows,v1=(iy+1)/(float)rows;
            float y0=top+(bottom-top)*v0,y1=top+(bottom-top)*v1;
            for(int ix=0;ix<cols;ix++){
                float u0=ix/(float)cols,u1=(ix+1)/(float)cols;
                float x0=left+(right-left)*u0,x1=left+(right-left)*u1;
                patchVertex(out,current,matrix,x0,y0,u0,v0,cx,cy,rx,ry,rz,light);
                patchVertex(out,current,matrix,x0,y1,u0,v1,cx,cy,rx,ry,rz,light);
                patchVertex(out,current,matrix,x1,y1,u1,v1,cx,cy,rx,ry,rz,light);
                patchVertex(out,current,matrix,x1,y0,u1,v0,cx,cy,rx,ry,rz,light);
            }
        }
    }

    private static void patchVertex(VertexConsumer out,PoseStack.Pose pose,Matrix4f matrix,
                                    float x,float y,float u,float v,float cx,float cy,
                                    float rx,float ry,float rz,int light) {
        double localX=(x-cx)/rx;
        double nx=localX,ny=(y-cy)/ry;
        double inside=Math.max(.08D,1.0D-nx*nx-ny*ny);
        float z=(float)(-rz*Math.sqrt(inside)-.055D);
        double nz=-Math.sqrt(inside)/rz;
        double normalX=(x-cx)/(rx*rx),normalY=(y-cy)/(ry*ry),normalZ=nz;
        double n=Math.sqrt(normalX*normalX+normalY*normalY+normalZ*normalZ);
        out.vertex(matrix,x,y,z).color(1.0F,1.0F,1.0F,1.0F).uv(u,v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(),(float)(normalX/n),(float)(normalY/n),(float)(normalZ/n)).endVertex();
    }

    private static float clampColor(float value){return Math.max(0.0F,Math.min(1.0F,value));}
}
