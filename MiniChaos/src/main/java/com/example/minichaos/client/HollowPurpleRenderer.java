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
    private static final double RANGE_SQ=112.0*112.0;
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        Map<Integer,HollowPurpleVfx.Effect> all=HollowPurpleVfx.active();
        if(all.isEmpty())return;
        Camera camera=event.getCamera();
        Vec3 cameraPos=camera.getPosition();
        HollowPurpleVfx.Effect nearest=null, secondNearest=null;
        double nearestDistanceSq=Double.POSITIVE_INFINITY, secondDistanceSq=Double.POSITIVE_INFINITY;
        // Keep the original nearest-two render budget without sorting/allocating a list each frame.
        int quality = MiniChaosClientConfig.VFX_QUALITY.get();
        double renderRange = quality == 0 ? 64.0D : quality == 1 ? 88.0D : 112.0D;
        double maxRenderDistanceSq = renderRange * renderRange;
        for(HollowPurpleVfx.Effect fx:all.values()){
            double dx=fx.x-cameraPos.x,dy=fx.y-cameraPos.y,dz=fx.z-cameraPos.z;
            double distanceSq=dx*dx+dy*dy+dz*dz;
            if(distanceSq>maxRenderDistanceSq)continue;
            if(distanceSq<nearestDistanceSq){
                secondNearest=nearest;secondDistanceSq=nearestDistanceSq;
                nearest=fx;nearestDistanceSq=distanceSq;
            }else if(distanceSq<secondDistanceSq){
                secondNearest=fx;secondDistanceSq=distanceSq;
            }
        }
        if(nearest==null)return;
        PoseStack pose=event.getPoseStack();
        Tesselator tess=Tesselator.getInstance();
        BufferBuilder b=tess.getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        b.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
        try{
            drawEffect(b,pose,cameraPos,nearest);
            if(secondNearest!=null && quality>0)drawEffect(b,pose,cameraPos,secondNearest);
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
        double a=Math.toRadians(fx.yaw);
        Vec3 forward=new Vec3(-Math.sin(a),0,Math.cos(a)).normalize();
        Vec3 right=new Vec3(Math.cos(a),0,Math.sin(a)).normalize();
        pose.pushPose();
        pose.translate(origin.x-cameraPos.x,origin.y-cameraPos.y,origin.z-cameraPos.z);
        Matrix4f m=pose.last().pose();
        if(fx.stage==0)convergence(b,m,t,right,forward);
        else if(fx.stage==1)singularity(b,m,t,right,forward);
        else if(fx.stage==2)projection(b,m,t,right,forward);
        else afterimage(b,m,t,right,forward);
        pose.popPose();
    }
    private static void convergence(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 f){
        // Blue and Red are two distinct techniques, staged clearly in front of the player's hands.
        // Their lateral gap closes gradually; no decorative orbit rings surround the character.
        float gather=smooth(t/280f);
        float merge=smooth((t-244f)/36f);
        float pulse=1.0f+.045f*(float)Math.sin(t*.12f);
        Vec3 handPoint=new Vec3(0,1.48,0).add(f.scale(1.82));
        double separation=1.42D-.92D*gather;
        double bob=.075D*Math.sin(t*.055D);
        Vec3 blue=handPoint.add(right.scale(-separation)).add(f.scale(.05*Math.sin(t*.045))).add(0,bob,0);
        Vec3 red=handPoint.add(right.scale(separation)).add(f.scale(.05*Math.cos(t*.047))).add(0,-bob,0);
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
            int strands=MiniChaosClientConfig.VFX_QUALITY.get()==0?3:5;
            for(int i=0;i<strands;i++){
                double u=(i+1.0)/(strands+1.0);
                Vec3 a=blue.lerp(handPoint,u*.88);
                Vec3 d=red.lerp(handPoint,u*.88);
                Vec3 bend=handPoint.add(0,.18*Math.sin(t*.04+i),0);
                segment(b,m,a,bend,.018,.18f,.52f,1f,.44f*sourceAlpha);
                segment(b,m,bend,d,.018,1f,.18f,.25f,.44f*sourceAlpha);
            }
        }
        // As the source energies meet, one violet-white forming core replaces them in place.
        if(merge>.02f){
            Vec3 core=handPoint.add(f.scale(.10));
            sphere(b,m,core,.50*merge,.34f,.07f,.82f,.34f*merge,18,24);
            sphere(b,m,core,.31*merge,.68f,.56f,1f,.76f*merge,18,22);
            sphere(b,m,core,.16*merge,.98f,.96f,1f,.98f*merge,14,18);
        }
        // Sparse forked arcs keep the charge alive without enclosing the player in geometry.
        int arcCount=MiniChaosClientConfig.VFX_QUALITY.get()==0?2:4;
        for(int i=0;i<arcCount;i++){
            double q=t*.021+i*Math.PI*2.0/arcCount;
            Vec3 a=handPoint.add(right.scale(Math.cos(q)*.66)).add(0,.30*Math.sin(q*1.7),0);
            Vec3 d=handPoint.add(right.scale(Math.cos(q+.78)*.98)).add(f.scale(.22*Math.sin(q))).add(0,.32*Math.cos(q*1.4),0);
            arc(b,m,a,d,.014,.72f,.58f,1f,.38f*(1f-.35f*merge));
        }
    }
    private static void singularity(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 f){
        float pulse=1f+.055f*(float)Math.sin(t*.16f);
        Vec3 c=new Vec3(0,1.48,0).add(f.scale(1.92));
        // Purple-white density core. Its centre stays beyond the player's collision box.
        sphere(b,m,c,.82*pulse,.20f,.025f,.56f,.32f,22,30);
        sphere(b,m,c,.59*pulse,.42f,.12f,.88f,.62f,22,28);
        sphere(b,m,c,.34*pulse,.78f,.68f,1f,.96f,20,26);
        sphere(b,m,c,.16*pulse,1f,.99f,1f,1f,16,20);
        int arcs=MiniChaosClientConfig.VFX_QUALITY.get()==0?4:7;
        for(int i=0;i<arcs;i++){
            double q=t*.031+i*Math.PI*2.0/arcs;
            Vec3 a=c.add(right.scale(Math.cos(q)*.58)).add(f.scale(Math.sin(q)*.38)).add(0,.22*Math.sin(q*1.9),0);
            Vec3 d=c.add(right.scale(Math.cos(q+.72)*1.05)).add(f.scale(Math.sin(q+.72)*.64)).add(0,.38*Math.cos(q*1.3),0);
            arc(b,m,a,d,.018,.70f,.46f,1f,.66f);
        }
        // Short fragments are pulled into the core, not spun around it.
        int fragments=MiniChaosClientConfig.VFX_QUALITY.get()==0?4:7;
        for(int i=0;i<fragments;i++){
            double q=i*Math.PI*2.0/fragments+t*.008;
            Vec3 from=c.add(right.scale(Math.cos(q)*1.2)).add(f.scale(Math.sin(q)*.88));
            Vec3 to=c.add(right.scale(Math.cos(q+.18)*.52)).add(f.scale(Math.sin(q+.18)*.42));
            segment(b,m,from,to,.026,.76f,.62f,1f,.62f);
        }
    }
    private static void projection(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 f){
        Vec3 start=new Vec3(0,1.48,0).add(f.scale(1.82));
        float grow=smooth(t/34f);
        double length=3+63*grow;
        float beamPulse=1.0f+.045f*(float)Math.sin(t*.22f);
        // Three independently animated shells create a broad violet body and a hard white-hot core.
        taperedTube(b,m,start,f,length,.12,2.40*beamPulse,.38f,.08f,.88f,.24f);
        taperedTube(b,m,start,f,length*.995,.22,4.25*beamPulse,.20f,.035f,.72f,.20f);
        taperedTube(b,m,start,f,length*.985,.045,.62*beamPulse,.82f,.88f,1f,.90f);
        taperedTube(b,m,start,f,length*.98,.40,3.85*beamPulse,.42f,.18f,1f,.13f);

        // A compact luminous compression front travels down the beam; no closed rings.
        double travel=Math.min(length,2.0+((t*1.32)%Math.max(3.0,length)));
        Vec3 travellingFront=start.add(f.scale(travel));
        sphere(b,m,travellingFront,.34,.68f,.48f,1f,.66f*grow,12,16);
        sphere(b,m,travellingFront,.17,.96f,.92f,1f,.92f*grow,10,14);

        // Curved plasma streamers twist around the beam's length on both sides.
        int quality = MiniChaosClientConfig.VFX_QUALITY.get();
        int streamerSegments = quality == 0 ? 28 : quality == 1 ? 42 : 58;
        for(int side=-1;side<=1;side+=2){
            Vec3 prev=start.add(right.scale(side*.35));
            for(int i=1;i<=streamerSegments;i++){
                double u=i/(double)streamerSegments;
                double wave=Math.sin(u*24+t*.13+side)*(.28+u*.52);
                Vec3 next=start.add(f.scale(length*u))
                        .add(right.scale(side*(.35+wave)))
                        .add(0,Math.cos(u*20+t*.11+side)*(.20+u*.36),0);
                segment(b,m,prev,next,.070,.58f,.24f,1f,.67f);prev=next;
            }
        }
        // Four counter-rotating filaments add a layered, braided 3D silhouette.
        int strandCount = quality == 0 ? 2 : quality == 1 ? 3 : 4;
        int strandSegments = quality == 0 ? 32 : quality == 1 ? 48 : 64;
        for(int strand=0;strand<strandCount;strand++){
            Vec3 prev=start.add(right.scale(.24));
            for(int i=1;i<=strandSegments;i++){
                double u=i/(double)strandSegments,q=u*Math.PI*15+t*.082+strand*Math.PI*2/strandCount;
                double radius=.42+.18*Math.sin(u*8+t*.05);
                Vec3 next=start.add(f.scale(length*u))
                        .add(right.scale(Math.cos(q)*radius))
                        .add(0,Math.sin(q)*radius,0);
                segment(b,m,prev,next,.040,.74f,.46f,1f,.64f);prev=next;
            }
        }
        // Small side arcs flicker out from the outer shell without using vanilla particles.
        for(int bolt=0;bolt<6;bolt++){
            double u=.12+bolt*.145;
            double q=t*.075+bolt*2.31;
            Vec3 base=start.add(f.scale(length*u)).add(right.scale(Math.cos(q)*1.65)).add(0,Math.sin(q)*1.65,0);
            Vec3 tip=base.add(right.scale(Math.cos(q+1.1)*(.55+.22*Math.sin(t*.12+bolt))))
                    .add(0,.42*Math.sin(t*.16+bolt*1.7),0).add(f.scale(.18*Math.cos(q)));
            segment(b,m,base,tip,.035,.66f,.42f,1f,.68f);
        }

        Vec3 end=start.add(f.scale(length));
        float impactAge=t-52.0f;
        float impactIn=smooth(impactAge/7.0f);
        float impactFade=1.0f-smooth((impactAge-10.0f)/44.0f);
        float impactPulse=1.0f+.16f*(float)Math.sin(t*.20f);
        // The terminal corona only blooms after the delayed server-side impact moment.
        sphere(b,m,end,.68*impactPulse,.62f,.32f,1f,.58f*impactIn,20,26);
        sphere(b,m,end,.30*impactPulse,.92f,.90f,1f,.88f*impactIn,18,22);
        if(impactAge>=0){
            double radius=.65+Math.max(0,impactAge)*.24;
            // A broken radial corona reads as a spatial shock front without mechanical orbit bands.
            sphere(b,m,end,Math.min(6.4,radius*.30),.54f,.30f,1f,.22f*impactFade,12,16);
            // Eight outward energy spokes briefly form a readable radial shock-bloom.
            if(impactAge<30){
                for(int spoke=0;spoke<8;spoke++){
                    double q=spoke*Math.PI/4+impactAge*.018;
                    Vec3 radial=right.scale(Math.cos(q)).add(0,Math.sin(q),0).normalize();
                    Vec3 a=end.add(radial.scale(.35));
                    Vec3 d=end.add(radial.scale(1.8+impactAge*.18)).add(f.scale(.10*Math.sin(q*3+t*.07)));
                    segment(b,m,a,d,.052,.82f,.60f,1f,.72f*impactFade);
                }
            }
        }
    }

    private static void afterimage(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 f){
        float fade=1f-smooth(t/140f);
        Vec3 impact=new Vec3(0,1.48,0).add(f.scale(67.82));
        sphere(b,m,impact,.62,.48f,.22f,.96f,.24f*fade,16,20);
        int rays=MiniChaosClientConfig.VFX_QUALITY.get()==0?6:10;
        for(int i=0;i<rays;i++){
            double q=i*Math.PI*2.0/rays+t*.004;
            Vec3 radial=right.scale(Math.cos(q)).add(0,.35*Math.sin(q*1.4),0).add(f.scale(Math.sin(q))).normalize();
            Vec3 a=impact.add(radial.scale(.30));
            Vec3 d=impact.add(radial.scale(1.4+Math.min(3.2,t*.035)));
            segment(b,m,a,d,.025,.72f,.54f,1f,.42f*fade);
        }
        for(int i=0;i<12;i++){
            double u=i/11.0;
            double drift=(t*.045+i*.73)%2.8;
            Vec3 bead=new Vec3(0,1.48,0).add(f.scale(49*(1-u)+1.82-drift))
                    .add(right.scale(Math.sin(t*.035+i*1.7)*(.25+u*.45)))
                    .add(0,Math.cos(t*.04+i*2.1)*(.18+u*.32),0);
            sphere(b,m,bead,.045+.035*(1-u),.48f,.35f,1f,.42f*fade,7,9);
        }
        Vec3 handPoint=new Vec3(0,1.48,0).add(f.scale(1.82));
        sphere(b,m,handPoint,.22,.52f,.30f,1f,.16f*fade,12,16);
    }
    private static void sphere(BufferBuilder b,Matrix4f m,Vec3 c,double r,float cr,float cg,float cb,float alpha,int rings,int sides){
        for(int y=0;y<rings;y++){double p0=-Math.PI/2+Math.PI*y/rings,p1=-Math.PI/2+Math.PI*(y+1)/rings;
            for(int x=0;x<sides;x++){double q0=2*Math.PI*x/sides,q1=2*Math.PI*(x+1)/sides;
                Vec3 a=sp(c,r,p0,q0),bb=sp(c,r,p1,q0),cc=sp(c,r,p1,q1),d=sp(c,r,p0,q1);
                tri(b,m,a,bb,cc,cr,cg,cb,alpha);tri(b,m,a,cc,d,cr,cg,cb,alpha);
            }}
    }
    private static Vec3 sp(Vec3 c,double r,double p,double q){return c.add(r*Math.cos(p)*Math.cos(q),r*Math.sin(p),r*Math.cos(p)*Math.sin(q));}
    private static void torus(BufferBuilder b,Matrix4f m,Vec3 c,float major,float minor,Vec3 normal,float r,float g,float blue,float alpha){
        Vec3 n=normal.normalize(),u=Math.abs(n.y)<.9?new Vec3(0,1,0).cross(n).normalize():new Vec3(1,0,0);Vec3 v=n.cross(u).normalize();int seg=56,side=8;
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
        final int sections=10,sides=16;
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
    private static void arc(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 d,double width,float r,float g,float blue,float alpha){
        Vec3 prev=a;for(int i=1;i<=12;i++){double u=i/12.0;Vec3 p=a.lerp(d,u).add(0,Math.sin(u*Math.PI)*.28,0);segment(b,m,prev,p,width,r,g,blue,alpha);prev=p;}
    }
    private static void segment(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 c,double w,float r,float g,float blue,float alpha){Vec3 d=c.subtract(a);if(d.lengthSqr()<1e-8)return;Vec3 side=d.cross(new Vec3(0,1,0));if(side.lengthSqr()<1e-6)side=d.cross(new Vec3(1,0,0));side=side.normalize().scale(w);tri(b,m,a.add(side),a.subtract(side),c.add(side),r,g,blue,alpha);tri(b,m,a.subtract(side),c.subtract(side),c.add(side),r,g,blue,alpha);}
    private static void tri(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 c,Vec3 d,float r,float g,float blue,float alpha){vertex(b,m,a,r,g,blue,alpha);vertex(b,m,c,r,g,blue,alpha);vertex(b,m,d,r,g,blue,alpha);}
    private static void vertex(BufferBuilder b,Matrix4f m,Vec3 p,float r,float g,float blue,float a){b.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(r,g,blue,a).endVertex();}
    private static float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    private HollowPurpleRenderer(){}
}
