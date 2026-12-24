package com.example.minichaos.client.vfx;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.client.AtomicVfx;
import com.example.minichaos.client.HollowPurpleVfx;
import com.example.minichaos.client.cinematic.AbilityTimelines;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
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
import org.joml.Vector3f;

/** Layered additive glows, used only for an ability whose shader failed to load. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FallbackVfx {
    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        boolean hollow = !VfxShaders.postReady() || VfxShaders.hollow == null;
        boolean atomic = !VfxShaders.postReady() || VfxShaders.atomic == null;
        if (!(hollow && !HollowPurpleVfx.active().isEmpty()) && !(atomic && !AtomicVfx.active().isEmpty())) return;

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        Matrix4f matrix = event.getPoseStack().last().pose();
        Camera camera = event.getCamera();
        if (hollow) {
            for (HollowPurpleVfx.Effect fx : HollowPurpleVfx.active().values()) {
                AbilityTimelines.Hollow h = AbilityTimelines.hollow(fx);
                glow(buffer, matrix, camera, h.blue(), h.blueRadius() * h.blueIntensity(), 30, 120, 255);
                glow(buffer, matrix, camera, h.red(), h.redRadius() * h.redIntensity(), 255, 40, 30);
                glow(buffer, matrix, camera, h.purple(), h.purpleRadius() * h.purpleIntensity(), 140, 40, 255);
                if (h.burstAge() >= 0.0F && h.burstAge() < 40.0F) {
                    glow(buffer, matrix, camera, h.impact(), 2.0F + h.burstAge() * 0.35F, 170, 90, 255);
                }
            }
        }
        if (atomic) {
            for (AtomicVfx.Effect fx : AtomicVfx.active().values()) {
                float t = AbilityTimelines.atomicAge(fx);
                Vec3 center = AbilityTimelines.atomicCenter(fx);
                if (t < 200.0F) glow(buffer, matrix, camera, center.add(0, 7, 0), 0.4F + 2.6F * t / 200.0F, 90, 170, 255);
                else glow(buffer, matrix, camera, center.add(0, 6, 0),
                        Math.min(18.0F, (t - 200.0F) * 0.4F) * (1.0F - AbilityTimelines.ss(400.0F, 500.0F, t)), 180, 80, 255);
            }
        }
        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** Camera-facing discs: a soft halo, a coloured body and a white core. */
    private static void glow(BufferBuilder buffer, Matrix4f matrix, Camera camera, Vec3 world, float radius,
                             int r, int g, int b) {
        if (radius < 0.05F) return;
        Vec3 c = world.subtract(camera.getPosition());
        Vector3f side = camera.getLeftVector(), up = camera.getUpVector();
        disc(buffer, matrix, c, side, up, radius * 2.2F, r, g, b, 90);
        disc(buffer, matrix, c, side, up, radius * 1.15F, r, g, b, 200);
        disc(buffer, matrix, c, side, up, radius * 0.45F, 255, 240, 255, 230);
    }

    private static void disc(BufferBuilder buffer, Matrix4f m, Vec3 c, Vector3f side, Vector3f up, float radius,
                             int r, int g, int b, int alpha) {
        for (int i = 0; i < 24; i++) {
            buffer.vertex(m, (float) c.x, (float) c.y, (float) c.z).color(r, g, b, alpha).endVertex();
            for (int j = i; j <= i + 1; j++) {
                double a = j * Math.PI / 12.0D;
                float x = (float) Math.cos(a) * radius, y = (float) Math.sin(a) * radius;
                buffer.vertex(m, (float) c.x + side.x() * x + up.x() * y, (float) c.y + side.y() * x + up.y() * y,
                        (float) c.z + side.z() * x + up.z() * y).color(r, g, b, 0).endVertex();
            }
        }
    }

    private FallbackVfx() {}
}
