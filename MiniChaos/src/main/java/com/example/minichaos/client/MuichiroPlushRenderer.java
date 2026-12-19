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
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * Rev29 plush reconstruction: compact seated silhouette, soft rounded fleece volumes,
 * layered dark-to-mint hair, symmetric sculpted face and a separately transformed item view.
 */
public final class MuichiroPlushRenderer implements BlockEntityRenderer<MuichiroPlushBlockEntity> {
    private static final ResourceLocation FLEECE = new ResourceLocation(MiniChaos.MOD_ID,
            "textures/entity/plush_fleece_rev29.png");
    private static final float SKIN_R = 0.96F, SKIN_G = 0.84F, SKIN_B = 0.79F;
    private static final float HAIR_R = 0.025F, HAIR_G = 0.045F, HAIR_B = 0.105F;
    private static final Map<Long, SphereSamples> SAMPLE_CACHE = new HashMap<>();
    private static final class SphereSamples {
        final double[] sinLat, cosLat, sinLon, cosLon;
        int ringsLen(){ return sinLat.length-1; }
        int sidesLen(){ return sinLon.length-1; }
        SphereSamples(int rings, int sides) {
            sinLat=new double[rings+1]; cosLat=new double[rings+1];
            sinLon=new double[sides+1]; cosLon=new double[sides+1];
            for(int i=0;i<=rings;i++){double a=-Math.PI*.5+Math.PI*i/rings;sinLat[i]=Math.sin(a);cosLat[i]=Math.cos(a);}
            for(int i=0;i<=sides;i++){double a=Math.PI*2*i/sides;sinLon[i]=Math.sin(a);cosLon[i]=Math.cos(a);}
        }
    }

    private final MuichiroPlushModel rig;
    public MuichiroPlushRenderer(BlockEntityRendererProvider.Context context) {
        this(new MuichiroPlushModel(context.bakeLayer(MuichiroPlushModel.LAYER)));
    }
    public MuichiroPlushRenderer(MuichiroPlushModel model) { this.rig=model; }

    @Override
    public void render(MuichiroPlushBlockEntity entity, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if(entity.getLevel()==null)return;
        Vec3 camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if(camera.distanceToSqr(Vec3.atCenterOf(entity.getBlockPos()))>80.0D*80.0D)return;
        long gameTime=entity.getLevel().getGameTime();
        int phase=Math.floorMod(entity.getBlockPos().hashCode(),173);
        float age=gameTime+partialTick+phase;
        int cycle=Math.floorMod((int)(gameTime+phase),240);
        rig.animate(age,(cycle>=92&&cycle<97)||(cycle>=211&&cycle<215),
                (cycle>=108&&cycle<116)||(cycle>=224&&cycle<231));
        Direction facing=entity.getBlockState().hasProperty(MuichiroPlushBlock.FACING)
                ?entity.getBlockState().getValue(MuichiroPlushBlock.FACING):Direction.NORTH;
        float yaw=switch(facing){case EAST->-90F;case SOUTH->180F;case WEST->90F;default->0F;};
        int light=Math.max(packedLight,LevelRenderer.getLightColor(entity.getLevel(),entity.getBlockPos()));
        pose.pushPose();
        pose.translate(0.5D,0.006D,0.5D);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(1F/16F,1F/16F,1F/16F);
        rig.root.translateAndRotate(pose);
        drawSeat(pose,buffers,light,age);
        drawTorso(pose,buffers,light,age);
        drawArms(pose,buffers,light);
        drawHead(pose,buffers,light,age);
        pose.popPose();
    }

