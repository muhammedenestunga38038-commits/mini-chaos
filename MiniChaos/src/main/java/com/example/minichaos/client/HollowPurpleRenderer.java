package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.registry.MiniChaosClientConfig;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.Map;

/** Custom world-space 3D geometry for the Hollow Purple cinematic. */
@Mod.EventBusSubscriber(modid=MiniChaos.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class HollowPurpleRenderer {
    private static int quality() {
        try { return MiniChaosClientConfig.VFX_QUALITY.get(); }
        catch (RuntimeException ignored) { return 1; }
    }
    private static int detail(int low, int balanced, int high) {
        return switch (quality()) { case 0 -> low; case 2 -> high; default -> balanced; };
    }
    private static double rangeSq() {
        double range = detail(90, 128, 160);
        return range * range;
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        Map<Integer,HollowPurpleVfx.Effect> all=HollowPurpleVfx.active();
        if(all.isEmpty())return;
        Camera camera=event.getCamera();
        Vec3 cameraPos=camera.getPosition();
        double rangeSq = rangeSq();
        int maxEffects = detail(1, 2, 3);
        int visibleEffects = 0;
        for (HollowPurpleVfx.Effect fx : all.values()) {
            double dx=fx.x-cameraPos.x, dy=fx.y-cameraPos.y, dz=fx.z-cameraPos.z;
            if (dx*dx+dy*dy+dz*dz <= rangeSq && ++visibleEffects >= maxEffects) break;
        }
        if (visibleEffects == 0) return;
        PoseStack pose=event.getPoseStack();
        Tesselator tess=Tesselator.getInstance();
        BufferBuilder b=tess.getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();
        ShaderInstance plasmaShader = HollowPurpleShader.get();
        if (plasmaShader != null) {
            RenderSystem.setShader(() -> plasmaShader);
            if (plasmaShader.getUniform("Time") != null) {
                plasmaShader.getUniform("Time").set((System.nanoTime() % 120_000_000_000L) / 1_000_000_000.0F);
            }
            if (plasmaShader.getUniform("CameraPos") != null) {
                plasmaShader.getUniform("CameraPos").set((float) cameraPos.x, (float) cameraPos.y, (float) cameraPos.z);
            }
        } else {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
        b.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
        try{
            // Limit simultaneous full geometry passes; the a small simultaneous-cast cap limits CPU mesh generation.
            int rendered = 0;
            for(HollowPurpleVfx.Effect fx:all.values()){
                double dx=fx.x-cameraPos.x,dy=fx.y-cameraPos.y,dz=fx.z-cameraPos.z;
                if(dx*dx+dy*dy+dz*dz<=rangeSq && rendered < maxEffects) {
                    drawEffect(b,pose,cameraPos,fx);
                    rendered++;
                }
            }
            BufferUploader.drawWithShader(b.end());
        }finally{
            RenderSystem.depthMask(true);RenderSystem.enableCull();RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();RenderSystem.disableBlend();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
    }
    private static void drawEffect(BufferBuilder b,PoseStack pose,Vec3 cameraPos,HollowPurpleVfx.Effect fx){
        Vec3 origin=new Vec3(fx.x,fx.y,fx.z);
        float t=fx.ageTicks();
        double yaw=Math.toRadians(fx.yaw), pitch=Math.toRadians(fx.pitch);
        Vec3 forward=new Vec3(-Math.sin(yaw)*Math.cos(pitch),-Math.sin(pitch),Math.cos(yaw)*Math.cos(pitch)).normalize();
        Vec3 right=new Vec3(Math.cos(yaw),0,Math.sin(yaw)).normalize();
        Vec3 up=forward.cross(right).normalize();
        pose.pushPose();
        pose.translate(origin.x-cameraPos.x,origin.y-cameraPos.y,origin.z-cameraPos.z);
        Matrix4f m=pose.last().pose();
        if(fx.stage==0)convergence(b,m,t,right,up,forward);
        else if(fx.stage==1)singularity(b,m,t,right,up,forward);
        else if(fx.stage==2)projection(b,m,t,right,up,forward,fx.currentProjectileDistance(),
                fx.projectileStopped,fx.currentImpactAge());
        else afterimage(b,m,t,right,up,forward,fx.projectileDistance);
        pose.popPose();
    }
    private static void convergence(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 up,Vec3 f){
        // Blue and Red are two distinct techniques, staged clearly in front of the player's hands.
        // Their lateral gap closes gradually; no decorative orbit rings surround the character.
        float gather=smooth(t/280f);
        float merge=smooth((t-244f)/36f);
        float pulse=1.0f+.045f*(float)Math.sin(t*.12f);
        Vec3 handPoint=new Vec3(0,1.48,0).add(f.scale(1.82));
        double separation=1.42D-.92D*gather;
        double bob=.075D*Math.sin(t*.055D);
        Vec3 blue=handPoint.add(right.scale(-separation)).add(f.scale(.05*Math.sin(t*.045))).add(up.scale(bob));
        Vec3 red=handPoint.add(right.scale(separation)).add(f.scale(.05*Math.cos(t*.047))).add(up.scale(-bob));
        float sourceAlpha=1.0f-.92f*merge;
        double radius=.38D+.07D*gather;
        // Blue: saturated azure outer corona, cyan-white inner core.
        sphere(b,m,blue,radius*1.28*pulse,.055f,.28f,1.0f,.26f*sourceAlpha,18,24);
        sphere(b,m,blue,radius*pulse,.12f,.48f,1.0f,.82f*sourceAlpha,18,24);
        sphere(b,m,blue,radius*.54,.62f,.88f,1.0f,.96f*sourceAlpha,16,20);
        // Red: vivid scarlet outer corona, warm white centre.
        sphere(b,m,red,radius*1.28*pulse,1.0f,.055f,.12f,.25f*sourceAlpha,18,24);
        sphere(b,m,red,radius*pulse,1.0f,.12f,.20f,.82f*sourceAlpha,18,24);
        sphere(b,m,red,radius*.54,1.0f,.68f,.70f,.96f*sourceAlpha,16,20);

        // Thin energy tethers form only during the final merge; they are open arcs, not rings.
        if(t>145f){
            int strands=detail(5,7,10);
            for(int i=0;i<strands;i++){
                double u=(i+1.0)/(strands+1.0);
                Vec3 a=blue.lerp(handPoint,u*.88);
                Vec3 d=red.lerp(handPoint,u*.88);
                Vec3 bend=handPoint.add(up.scale(.18*Math.sin(t*.04+i)));
                segment(b,m,a,bend,.018,.18f,.52f,1f,.44f*sourceAlpha);
                segment(b,m,bend,d,.018,1f,.18f,.25f,.44f*sourceAlpha);
            }
        }
        // As the source energies meet, one violet-white forming core replaces them in place.
        if(merge>.02f){
            Vec3 core=handPoint.add(f.scale(.10));
            sphere(b,m,core,.50*merge,.34f,.07f,.82f,.34f*merge,24,32);
            sphere(b,m,core,.31*merge,.68f,.56f,1f,.76f*merge,22,30);
            sphere(b,m,core,.16*merge,.98f,.96f,1f,.98f*merge,18,24);
        }
        // Blue and red plasma ribbons spiral inward on separate helical paths before collapsing into violet.
        for(int polarity=0;polarity<2;polarity++){
            Vec3 source=polarity==0?blue:red;
            int ribbonCount=detail(3,4,5);
            for(int ribbon=0;ribbon<ribbonCount;ribbon++){
                Vec3 previous=source;
                int ribbonSteps=detail(20,30,40);
                for(int step=1;step<=ribbonSteps;step++){
                    double u=step/(double)ribbonSteps;
                    double phase=t*.065+u*Math.PI*5.0+ribbon*Math.PI*2.0/ribbonCount+polarity*Math.PI;
                    double ribbonRadius=(.10+.58*(1.0-u))*(1.0-.55*merge);
                    Vec3 centre=source.lerp(handPoint,u);
                    Vec3 next=centre.add(right.scale(Math.cos(phase)*ribbonRadius))
                            .add(up.scale(Math.sin(phase)*ribbonRadius*.66))
                            .add(f.scale(.10*Math.sin(phase*1.7)*u));
                    if(polarity==0) segment(b,m,previous,next,.024,.13f,.56f,1f,.76f*sourceAlpha);
                    else segment(b,m,previous,next,.024,1f,.16f,.22f,.74f*sourceAlpha);
                    previous=next;
                }
            }
        }
        // Sparse forked arcs keep the charge alive without enclosing the player in geometry.
        int arcCount=detail(5,7,9);
        for(int i=0;i<arcCount;i++){
            double q=t*.021+i*Math.PI*2.0/arcCount;
            Vec3 a=handPoint.add(right.scale(Math.cos(q)*.66)).add(up.scale(.30*Math.sin(q*1.7)));
            Vec3 d=handPoint.add(right.scale(Math.cos(q+.78)*.98)).add(f.scale(.22*Math.sin(q))).add(up.scale(.32*Math.cos(q*1.4)));
            arc(b,m,a,d,up,.014,.72f,.58f,1f,.38f*(1f-.35f*merge));
        }
    }
    private static void singularity(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 up,Vec3 f){
        float pulse=1f+.055f*(float)Math.sin(t*.16f);
        Vec3 c=new Vec3(0,1.48,0).add(f.scale(1.92));
        // Purple-white density core. Its centre stays beyond the player's collision box.
        sphere(b,m,c,1.02*pulse,.13f,.012f,.43f,.24f,28,36);
        sphere(b,m,c,.78*pulse,.30f,.055f,.72f,.48f,26,34);
        sphere(b,m,c,.54*pulse,.52f,.24f,.94f,.74f,24,32);
        sphere(b,m,c,.32*pulse,.80f,.72f,1f,.98f,22,30);
        sphere(b,m,c,.145*pulse,1f,.99f,1f,1f,18,24);
        int arcs=detail(8,12,18);
        for(int i=0;i<arcs;i++){
            double q=t*.031+i*Math.PI*2.0/arcs;
            Vec3 a=c.add(right.scale(Math.cos(q)*.58)).add(f.scale(Math.sin(q)*.38)).add(up.scale(.22*Math.sin(q*1.9)));
            Vec3 d=c.add(right.scale(Math.cos(q+.72)*1.05)).add(f.scale(Math.sin(q+.72)*.64)).add(up.scale(.38*Math.cos(q*1.3)));
            arc(b,m,a,d,up,.018,.70f,.46f,1f,.66f);
        }
        // Three true 3D toroidal energy shells intersect through the core, rather than flat orbit lines.
        torus(b,m,c,1.12F,.035F,f,.72F,.42F,1.0F,.62F);
        torus(b,m,c,.86F,.026F,right,.34F,.62F,1.0F,.52F);
        torus(b,m,c,.72F,.022F,up,.88F,.45F,1.0F,.48F);
        // Short fragments are pulled into the core, not spun around it.
        int fragments=detail(7,10,14);
        for(int i=0;i<fragments;i++){
            double q=i*Math.PI*2.0/fragments+t*.008;
            Vec3 from=c.add(right.scale(Math.cos(q)*1.2)).add(f.scale(Math.sin(q)*.88));
            Vec3 to=c.add(right.scale(Math.cos(q+.18)*.52)).add(f.scale(Math.sin(q+.18)*.42));
            segment(b,m,from,to,.026,.76f,.62f,1f,.62f);
        }
    }
    /**
     * A compact moving Hollow Purple sphere. Only a short energy wake follows it; the
     * projectile silhouette never becomes a 66-block-long beam or a screen-filling shell.
     */
    private static void projection(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 up,Vec3 f,
                                   double travelDistance,boolean stopped,float impactAge){
        Vec3 start=new Vec3(0,1.48,0).add(f.scale(1.82));
        Vec3 center=start.add(f.scale(Math.max(3.0D,Math.min(66.0D,travelDistance))));
        float pulse=1.0F+0.035F*(float)Math.sin(t*.29F);
        float reveal=smooth(t/2.5F);

        // Dense layered volume: a dark violet boundary, a luminous lavender shell,
        // and a concentrated near-white core keep the orb readable at range.
        sphere(b,m,center,2.42D*pulse,.20F,.035F,.60F,.22F*reveal,30,40);
        sphere(b,m,center,2.03D*pulse,.39F,.12F,.82F,.35F*reveal,28,38);
        sphere(b,m,center,1.56D*pulse,.60F,.40F,.96F,.48F*reveal,26,36);
        sphere(b,m,center,1.02D*pulse,.78F,.72F,1.0F,.66F*reveal,24,32);
        sphere(b,m,center,.53D*pulse,.94F,.91F,1.0F,.88F*reveal,20,28);
        sphere(b,m,center,.22D*pulse,1.0F,.99F,1.0F,.98F*reveal,16,22);

        // Intersecting, independently rotating 3D toroids form the recognizable energy shell.
        Vec3 ringA=right.scale(Math.cos(t*.055D)).add(up.scale(Math.sin(t*.055D))).normalize();
        Vec3 ringB=right.scale(Math.cos(-t*.043D+.9D)).add(up.scale(Math.sin(-t*.043D+.9D))).normalize();
        torus(b,m,center,1.98F,.060F,f,.65F,.35F,1.0F,.74F*reveal);
        torus(b,m,center,1.55F,.047F,ringA,.42F,.66F,1.0F,.66F*reveal);
        torus(b,m,center,1.15F,.038F,ringB,.92F,.77F,1.0F,.72F*reveal);
        torus(b,m,center,.78F,.028F,right,.78F,.48F,1.0F,.60F*reveal);

        // Fine curved arcs sit close to the surface instead of streaming across the world.
        int arcs=detail(6,9,12);
        for(int i=0;i<arcs;i++){
            double a=t*.035D+i*Math.PI*2.0D/arcs;
            Vec3 radial=right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).normalize();
            Vec3 p0=center.add(radial.scale(1.45D)).add(f.scale(.30D*Math.sin(a*2.0D)));
            Vec3 p1=center.add(radial.scale(2.26D)).add(f.scale(.22D*Math.cos(a*1.7D)));
            arc(b,m,p0,p1,f,.018D,.76F,.59F,1.0F,.62F*reveal);
        }
        int innerFilaments=detail(4,6,8);
        for(int i=0;i<innerFilaments;i++){
            double a=t*.07D+i*Math.PI*2.0D/innerFilaments;
            Vec3 a0=center.add(right.scale(Math.cos(a)*1.52D)).add(up.scale(Math.sin(a)*1.52D));
            Vec3 a1=center.add(right.scale(Math.cos(a+1.0D)*.48D))
                    .add(up.scale(Math.sin(a+1.0D)*.48D)).add(f.scale(.25D));
            segment(b,m,a0,a1,.024D,.92F,.78F,1.0F,.68F*reveal);
        }

        // The wake is deliberately short (3.8 blocks), tapered and attached to the orb.
        Vec3 wakeStart=center.subtract(f.scale(3.8D));
        taperedTube(b,m,wakeStart,f,3.55D,.72D,.07D,.43F,.16F,.91F,.30F*reveal);
        taperedTube(b,m,wakeStart.add(f.scale(.12D)),f,3.30D,.35D,.025D,.84F,.77F,1.0F,.56F*reveal);
        for(int strand=0;strand<3;strand++){
            Vec3 previous=wakeStart.add(right.scale((strand-1)*.22D));
            for(int step=1;step<=14;step++){
                double u=step/14.0D;
                double phase=t*.09D+u*Math.PI*3.5D+strand*Math.PI*2.0D/3.0D;
                Vec3 next=wakeStart.add(f.scale(3.55D*u))
                        .add(right.scale(Math.cos(phase)*(.10D+.16D*u)))
                        .add(up.scale(Math.sin(phase)*(.08D+.11D*u)));
                segment(b,m,previous,next,.020D,.75F,.58F,1.0F,.55F*reveal);
                previous=next;
            }
        }

        // When the sphere reaches its range or meets a wall, its expanding impact halo
        // blooms at the exact server-reported stop point.
        if(impactAge>=0.0F){
            float fade=1.0F-smooth(impactAge/58.0F);
            float expansion=1.1F+Math.min(7.0F,impactAge*.24F);
            sphere(b,m,center,Math.min(8.6D,expansion*1.12D),.34F,.12F,.86F,.20F*fade,24,32);
            sphere(b,m,center,Math.min(5.2D,expansion*.68D),.68F,.48F,1.0F,.25F*fade,22,30);
            sphere(b,m,center,Math.max(.28D,1.15D-impactAge*.012D),.92F,.86F,1.0F,.54F*fade,18,24);
            torus(b,m,center,(float)Math.min(8.0D,expansion),.075F,f,.77F,.50F,1.0F,.56F*fade);
            torus(b,m,center,(float)Math.min(6.0D,expansion*.76D),.048F,ringA,.48F,.68F,1.0F,.46F*fade);
            int spokes=detail(8,12,16);
            for(int i=0;i<spokes;i++){
                double a=i*Math.PI*2.0D/spokes+impactAge*.013D;
                Vec3 radial=right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).normalize();
                Vec3 from=center.add(radial.scale(.7D));
                Vec3 to=center.add(radial.scale(expansion*(.84D+.12D*Math.sin(i*1.7D))));
                segment(b,m,from,to,.042D,.88F,.70F,1.0F,.48F*fade);
            }
        }
    }

    private static void afterimage(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 up,Vec3 f,
                                   double travelledDistance){
        float fade=1f-smooth(t/140f);
        Vec3 impact=new Vec3(0,1.48,0).add(f.scale(1.82D+Math.max(3.0D,Math.min(66.0D,travelledDistance))));
        float collapse=smooth(t/74.0F);
        sphere(b,m,impact,.72*(1.0D-.40D*collapse),.43f,.24f,.96f,.28f*fade,24,32);
        sphere(b,m,impact,.32*(1.0D-.36D*collapse),.91f,.86f,1f,.48f*fade,20,28);
        torus(b,m,impact,(float)(3.1D+1.2D*collapse),.050F,up,.68F,.43F,1F,.34F*fade);
        torus(b,m,impact,(float)(2.35D+.7D*collapse),.038F,f,.88F,.68F,1F,.28F*fade);
        torus(b,m,impact,(float)(1.52D+.3D*collapse),.030F,right,.52F,.40F,1F,.22F*fade);
        int rays=detail(7,10,14);
        for(int i=0;i<rays;i++){
            double q=i*Math.PI*2.0/rays+t*.006;
            Vec3 radial=right.scale(Math.cos(q)).add(up.scale(Math.sin(q))).normalize();
            double reach=1.5D+Math.min(2.6D,t*.025D);
            segment(b,m,impact.add(radial.scale(.25D)),impact.add(radial.scale(reach)),
                    .024D,.72f,.54f,1f,.36f*fade);
        }
        // A few detached motes stay near the impact point; no long residual line remains.
        int motes=detail(6,10,14);
        for(int i=0;i<motes;i++){
            double a=i*Math.PI*2.0D/motes+t*.012D;
            double radius=1.1D+Math.min(2.1D,t*.018D);
            Vec3 mote=impact.add(right.scale(Math.cos(a)*radius))
                    .add(up.scale(Math.sin(a)*radius*.72D)).add(f.scale(.18D*Math.sin(a*2.0D+t*.04D)));
            sphere(b,m,mote,.055D,.72f,.56f,1f,.36f*fade,7,9);
        }
    }
    /** Dense, animated 3D ribbon shell with a distorted cross-section around the beam axis. */
    private static void drawWarpedBeamSkin(BufferBuilder b, Matrix4f m, Vec3 start, Vec3 forward,
                                           Vec3 right, Vec3 up, double length, double startRadius,
                                           double endRadius, float time, float red, float green,
                                           float blue, float alpha) {
        final int sections=detail(40,64,96), sides=detail(16,22,28);
        for(int section=0; section<sections; section++) {
            double u0=section/(double)sections, u1=(section+1)/(double)sections;
            double taper0=startRadius+(endRadius-startRadius)*smooth((float)u0);
            double taper1=startRadius+(endRadius-startRadius)*smooth((float)u1);
            for(int side=0; side<sides; side++) {
                double a0=2.0D*Math.PI*side/sides, a1=2.0D*Math.PI*(side+1)/sides;
                Vec3 p00=warpedBeamPoint(start,forward,right,up,length,u0,a0,taper0,time);
                Vec3 p01=warpedBeamPoint(start,forward,right,up,length,u0,a1,taper0,time);
                Vec3 p10=warpedBeamPoint(start,forward,right,up,length,u1,a0,taper1,time);
                Vec3 p11=warpedBeamPoint(start,forward,right,up,length,u1,a1,taper1,time);
                float shimmer=(float)(.82D+.18D*Math.sin(a0*7.0D+u0*29.0D-time*.14D));
                float edge=(float)(.80D+.20D*Math.cos(a0*5.0D-u0*17.0D+time*.09D));
                tri(b,m,p00,p10,p11,red*shimmer,green*shimmer,blue,alpha*edge);
                tri(b,m,p00,p11,p01,red*edge,green*edge,blue,alpha*shimmer);
            }
        }
    }

    private static Vec3 warpedBeamPoint(Vec3 start,Vec3 forward,Vec3 right,Vec3 up,
                                        double length,double u,double angle,double radius,float time) {
        double ripple=1.0D+.085D*Math.sin(angle*7.0D+u*31.0D+time*.12D)
                +.045D*Math.sin(angle*13.0D-u*19.0D-time*.17D);
        double r=radius*ripple;
        double drift=.16D*Math.sin(u*22.0D+time*.08D);
        Vec3 center=start.add(forward.scale(length*u)).add(right.scale(drift));
        return center.add(right.scale(Math.cos(angle)*r)).add(up.scale(Math.sin(angle)*r));
    }

    private static void sphere(BufferBuilder b,Matrix4f m,Vec3 c,double r,float cr,float cg,float cb,float alpha,int rings,int sides){
        double meshScale = quality() == 0 ? 0.58D : quality() == 2 ? 1.0D : 0.76D;
        rings = Math.max(7, (int)Math.round(rings * meshScale));
        sides = Math.max(10, (int)Math.round(sides * meshScale));
        for(int y=0;y<rings;y++){double p0=-Math.PI/2+Math.PI*y/rings,p1=-Math.PI/2+Math.PI*(y+1)/rings;
            for(int x=0;x<sides;x++){double q0=2*Math.PI*x/sides,q1=2*Math.PI*(x+1)/sides;
                Vec3 a=sp(c,r,p0,q0),bb=sp(c,r,p1,q0),cc=sp(c,r,p1,q1),d=sp(c,r,p0,q1);
                tri(b,m,a,bb,cc,cr,cg,cb,alpha);tri(b,m,a,cc,d,cr,cg,cb,alpha);
            }}
    }
    private static Vec3 sp(Vec3 c,double r,double p,double q){return c.add(r*Math.cos(p)*Math.cos(q),r*Math.sin(p),r*Math.cos(p)*Math.sin(q));}
    private static void torus(BufferBuilder b,Matrix4f m,Vec3 c,float major,float minor,Vec3 normal,float r,float g,float blue,float alpha){
        Vec3 n=normal.normalize(),u=Math.abs(n.y)<.9?new Vec3(0,1,0).cross(n).normalize():new Vec3(1,0,0);Vec3 v=n.cross(u).normalize();int seg=detail(36,60,88),side=detail(8,10,12);
        for(int i=0;i<seg;i++)for(int j=0;j<side;j++){
            Vec3 a=tor(c,u,v,major,minor,i,j,seg,side),bb=tor(c,u,v,major,minor,i+1,j,seg,side),cc=tor(c,u,v,major,minor,i+1,j+1,seg,side),d=tor(c,u,v,major,minor,i,j+1,seg,side);
            tri(b,m,a,bb,cc,r,g,blue,alpha);tri(b,m,a,cc,d,r,g,blue,alpha);
        }
    }
    private static Vec3 tor(Vec3 c,Vec3 u,Vec3 v,float major,float minor,int i,int j,int seg,int side){double a=2*Math.PI*i/seg,z=2*Math.PI*j/side;return c.add(u.scale((major+minor*Math.cos(z))*Math.cos(a))).add(v.scale((major+minor*Math.cos(z))*Math.sin(a))).add(u.cross(v).scale(minor*Math.sin(z)));}
    private static void taperedTube(BufferBuilder b,Matrix4f m,Vec3 start,Vec3 direction,double length,
                                   double startRadius,double endRadius,float r,float g,float blue,float alpha){
        Vec3 f=direction.normalize(),u=new Vec3(0,1,0).cross(f);
        if(u.lengthSqr()<1e-5)u=new Vec3(1,0,0);
        u=u.normalize();Vec3 v=f.cross(u).normalize();
        final int sections=detail(12,18,24),sides=detail(12,18,24);
        for(int i=0;i<sections;i++){
            double t0=i/(double)sections,t1=(i+1)/(double)sections;
            double radius0=startRadius+(endRadius-startRadius)*smooth((float)t0);
            double radius1=startRadius+(endRadius-startRadius)*smooth((float)t1);
            Vec3 c0=start.add(f.scale(length*t0)),c1=start.add(f.scale(length*t1));
            for(int j=0;j<sides;j++){
                double a0=2*Math.PI*j/sides,a1=2*Math.PI*(j+1)/sides;
                Vec3 p0=c0.add(u.scale(Math.cos(a0)*radius0)).add(v.scale(Math.sin(a0)*radius0));
                Vec3 p1=c0.add(u.scale(Math.cos(a1)*radius0)).add(v.scale(Math.sin(a1)*radius0));
                Vec3 q0=c1.add(u.scale(Math.cos(a0)*radius1)).add(v.scale(Math.sin(a0)*radius1));
                Vec3 q1=c1.add(u.scale(Math.cos(a1)*radius1)).add(v.scale(Math.sin(a1)*radius1));
                tri(b,m,p0,q0,q1,r,g,blue,alpha);tri(b,m,p0,q1,p1,r,g,blue,alpha);
            }
        }
    }
    private static void arc(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 d,Vec3 up,double width,float r,float g,float blue,float alpha){
        Vec3 prev=a;int arcSteps=detail(8,14,24);for(int i=1;i<=arcSteps;i++){double u=i/(double)arcSteps;Vec3 p=a.lerp(d,u).add(up.scale(Math.sin(u*Math.PI)*.28));segment(b,m,prev,p,width,r,g,blue,alpha);prev=p;}
    }
    private static void segment(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 c,double w,float r,float g,float blue,float alpha){Vec3 d=c.subtract(a);if(d.lengthSqr()<1e-8)return;Vec3 side=d.cross(new Vec3(0,1,0));if(side.lengthSqr()<1e-6)side=d.cross(new Vec3(1,0,0));side=side.normalize().scale(w);tri(b,m,a.add(side),a.subtract(side),c.add(side),r,g,blue,alpha);tri(b,m,a.subtract(side),c.subtract(side),c.add(side),r,g,blue,alpha);}
    private static void tri(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 c,Vec3 d,float r,float g,float blue,float alpha){vertex(b,m,a,r,g,blue,alpha);vertex(b,m,c,r,g,blue,alpha);vertex(b,m,d,r,g,blue,alpha);}
    private static void vertex(BufferBuilder b,Matrix4f m,Vec3 p,float r,float g,float blue,float a){b.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(r,g,blue,a).endVertex();}
    private static float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    private HollowPurpleRenderer(){}
}
