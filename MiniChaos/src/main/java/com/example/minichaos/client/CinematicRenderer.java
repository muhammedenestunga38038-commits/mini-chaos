package com.example.minichaos.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CinematicRenderer {
    @SubscribeEvent
    public static void renderWorld(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var effects = CinematicVfx.effects();
        if (effects.isEmpty()) return;
        Camera camera = event.getCamera();
        PoseStack pose = event.getPoseStack();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.lineWidth(2.4F);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        for (CinematicVfx.Effect fx : effects.values()) {
            float t = fx.age();
            double x = fx.x - camera.getPosition().x;
            double y = fx.y - camera.getPosition().y;
            double z = fx.z - camera.getPosition().z;
            float pulse = 0.78F + 0.22F * (float)Math.sin(t * 6.0F);
            float radius = switch (fx.stage) {
                case 0 -> 0.8F + Math.min(1.7F, t * 0.55F);
                case 1 -> 2.2F + 0.25F * (float)Math.sin(t * 4.0F);
                case 2 -> 3.0F + 0.35F * (float)Math.sin(t * 2.7F);
                case 3 -> Math.max(0.15F, 3.0F - t * 5.5F);
                case 4 -> 7.5F + 0.5F * (float)Math.sin(t * 35.0F);
                case 5 -> 7.5F + Math.min(3.0F, t * 1.2F);
                default -> 1.0F;
            };
            pose.pushPose();
            Matrix4f m = pose.last().pose();
            ring(b,m,x,y,z,radius,t*1.7F,pulse,0.35F,1.0F);
            ringTilted(b,m,x,y,z,radius*0.78F,t*-2.1F,0.55F,0.10F,1.0F);
            ringTilted(b,m,x,y,z,radius*0.56F,t*1.25F,0.95F,0.72F,1.0F);
            if (fx.stage == 2 || fx.stage == 3) spokes(b,m,x,y,z,radius,t);
            if (fx.stage == 4 || fx.stage == 5) {
                for (int i=0;i<4;i++) ringTilted(b,m,x,y,z,radius*(0.35F+i*0.18F),t*(i%2==0?2.4F:-2.0F),1.0F,0.72F,1.0F);
            }
            pose.popPose();
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static void ring(VertexConsumer b, Matrix4f m, double x,double y,double z,double r,double rot,float cr,float cg,float cb) {
        int n=96;
        for(int i=0;i<n;i++) {
            double a=i*Math.PI*2/n+rot, next=(i+1)*Math.PI*2/n+rot;
            vertex(b,m,x+Math.cos(a)*r,y,z+Math.sin(a)*r,cr,cg,cb,0.95F);
            vertex(b,m,x+Math.cos(next)*r,y,z+Math.sin(next)*r,cr,cg,cb,0.95F);
        }
    }
    private static void ringTilted(VertexConsumer b, Matrix4f m,double x,double y,double z,double r,double rot,float cr,float cg,float cb) {
        int n=96;
        for(int i=0;i<n;i++) {
            double a=i*Math.PI*2/n+rot, c=(i+1)*Math.PI*2/n+rot;
            double y1=Math.sin(a)*r*0.38, y2=Math.sin(c)*r*0.38;
            vertex(b,m,x+Math.cos(a)*r,y+y1,z+Math.sin(a)*r*0.38,cr,cg,cb,0.88F);
            vertex(b,m,x+Math.cos(c)*r,y+y2,z+Math.sin(c)*r*0.38,cr,cg,cb,0.88F);
        }
    }
    private static void spokes(VertexConsumer b,Matrix4f m,double x,double y,double z,double r,double t) {
        for(int i=0;i<18;i++) {
            double a=i*Math.PI*2/18+t*0.7;
            double inner=r*0.35, outer=r*(0.78+0.08*Math.sin(t*4+i));
            vertex(b,m,x+Math.cos(a)*inner,y-0.7,z+Math.sin(a)*inner,0.95F,0.3F,1.0F,0.8F);
            vertex(b,m,x+Math.cos(a)*outer,y+0.7,z+Math.sin(a)*outer,0.65F,0.1F,1.0F,0.1F);
        }
    }
    private static void vertex(VertexConsumer b,Matrix4f m,double x,double y,double z,float r,float g,float bl,float a) {
        b.vertex(m,(float)x,(float)y,(float)z).color(r,g,bl,a).endVertex();
    }
    private CinematicRenderer() {}
}