    /** Item-space transforms are independent of the block's world placement and scale. */
    public void renderItem(PoseStack pose, MultiBufferSource buffers, int light,
                           int overlay, ItemDisplayContext context) {
        long tick=Minecraft.getInstance().level==null?System.currentTimeMillis()/50L:Minecraft.getInstance().level.getGameTime();
        int cycle=Math.floorMod((int)tick,240);
        rig.animate(tick,(cycle>=92&&cycle<97)||(cycle>=211&&cycle<215),
                (cycle>=108&&cycle<116)||(cycle>=224&&cycle<231));
        float scale;
        pose.pushPose();
        switch(context){
            case GUI -> { scale=0.039F; pose.translate(0.0D,-0.36D,0.0D); pose.mulPose(Axis.YP.rotationDegrees(-8F)); }
            case FIXED -> { scale=0.036F; pose.translate(0.0D,-0.34D,0.0D); }
            case GROUND -> { scale=0.027F; pose.translate(0.0D,-0.25D,0.0D); pose.mulPose(Axis.XP.rotationDegrees(-4F)); }
            case FIRST_PERSON_RIGHT_HAND -> { scale=0.032F; pose.translate(-0.018D,-0.31D,0.045D); pose.mulPose(Axis.XP.rotationDegrees(-7F)); pose.mulPose(Axis.YP.rotationDegrees(-8F)); }
            case FIRST_PERSON_LEFT_HAND -> { scale=0.032F; pose.translate(0.018D,-0.31D,0.045D); pose.mulPose(Axis.XP.rotationDegrees(-7F)); pose.mulPose(Axis.YP.rotationDegrees(8F)); }
            case THIRD_PERSON_RIGHT_HAND -> { scale=0.030F; pose.translate(-0.012D,-0.34D,0.035D); pose.mulPose(Axis.YP.rotationDegrees(-6F)); }
            case THIRD_PERSON_LEFT_HAND -> { scale=0.030F; pose.translate(0.012D,-0.34D,0.035D); pose.mulPose(Axis.YP.rotationDegrees(6F)); }
            case HEAD -> { scale=0.032F; pose.translate(0.0D,-0.34D,0.0D); }
            default -> { scale=0.036F; pose.translate(0.0D,-0.34D,0.0D); }
        }
        pose.scale(scale,scale,scale);
        rig.root.translateAndRotate(pose);
        drawSeat(pose,buffers,light,tick);
        drawTorso(pose,buffers,light,tick);
        drawArms(pose,buffers,light);
        drawHead(pose,buffers,light,tick);
        pose.popPose();
    }

    private void drawSeat(PoseStack p,MultiBufferSource b,int l,float age){
        // Seated legs remain within the block footprint; the shoe soles are just above y=0.
        ellipsoid(p,b,l,0F,2.05F,0.32F,3.95F,1.72F,2.95F,.045F,.055F,.105F,26,34);
        for(int side:new int[]{-1,1}){
            ellipsoid(p,b,l,side*2.10F,1.58F,-1.52F,1.82F,1.33F,1.92F,.055F,.067F,.13F,24,32);
            ellipsoid(p,b,l,side*2.20F,.64F,-2.88F,1.38F,.62F,1.02F,.035F,.045F,.09F,22,30);
            ellipsoid(p,b,l,side*2.20F,.15F,-2.93F,1.18F,.13F,.88F,.13F,.15F,.19F,16,22);
            // Small paired stitching on the padded knee/leg seam.
            stitch(p,b,l,new Vec3(side*2.20D,2.18D,-3.22D),new Vec3(side*2.05D,2.00D,-3.34D),.018F,.34F,.42F,.49F);
        }
        ellipsoid(p,b,l,0F,3.05F,.26F,4.05F,1.52F,2.86F,.045F,.055F,.11F,24,32);
    }

