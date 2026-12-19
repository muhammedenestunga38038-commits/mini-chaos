package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.block.MuichiroPlushBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

/**
 * Custom smooth-mesh chibi plush renderer. The character is built from shaded ellipsoids
 * and curved texture patches rather than a stack of Minecraft cubes or a flat skin plane.
 */
public final class MuichiroPlushRenderer implements BlockEntityRenderer<MuichiroPlushBlockEntity> {
    private static final ResourceLocation WHITE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/entity/muichiro_plush_white.png");
    private static final ResourceLocation UNIFORM_FRONT = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/uniform_front.png");
    private static final ResourceLocation FACE_OPEN = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/face_open.png");
    private static final ResourceLocation FACE_BLINK = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/face_blink.png");
    private static final ResourceLocation FACE_SMILE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/face_smile.png");
    private static final ResourceLocation FACE_BLINK_SMILE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/block/muichiro_plush/face_blink_smile.png");

    private final MuichiroPlushModel animation;

    public MuichiroPlushRenderer(BlockEntityRendererProvider.Context context) {
        this.animation = new MuichiroPlushModel(context.bakeLayer(MuichiroPlushModel.LAYER));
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
        poseStack.scale(1.76F / 16.0F, -1.76F / 16.0F, 1.76F / 16.0F);
        poseStack.translate(0.0D, animation.root.y + breathe * .035D, 0.0D);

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

        // Arms lean naturally inward so the palms meet at the chest.
        animatedArm(poseStack,buffers,light,-2.32F,-6.12F,-2.05F,1.28F,2.65F,1.38F,
                -.62F,animation.leftArm.xRot);
        animatedArm(poseStack,buffers,light,2.32F,-6.12F,-2.05F,1.28F,2.65F,1.38F,
                .62F,animation.rightArm.xRot);
        ellipsoid(poseStack,buffers,light,-.48F,-5.93F,-3.47F,.88F,.88F,.76F,
                .86F,.78F,.76F,16,20);
        ellipsoid(poseStack,buffers,light, .48F,-5.93F,-3.47F,.88F,.88F,.76F,
                .94F,.84F,.82F,16,20);

        // Turquoise bow, raised buttons and the small chest insignia are separate 3-D pieces.
        ellipsoid(poseStack,buffers,light,-.88F,-3.34F,-3.18F,1.02F,.48F,.42F,.08F,.66F,.72F,16,20);
        ellipsoid(poseStack,buffers,light, .88F,-3.34F,-3.18F,1.02F,.48F,.42F,.08F,.66F,.72F,16,20);
        ellipsoid(poseStack,buffers,light,0,-3.34F,-3.34F,.43F,.54F,.42F,.12F,.80F,.86F,14,18);
        for (int i=0;i<3;i++) {
            ellipsoid(poseStack,buffers,light,0,-4.65F-i*1.04F,-3.00F,.17F,.17F,.12F,
                    .72F,.82F,.86F,12,16);
        }
        ellipsoid(poseStack,buffers,light,1.55F,-5.10F,-3.03F,.38F,.55F,.12F,.06F,.68F,.74F,14,18);
        ellipsoid(poseStack,buffers,light,1.90F,-4.83F,-3.06F,.22F,.14F,.10F,.06F,.68F,.74F,12,16);
        ellipsoid(poseStack,buffers,light,1.90F,-5.15F,-3.06F,.22F,.14F,.10F,.06F,.68F,.74F,12,16);

        // The head has a true rounded volume; the facial art is wrapped over its front curvature.
        poseStack.pushPose();
        animation.head.translateAndRotate(poseStack);
        ellipsoid(poseStack,buffers,light,0,-3.72F,.03F,6.42F,6.05F,5.02F,
                .98F,.79F,.78F,28,36);
        // Long rear hair mass, crown and crown puffs create a consistent silhouette from every side.
        ellipsoid(poseStack,buffers,light,0,-4.05F,1.78F,6.82F,7.88F,3.18F,
                .035F,.045F,.105F,24,32);
        ellipsoid(poseStack,buffers,light,0,-8.10F,.10F,6.78F,2.62F,5.18F,
                .040F,.050F,.12F,24,32);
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
        // Short turquoise strand glints sit on the outer lower locks.
        ellipsoid(poseStack,buffers,light,-6.42F,3.65F,-2.03F,.24F,2.18F,.15F,
                .12F,.66F,.75F,12,16);
        ellipsoid(poseStack,buffers,light,6.42F,3.65F,-2.03F,.24F,2.18F,.15F,
                .12F,.66F,.75F,12,16);

        ResourceLocation face = blink ? (smile ? FACE_BLINK_SMILE : FACE_BLINK)
                : (smile ? FACE_SMILE : FACE_OPEN);
        curvedFace(poseStack,buffers,face,light);

        // Small five-petal turquoise clips are real rounded pieces, not plus-shaped pixels.
        flower(poseStack,buffers,light,-5.45F,-5.35F,-4.58F,age);
        flower(poseStack,buffers,light,5.45F,-5.35F,-4.58F,age+1.4F);
        poseStack.popPose();
        poseStack.popPose();
    }

