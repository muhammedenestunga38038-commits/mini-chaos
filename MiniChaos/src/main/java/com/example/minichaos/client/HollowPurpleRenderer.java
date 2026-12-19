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
        float p=0.5f+0.5f*(float)Math.sin(t*.11f);float gather=smooth(t/280f);
        Vec3 c=new Vec3(0,1.55,0);double orbit=.012*t;
        // The two cores visibly spiral inward over the full convergence phase.
        double approach=1.0-.48*gather;
        Vec3 blue=c.add(right.scale((-1.05-0.42*Math.sin(orbit))*approach)).add(f.scale(.25*Math.cos(orbit))).add(0,.25*Math.sin(orbit*1.7),0);
        Vec3 red=c.add(right.scale((1.05+0.42*Math.sin(orbit+1))*approach)).add(f.scale(.25*Math.cos(orbit+1))).add(0,.25*Math.sin(orbit*1.7+1),0);
        sphere(b,m,blue,0.42+0.14*gather,0.18f,0.60f,1f,.65f+.2f*p,18,24);
        sphere(b,m,blue,0.24+0.08*gather,.72f,.92f,1f,.72f,16,20);
        sphere(b,m,red,0.42+0.14*gather,1f,.16f,.30f,.62f+.2f*p,18,24);
        sphere(b,m,red,0.24+0.08*gather,1f,.70f,.76f,.75f,16,20);
        torus(b,m,c,1.55f+gather*.45f,.045f,new Vec3(0,1,0),.25f,.50f,1f,.54f);
        torus(b,m,c,1.55f+gather*.45f,.045f,new Vec3(0,1,0),1f,.12f,.28f,.54f);
        for(int i=0;i<3;i++){
            double q=orbit*(i%2==0?1:-1)+i*2.094;
            Vec3 n=new Vec3(Math.cos(q),.28*Math.sin(q*1.3),Math.sin(q)).normalize();
            torus(b,m,c,1.9f+i*.25f,.025f,n,i==1?.15f:.35f,i==1?.5f:.2f,1f,.38f);
        }
        // Fine converging filaments are sampled as narrow 3D ribbons between the two cores.
        int filamentCount = MiniChaosClientConfig.VFX_QUALITY.get() == 0 ? 5
                : MiniChaosClientConfig.VFX_QUALITY.get() == 1 ? 7 : 9;
        for(int i=0;i<filamentCount;i++){
            double u=i/(double)(filamentCount-1);Vec3 point=blue.scale(1-u).add(red.scale(u)).add(0,.34*Math.sin(u*Math.PI*2+orbit),0);
            sphere(b,m,point,.035,.55f,.72f,1f,.55f,8,10);
        }
        // Rotating magnetic field arcs and a thin outer containment halo.
        for(int i=0;i<6;i++){
            double q=orbit*.72+i*Math.PI/3;
            Vec3 a=c.add(right.scale(Math.cos(q)*2.15)).add(f.scale(Math.sin(q)*1.05)).add(0,Math.sin(q*2)*.55,0);
            Vec3 d=c.add(right.scale(Math.cos(q+1.15)*1.35)).add(f.scale(Math.sin(q+1.15)*.72)).add(0,Math.cos(q*1.4)*.42,0);
            arc(b,m,a,d,.025,.42f,.68f,1f,.52f);
        }
        torus(b,m,c,2.35f,.018f,new Vec3(.18,1,.12),.30f,.58f,1f,.22f);
        sphere(b,m,c,.22+gather*.2,.58f,.28f,1f,.18f,14,18);
    }
    private static void singularity(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 f){
        float pulse=1f+.08f*(float)Math.sin(t*.18f);Vec3 c=new Vec3(0,1.58,0).add(f.scale(.15));
        sphere(b,m,c,.82*pulse,.34f,.05f,.72f,.30f,22,30);
        sphere(b,m,c,.59*pulse,.55f,.20f,.95f,.48f,22,30);
        sphere(b,m,c,.30*pulse,.92f,.82f,1f,.92f,20,28);
        for(int i=0;i<5;i++){
            double q=t*.018+i*Math.PI/5;Vec3 n=new Vec3(Math.cos(q),.22*Math.sin(q*2),Math.sin(q)).normalize();
            torus(b,m,c,1.18f+i*.16f,.035f,n,i%2==0?.55f:.25f,.18f,1f,.70f);
        }
        int beadCount = MiniChaosClientConfig.VFX_QUALITY.get() == 0 ? 7 : 14;
        for(int i=0;i<beadCount;i++){
            double q=i*Math.PI*2/beadCount+t*.035;Vec3 pos=c.add(Math.cos(q)*1.45,Math.sin(q*2+t*.02)*.48,Math.sin(q)*1.45);
            sphere(b,m,pos,.055,.45f,.25f,1f,.70f,8,10);
        }
        // Interlaced orbit bands and short electrical bridges add depth to the core.
        for(int i=0;i<3;i++){
            Vec3 n=new Vec3(Math.sin(t*.012+i*2.1),1,Math.cos(t*.012+i*2.1)).normalize();
            torus(b,m,c,1.72f+i*.16f,.022f,n,.48f,.20f,1f,.34f);
        }
        int arcCount = MiniChaosClientConfig.VFX_QUALITY.get() == 0 ? 4 : 8;
        for(int i=0;i<arcCount;i++){
            double q=t*.027+i*Math.PI*2/arcCount;Vec3 a=c.add(Math.cos(q)*.72,Math.sin(q*1.7)*.5,Math.sin(q)*.72);
            Vec3 d=c.add(Math.cos(q+1.2)*1.35,Math.sin(q*1.7+1.2)*.72,Math.sin(q+1.2)*1.35);
            arc(b,m,a,d,.018,.68f,.36f,1f,.58f);
        }
    }
    private static void projection(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 f){
        Vec3 start=new Vec3(0,1.58,0).add(f.scale(1.15));
        float grow=smooth(t/34f);
        double length=3+57*grow;
        float beamPulse=1.0f+.045f*(float)Math.sin(t*.22f);
        // Three independently animated shells create a broad violet body and a hard white-hot core.
        taperedTube(b,m,start,f,length,.12,1.85*beamPulse,.38f,.08f,.88f,.24f);
        taperedTube(b,m,start,f,length*.995,.22,3.35*beamPulse,.20f,.035f,.72f,.20f);
        taperedTube(b,m,start,f,length*.985,.045,.62*beamPulse,.82f,.88f,1f,.90f);
        taperedTube(b,m,start,f,length*.98,.40,2.85*beamPulse,.42f,.18f,1f,.13f);

        // A fast compression ring races down the beam, selling forward travel rather than a static tube.
        double travel=Math.min(length,2.0+((t*1.10)%Math.max(3.0,length)));
        Vec3 travellingFront=start.add(f.scale(travel));
        torus(b,m,travellingFront,1.18f,.055f,f,.78f,.46f,1f,.76f*grow);
        torus(b,m,travellingFront,.72f,.028f,f,.95f,.92f,1f,.78f*grow);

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
            torus(b,m,end,(float)radius,.050f,f,.70f,.36f,1f,.80f*impactFade);
            torus(b,m,end,(float)(radius*.72),.032f,f,.95f,.82f,1f,.72f*impactFade);
            torus(b,m,end,(float)(radius*.88),.027f,new Vec3(0,1,0),.44f,.18f,1f,.45f*impactFade);
            torus(b,m,end,(float)(radius*1.12),.022f,new Vec3(.18,1,.12),.62f,.34f,1f,.36f*impactFade);
            // Eight outward energy spokes briefly form a readable radial shock-bloom.
            if(impactAge<30){
                for(int spoke=0;spoke<8;spoke++){
                    double q=spoke*Math.PI/4+impactAge*.018;
                    Vec3 radial=right.scale(Math.cos(q)).add(0,Math.sin(q),0).normalize();
                    Vec3 a=end.add(radial.scale(.35));
                    Vec3 d=end.add(radial.scale(1.2+impactAge*.13)).add(f.scale(.10*Math.sin(q*3+t*.07)));
                    segment(b,m,a,d,.052,.82f,.60f,1f,.72f*impactFade);
                }
            }
        }
    }

    private static void afterimage(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 f){
        float fade=1f-smooth(t/140f);
        Vec3 impact=new Vec3(0,1.58,0).add(f.scale(60));
        for(int i=0;i<6;i++){
            double q=t*.008+i*Math.PI/6;
            Vec3 normal=new Vec3(Math.cos(q),.15*Math.sin(q*2),Math.sin(q)).normalize();
            torus(b,m,impact,2.6f+i*.92f,.035f,normal,.42f,.18f,1f,.48f*fade);
        }
        sphere(b,m,impact,.52,.55f,.20f,.95f,.24f*fade,18,22);
        // Residual energy beads drift backward along the beam path and dissolve in sequence.
        for(int i=0;i<14;i++){
            double u=i/13.0;
            double drift=(t*.045+i*.73)%2.8;
            Vec3 bead=new Vec3(0,1.58,0).add(f.scale(48*(1-u)-drift))
                    .add(right.scale(Math.sin(t*.035+i*1.7)*(.25+u*.45)))
                    .add(0,Math.cos(t*.04+i*2.1)*(.18+u*.32),0);
            sphere(b,m,bead,.045+.035*(1-u),.48f,.35f,1f,.42f*fade,7,9);
        }
        // A faint remnant at the caster's hands closes the sequence visually.
        Vec3 origin=new Vec3(0,1.55,0).add(f.scale(1.3));
        torus(b,m,origin,1.15f,.025f,new Vec3(.15,1,.1),.42f,.25f,1f,.25f*fade);
        sphere(b,m,origin,.28,.52f,.30f,1f,.16f*fade,12,16);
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