    private void drawTorso(PoseStack p,MultiBufferSource b,int l,float age){
        float breath=(float)Math.sin(age*.075F)*.055F;
        ellipsoid(p,b,l,0F,6.75F,.12F,3.52F,3.62F+breath,2.72F,.022F,.032F,.073F,30,38);
        // Soft shoulder and waist padding blend the torso into the seated lap.
        ellipsoid(p,b,l,0F,8.75F,.02F,3.10F,1.38F,2.50F,.028F,.04F,.09F,24,32);
        ellipsoid(p,b,l,0F,4.65F,-1.05F,3.40F,.34F,1.85F,.17F,.19F,.23F,18,24);
        // High soft collar and layered front lapels.
        ellipsoid(p,b,l,0F,9.55F,-1.55F,2.22F,.78F,1.15F,.012F,.018F,.045F,24,32);
        ellipsoid(p,b,l,0F,9.18F,-2.15F,.80F,.72F,.48F,.045F,.055F,.09F,18,24);
        for(int side:new int[]{-1,1}){
            oriented(p,b,l,side*1.28F,8.82F,-2.35F,.42F,1.30F,.19F,side*.15F,.10F,.12F,.17F,14,18);
            // Thread-like shoulder seams catch light softly, not as metallic trim.
            stitch(p,b,l,new Vec3(side*2.72D,8.72D,-1.55D),new Vec3(side*2.42D,9.18D,-1.77D),.028F,.23F,.29F,.36F);
        }
        // Three small warm brass buttons are inset into the uniform front.
        for(int i=0;i<3;i++){
            float y=8.10F-i*1.34F;
            ellipsoid(p,b,l,0F,y,-2.62F,.245F,.245F,.105F,.24F,.17F,.075F,14,18);
            ellipsoid(p,b,l,0F,y,-2.715F,.155F,.155F,.06F,.88F,.69F,.30F,14,18);
            ellipsoid(p,b,l,-.035F,y+.035F,-2.768F,.045F,.045F,.025F,1F,.91F,.58F,10,12);
        }
        // Tiny paired seam stitches along the lower jacket edge.
        for(int i=0;i<5;i++){
            float x=-2.4F+i*1.2F;
            stitch(p,b,l,new Vec3(x,5.12D,-2.17D),new Vec3(x+.09D,5.02D,-2.22D),.014F,.30F,.38F,.43F);
        }
    }

    private void drawArms(PoseStack p,MultiBufferSource b,int l){
        p.pushPose();rig.leftArm.translateAndRotate(p);
        ellipsoid(p,b,l,-.72F,-1.22F,-.52F,1.30F,2.02F,1.26F,.025F,.04F,.09F,22,30);
        ellipsoid(p,b,l,-.92F,-2.65F,-1.22F,.94F,.62F,.82F,SKIN_R,SKIN_G,SKIN_B,18,24);
        p.popPose();
        p.pushPose();rig.rightArm.translateAndRotate(p);
        ellipsoid(p,b,l,.72F,-1.22F,-.52F,1.30F,2.02F,1.26F,.025F,.04F,.09F,22,30);
        ellipsoid(p,b,l,.92F,-2.65F,-1.22F,.94F,.62F,.82F,SKIN_R,SKIN_G,SKIN_B,18,24);
        p.popPose();
    }

    private void drawHead(PoseStack p,MultiBufferSource b,int l,float age){
        p.pushPose();rig.head.translateAndRotate(p);
        // Plush skin base: wide, rounded chibi proportions.
        ellipsoid(p,b,l,0F,0F,0F,6.18F,5.78F,4.92F,SKIN_R,SKIN_G,SKIN_B,42,54);
        // Ears are soft and symmetrical, mostly tucked under the hair.
        for(int side:new int[]{-1,1}){
            ellipsoid(p,b,l,side*5.88F,-.10F,-.12F,.70F,1.02F,.66F,.91F,.73F,.70F,18,24);
            ellipsoid(p,b,l,side*6.12F,-.16F,-.52F,.27F,.50F,.16F,.84F,.53F,.55F,14,18);
        }
        drawFace(p,b,l);
        // Rounded dark crown is set behind the face plane; it cannot read as a flat hat.
        ellipsoid(p,b,l,0F,4.15F,.76F,5.95F,2.02F,4.62F,HAIR_R,HAIR_G,HAIR_B,34,46);
        ellipsoid(p,b,l,0F,4.92F,1.65F,4.95F,1.12F,3.60F,.045F,.072F,.15F,28,38);
        // Cool blue highlights on a few upper locks suggest soft individual fibers.
        for(int side:new int[]{-1,1}){
            oriented(p,b,l,side*3.75F,4.30F,-2.80F,1.55F,.86F,.70F,side*.16F,.055F,.082F,.16F,18,24);
        }
        // Two small mist-colored clips/pins frame the temples symmetrically.
        p.pushPose();rig.frontHair.translateAndRotate(p);
        drawBangs(p,b,l,age);
        flower(p,b,l,-4.78F,1.82F,-3.55F,age);
        flower(p,b,l,4.78F,1.82F,-3.55F,age+7F);
        p.popPose();
        p.pushPose();rig.leftHair.translateAndRotate(p);drawSideLock(p,b,l,-1);p.popPose();
        p.pushPose();rig.rightHair.translateAndRotate(p);drawSideLock(p,b,l,1);p.popPose();
        p.pushPose();rig.rearHair.translateAndRotate(p);drawRearHair(p,b,l,age);p.popPose();
        p.popPose();
    }