    private static void flower(PoseStack pose,MultiBufferSource buffers,int light,
                               float x,float y,float z,float age) {
        float pulse=1.0F+.025F*(float)Math.sin(age*.06F);
        for(int i=0;i<5;i++){
            double a=i*Math.PI*2.0/5.0;
            ellipsoid(pose,buffers,light,x+(float)Math.cos(a)*.28F* pulse,
                    y+(float)Math.sin(a)*.28F*pulse,z,.22F,.31F,.16F,.10F,.76F,.82F,12,16);
        }
        ellipsoid(pose,buffers,light,x,y,z-.10F,.18F,.18F,.16F,.92F,.94F,.98F,12,16);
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
        float cr=clampColor(red),cg=clampColor(green),cb=clampColor(blue);
        for(int lat=0;lat<rings;lat++){
            double p0=-Math.PI*.5+Math.PI*lat/rings;
            double p1=-Math.PI*.5+Math.PI*(lat+1)/rings;
            for(int lon=0;lon<sides;lon++){
                double q0=Math.PI*2.0*lon/sides;
                double q1=Math.PI*2.0*(lon+1)/sides;
                meshVertex(out,current,matrix,cx,cy,cz,rx,ry,rz,p0,q0,cr,cg,cb,light);
                meshVertex(out,current,matrix,cx,cy,cz,rx,ry,rz,p1,q0,cr,cg,cb,light);
                meshVertex(out,current,matrix,cx,cy,cz,rx,ry,rz,p1,q1,cr,cg,cb,light);
                meshVertex(out,current,matrix,cx,cy,cz,rx,ry,rz,p0,q1,cr,cg,cb,light);
            }
        }
    }

    private static void meshVertex(VertexConsumer out,PoseStack.Pose pose,Matrix4f matrix,
                                   float cx,float cy,float cz,float rx,float ry,float rz,
                                   double phi,double theta,float r,float g,float b,int light) {
        double cp=Math.cos(phi),sp=Math.sin(phi),ct=Math.cos(theta),st=Math.sin(theta);
        float x=cx+(float)(rx*cp*ct), y=cy+(float)(ry*sp), z=cz+(float)(rz*cp*st);
        double nx=cp*ct/rx, ny=sp/ry, nz=cp*st/rz;
        double n=Math.sqrt(nx*nx+ny*ny+nz*nz);
        out.vertex(matrix,x,y,z).color(r,g,b,1.0F)
                .uv((float)(theta/(Math.PI*2.0)),(float)((phi+Math.PI*.5)/Math.PI))
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(),(float)(nx/n),(float)(ny/n),(float)(nz/n)).endVertex();
    }

    /** Curved facial atlas patch that follows the head's ellipsoid, including blink/smile frames. */
    private static void curvedFace(PoseStack pose,MultiBufferSource buffers,ResourceLocation texture,int light) {
        curvedTexture(pose,buffers,texture,light,-5.35F,-7.48F,5.35F,.22F,
                0.0F,-3.63F,6.45F,6.15F,5.05F);
    }

    /** Render a UV-mapped patch bent over an ellipsoid rather than floating as a flat billboard. */
    private static void curvedTexture(PoseStack pose,MultiBufferSource buffers,ResourceLocation texture,int light,
                                      float left,float top,float right,float bottom,
                                      float cx,float cy,float rx,float ry,float rz) {
        VertexConsumer out=buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        PoseStack.Pose current=pose.last(); Matrix4f matrix=current.pose();
        final int cols=28,rows=22;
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
        out.vertex(matrix,x,y,z).color(255,255,255,255).uv(u,v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(),(float)(normalX/n),(float)(normalY/n),(float)(normalZ/n)).endVertex();
    }

    private static float clampColor(float value){return Math.max(0.0F,Math.min(1.0F,value));}
}
