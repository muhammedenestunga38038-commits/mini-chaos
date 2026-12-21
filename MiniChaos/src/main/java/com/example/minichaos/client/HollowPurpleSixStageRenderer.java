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

/**
 * Rebuilt Hollow Purple world renderer.
 * Six clean stages: Blue, Red, convergence, formed sphere, travelling sphere and impact.
 * The projectile remains a compact 3D orb with a short wake; no legacy beam mesh is drawn.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HollowPurpleSixStageRenderer {
    private static int quality() {
        try { return MiniChaosClientConfig.VFX_QUALITY.get(); }
        catch (RuntimeException ignored) { return 2; }
    }
    private static int detail(int low, int balanced, int high) {
        return switch (quality()) { case 0 -> low; case 2 -> high; default -> balanced; };
    }
    private static double rangeSq() {
        double range = detail(90, 128, 160);
        return range * range;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Map<Integer, HollowPurpleVfx.Effect> effects = HollowPurpleVfx.active();
        if (effects.isEmpty()) return;

        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
        double visibleRange = rangeSq();
        int maxEffects = detail(2, 3, 4);
        PoseStack pose = event.getPoseStack();
        BufferBuilder builder = Tesselator.getInstance().getBuilder();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        ShaderInstance shader = HollowPurpleShader.get();
        if (shader != null) {
            RenderSystem.setShader(() -> shader);
            if (shader.getUniform("Time") != null) {
                shader.getUniform("Time").set((System.nanoTime() % 120_000_000_000L) / 1_000_000_000.0F);
            }
            if (shader.getUniform("CameraPos") != null) {
                shader.getUniform("CameraPos").set((float) cameraPos.x, (float) cameraPos.y, (float) cameraPos.z);
            }
        } else {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }

        builder.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        try {
            int rendered = 0;
            for (HollowPurpleVfx.Effect fx : effects.values()) {
                if (rendered >= maxEffects) break;
                double dx = fx.x - cameraPos.x, dy = fx.y - cameraPos.y, dz = fx.z - cameraPos.z;
                if (dx * dx + dy * dy + dz * dz > visibleRange) continue;
                drawEffect(builder, pose, cameraPos, fx);
                rendered++;
            }
            BufferUploader.drawWithShader(builder.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
    }

    private static void drawEffect(BufferBuilder b, PoseStack pose, Vec3 cameraPos,
                                   HollowPurpleVfx.Effect fx) {
        Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
        float t = fx.stageAgeTicks();
        double yaw = Math.toRadians(fx.yaw), pitch = Math.toRadians(fx.pitch);
        Vec3 forward = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch),
                Math.cos(yaw) * Math.cos(pitch)).normalize();
        Vec3 right = new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw)).normalize();
        Vec3 up = forward.cross(right).normalize();

        pose.pushPose();
        pose.translate(origin.x - cameraPos.x, origin.y - cameraPos.y, origin.z - cameraPos.z);
        Matrix4f matrix = pose.last().pose();
        switch (fx.stage) {
            case 0 -> drawBlueFormation(b, matrix, t, right, up, forward);
            case 1 -> drawRedFormation(b, matrix, t, right, up, forward);
            case 2 -> drawConvergence(b, matrix, t, right, up, forward);
            case 3 -> drawFormedOrb(b, matrix, t, right, up, forward, 1.0F);
            case 4 -> {
                drawTravellingOrb(b, matrix, t, right, up, forward,
                        fx.currentProjectileDistance(), fx.projectileStopped, fx.currentImpactAge());
            }
            case 5 -> drawImpact(b, matrix, t, right, up, forward,
                    fx.projectileDistance, fx.currentImpactAge());
            default -> { }
        }
        pose.popPose();
    }

    private static Vec3 handPoint(Vec3 forward) {
        return new Vec3(0.0D, 1.48D, 0.0D).add(forward.scale(1.82D));
    }

    /** Stage 1: Blue's compact attraction core and tight inward-running rings. */
    private static void drawBlueFormation(BufferBuilder b, Matrix4f m, float t,
                                          Vec3 right, Vec3 up, Vec3 forward) {
        float fade = smooth(t / 12.0F) * (1.0F - smooth((t - 77.0F) / 13.0F));
        float pulse = 1.0F + 0.045F * (float) Math.sin(t * 0.16F);
        Vec3 c = handPoint(forward).add(right.scale(-0.92D)).add(up.scale(0.12D * Math.sin(t * 0.045D)));
        sphere(b, m, c, 0.95D * pulse, 0.035F, 0.22F, 0.92F, 0.15F * fade, 26, 34);
        sphere(b, m, c, 0.69D * pulse, 0.08F, 0.48F, 1.0F, 0.25F * fade, 24, 32);
        sphere(b, m, c, 0.34D, 0.66F, 0.90F, 1.0F, 0.40F * fade, 20, 28);
        Vec3 ringA = rotatePlane(right, up, t * 0.034D);
        Vec3 ringB = rotatePlane(right, forward, -t * 0.029D + 0.8D);
        torus(b, m, c, 1.18F, 0.045F, forward, 0.12F, 0.62F, 1.0F, 0.60F * fade);
        torus(b, m, c, 0.94F, 0.036F, ringA, 0.20F, 0.78F, 1.0F, 0.52F * fade);
        torus(b, m, c, 0.72F, 0.027F, ringB, 0.62F, 0.90F, 1.0F, 0.45F * fade);
        int strands = detail(5, 8, 11);
        for (int i = 0; i < strands; i++) {
            double a = i * Math.PI * 2.0D / strands + t * 0.052D;
            Vec3 outer = c.add(right.scale(Math.cos(a) * 1.35D)).add(up.scale(Math.sin(a) * 1.05D));
            Vec3 inner = c.add(right.scale(Math.cos(a + 0.72D) * 0.34D))
                    .add(up.scale(Math.sin(a + 0.72D) * 0.28D)).add(forward.scale(0.12D));
            curvedArc(b, m, outer, inner, forward, 0.023D, 0.22F, 0.70F, 1.0F, 0.52F * fade);
        }
        torus(b, m, new Vec3(c.x, 0.10D, c.z), 0.86F + 0.08F * (float) Math.sin(t * 0.07F),
                0.025F, new Vec3(0, 1, 0), 0.12F, 0.56F, 1.0F, 0.34F * fade);
    }

    /** Stage 2: Red's repulsion core; its filaments flow outward, contrasting Blue. */
    private static void drawRedFormation(BufferBuilder b, Matrix4f m, float t,
                                         Vec3 right, Vec3 up, Vec3 forward) {
        float fade = smooth(t / 12.0F) * (1.0F - smooth((t - 77.0F) / 13.0F));
        float pulse = 1.0F + 0.05F * (float) Math.sin(t * 0.17F + 0.7F);
        Vec3 c = handPoint(forward).add(right.scale(0.92D)).add(up.scale(0.10D * Math.sin(t * 0.047D)));
        sphere(b, m, c, 0.95D * pulse, 0.78F, 0.025F, 0.075F, 0.16F * fade, 26, 34);
        sphere(b, m, c, 0.68D * pulse, 1.0F, 0.12F, 0.15F, 0.27F * fade, 24, 32);
        sphere(b, m, c, 0.33D, 1.0F, 0.68F, 0.63F, 0.42F * fade, 20, 28);
        Vec3 ringA = rotatePlane(right, up, -t * 0.032D);
        Vec3 ringB = rotatePlane(right, forward, t * 0.027D + 0.7D);
        torus(b, m, c, 1.18F, 0.045F, forward, 1.0F, 0.13F, 0.18F, 0.60F * fade);
        torus(b, m, c, 0.94F, 0.036F, ringA, 1.0F, 0.25F, 0.20F, 0.52F * fade);
        torus(b, m, c, 0.72F, 0.027F, ringB, 1.0F, 0.70F, 0.55F, 0.45F * fade);
        int strands = detail(5, 8, 11);
        for (int i = 0; i < strands; i++) {
            double a = i * Math.PI * 2.0D / strands - t * 0.054D;
            Vec3 inner = c.add(right.scale(Math.cos(a) * 0.28D)).add(up.scale(Math.sin(a) * 0.25D));
            Vec3 outer = c.add(right.scale(Math.cos(a + 0.48D) * 1.48D))
                    .add(up.scale(Math.sin(a + 0.48D) * 1.18D)).add(forward.scale(0.18D));
            curvedArc(b, m, inner, outer, forward, 0.022D, 1.0F, 0.22F, 0.20F, 0.55F * fade);
        }
        torus(b, m, new Vec3(c.x, 0.10D, c.z), 0.86F + 0.08F * (float) Math.sin(t * 0.07F),
                0.025F, new Vec3(0, 1, 0), 1.0F, 0.12F, 0.15F, 0.34F * fade);
    }

    /** Stage 3: Blue and Red converge; the white-violet core grows only as the sources collapse. */
    private static void drawConvergence(BufferBuilder b, Matrix4f m, float t,
                                        Vec3 right, Vec3 up, Vec3 forward) {
        float u = smooth(t / 100.0F);
        float sourceFade = 1.0F - smooth((u - 0.50F) / 0.42F);
        Vec3 hand = handPoint(forward);
        double separation = 1.04D * (1.0D - u);
        Vec3 blue = hand.add(right.scale(-separation));
        Vec3 red = hand.add(right.scale(separation));
        float sourceRadius = 0.76F - 0.22F * u;
        sphere(b, m, blue, sourceRadius, 0.05F, 0.43F, 1.0F, 0.26F * sourceFade, 22, 30);
        sphere(b, m, red, sourceRadius, 1.0F, 0.08F, 0.16F, 0.26F * sourceFade, 22, 30);
        torus(b, m, blue, sourceRadius * 1.28F, 0.032F, forward, 0.22F, 0.68F, 1.0F, 0.38F * sourceFade);
        torus(b, m, red, sourceRadius * 1.28F, 0.032F, forward, 1.0F, 0.21F, 0.22F, 0.38F * sourceFade);

        float core = smooth((u - 0.22F) / 0.78F);
        float flash = (float) Math.pow(Math.sin(Math.PI * Math.min(1.0F, u)), 5.0D);
        sphere(b, m, hand, 0.22D + 1.05D * core, 0.19F, 0.035F, 0.52F,
                0.15F + 0.16F * core + 0.12F * flash, 30, 40);
        sphere(b, m, hand, 0.16D + 0.72D * core, 0.49F, 0.26F, 0.91F,
                0.20F + 0.18F * core, 28, 38);
        sphere(b, m, hand, 0.10D + 0.43D * core, 0.78F, 0.70F, 1.0F,
                0.28F + 0.18F * core, 24, 34);
        sphere(b, m, hand, 0.08D + 0.19D * core, 1.0F, 0.98F, 1.0F,
                0.40F + 0.20F * core, 20, 28);

        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI * 2.0D / 10.0D + t * 0.022D;
            Vec3 fromBlue = blue.add(right.scale(-Math.cos(a) * 0.62D)).add(up.scale(Math.sin(a) * 0.58D));
            Vec3 fromRed = red.add(right.scale(Math.cos(a) * 0.62D)).add(up.scale(Math.sin(a + 0.5D) * 0.58D));
            curvedArc(b, m, fromBlue, hand, forward, 0.018D, 0.20F, 0.60F, 1.0F, 0.45F * sourceFade);
            curvedArc(b, m, fromRed, hand, forward, 0.018D, 1.0F, 0.22F, 0.26F, 0.45F * sourceFade);
        }
        Vec3 n1 = rotatePlane(right, up, t * 0.026D);
        Vec3 n2 = rotatePlane(right, forward, -t * 0.031D);
        torus(b, m, hand, 1.10F + 0.52F * core, 0.044F, n1, 0.70F, 0.42F, 1.0F, 0.48F * core);
        torus(b, m, hand, 0.86F + 0.38F * core, 0.035F, n2, 0.48F, 0.58F, 1.0F, 0.45F * core);
    }

    /** Stage 4: completed compact 3D sphere held before release. */
    private static void drawFormedOrb(BufferBuilder b, Matrix4f m, float t,
                                      Vec3 right, Vec3 up, Vec3 forward, float alpha) {
        Vec3 center = handPoint(forward);
        drawPurpleOrb(b, m, center, t, right, up, forward, alpha, false);
        // Small floor response, not a second giant ray or pillar.
        torus(b, m, new Vec3(center.x, 0.12D, center.z), 1.48F + 0.09F * (float) Math.sin(t * 0.08F),
                0.032F, new Vec3(0, 1, 0), 0.62F, 0.34F, 1.0F, 0.22F * alpha);
    }

    /** Stage 5: the same-size sphere flies. Only a short wake is drawn behind it. */
    private static void drawTravellingOrb(BufferBuilder b, Matrix4f m, float t,
                                          Vec3 right, Vec3 up, Vec3 forward,
                                          double distance, boolean stopped, float impactAge) {
        Vec3 start = handPoint(forward);
        Vec3 center = start.add(forward.scale(Math.max(3.0D, Math.min(66.0D, distance))));
        float alpha = stopped && impactAge >= 0.0F ? 1.0F - smooth(impactAge / 8.0F) : 1.0F;
        if (alpha > 0.015F) drawPurpleOrb(b, m, center, t, right, up, forward, alpha, true);
        if (stopped && impactAge >= 0.0F) {
            drawImpact(b, m, impactAge, right, up, forward, distance, impactAge);
        }
    }

    private static void drawPurpleOrb(BufferBuilder b, Matrix4f m, Vec3 center, float t,
                                      Vec3 right, Vec3 up, Vec3 forward,
                                      float alpha, boolean shortWake) {
        // A true volume stack: violet outer shell, turbulent mid-shell, bright inner plasma,
        // and a compact white heart. All layers share one centre and retain a spherical silhouette.
        float pulse = 1.0F + 0.018F * (float) Math.sin(t * 0.115F);
        sphere(b, m, center, 2.26D * pulse, 0.12F, 0.018F, 0.38F, 0.18F * alpha, 56, 72);
        sphere(b, m, center, 2.02D * pulse, 0.22F, 0.035F, 0.56F, 0.18F * alpha, 52, 68);
        sphere(b, m, center, 1.68D * pulse, 0.34F, 0.10F, 0.76F, 0.22F * alpha, 48, 64);
        sphere(b, m, center, 1.34D * pulse, 0.48F, 0.27F, 0.91F, 0.24F * alpha, 42, 58);
        sphere(b, m, center, 0.98D * pulse, 0.66F, 0.52F, 1.0F, 0.27F * alpha, 38, 52);
        sphere(b, m, center, 0.62D * pulse, 0.82F, 0.75F, 1.0F, 0.31F * alpha, 34, 48);
        sphere(b, m, center, 0.30D * pulse, 0.96F, 0.94F, 1.0F, 0.40F * alpha, 28, 40);
        sphere(b, m, center, 0.105D * pulse, 1.0F, 1.0F, 1.0F, 0.50F * alpha, 22, 32);

        // Four independent rings rotate through distinct planes and speeds.
        Vec3 ringA = rotatePlane(right, up, t * 0.041D);
        Vec3 ringB = rotatePlane(right, forward, -t * 0.033D + 0.75D);
        Vec3 ringC = rotatePlane(up, forward, t * 0.027D + 1.2D);
        Vec3 ringD = rotatePlane(right, up, -t * 0.019D + 1.95D).add(forward.scale(0.18D)).normalize();
        torus(b, m, center, 2.02F, 0.056F, ringA, 0.69F, 0.38F, 1.0F, 0.62F * alpha);
        torus(b, m, center, 1.77F, 0.048F, ringB, 0.42F, 0.58F, 1.0F, 0.58F * alpha);
        torus(b, m, center, 1.49F, 0.041F, ringC, 0.88F, 0.69F, 1.0F, 0.52F * alpha);
        torus(b, m, center, 1.15F, 0.028F, ringD, 0.78F, 0.72F, 1.0F, 0.40F * alpha);

        // Curved surface filaments twist inward; they are short arcs, not a beam or long trail.
        int arcs = detail(10, 16, 22);
        for (int i = 0; i < arcs; i++) {
            double a = i * Math.PI * 2.0D / arcs + t * 0.014D;
            double bAngle = a + 0.82D + 0.12D * Math.sin(t * 0.05D + i);
            Vec3 from = center.add(right.scale(Math.cos(a) * 2.08D))
                    .add(up.scale(Math.sin(a) * 1.94D)).add(forward.scale(0.10D * Math.sin(a * 2.0D)));
            Vec3 to = center.add(right.scale(Math.cos(bAngle) * 0.72D))
                    .add(up.scale(Math.sin(bAngle) * 0.70D)).add(forward.scale(0.30D));
            curvedArc(b, m, from, to, forward, 0.018D, 0.82F, 0.70F, 1.0F, 0.45F * alpha);
        }

        // A few luminous nodes orbit just inside the outer shell, adding readable depth.
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI * 2.0D / 8.0D + t * 0.025D;
            Vec3 node = center.add(right.scale(Math.cos(a) * 1.36D))
                    .add(up.scale(Math.sin(a) * 1.36D))
                    .add(forward.scale(0.34D * Math.sin(a * 2.0D + t * 0.018D)));
            sphere(b, m, node, 0.075D, 0.80F, 0.72F, 1.0F, 0.50F * alpha, 12, 16);
        }

        if (shortWake) {
            // Wake is deliberately shorter than the orb diameter and fades immediately behind it.
            Vec3 wakeStart = center.subtract(forward.scale(1.72D));
            taperedWake(b, m, wakeStart, forward, 1.20D, 0.23D, 0.012D,
                    0.42F, 0.20F, 0.88F, 0.22F * alpha);
            for (int strand = 0; strand < 3; strand++) {
                double phase = t * 0.062D + strand * Math.PI * 2.0D / 3.0D;
                Vec3 a = wakeStart.add(right.scale(Math.cos(phase) * 0.14D))
                        .add(up.scale(Math.sin(phase) * 0.14D));
                Vec3 d = center.subtract(forward.scale(0.22D))
                        .add(right.scale(Math.cos(phase + 0.7D) * 0.11D))
                        .add(up.scale(Math.sin(phase + 0.7D) * 0.11D));
                curvedArc(b, m, a, d, up, 0.012D, 0.76F, 0.62F, 1.0F, 0.28F * alpha);
            }
        }
    }

    /** Stage 6: a spherical impact with a bright center, expanding shells and a horizontal ground ring. */
    private static void drawImpact(BufferBuilder b, Matrix4f m, float stageAge,
                                   Vec3 right, Vec3 up, Vec3 forward,
                                   double travelledDistance, float impactAge) {
        float t = Math.max(0.0F, impactAge >= 0.0F ? impactAge : stageAge);
        float fade = 1.0F - smooth(t / 140.0F);
        float expansion = 0.9F + 7.3F * smooth(t / 76.0F);
        Vec3 center = handPoint(forward).add(forward.scale(Math.max(3.0D, Math.min(66.0D, travelledDistance))));
        float coreFade = 1.0F - smooth(t / 26.0F);

        sphere(b, m, center, Math.max(0.24D, 1.16D - 0.75D * smooth(t / 32.0F)),
                0.97F, 0.94F, 1.0F, 0.62F * fade, 26, 36);
        sphere(b, m, center, 1.2D + expansion * 0.62D, 0.46F, 0.18F, 0.92F,
                0.17F * fade, 28, 38);
        sphere(b, m, center, 0.8D + expansion * 0.43D, 0.72F, 0.54F, 1.0F,
                0.16F * fade, 26, 36);

        Vec3 ringA = rotatePlane(right, up, t * 0.010D);
        Vec3 ringB = rotatePlane(right, forward, -t * 0.008D + 0.9D);
        torus(b, m, center, expansion, 0.075F, ringA, 0.80F, 0.48F, 1.0F, 0.55F * fade);
        torus(b, m, center, expansion * 0.74F, 0.055F, ringB, 0.55F, 0.68F, 1.0F, 0.48F * fade);
        torus(b, m, center, expansion * 0.48F, 0.040F, forward, 0.91F, 0.82F, 1.0F, 0.40F * fade);

        int spokes = detail(10, 16, 22);
        for (int i = 0; i < spokes; i++) {
            double a = i * Math.PI * 2.0D / spokes + t * 0.009D;
            Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).normalize();
            double reach = expansion * (0.83D + 0.10D * Math.sin(i * 1.7D));
            Vec3 from = center.add(radial.scale(0.58D));
            Vec3 to = center.add(radial.scale(reach));
            segment(b, m, from, to, 0.034D, 0.88F, 0.72F, 1.0F, 0.48F * fade);
            if ((i & 1) == 0) {
                Vec3 fork = to.add(forward.scale(0.20D * Math.sin(a * 3.0D)));
                Vec3 forkEnd = fork.add(radial.scale(0.48D)).add(up.scale(0.28D * Math.cos(a * 2.0D)));
                segment(b, m, fork, forkEnd, 0.018D, 0.70F, 0.58F, 1.0F, 0.36F * fade);
            }
        }
        Vec3 ground = new Vec3(center.x, center.y - 1.42D, center.z);
        torus(b, m, ground, expansion * 0.88F, 0.062F, new Vec3(0, 1, 0),
                0.80F, 0.55F, 1.0F, 0.52F * fade);
        torus(b, m, ground, expansion * 0.58F, 0.040F, new Vec3(0, 1, 0),
                0.96F, 0.86F, 1.0F, 0.36F * fade);

        for (int i = 0; i < detail(7, 10, 14); i++) {
            double a = i * Math.PI * 2.0D / detail(7, 10, 14) + t * 0.014D;
            Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).normalize();
            Vec3 shard = center.add(radial.scale(1.2D + Math.min(5.4D, t * 0.055D)))
                    .add(forward.scale(0.20D * Math.sin(a * 2.0D + t * 0.025D)));
            sphere(b, m, shard, 0.075D * (1.0D - 0.36D * smooth(t / 110.0F)),
                    0.82F, 0.70F, 1.0F, 0.42F * fade, 8, 10);
        }
        sphere(b, m, center, 0.28D, 1.0F, 0.98F, 1.0F, 0.40F * coreFade, 16, 22);
    }

    private static Vec3 rotatePlane(Vec3 a, Vec3 b, double angle) {
        return a.scale(Math.cos(angle)).add(b.scale(Math.sin(angle))).normalize();
    }

    private static void sphere(BufferBuilder b, Matrix4f m, Vec3 center, double radius,
                               float r, float g, float blue, float alpha, int rings, int sides) {
        for (int y = 0; y < rings; y++) {
            double p0 = -Math.PI / 2.0D + Math.PI * y / rings;
            double p1 = -Math.PI / 2.0D + Math.PI * (y + 1) / rings;
            for (int x = 0; x < sides; x++) {
                double q0 = 2.0D * Math.PI * x / sides;
                double q1 = 2.0D * Math.PI * (x + 1) / sides;
                Vec3 a = spherePoint(center, radius, p0, q0);
                Vec3 bb = spherePoint(center, radius, p1, q0);
                Vec3 c = spherePoint(center, radius, p1, q1);
                Vec3 d = spherePoint(center, radius, p0, q1);
                tri(b, m, a, bb, c, r, g, blue, alpha);
                tri(b, m, a, c, d, r, g, blue, alpha);
            }
        }
    }

    private static Vec3 spherePoint(Vec3 c, double r, double p, double q) {
        return c.add(r * Math.cos(p) * Math.cos(q), r * Math.sin(p), r * Math.cos(p) * Math.sin(q));
    }

    private static void torus(BufferBuilder b, Matrix4f m, Vec3 center,
                              float major, float minor, Vec3 normal,
                              float r, float g, float blue, float alpha) {
        Vec3 n = normal.normalize();
        Vec3 u = Math.abs(n.y) < 0.90D
                ? new Vec3(0, 1, 0).cross(n).normalize() : new Vec3(1, 0, 0).cross(n).normalize();
        Vec3 v = n.cross(u).normalize();
        int segments = detail(28, 48, 68), sides = detail(7, 9, 11);
        for (int i = 0; i < segments; i++) {
            for (int j = 0; j < sides; j++) {
                Vec3 a = torusPoint(center, u, v, n, major, minor, i, j, segments, sides);
                Vec3 bb = torusPoint(center, u, v, n, major, minor, i + 1, j, segments, sides);
                Vec3 c = torusPoint(center, u, v, n, major, minor, i + 1, j + 1, segments, sides);
                Vec3 d = torusPoint(center, u, v, n, major, minor, i, j + 1, segments, sides);
                tri(b, m, a, bb, c, r, g, blue, alpha);
                tri(b, m, a, c, d, r, g, blue, alpha);
            }
        }
    }

    private static Vec3 torusPoint(Vec3 c, Vec3 u, Vec3 v, Vec3 n,
                                   float major, float minor, int i, int j, int segments, int sides) {
        double a = 2.0D * Math.PI * i / segments;
        double z = 2.0D * Math.PI * j / sides;
        double radius = major + minor * Math.cos(z);
        return c.add(u.scale(radius * Math.cos(a)))
                .add(v.scale(radius * Math.sin(a))).add(n.scale(minor * Math.sin(z)));
    }

    private static void taperedWake(BufferBuilder b, Matrix4f m, Vec3 start, Vec3 direction,
                                    double length, double startRadius, double endRadius,
                                    float r, float g, float blue, float alpha) {
        Vec3 f = direction.normalize();
        Vec3 u = new Vec3(0, 1, 0).cross(f);
        if (u.lengthSqr() < 1.0E-5D) u = new Vec3(1, 0, 0);
        u = u.normalize();
        Vec3 v = f.cross(u).normalize();
        int sections = detail(8, 12, 16), sides = detail(8, 12, 16);
        for (int i = 0; i < sections; i++) {
            double t0 = i / (double) sections, t1 = (i + 1) / (double) sections;
            double radius0 = startRadius + (endRadius - startRadius) * t0;
            double radius1 = startRadius + (endRadius - startRadius) * t1;
            Vec3 c0 = start.add(f.scale(length * t0));
            Vec3 c1 = start.add(f.scale(length * t1));
            for (int j = 0; j < sides; j++) {
                double a0 = 2.0D * Math.PI * j / sides;
                double a1 = 2.0D * Math.PI * (j + 1) / sides;
                Vec3 p0 = c0.add(u.scale(Math.cos(a0) * radius0)).add(v.scale(Math.sin(a0) * radius0));
                Vec3 p1 = c0.add(u.scale(Math.cos(a1) * radius0)).add(v.scale(Math.sin(a1) * radius0));
                Vec3 q0 = c1.add(u.scale(Math.cos(a0) * radius1)).add(v.scale(Math.sin(a0) * radius1));
                Vec3 q1 = c1.add(u.scale(Math.cos(a1) * radius1)).add(v.scale(Math.sin(a1) * radius1));
                tri(b, m, p0, q0, q1, r, g, blue, alpha);
                tri(b, m, p0, q1, p1, r, g, blue, alpha);
            }
        }
    }

    private static void curvedArc(BufferBuilder b, Matrix4f m, Vec3 a, Vec3 end,
                                  Vec3 bend, double width, float r, float g, float blue, float alpha) {
        Vec3 previous = a;
        int steps = detail(7, 12, 18);
        for (int i = 1; i <= steps; i++) {
            double u = i / (double) steps;
            Vec3 point = a.lerp(end, u).add(bend.scale(Math.sin(u * Math.PI) * 0.24D));
            segment(b, m, previous, point, width, r, g, blue, alpha);
            previous = point;
        }
    }

    private static void segment(BufferBuilder b, Matrix4f m, Vec3 a, Vec3 end,
                               double width, float r, float g, float blue, float alpha) {
        Vec3 d = end.subtract(a);
        if (d.lengthSqr() < 1.0E-8D) return;
        Vec3 side = d.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1.0E-6D) side = d.cross(new Vec3(1, 0, 0));
        side = side.normalize().scale(width);
        tri(b, m, a.add(side), a.subtract(side), end.add(side), r, g, blue, alpha);
        tri(b, m, a.subtract(side), end.subtract(side), end.add(side), r, g, blue, alpha);
    }

    private static void tri(BufferBuilder b, Matrix4f m, Vec3 a, Vec3 c, Vec3 d,
                            float r, float g, float blue, float alpha) {
        vertex(b, m, a, r, g, blue, alpha);
        vertex(b, m, c, r, g, blue, alpha);
        vertex(b, m, d, r, g, blue, alpha);
    }

    private static void vertex(BufferBuilder b, Matrix4f m, Vec3 p,
                               float r, float g, float blue, float alpha) {
        b.vertex(m, (float) p.x, (float) p.y, (float) p.z)
                .color(r, g, blue, alpha).endVertex();
    }

    private static float smooth(float x) {
        x = Math.max(0.0F, Math.min(1.0F, x));
        return x * x * (3.0F - 2.0F * x);
    }

    private HollowPurpleSixStageRenderer() {}
}