    private void drawFace(PoseStack p,MultiBufferSource b,int l){
        for(int side:new int[]{-1,1}){
            float x=side*2.02F, y=-.70F, z=faceZ(x,y)-.05F;
            // Dark plush eye rim, warm sclera, bright turquoise iris and a deep pupil.
            ellipsoid(p,b,l,x,y,z,1.12F,.98F,.24F,.13F,.10F,.16F,22,28);
            if(rig.blink()){
                stitch(p,b,l,new Vec3(x-.78D,y-.02D,z-.27D),new Vec3(x+.78D,y-.02D,z-.27D),.105F,.12F,.09F,.14F);
                oriented(p,b,l,x,y-.16F,z-.25F,.78F,.15F,.10F,0F,.90F,.66F,.63F,12,16);
            }else{
                ellipsoid(p,b,l,x,y,z-.20F,.91F,.79F,.17F,.97F,.95F,.88F,24,30);
                ellipsoid(p,b,l,x+side*.06F,y-.035F,z-.335F,.50F,.62F,.105F,.08F,.62F,.67F,22,28);
                ellipsoid(p,b,l,x+side*.06F,y-.08F,z-.415F,.235F,.40F,.075F,.018F,.075F,.115F,18,22);
                ellipsoid(p,b,l,x-.10F,y+.22F,z-.495F,.19F,.22F,.035F,1F,1F,1F,12,16);
                ellipsoid(p,b,l,x+.19F,y-.24F,z-.48F,.085F,.095F,.026F,.74F,.92F,.93F,10,12);
            }
            float cheekX=side*3.70F, cheekY=-2.20F, cheekZ=faceZ(cheekX,cheekY)-.06F;
            ellipsoid(p,b,l,cheekX,cheekY,cheekZ,.74F,.34F,.13F,1F,.48F,.53F,16,22);
            // Soft eyebrow follows the eye line without making the expression severe.
            stitch(p,b,l,new Vec3(x-.62D,-1.62D,faceZ(x-.62F,-1.62F)-.12D),
                    new Vec3(x+.58D,-1.58D,faceZ(x+.58F,-1.58F)-.12D),.075F,.18F,.14F,.18F);
        }
        float noseZ=faceZ(0F,-1.72F)-.075F;
        ellipsoid(p,b,l,0F,-1.72F,noseZ,.17F,.12F,.09F,.91F,.65F,.59F,12,16);
        float mouthZ=faceZ(0F,-2.60F)-.075F;
        if(rig.smile()){
            stitch(p,b,l,new Vec3(-.36D,-2.62D,mouthZ),new Vec3(.36D,-2.62D,mouthZ),.065F,.43F,.16F,.22F);
        }else{
            ellipsoid(p,b,l,0F,-2.62F,mouthZ,.19F,.11F,.06F,.40F,.14F,.20F,12,16);
        }
    }

