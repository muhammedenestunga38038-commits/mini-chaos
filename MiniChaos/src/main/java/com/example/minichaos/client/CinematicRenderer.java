package com.example.minichaos.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CinematicRenderer {
    @SubscribeEvent
    public static void renderWorld(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (CinematicVfx.effects().isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Camera camera = event.getCamera();
        PoseStack pose = event.getPoseStack();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.lineWidth(2.0F);
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder b = tess.getBuilder();
        b.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        for (CinematicVfx.Effect fx : CinematicVfx.effects().values()) {
            float t = fx.age();
            double cx = fx.x - camera.getPosition().x;
            double cy = fx.y - camera.getPosition().y;
            double cz = fx.z - camera.getPosition().z;
            float pulse = 0.85F + 0.15F * (float)Math.sin(t * 5.0);
            float radius = switch (fx.stage) {
                case 0 -> 0.9F + Math.min(1.5F, t * 0.22F);
                case 1, 2 -> 2.0F + 0.12F * (float)Math.sin(t * 3.0);
                case 3 -> Math.max(0.18F, 2.0F - t * 4.0F);
                case 5 -> 2.0F + Math.min(5.5F, t * 1.8F);
                default -> 1.0F;
            };
            pose.pushPose();
            Matrix4f m = pose.last().pose();
            ring(b, m, cx, cy, cz, radius, t * (fx.stage == 2 ? 2.4F : 1.2F), pulse, 0.72F, 1.0F);
            ring(b, m, cx, cy, cz, radius * 0.72F, -t * 1.7F, 0.55F, 0.18F, 1.0F);
            sphere(b, m, cx, cy, cz, radius * 0.55F, t, 0.8F);
            pose.popPose();
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static void ring(VertexConsumer b, Matrix4f m, double x, double y, double z,
                             double r, double rot, float red, float green, float blue) {
        int segments = 64;
        for (int i = 0; i < segments; i++) {
            double a1 = (i / (double)segments) * Math.PI * 2 + rot;
            double a2 = ((i + 1) / (double)segments) * Math.PI * 2 + rot;
            vertex(b,m,x+Math.cos(a1)*r,y,z+Math.sin(a1)*r,red,green,blue,0.95F);
            vertex(b,m,x+Math.cos(a2)*r,y,z+Math.sin(a2)*r,red,green,blue,0.95F);
        }
    }
    private static void sphere(VertexConsumer b, Matrix4f m, double x, double y, double z,
                               double r, double rot, float alpha) {
        for (int lat = -2; lat <= 2; lat++) {
            double phi = lat * Math.PI / 6.0;
            double rr = r * Math.cos(phi), yy = y + r * Math.sin(phi);
            ring(b,m,x,yy,z,rr,rot + lat * 0.3,0.75F,0.25F,1.0F);
        }
        ring(b,m,x,y,z,r,rot,0.95F,0.72F,1.0F);
    }
    private static void vertex(VertexConsumer b, Matrix4f m, double x,double y,double z,
                               float r,float g,float bl,float a) {
        b.vertex(m,(float)x,(float)y,(float)z).color(r,g,bl,a).endVertex();
    }
    private CinematicRenderer() {}
}
