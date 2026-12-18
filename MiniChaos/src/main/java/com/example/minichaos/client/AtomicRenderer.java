package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.Map;

@Mod.EventBusSubscriber(modid=MiniChaos.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class AtomicRenderer {
    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Map<Integer,AtomicVfx.Effect> effects=AtomicVfx.active();
        if(effects.isEmpty()) return;
        Camera camera=event.getCamera(); Vec3 cam=camera.getPosition();
        PoseStack pose=event.getPoseStack(); Tesselator tess=Tesselator.getInstance();
        BufferBuilder b=tess.getBuilder();
        RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull(); RenderSystem.enableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        b.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
        try {
            for(AtomicVfx.Effect fx:effects.values()) {
                Vec3 origin=new Vec3(fx.x,fx.y+0.12,fx.z);
                if(cam.distanceToSqr(origin)>100*100) continue;
                float t=fx.ageTicks();
                pose.pushPose();
                pose.translate(origin.x-cam.x,origin.y-cam.y,origin.z-cam.z);
                Matrix4f m=pose.last().pose();
                if(fx.stage==0) {
                    float p=smooth(Math.min(1,t/100F));
                    float pulse=1F+(float)Math.sin(t*0.24F)*0.055F;
                    sphere(b,m,0,1.05F+2.6F*p,0,0.55F+1.2F*p,0.55F+1.2F*p,0.55F+1.2F*p,
                            0.36F,0.08F,0.72F,0.14F);
                    ring(b,m,0,0.25F,0,2.2F*pulse,0.10F,0.48F,0.12F,0.86F,0.9F);
                    ring(b,m,0,0.30F,0,1.45F*pulse,0.055F,0.85F,0.72F,1.0F,0.95F);
                    for(int i=0;i<3;i++) {
                        float a=t*0.055F+i*2.094F;
                        ringTilt(b,m,(float)Math.cos(a)*0.18F,0.8F,(float)Math.sin(a)*0.18F,
                                1.3F+0.8F*p,0.045F,a,0.56F,0.22F,1.0F,0.82F);
                    }
                    drawEnergySpokes(b,m,2.0F+2.8F*p,1.5F*p,t,0.76F);

                } else if(fx.stage==1) {
                    float p=smooth(Math.min(1,t/24F));
                    float radius=2.5F+16F*p;
                    sphere(b,m,0,1.0F,0,radius,radius*0.74F,radius,0.76F,0.30F,1.0F,0.14F*(1-p));
                    ring(b,m,0,0.15F,0,radius,0.42F,0.92F,0.70F,1.0F,0.8F*(1-p*0.65F));
                    ring(b,m,0,0.18F,0,radius*0.72F,0.20F,0.28F,0.04F,0.78F,0.72F*(1-p*0.55F));
                    ringTilt(b,m,0,1.0F,0,radius*0.86F,0.26F,0.8F,1.0F,0.95F,1.0F,0.78F*(1-p*0.6F));
                    drawEnergySpokes(b,m,radius,2.4F*(1.0F-p),t,0.88F*(1.0F-p*0.45F));
                } else {
                    float p=1F-smooth(Math.min(1,t/48F));
                    float radius=17F+5F*smooth(t/48F);
                    ring(b,m,0,0.1F,0,radius,0.18F,0.58F,0.22F,1.0F,0.62F*p);
                    sphere(b,m,0,1.0F,0,8F*p,5F*p,8F*p,0.38F,0.12F,0.88F,0.08F*p);
                }
                pose.popPose();
            }
            BufferUploader.drawWithShader(b.end());
        } finally {
            RenderSystem.enableCull(); RenderSystem.enableDepthTest(); RenderSystem.disableBlend();
        }
    }

    private static void drawEnergySpokes(BufferBuilder b, Matrix4f m, float radius,
                                         float height, float time, float alpha) {
        int count = 22;
        for (int i = 0; i < count; i++) {
            float angle = (float) (Math.PI * 2.0 * i / count + time * 0.018F);
            float next = angle + (float) (Math.PI * 2.0 / count * 0.42);
            float inner = 1.55F + 0.18F * (float) Math.sin(time * 0.13F + i);
            float outer = radius * (0.82F + 0.12F * (float) Math.sin(i * 2.7F + time * 0.025F));
            float x0 = (float) Math.cos(angle) * inner;
            float z0 = (float) Math.sin(angle) * inner;
            float x1 = (float) Math.cos(angle) * outer;
            float z1 = (float) Math.sin(angle) * outer;
            float x2 = (float) Math.cos(next) * outer * 0.82F;
            float z2 = (float) Math.sin(next) * outer * 0.82F;
            float peakY = 0.15F + height * (0.65F + 0.35F * (float) Math.sin(time * 0.06F + i));
            float r = (i % 3 == 0) ? 0.96F : 0.56F;
            float g = (i % 3 == 0) ? 0.72F : 0.20F;
            float bl = 1.0F;
            vertex(b,m,x0,0.16F,z0,r,g,bl,alpha);
            vertex(b,m,x1,0.08F,z1,r,g,bl,alpha*0.42F);
            vertex(b,m,(x1+x2)*0.5F,peakY,(z1+z2)*0.5F,r,g,bl,alpha*0.82F);
            vertex(b,m,x0,0.16F,z0,r,g,bl,alpha);
            vertex(b,m,(x1+x2)*0.5F,peakY,(z1+z2)*0.5F,r,g,bl,alpha*0.82F);
            vertex(b,m,x2,0.08F,z2,r,g,bl,alpha*0.42F);
        }
    }

    private static float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    private static void vertex(BufferBuilder b,Matrix4f m,float x,float y,float z,float r,float g,float bl,float a){
        b.vertex(m,x,y,z).color(r,g,bl,a).endVertex();
    }
    private static void sphere(BufferBuilder b,Matrix4f m,float x,float y,float z,float rx,float ry,float rz,
                               float r,float g,float bl,float a) {
        int rings=8, seg=20;
        for(int i=0;i<rings;i++){
            double p0=-Math.PI/2+Math.PI*i/rings,p1=-Math.PI/2+Math.PI*(i+1)/rings;
            for(int j=0;j<seg;j++){
                double q0=2*Math.PI*j/seg,q1=2*Math.PI*(j+1)/seg;
                float[] v0=point(x,y,z,rx,ry,rz,p0,q0),v1=point(x,y,z,rx,ry,rz,p1,q0);
                float[] v2=point(x,y,z,rx,ry,rz,p1,q1),v3=point(x,y,z,rx,ry,rz,p0,q1);
                vertex(b,m,v0[0],v0[1],v0[2],r,g,bl,a);vertex(b,m,v1[0],v1[1],v1[2],r,g,bl,a);vertex(b,m,v2[0],v2[1],v2[2],r,g,bl,a);
                vertex(b,m,v0[0],v0[1],v0[2],r,g,bl,a);vertex(b,m,v2[0],v2[1],v2[2],r,g,bl,a);vertex(b,m,v3[0],v3[1],v3[2],r,g,bl,a);
            }
        }
    }
    private static float[] point(float x,float y,float z,float rx,float ry,float rz,double p,double q){
        return new float[]{x+(float)(Math.cos(p)*Math.cos(q))*rx,y+(float)Math.sin(p)*ry,z+(float)(Math.cos(p)*Math.sin(q))*rz};
    }
    private static void ring(BufferBuilder b,Matrix4f m,float x,float y,float z,float radius,float thickness,
                             float r,float g,float bl,float a){
        ringTilt(b,m,x,y,z,radius,thickness,0,r,g,bl,a);
    }
    private static void ringTilt(BufferBuilder b,Matrix4f m,float x,float y,float z,float radius,float thickness,
                                 float tilt,float r,float g,float bl,float a){
        int n=64;
        for(int i=0;i<n;i++){
            double a0=2*Math.PI*i/n,a1=2*Math.PI*(i+1)/n;
            for(int side=0;side<2;side++){
                float rr=radius+(side==0?0.0F:thickness);
                float x0=x+(float)Math.cos(a0)*rr, z0=z+(float)Math.sin(a0)*rr;
                float x1=x+(float)Math.cos(a1)*rr, z1=z+(float)Math.sin(a1)*rr;
                float y0=y+(float)Math.sin(a0)*rr*(float)Math.sin(tilt);
                float y1=y+(float)Math.sin(a1)*rr*(float)Math.sin(tilt);
                float ix0=x+(float)Math.cos(a0)*(radius+(side==0?thickness:0));
                float iz0=z+(float)Math.sin(a0)*(radius+(side==0?thickness:0));
                float ix1=x+(float)Math.cos(a1)*(radius+(side==0?thickness:0));
                float iz1=z+(float)Math.sin(a1)*(radius+(side==0?thickness:0));
                float iy0=y+(float)Math.sin(a0)*(radius+(side==0?thickness:0))*(float)Math.sin(tilt);
                float iy1=y+(float)Math.sin(a1)*(radius+(side==0?thickness:0))*(float)Math.sin(tilt);
                vertex(b,m,x0,y+y0-y,z0,r,g,bl,a);vertex(b,m,x1,y+y1-y,z1,r,g,bl,a);vertex(b,m,ix1,iy1,iz1,r,g,bl,a);
                vertex(b,m,x0,y+y0-y,z0,r,g,bl,a);vertex(b,m,ix1,iy1,iz1,r,g,bl,a);vertex(b,m,ix0,iy0,iz0,r,g,bl,a);
            }
        }
    }
    private AtomicRenderer(){}
}