    private void drawBangs(PoseStack p,MultiBufferSource b,int l,float age){
        float sway=(float)Math.sin(age*.04F)*.035F;
        // Five separated locks: rounded roots, tapered lower tips and no eye obstruction.
        oriented(p,b,l,-4.03F,1.02F,-3.40F,1.10F,1.28F,.84F,-.20F+sway,HAIR_R,HAIR_G,HAIR_B,18,24);
        oriented(p,b,l,-2.18F,1.18F,-4.03F,1.02F,1.20F,.63F,-.09F+sway,HAIR_R,HAIR_G,HAIR_B,18,24);
        oriented(p,b,l,-.35F,1.05F,-4.28F,.88F,1.34F,.52F,-.035F+sway,HAIR_R,HAIR_G,HAIR_B,18,24);
        oriented(p,b,l,1.62F,1.16F,-4.05F,.98F,1.18F,.61F,.09F+sway,HAIR_R,HAIR_G,HAIR_B,18,24);
        oriented(p,b,l,3.53F,1.00F,-3.50F,1.08F,1.26F,.82F,.19F+sway,HAIR_R,HAIR_G,HAIR_B,18,24);
        // Fine cool edge glints mimic soft fibers, not hard plastic highlights.
        stitch(p,b,l,new Vec3(-2.82D,1.10D,-4.42D),new Vec3(-2.55D,.18D,-4.57D),.035F,.11F,.18F,.27F);
        stitch(p,b,l,new Vec3(2.55D,.18D,-4.57D),new Vec3(2.82D,1.10D,-4.42D),.035F,.11F,.18F,.27F);
    }

    private void drawSideLock(PoseStack p,MultiBufferSource b,int l,int side){
        float x=-side*.05F;
        ellipsoid(p,b,l,x,-2.48F,.12F,1.02F,3.55F,1.13F,HAIR_R,HAIR_G,HAIR_B,24,30);
        ellipsoid(p,b,l,x-side*.04F,-5.45F,-.02F,.92F,1.55F,1.02F,.035F,.095F,.17F,20,26);
        ellipsoid(p,b,l,x-side*.02F,-6.72F,-.10F,.78F,.98F,.91F,.055F,.28F,.34F,18,24);
        ellipsoid(p,b,l,x,-7.42F,-.12F,.60F,.49F,.72F,.10F,.43F,.49F,16,22);
    }

    private void drawRearHair(PoseStack p,MultiBufferSource b,int l,float age){
        ellipsoid(p,b,l,0F,-2.05F,.10F,4.72F,3.42F,1.78F,HAIR_R,HAIR_G,HAIR_B,28,38);
        for(int i=-2;i<=2;i++){
            float x=i*1.78F, sway=(float)Math.sin(age*.026F+i*.6F)*.06F;
            ellipsoid(p,b,l,x+sway,-4.85F,.10F,1.02F,2.50F,1.05F,.032F,.075F,.14F,18,24);
            ellipsoid(p,b,l,x+sway,-6.62F,.02F,.88F,1.18F,.94F,.045F,.22F,.28F,16,22);
            ellipsoid(p,b,l,x+sway,-7.42F,-.02F,.71F,.58F,.78F,.075F,.39F,.45F,14,18);
        }
    }

    private static void flower(PoseStack p,MultiBufferSource b,int l,float x,float y,float z,float age){
        float pulse=1F+.025F*(float)Math.sin(age*.045F);
        for(int i=0;i<5;i++){
            double a=i*Math.PI*2/5;
            ellipsoid(p,b,l,x+(float)Math.cos(a)*.19F*pulse,y+(float)Math.sin(a)*.19F*pulse,z,
                    .16F,.21F,.095F,.07F,.45F,.56F,12,16);
        }
        ellipsoid(p,b,l,x,y,z-.08F,.12F,.12F,.07F,.89F,.96F,.98F,10,12);
    }

    private static float faceZ(float x,float y){
        double inside=Math.max(.08D,1.0D-(x*x)/(6.18D*6.18D)-(y*y)/(5.78D*5.78D));
        return (float)(-4.92D*Math.sqrt(inside));
    }
    private static void oriented(PoseStack p,MultiBufferSource b,int l,float x,float y,float z,
                                 float rx,float ry,float rz,float angle,float r,float g,float bl,int rings,int sides){
        p.pushPose();p.translate(x,y,z);p.mulPose(Axis.ZP.rotation(angle));ellipsoid(p,b,l,0,0,0,rx,ry,rz,r,g,bl,rings,sides);p.popPose();
    }
    private static void stitch(PoseStack p,MultiBufferSource b,int l,Vec3 a,Vec3 c,float width,float r,float g,float bl){
        Vec3 d=c.subtract(a);if(d.lengthSqr()<1.0E-7)return;
        Vec3 side=d.cross(new Vec3(0,1,0));if(side.lengthSqr()<1.0E-6)side=d.cross(new Vec3(1,0,0));
        side=side.normalize().scale(width);VertexConsumer out=b.getBuffer(RenderType.entityCutoutNoCull(FLEECE));Matrix4f m=p.last().pose();
        Vec3 v0=a.add(side),v1=a.subtract(side),v2=c.add(side),v3=c.subtract(side);
        vertex(out,m,v0,r,g,bl,l);vertex(out,m,v1,r,g,bl,l);vertex(out,m,v2,r,g,bl,l);
        vertex(out,m,v1,r,g,bl,l);vertex(out,m,v3,r,g,bl,l);vertex(out,m,v2,r,g,bl,l);
    }
    private static void ellipsoid(PoseStack p,MultiBufferSource b,int light,float cx,float cy,float cz,
                                  float rx,float ry,float rz,float r,float g,float bl,int rings,int sides){
        VertexConsumer out=b.getBuffer(RenderType.entityCutoutNoCull(FLEECE));PoseStack.Pose pose=p.last();Matrix4f m=pose.pose();
        rings=Math.max(8,rings);sides=Math.max(12,sides);SphereSamples s=samples(rings,sides);
        for(int lat=0;lat<rings;lat++)for(int lon=0;lon<sides;lon++){
            meshVertex(out,pose,m,cx,cy,cz,rx,ry,rz,s,lat,lon,r,g,bl,light);
            meshVertex(out,pose,m,cx,cy,cz,rx,ry,rz,s,lat+1,lon,r,g,bl,light);
            meshVertex(out,pose,m,cx,cy,cz,rx,ry,rz,s,lat+1,lon+1,r,g,bl,light);
            meshVertex(out,pose,m,cx,cy,cz,rx,ry,rz,s,lat,lon+1,r,g,bl,light);
        }
    }
    private static SphereSamples samples(int rings,int sides){
        long key=((long)rings<<32)|(sides&0xffffffffL);return SAMPLE_CACHE.computeIfAbsent(key,k->new SphereSamples(rings,sides));
    }
    private static void meshVertex(VertexConsumer out,PoseStack.Pose pose,Matrix4f m,float cx,float cy,float cz,
                                   float rx,float ry,float rz,SphereSamples s,int lat,int lon,float r,float g,float bl,int light){
        int u=Math.min(lon,s.sinLon.length-1);double cp=s.cosLat[lat],sp=s.sinLat[lat],ct=s.cosLon[u],st=s.sinLon[u];
        float x=cx+(float)(rx*cp*ct),y=cy+(float)(ry*sp),z=cz+(float)(rz*cp*st);
        double nx=cp*ct/rx,ny=sp/ry,nz=cp*st/rz,n=Math.sqrt(nx*nx+ny*ny+nz*nz);
        float shade=(float)(.965D+.035D*Math.sin(lat*.37D+lon*.21D));
        out.vertex(m,x,y,z).color(r*shade,g*shade,bl*shade,1F)
                .uv((float)lon/s.sidesLen(),(float)lat/s.ringsLen()).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light).normal(pose.normal(),(float)(nx/n),(float)(ny/n),(float)(nz/n)).endVertex();
    }
    private static void vertex(VertexConsumer out,Matrix4f m,Vec3 p,float r,float g,float bl,int light){
        out.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(r,g,bl,1F).uv(0,0)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0,1,0).endVertex();
    }
}
