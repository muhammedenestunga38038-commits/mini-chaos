package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.registry.MiniChaosClientConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.renderer.ShaderInstance;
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

/**
 * Cosmic Atomic cinematic geometry. Its visual language is an original anime-style
 * arcane ascension: overhead halo, vertical ritual arrays, spiralling energy ribbons,
 * a brief compressed core, then a single huge white-violet release and fading rings.
 * All effects are world-space 3D geometry; no billboard textures or vanilla particles.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AtomicRenderer {
    /** Visual room radius; matches AtomicManager.TERRAIN_RADIUS without loading chunks. */
    private static final float ROOM_WAVE_RADIUS = 100.0F;
    private static final float WAVE_MAX_RADIAL_SCALE = 1.067F;
    private static int quality() {
        try { return MiniChaosClientConfig.VFX_QUALITY.get(); }
        catch (RuntimeException ignored) { return 1; }
    }
    private static int detail(int low, int balanced, int high) {
        return switch (quality()) { case 0 -> low; case 2 -> high; default -> balanced; };
    }
    private static double maxRenderDistanceSq() {
        double range = detail(112, 150, 192);
        return range * range;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Map<Integer, AtomicVfx.Effect> active = AtomicVfx.active();
        if (active.isEmpty()) return;

        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
        // Only nearby casts are considered, with a small concurrent-render cap to avoid
        // multiplying the CPU-built mesh cost on busy multiplayer servers.
        double rangeSq = maxRenderDistanceSq();
        int maxEffects = detail(1, 2, 3);
        boolean hasVisibleEffect = false;
        int visibleCount = 0;
        for (AtomicVfx.Effect fx : active.values()) {
            double dx = fx.x - cameraPos.x;
            double dy = fx.y - cameraPos.y;
            double dz = fx.z - cameraPos.z;
            if (dx*dx + dy*dy + dz*dz <= rangeSq) {
                hasVisibleEffect = true;
                visibleCount++;
                if (visibleCount >= maxEffects) break;
            }
        }
        if (!hasVisibleEffect) return;

        PoseStack pose = event.getPoseStack();
        Tesselator tessellator = Tesselator.getInstance();
        BufferBuilder buffer = tessellator.getBuilder();
        RenderSystem.enableBlend();
        // Emissive additive blending gives the custom energy material a bright plasma response.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        ShaderInstance atomicShader = AtomicShader.get();
        if (atomicShader != null) {
            RenderSystem.setShader(() -> atomicShader);
            if (atomicShader.getUniform("Time") != null) {
                atomicShader.getUniform("Time").set((System.nanoTime() % 120_000_000_000L) / 1_000_000_000.0F);
            }
            if (atomicShader.getUniform("CameraPos") != null) {
                atomicShader.getUniform("CameraPos").set((float) cameraPos.x, (float) cameraPos.y, (float) cameraPos.z);
            }
        } else {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
        buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        try {
            int rendered = 0;
            for (AtomicVfx.Effect fx : active.values()) {
                double dx=fx.x-cameraPos.x, dy=fx.y-cameraPos.y, dz=fx.z-cameraPos.z;
                if (dx*dx+dy*dy+dz*dz <= rangeSq && rendered < maxEffects) {
                    drawEffect(buffer, pose, cameraPos, fx);
                    rendered++;
                }
            }
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
    }

    private static void drawEffect(BufferBuilder buffer, PoseStack pose, Vec3 cameraPos, AtomicVfx.Effect fx) {
        Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
        float t = fx.ageTicks();
        pose.pushPose();
        pose.translate(origin.x - cameraPos.x, origin.y - cameraPos.y, origin.z - cameraPos.z);
        Matrix4f matrix = pose.last().pose();
        if (fx.stage == 0) drawAscension(buffer, matrix, t);
        else if (fx.stage == 1) drawAtomicRelease(buffer, matrix, t);
        else drawAfterglow(buffer, matrix, t);
        pose.popPose();
    }

    /** Long, controlled power-up: ground seal, crown halo, vertical rings and three ribbons. */
    private static void drawAscension(BufferBuilder b, Matrix4f m, float t) {
        float charge = smooth(t / 200.0F);
        float pulse = 1.0F + 0.035F * (float) Math.sin(t * 0.21F);
        float alpha = 0.28F + 0.58F * charge;
        float compressed = smooth((t - 165.0F) / 30.0F);

        // A layered floor sigil anchors the caster, rather than a single flat ring.
        drawTorus(b, m, new Vec3(0.0D, 0.075D, 0.0D), 2.2F + charge * 1.45F,
                0.075F, new Vec3(0, 1, 0), 0.72F, 0.30F, 0.96F, 0.82F * alpha);
        drawTorus(b, m, new Vec3(0.0D, 0.095D, 0.0D), 3.5F + charge * 1.4F,
                0.035F, new Vec3(0, 1, 0), 0.42F, 0.10F, 0.86F, 0.68F * alpha);
        drawGroundTicks(b, m, 4.8F + charge * 0.6F, t, 0.65F * alpha);

        // The signature crown halo hovers over the full-body caster silhouette.
        float haloY = 5.25F + 0.13F * (float) Math.sin(t * 0.045F);
        drawTorus(b, m, new Vec3(0.0D, haloY, 0.0D), 2.15F * pulse,
                0.11F, new Vec3(0, 1, 0), 0.88F, 0.52F, 1.0F, 0.96F);
        drawTorus(b, m, new Vec3(0.0D, haloY + 0.09D, 0.0D), 1.78F * pulse,
                0.035F, new Vec3(0, 1, 0), 0.92F, 0.82F, 1.0F, 0.86F);

        // Tall ritual rings behind and around the caster. Their planes rotate independently.
        float spin = t * 0.012F;
        for (int i = 0; i < 4; i++) {
            float a = spin + (float) (Math.PI * i / 4.0D);
            Vec3 normal = new Vec3(Math.cos(a), 0.18D * Math.sin(a * 1.7D), Math.sin(a)).normalize();
            float radius = 3.25F + 0.28F * (float) Math.sin(t * 0.035F + i);
            drawTorus(b, m, new Vec3(0.0D, 2.45D, 0.0D), radius, 0.055F,
                    normal, i % 2 == 0 ? 0.58F : 0.32F, 0.18F, 1.0F, 0.65F * alpha);
        }

        // Six vertical arcane panels rise in the background, giving the scene depth.
        drawRitualPillars(b, m, 5.6F + charge * 1.1F, 7.2F + charge * 2.0F, t, 0.72F * alpha);

        // A compressed, layered nucleus forms at the chest late in the charge.
        float coreRadius = 0.38F + 0.95F * charge - 0.52F * compressed;
        drawEllipsoid(b, m, 0.0F, 1.42F, 0.0F, coreRadius * 0.78F,
                coreRadius * 1.18F, coreRadius * 0.78F, 0.46F, 0.12F, 0.95F, 0.19F);
        drawEllipsoid(b, m, 0.0F, 1.42F, 0.0F, coreRadius * 0.48F,
                coreRadius * 0.78F, coreRadius * 0.48F, 0.90F, 0.75F, 1.0F, 0.34F + 0.38F * charge);
        // A displaced, shader-treated shell breaks the perfectly smooth Minecraft-sphere look.
        drawWarpedShell(b, m, 0.0F, 1.42F, 0.0F,
                coreRadius * 0.96F, coreRadius * 1.12F, coreRadius * 0.96F,
                t, 0.075F + 0.11F * charge, 0.34F + 0.36F * charge);
        drawPlasmaTendrils(b, m, 0.0F, 1.42F, 0.0F, 1.7F + charge * 1.9F,
                9, t, 0.34F + 0.32F * charge);
        drawTorus(b, m, new Vec3(0, 1.42D, 0), 0.78F + charge * 0.45F,
                0.045F, new Vec3(0.25D, 0.88D, 0.39D), 0.95F, 0.64F, 1.0F, 0.82F);

        // Three interwoven 3D ribbons orbit the body, widening as the charge climbs.
        for (int lane = 0; lane < 3; lane++) {
            drawHelixRibbon(b, m, lane, 1.1F + 0.62F * charge, 3.5F + 1.1F * charge,
                    t, 0.72F + 0.23F * charge);
        }
        drawFloatingShards(b, m, t, 0.55F + 0.3F * charge);
        drawChargeConvergence(b, m, t, charge, compressed);

        // The final two seconds visually compress the entire array before release.
        if (compressed > 0.0F) {
            float beamAlpha = smooth(compressed) * 0.82F;
            drawTorus(b, m, new Vec3(0, 2.7D, 0), 4.2F - 1.5F * compressed,
                    0.09F, new Vec3(0.18D, 0.93D, 0.31D), 0.98F, 0.83F, 1.0F, beamAlpha);
            drawVerticalLance(b, m, 0.72F + 0.24F * (1.0F - compressed), 5.8F, beamAlpha);
        }
    }


    /** Sequential convergence detail: the field tightens around the caster before the release. */
    private static void drawChargeConvergence(BufferBuilder b, Matrix4f m, float t,
                                              float charge, float compressed) {
        float gather = smooth((t - 54.0F) / 76.0F);
        float converge = smooth((t - 132.0F) / 48.0F);
        float fade = 1.0F - 0.38F * compressed;
        // Three oblique orbital bands slowly narrow toward the chest core.
        for (int lane = 0; lane < 3; lane++) {
            float lanePhase = lane * 2.0943951F;
            float radius = (3.10F - lane * 0.34F) * (1.0F - 0.28F * gather - 0.24F * converge);
            float vertical = 1.10F + lane * 0.66F;
            Vec3 normal = new Vec3(
                    Math.cos(t * 0.010F + lanePhase),
                    0.40D + 0.30D * Math.sin(t * 0.008F + lanePhase),
                    Math.sin(t * 0.010F + lanePhase)).normalize();
            drawTorus(b, m, new Vec3(0.0D, vertical, 0.0D), radius,
                    0.026F + 0.018F * charge, normal,
                    0.56F + lane * 0.12F, 0.34F + lane * 0.08F, 1.0F,
                    (0.24F + 0.25F * gather) * fade);
        }
        // Eight tapered energy lanes travel from the outer seal into the nucleus.
        for (int lane = 0; lane < 8; lane++) {
            double angle = lane * Math.PI * 0.25D + t * 0.008D;
            double outerR = 4.2D - 0.85D * converge;
            double innerR = 0.62D + 0.35D * (1.0D - converge);
            Vec3 outer = new Vec3(Math.cos(angle) * outerR, 1.25D + 1.65D * ((lane % 3) / 2.0D),
                    Math.sin(angle) * outerR);
            Vec3 mid = new Vec3(Math.cos(angle + 0.18D) * (outerR * 0.52D),
                    1.42D + 0.42D * Math.sin(t * 0.035D + lane),
                    Math.sin(angle + 0.18D) * (outerR * 0.52D));
            Vec3 inner = new Vec3(Math.cos(angle + 0.34D) * innerR, 1.42D,
                    Math.sin(angle + 0.34D) * innerR);
            float laneAlpha = (0.18F + 0.30F * gather) * (1.0F - 0.55F * compressed);
            segment(b, m, outer, mid, 0.032D, 0.65F, 0.39F, 1.0F, laneAlpha);
            segment(b, m, mid, inner, 0.023D, 0.92F, 0.78F, 1.0F, laneAlpha * (0.50F + 0.45F * converge));
        }
        // A white-violet compression ring closes around the core in the final sequence.
        if (compressed > 0.001F) {
            float ringRadius = 2.75F - 1.25F * compressed;
            float ringAlpha = smooth(compressed) * 0.66F;
            drawTorus(b, m, new Vec3(0.0D, 1.42D, 0.0D), ringRadius,
                    0.055F, new Vec3(0.25D, 0.91D, 0.32D),
                    0.82F, 0.68F, 1.0F, ringAlpha);
        }
    }

    /** Expanding white-violet plasma body, turbulent filaments and a distorted pressure front. */
    private static void drawAtomicRelease(BufferBuilder b, Matrix4f m, float t) {
        float p = smooth(Math.min(1.0F, t / 200.0F));
        float activation = smooth(t / 11.0F);
        float flash = 1.0F - smooth(t / 36.0F);
        // Begin from the charge core's compact silhouette, flare for the release, then
        // let the pressure front expand across the full 100-block gameplay field.
        float radius = 1.8F + 98.2F * p;
        float fade = 1.0F - 0.72F * p;
        float initialShock = 1.0F - smooth(t / 28.0F);
        float shockRadius = 2.4F + 18.0F * smooth(t / 28.0F);
        if (initialShock > 0.002F) {
            drawTorus(b, m, new Vec3(0.0D, 0.19D, 0.0D), shockRadius,
                    0.12F * initialShock + 0.035F, new Vec3(0.0D, 1.0D, 0.0D),
                    0.92F, 0.80F, 1.0F, 0.86F * initialShock);
            drawTorus(b, m, new Vec3(0.0D, 0.36D, 0.0D), shockRadius * 0.78F,
                    0.055F, new Vec3(0.20D, 0.94D, 0.25D),
                    0.58F, 0.30F, 1.0F, 0.58F * initialShock);
        }

        // Carry the final charge seal into the first 24 release ticks. The charge stage
        // ends with radii 3.65/4.90 and a 5.40-block tick ring, so those exact shapes
        // now fade over the growing blast instead of vanishing at the stage boundary.
        float chargeCarry = 1.0F - smooth(t / 24.0F);
        if (chargeCarry > 0.002F) {
            drawTorus(b, m, new Vec3(0.0D, 0.075D, 0.0D), 3.65F, 0.075F,
                    new Vec3(0, 1, 0), 0.72F, 0.30F, 0.96F, 0.70F * chargeCarry);
            drawTorus(b, m, new Vec3(0.0D, 0.095D, 0.0D), 4.90F, 0.035F,
                    new Vec3(0, 1, 0), 0.42F, 0.10F, 0.86F, 0.58F * chargeCarry);
            drawGroundTicks(b, m, 5.40F, t + 200.0F, 0.56F * chargeCarry);
            float haloPulse = 1.0F + 0.035F * (float)Math.sin((t + 200.0F) * 0.21F);
            drawTorus(b, m, new Vec3(0.0D, 5.25D, 0.0D), 2.15F * haloPulse, 0.11F,
                    new Vec3(0, 1, 0), 0.88F, 0.52F, 1.0F, 0.82F * chargeCarry);
            drawTorus(b, m, new Vec3(0.0D, 5.34D, 0.0D), 1.78F * haloPulse, 0.035F,
                    new Vec3(0, 1, 0), 0.92F, 0.82F, 1.0F, 0.72F * chargeCarry);
        }

        // A concentrated violet containment shell surrounds a smaller white-lilac nucleus.
        // The core fades as the pressure front expands, so the camera is not buried in a
        // uniformly opaque purple sphere during the whole release.
        float core = 0.90F + 2.30F * flash * activation;
        drawWarpedShell(b, m, 0.0F, 1.35F, 0.0F,
                core * 1.38F, core * 1.48F, core * 1.38F,
                t + 11.0F, 0.105F, 0.15F + 0.20F * flash);
        drawWarpedShell(b, m, 0.0F, 1.35F, 0.0F,
                core * 0.96F, core * 1.04F, core * 0.96F,
                -t * 1.27F, 0.07F, 0.22F + 0.25F * flash);
        drawWarpedShell(b, m, 0.0F, 1.35F, 0.0F,
                core * 0.48F, core * 0.58F, core * 0.48F,
                t * 1.8F, 0.035F, 0.24F + 0.34F * flash);
        float nucleusPulse = 0.92F + 0.08F * (float)Math.sin(t * 0.31F);
        drawEllipsoid(b, m, 0.0F, 1.35F, 0.0F, core * 0.34F * nucleusPulse,
                core * 0.42F * nucleusPulse, core * 0.34F * nucleusPulse,
                0.72F, 0.48F, 1.0F, 0.14F + 0.12F * flash);
        drawEllipsoid(b, m, 0.0F, 1.35F, 0.0F, core * 0.17F * nucleusPulse,
                core * 0.22F * nucleusPulse, core * 0.17F * nucleusPulse,
                0.94F, 0.91F, 1.0F, 0.22F + 0.18F * flash);

        // The broad pressure wave still reaches the full attack radius, while the central
        // fireball stays more compact and layered instead of becoming an opaque screen-filling shell.
        float shellX = 1.8F + radius * 0.74F;
        float shellY = 1.4F + radius * 0.66F;
        drawWarpedShell(b, m, 0.0F, 1.35F, 0.0F, shellX, shellY, shellX,
                t * 0.76F, 0.025F + 0.025F * (1.0F - p), 0.13F * fade);
        drawWarpedShell(b, m, 0.0F, 1.35F, 0.0F, shellX * 0.82F, shellY * 0.83F, shellX * 0.82F,
                -t * 0.91F, 0.04F + 0.015F * p, 0.095F * fade);

        // Fewer, shorter plasma tongues frame the blast silhouette without filling it with noise.
        drawPlasmaTendrils(b, m, 0.0F, 1.35F, 0.0F, radius * 0.94F,
                16, t, 0.46F * fade);

        // Keep the signature vertical release column, but give the fireball and its core more room.
        float columnFade = 1.0F - smooth(t / 145.0F);
        float columnHeight = 6.6F + 85.4F * smooth(t / 28.0F) - 16.0F * smooth(t / 145.0F);
        drawEnergyColumn(b, m, 0.72F + 0.38F * flash, columnHeight, t, 0.72F * columnFade);

        // Ground fissures and two main pressure rings remain visible but are no longer over-bright.
        drawGroundFractures(b, m, radius * 0.94F, t, 0.62F * fade);
        drawWarpedWave(b, m, radius, 0.11F, t, 0.34F, 0.72F * fade);
        drawWarpedWave(b, m, radius * 0.76F, 0.22F, -t * 1.12F, 0.16F, 0.44F * fade);
        drawWarpedWave(b, m, radius * 0.64F, 1.25F, t * 0.72F, 0.12F, 0.30F * fade);

        // Sparse directional lances frame the expanding shock front.
        drawBurstRays(b, m, radius * 0.98F, t, 0.26F * fade);
        // A three-plane pressure crown makes the expanding shell read as a 3D event,
        // not a single flat ring. Its radii are hard-capped inside the 100-block room.
        drawPressureCrown(b, m, radius, t, 0.22F * fade);
        drawVerticalLance(b, m, 0.86F + 0.45F * (1.0F - p), 8.0F * (1.0F - smooth(t / 60.0F)), 0.48F * flash);
    }

    /** High-resolution displaced sphere mesh. The fragment shader adds animated plasma turbulence. */
    private static void drawWarpedShell(BufferBuilder b, Matrix4f m, float cx, float cy, float cz,
                                        float rx, float ry, float rz, float time,
                                        float distortion, float alpha) {
        final int latitude = detail(16, 24, 30);
        final int longitude = detail(30, 48, 60);
        for (int i = 0; i < latitude; i++) {
            double p0 = -Math.PI / 2.0D + Math.PI * i / latitude;
            double p1 = -Math.PI / 2.0D + Math.PI * (i + 1) / latitude;
            for (int j = 0; j < longitude; j++) {
                double q0 = Math.PI * 2.0D * j / longitude;
                double q1 = Math.PI * 2.0D * (j + 1) / longitude;
                Vec3 a = warpedSpherePoint(cx, cy, cz, rx, ry, rz, p0, q0, time, distortion);
                Vec3 d = warpedSpherePoint(cx, cy, cz, rx, ry, rz, p0, q1, time, distortion);
                Vec3 c = warpedSpherePoint(cx, cy, cz, rx, ry, rz, p1, q1, time, distortion);
                Vec3 e = warpedSpherePoint(cx, cy, cz, rx, ry, rz, p1, q0, time, distortion);
                float pulse = 0.78F + 0.22F * (float)Math.sin(q0 * 9.0D + p0 * 5.0D + time * 0.13F);
                float r = 0.58F + 0.28F * pulse;
                float g = 0.24F + 0.25F * pulse;
                float bl = 0.96F + 0.04F * pulse;
                float aAlpha = alpha * (0.72F + 0.28F * pulse);
                vertex(b, m, a, r, g, bl, aAlpha);
                vertex(b, m, e, r * 0.92F, g * 0.91F, bl, aAlpha);
                vertex(b, m, c, 0.88F, 0.78F, 1.0F, aAlpha);
                vertex(b, m, a, r, g, bl, aAlpha);
                vertex(b, m, c, 0.88F, 0.78F, 1.0F, aAlpha);
                vertex(b, m, d, r * 0.95F, g * 0.94F, bl, aAlpha);
            }
        }
    }

    private static Vec3 warpedSpherePoint(float cx, float cy, float cz, float rx, float ry, float rz,
                                          double latitude, double longitude, float time, float distortion) {
        double waveA = Math.sin(longitude * 8.0D + latitude * 5.0D + time * 0.17D);
        double waveB = Math.sin(longitude * 17.0D - latitude * 9.0D - time * 0.11D);
        double waveC = Math.cos(longitude * 5.0D + latitude * 13.0D + time * 0.08D);
        double radial = 1.0D + distortion * (waveA * 0.58D + waveB * 0.24D + waveC * 0.18D);
        double cp = Math.cos(latitude);
        return new Vec3(cx + cp * Math.cos(longitude) * rx * radial,
                cy + Math.sin(latitude) * ry * radial,
                cz + cp * Math.sin(longitude) * rz * radial);
    }

    /** Tapered, curved strips radiating out from the core like turbulent plasma tongues. */
    private static void drawPlasmaTendrils(BufferBuilder b, Matrix4f m, float cx, float cy, float cz,
                                           float maxRadius, int count, float time, float alpha) {
        final int segments = detail(12, 17, 22);
        count = Math.min(count, detail(4, 6, 8));
        for (int strand = 0; strand < count; strand++) {
            double angle = strand * 2.399963229728653D;
            double elevation = -0.92D + 1.84D * ((strand * 0.61803398875D) % 1.0D);
            Vec3 direction = new Vec3(Math.cos(elevation) * Math.cos(angle), Math.sin(elevation),
                    Math.cos(elevation) * Math.sin(angle)).normalize();
            Vec3 axisA = direction.cross(new Vec3(0.0D, 1.0D, 0.0D));
            if (axisA.lengthSqr() < 0.0001D) axisA = direction.cross(new Vec3(1.0D, 0.0D, 0.0D));
            axisA = axisA.normalize();
            Vec3 axisB = direction.cross(axisA).normalize();
            float phase = strand * 1.731F;
            for (int segment = 0; segment < segments; segment++) {
                float u0 = segment / (float)segments;
                float u1 = (segment + 1) / (float)segments;
                Vec3 p0 = tendrilPoint(cx, cy, cz, direction, axisA, axisB, maxRadius, u0, time, phase);
                Vec3 p1 = tendrilPoint(cx, cy, cz, direction, axisA, axisB, maxRadius, u1, time, phase);
                Vec3 tangent = p1.subtract(p0).normalize();
                Vec3 side = tangent.cross(axisB);
                if (side.lengthSqr() < 0.0001D) side = tangent.cross(axisA);
                side = side.normalize();
                float width0 = (0.16F * (1.0F - u0) + 0.018F) * (0.72F + 0.28F * (float)Math.sin(phase + time * 0.09F));
                float width1 = (0.16F * (1.0F - u1) + 0.018F) * (0.72F + 0.28F * (float)Math.sin(phase + time * 0.09F));
                Vec3 a = p0.add(side.scale(width0));
                Vec3 c = p0.subtract(side.scale(width0));
                Vec3 d = p1.subtract(side.scale(width1));
                Vec3 e = p1.add(side.scale(width1));
                float hot = 1.0F - u0;
                float red = 0.48F + hot * 0.50F;
                float green = 0.18F + hot * 0.68F;
                float blue = 1.0F;
                float segmentAlpha = alpha * (0.92F - 0.42F * u0);
                vertex(b, m, a, red, green, blue, segmentAlpha);
                vertex(b, m, c, red * 0.78F, green * 0.72F, blue, segmentAlpha * 0.76F);
                vertex(b, m, d, 0.82F, 0.64F, 1.0F, segmentAlpha * 0.68F);
                vertex(b, m, a, red, green, blue, segmentAlpha);
                vertex(b, m, d, 0.82F, 0.64F, 1.0F, segmentAlpha * 0.68F);
                vertex(b, m, e, 0.96F, 0.84F, 1.0F, segmentAlpha * 0.78F);
            }
        }
    }

    private static Vec3 tendrilPoint(float cx, float cy, float cz, Vec3 direction,
                                     Vec3 axisA, Vec3 axisB, float maxRadius,
                                     float u, float time, float phase) {
        double radius = maxRadius * (0.06D + 0.92D * u);
        double swirl = Math.sin(u * 10.0D + time * 0.13D + phase) * 0.32D * u;
        double flutter = Math.cos(u * 14.0D - time * 0.10D + phase * 1.7D) * 0.16D * u;
        return new Vec3(cx, cy, cz).add(direction.scale(radius))
                .add(axisA.scale(swirl)).add(axisB.scale(flutter));
    }

    /** Uneven expanding shock ring with a rippled upper edge and a tapered luminous rim. */
    private static void drawWarpedWave(BufferBuilder b, Matrix4f m, float radius, float baseY,
                                       float time, float thickness, float alpha) {
        // The physical Atomic field has a 100-block radius. Reserve room for the wave's
        // maximum 6.7% wobble so its outer edge never escapes the intended boundary.
        float safeCenterRadius = Math.max(0.0F,
                (ROOM_WAVE_RADIUS - Math.max(0.0F, thickness) - 0.02F) / WAVE_MAX_RADIAL_SCALE);
        radius = Math.max(0.0F, Math.min(radius, safeCenterRadius));
        final int segments = detail(64, 96, 128);
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2.0D * i / segments + time * 0.0018D;
            double a1 = Math.PI * 2.0D * (i + 1) / segments + time * 0.0018D;
            float wobble0 = 1.0F + 0.045F * (float)Math.sin(a0 * 9.0D + time * 0.19D)
                    + 0.022F * (float)Math.sin(a0 * 19.0D - time * 0.11D);
            float wobble1 = 1.0F + 0.045F * (float)Math.sin(a1 * 9.0D + time * 0.19D)
                    + 0.022F * (float)Math.sin(a1 * 19.0D - time * 0.11D);
            float r0 = radius * wobble0;
            float r1 = radius * wobble1;
            float y0 = baseY + 0.16F * (float)Math.sin(a0 * 7.0D + time * 0.16D);
            float y1 = baseY + 0.16F * (float)Math.sin(a1 * 7.0D + time * 0.16D);
            float outer0 = Math.min(ROOM_WAVE_RADIUS - 0.01F,
                    r0 + thickness * (0.72F + 0.28F * (float)Math.sin(a0 * 5.0D + time * 0.13D)));
            float outer1 = Math.min(ROOM_WAVE_RADIUS - 0.01F,
                    r1 + thickness * (0.72F + 0.28F * (float)Math.sin(a1 * 5.0D + time * 0.13D)));
            float x00 = (float)Math.cos(a0) * r0, z00 = (float)Math.sin(a0) * r0;
            float x01 = (float)Math.cos(a0) * outer0, z01 = (float)Math.sin(a0) * outer0;
            float x10 = (float)Math.cos(a1) * r1, z10 = (float)Math.sin(a1) * r1;
            float x11 = (float)Math.cos(a1) * outer1, z11 = (float)Math.sin(a1) * outer1;
            float pulse = 0.72F + 0.28F * (float)Math.sin(a0 * 12.0D - time * 0.25D);
            vertex(b, m, x00, y0, z00, 0.94F, 0.76F, 1.0F, alpha * pulse);
            vertex(b, m, x01, y0 + 0.08F, z01, 0.48F, 0.12F, 0.92F, alpha * 0.24F);
            vertex(b, m, x11, y1 + 0.08F, z11, 0.58F, 0.25F, 1.0F, alpha * 0.20F);
            vertex(b, m, x00, y0, z00, 0.94F, 0.76F, 1.0F, alpha * pulse);
            vertex(b, m, x11, y1 + 0.08F, z11, 0.58F, 0.25F, 1.0F, alpha * 0.20F);
            vertex(b, m, x10, y1, z10, 0.92F, 0.76F, 1.0F, alpha * pulse);
        }
    }

    /** The finale retains broken orbit arcs and a few sparks instead of cutting to nothing. */
    private static void drawAfterglow(BufferBuilder b, Matrix4f m, float t) {
        // The release first leaves a hot outer aftershock, then the field contracts
        // inward while a lower, dimmer residual ring remains visible through the fade.
        float settle = smooth(Math.min(1.0F, t / 72.0F));
        float fade = 1.0F - smooth(Math.min(1.0F, t / 100.0F));
        float firstAftershock = 1.0F - smooth(t / 34.0F);
        float outerRadius = 98.6F - 28.0F * settle;
        float middleRadius = 76.0F - 24.0F * settle;
        float innerRadius = 34.0F + 13.0F * settle;

        drawTorus(b, m, new Vec3(0, 0.11D, 0), outerRadius, 0.095F,
                new Vec3(0, 1, 0), 0.43F, 0.16F, 0.91F, 0.46F * fade);
        drawTorus(b, m, new Vec3(0, 0.16D, 0), middleRadius, 0.064F,
                new Vec3(0, 1, 0), 0.78F, 0.48F, 1.0F, 0.32F * fade);
        drawTorus(b, m, new Vec3(0, 1.35D, 0), innerRadius, 0.055F,
                new Vec3(0.16D, 0.96D, 0.22D), 0.70F, 0.42F, 1.0F, 0.34F * fade);
        drawTorus(b, m, new Vec3(0, 0.24D, 0), 13.0F + 12.0F * settle, 0.042F,
                new Vec3(0, 1, 0), 0.61F, 0.33F, 1.0F, 0.22F * fade);

        // The outer shell and ground fissures taper away together; their bounds remain
        // below the established 100-block gameplay/terrain radius.
        if (firstAftershock > 0.0F) {
            drawWarpedShell(b, m, 0.0F, 1.35F, 0.0F, 73.0F, 64.0F, 73.0F,
                    t * 0.58F + 200.0F, 0.018F, 0.028F * firstAftershock);
            drawPlasmaTendrils(b, m, 0.0F, 1.35F, 0.0F, 91.5F,
                    12, t + 200.0F, 0.095F * firstAftershock);
            drawGroundFractures(b, m, 92.0F, t + 200.0F, 0.13F * firstAftershock);
            drawBurstRays(b, m, 97.0F, t + 200.0F, 0.055F * firstAftershock);
        }
        drawFloatingShards(b, m, t + 200.0F, 0.22F * fade);
        drawResidualOrbitArcs(b, m, t, outerRadius, middleRadius, fade);
        drawPressureCrown(b, m, outerRadius, t + 200.0F, 0.10F * fade);
        float remnantScale = 1.0F - settle;
        if (remnantScale > 0.012F) {
            drawEllipsoid(b, m, 0, 1.0F, 0, 5.8F * remnantScale,
                    3.6F * remnantScale, 5.8F * remnantScale, 0.42F, 0.16F, 0.91F, 0.045F * fade);
        }
    }


    /** Broken orbital remnants contract and fade independently after the main shock front. */
    private static void drawResidualOrbitArcs(BufferBuilder b, Matrix4f m, float t,
                                              float outerRadius, float middleRadius, float fade) {
        int arcs = detail(5, 8, 12);
        for (int i = 0; i < arcs; i++) {
            double base = i * Math.PI * 2.0D / arcs + t * (i % 2 == 0 ? 0.0028D : -0.0022D);
            double span = Math.PI * (0.34D + 0.08D * (i % 3));
            double radius = i % 2 == 0 ? outerRadius : middleRadius;
            Vec3 previous = null;
            int steps = detail(8, 12, 18);
            for (int step = 0; step <= steps; step++) {
                double u = step / (double) steps;
                double angle = base + span * u;
                double wobble = 1.0D + 0.012D * Math.sin(angle * 7.0D + t * 0.09D);
                Vec3 point = new Vec3(Math.cos(angle) * radius * wobble,
                        0.20D + 0.30D * Math.sin(angle * 2.0D + t * 0.045D + i),
                        Math.sin(angle) * radius * wobble);
                if (previous != null) {
                    float alpha = fade * (0.095F + 0.045F * (float) Math.sin(u * Math.PI));
                    segment(b, m, previous, point, 0.025D + 0.008D * (i % 3),
                            0.72F, 0.48F, 1.0F, alpha);
                }
                previous = point;
            }
        }
    }

    private static void drawGroundTicks(BufferBuilder b, Matrix4f m, float radius, float t, float alpha) {
        int count = detail(16, 24, 32);
        for (int i = 0; i < count; i++) {
            float a = (float) (Math.PI * 2.0D * i / count + t * 0.002F);
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            float inner = radius - (i % 4 == 0 ? 0.62F : 0.28F);
            float outer = radius + (i % 4 == 0 ? 0.12F : 0.0F);
            float ox = -s * 0.035F, oz = c * 0.035F;
            quad(b, m, c * inner, 0.11F, s * inner,
                    c * outer, 0.11F, s * outer,
                    c * outer + ox, 0.11F, s * outer + oz,
                    c * inner + ox, 0.11F, s * inner + oz,
                    0.56F, 0.30F, 1.0F, alpha * (i % 4 == 0 ? 1.0F : 0.55F));
        }
    }

    private static void drawRitualPillars(BufferBuilder b, Matrix4f m, float radius,
                                         float height, float t, float alpha) {
        for (int i = 0; i < 8; i++) {
            float a = (float) (Math.PI * 2.0D * i / 8.0D + t * 0.002F);
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            float yTop = height * (0.82F + 0.18F * (float) Math.sin(t * 0.04F + i));
            float width = 0.10F + (i % 2) * 0.035F;
            float x = c * radius, z = s * radius;
            float sideX = -s * width, sideZ = c * width;
            quad(b, m, x - sideX, 0.15F, z - sideZ,
                    x + sideX, 0.15F, z + sideZ,
                    x + sideX * 0.35F, yTop, z + sideZ * 0.35F,
                    x - sideX * 0.35F, yTop, z - sideZ * 0.35F,
                    0.52F, 0.18F, 0.95F, alpha * 0.65F);
            quad(b, m, x + sideX, 0.15F, z + sideZ,
                    x - sideX, 0.15F, z - sideZ,
                    x - sideX * 0.35F, yTop, z - sideZ * 0.35F,
                    x + sideX * 0.35F, yTop, z + sideZ * 0.35F,
                    0.93F, 0.79F, 1.0F, alpha * 0.88F);
        }
    }

    private static void drawHelixRibbon(BufferBuilder b, Matrix4f m, int lane, float baseRadius,
                                        float height, float t, float alpha) {
        final int segments = detail(42, 64, 84);
        float laneOffset = lane * (float) (Math.PI * 2.0D / 3.0D);
        for (int i = 0; i < segments; i++) {
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            float a0 = t * 0.047F + laneOffset + u0 * (float) Math.PI * 3.4F;
            float a1 = t * 0.047F + laneOffset + u1 * (float) Math.PI * 3.4F;
            float r0 = baseRadius + 0.28F * (float) Math.sin(u0 * 9.0F + t * 0.035F);
            float r1 = baseRadius + 0.28F * (float) Math.sin(u1 * 9.0F + t * 0.035F);
            float y0 = 0.38F + u0 * height;
            float y1 = 0.38F + u1 * height;
            float w = 0.09F + 0.055F * (float) Math.sin(u0 * Math.PI);
            float x0 = (float) Math.cos(a0) * r0, z0 = (float) Math.sin(a0) * r0;
            float x1 = (float) Math.cos(a1) * r1, z1 = (float) Math.sin(a1) * r1;
            float ox0 = (float) -Math.sin(a0) * w, oz0 = (float) Math.cos(a0) * w;
            float ox1 = (float) -Math.sin(a1) * w, oz1 = (float) Math.cos(a1) * w;
            float red = lane == 1 ? 0.92F : 0.58F;
            float green = lane == 1 ? 0.72F : 0.25F;
            quad(b, m, x0 - ox0, y0, z0 - oz0, x0 + ox0, y0, z0 + oz0,
                    x1 + ox1, y1, z1 + oz1, x1 - ox1, y1, z1 - oz1,
                    red, green, 1.0F, alpha);
        }
    }

    private static void drawFloatingShards(BufferBuilder b, Matrix4f m, float t, float alpha) {
        for (int i = 0; i < detail(5, 7, 10); i++) {
            float a = t * (0.015F + i * 0.0007F) + i * 0.6283185F;
            float orbit = 2.8F + 0.35F * (float) Math.sin(t * 0.04F + i);
            float x = (float) Math.cos(a) * orbit;
            float z = (float) Math.sin(a) * orbit;
            float y = 0.65F + (i % 5) * 0.82F + 0.18F * (float) Math.sin(t * 0.06F + i);
            float size = 0.16F + (i % 3) * 0.045F;
            drawShard(b, m, x, y, z, size, 0.72F, 0.22F, 1.0F, alpha);
        }
    }

    private static void drawShard(BufferBuilder b, Matrix4f m, float x, float y, float z,
                                  float size, float r, float g, float bl, float alpha) {
        float topY = y + size * 1.8F, bottomY = y - size * 1.2F;
        float w = size * 0.62F;
        float[][] p = {{x, topY, z}, {x - w, y, z}, {x, y, z + w},
                {x + w, y, z}, {x, y, z - w}, {x, bottomY, z}};
        int[][] faces = {{0,1,2},{0,2,3},{0,3,4},{0,4,1},{5,2,1},{5,3,2},{5,4,3},{5,1,4}};
        for (int i = 0; i < faces.length; i++) {
            float shade = (i % 2 == 0) ? 1.0F : 0.68F;
            int[] f = faces[i];
            vertex(b,m,p[f[0]][0],p[f[0]][1],p[f[0]][2],r*shade,g*shade,bl,alpha);
            vertex(b,m,p[f[1]][0],p[f[1]][1],p[f[1]][2],r*shade,g*shade,bl,alpha);
            vertex(b,m,p[f[2]][0],p[f[2]][1],p[f[2]][2],r*shade,g*shade,bl,alpha);
        }
    }

    private static void drawVerticalLance(BufferBuilder b, Matrix4f m, float radius, float height, float alpha) {
        if (height <= 0.01F) return;
        for (int i = 0; i < detail(6, 9, 12); i++) {
            float a = i * (float) (Math.PI * 2.0D / 12.0D);
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            float x0 = c * radius, z0 = s * radius;
            float x1 = c * (radius + 0.08F), z1 = s * (radius + 0.08F);
            vertex(b,m,x0,0.25F,z0,0.9F,0.65F,1.0F,alpha);
            vertex(b,m,x1,0.25F,z1,0.56F,0.24F,1.0F,alpha*0.4F);
            vertex(b,m,c*0.06F,height,s*0.06F,1.0F,0.92F,1.0F,alpha*0.88F);
        }
    }

    /** Multi-shell vertical plasma column with a white-hot spine and violet outer sheath. */
    private static void drawEnergyColumn(BufferBuilder b, Matrix4f m, float radius,
                                         float height, float time, float alpha) {
        if (height <= 0.1F || alpha <= 0.005F) return;
        final int segments = detail(24, 36, 48);
        final float[] y = {0.10F, height * 0.12F, height * 0.48F, height};
        final float[] shape = {1.95F, 1.10F, 0.72F, 0.20F};
        final float[] shells = {1.72F, 1.0F, 0.43F};
        for (int layer = 0; layer < shells.length; layer++) {
            float shell = shells[layer];
            for (int i = 0; i < segments; i++) {
                double a0 = Math.PI * 2.0D * i / segments;
                double a1 = Math.PI * 2.0D * (i + 1) / segments;
                float wobble0 = 1.0F + 0.10F * (float)Math.sin(a0 * 7.0D + time * 0.22F)
                        + 0.045F * (float)Math.sin(a0 * 17.0D - time * 0.31F);
                float wobble1 = 1.0F + 0.10F * (float)Math.sin(a1 * 7.0D + time * 0.22F)
                        + 0.045F * (float)Math.sin(a1 * 17.0D - time * 0.31F);
                for (int band = 0; band < 3; band++) {
                    float r00 = radius * shell * shape[band] * wobble0;
                    float r01 = radius * shell * shape[band + 1] * wobble0;
                    float r10 = radius * shell * shape[band] * wobble1;
                    float r11 = radius * shell * shape[band + 1] * wobble1;
                    float x00 = (float)Math.cos(a0) * r00, z00 = (float)Math.sin(a0) * r00;
                    float x01 = (float)Math.cos(a0) * r01, z01 = (float)Math.sin(a0) * r01;
                    float x10 = (float)Math.cos(a1) * r10, z10 = (float)Math.sin(a1) * r10;
                    float x11 = (float)Math.cos(a1) * r11, z11 = (float)Math.sin(a1) * r11;
                    float pulse = 0.72F + 0.28F * (float)Math.sin(a0 * 13.0D - time * 0.42F + band);
                    float layerAlpha = alpha * (layer == 0 ? 0.26F : layer == 1 ? 0.48F : 0.82F) * pulse;
                    float outerR = layer == 0 ? 0.28F : layer == 1 ? 0.54F : 0.88F;
                    float outerG = layer == 0 ? 0.045F : layer == 1 ? 0.16F : 0.72F;
                    float outerB = 1.0F;
                    float innerR = layer == 2 ? 1.0F : 0.72F;
                    float innerG = layer == 2 ? 0.94F : 0.48F;
                    float innerB = 1.0F;
                    gradientQuad(b, m,
                            x00, y[band], z00, x10, y[band], z10,
                            x11, y[band + 1], z11, x01, y[band + 1], z01,
                            outerR, outerG, outerB, layerAlpha * 0.66F,
                            innerR, innerG, innerB, layerAlpha);
                }
            }
        }

        // A few twisting filaments travel up the column and make its silhouette feel alive.
        for (int strand = 0; strand < detail(3, 5, 7); strand++) {
            float phase = strand * (float)(Math.PI * 2.0D / 7.0D);
            Vec3 previous = null;
            int strandSteps = detail(24, 36, 48);
            for (int step = 0; step <= strandSteps; step++) {
                float u = step / (float)strandSteps;
                float a = phase + time * 0.055F + u * 9.0F;
                float r = radius * (0.18F + 0.38F * (float)Math.sin(u * Math.PI))
                        * (0.78F + 0.22F * (float)Math.sin(time * 0.16F + strand));
                Vec3 point = new Vec3(Math.cos(a) * r, 0.15D + height * u, Math.sin(a) * r);
                if (previous != null) {
                    Vec3 tangent = point.subtract(previous).normalize();
                    Vec3 side = tangent.cross(new Vec3(0.0D, 1.0D, 0.0D));
                    if (side.lengthSqr() < 0.0001D) side = tangent.cross(new Vec3(1.0D, 0.0D, 0.0D));
                    side = side.normalize().scale(0.035D + 0.025D * (1.0D - u));
                    Vec3 a0 = previous.add(side), a1 = previous.subtract(side);
                    Vec3 b0 = point.subtract(side), b1 = point.add(side);
                    float strandAlpha = alpha * (1.0F - u * 0.62F) * 0.72F;
                    quad(b, m, (float)a0.x, (float)a0.y, (float)a0.z,
                            (float)a1.x, (float)a1.y, (float)a1.z,
                            (float)b0.x, (float)b0.y, (float)b0.z,
                            (float)b1.x, (float)b1.y, (float)b1.z,
                            0.82F, 0.62F, 1.0F, strandAlpha);
                }
                previous = point;
            }
        }
    }

    /** Branching violet fissures that race along the ground during the first shockwave. */
    private static void drawGroundFractures(BufferBuilder b, Matrix4f m, float radius,
                                            float time, float alpha) {
        radius = Math.max(0.0F, Math.min(radius, ROOM_WAVE_RADIUS - 1.0F));
        if (radius <= 0.1F || alpha <= 0.005F) return;
        final int rays = detail(10, 16, 22);
        for (int i = 0; i < rays; i++) {
            double angle = i * (Math.PI * 2.0D / rays) + 0.035D * Math.sin(time * 0.07D + i);
            float end = radius * (0.58F + 0.38F * (float)Math.sin(i * 3.17F + time * 0.045F));
            float start = 0.85F + (i % 4) * 0.16F;
            float bend = 0.20F + 0.24F * (float)Math.sin(i * 1.91F);
            Vec3 last = new Vec3(Math.cos(angle) * start, 0.12D, Math.sin(angle) * start);
            int pieces = 6;
            pieces = Math.min(pieces, detail(3, 4, 6));
            for (int j = 1; j <= pieces; j++) {
                float u = j / (float)pieces;
                double a = angle + bend * (u - 0.5F) + 0.045D * Math.sin(time * 0.12D + i + j);
                double r = start + (end - start) * u;
                Vec3 next = new Vec3(Math.cos(a) * r, 0.12D + 0.035D * Math.sin(time * 0.1D + i + j), Math.sin(a) * r);
                Vec3 tangent = next.subtract(last).normalize();
                Vec3 side = new Vec3(-tangent.z, 0.0D, tangent.x).normalize()
                        .scale((0.075D * (1.0D - u) + 0.012D) * (i % 3 == 0 ? 1.5D : 1.0D));
                Vec3 p0 = last.add(side), p1 = last.subtract(side);
                Vec3 p2 = next.subtract(side.scale(0.65D)), p3 = next.add(side.scale(0.65D));
                float glow = 1.0F - 0.58F * u;
                float aGlow = alpha * glow * (0.78F + 0.22F * (float)Math.sin(time * 0.18F + i));
                quad(b, m, (float)p0.x, (float)p0.y, (float)p0.z,
                        (float)p1.x, (float)p1.y, (float)p1.z,
                        (float)p2.x, (float)p2.y, (float)p2.z,
                        (float)p3.x, (float)p3.y, (float)p3.z,
                        0.72F + 0.24F * glow, 0.34F + 0.48F * glow, 1.0F, aGlow);
                last = next;
            }

            // Short offshoots make the cracks look like branching energy veins, not spokes.
            if (i % 3 == 0) {
                double branchAngle = angle + (i % 2 == 0 ? 0.42D : -0.42D);
                double branchStart = end * 0.48D;
                double branchEnd = end * 0.69D;
                Vec3 from = new Vec3(Math.cos(angle) * branchStart, 0.13D, Math.sin(angle) * branchStart);
                Vec3 to = new Vec3(Math.cos(branchAngle) * branchEnd, 0.13D, Math.sin(branchAngle) * branchEnd);
                Vec3 direction = to.subtract(from).normalize();
                Vec3 side = new Vec3(-direction.z, 0.0D, direction.x).normalize().scale(0.035D);
                quad(b, m,
                        (float)(from.x + side.x), 0.13F, (float)(from.z + side.z),
                        (float)(from.x - side.x), 0.13F, (float)(from.z - side.z),
                        (float)(to.x - side.x * 0.35D), 0.13F, (float)(to.z - side.z * 0.35D),
                        (float)(to.x + side.x * 0.35D), 0.13F, (float)(to.z + side.z * 0.35D),
                        0.52F, 0.22F, 1.0F, alpha * 0.52F);
            }
        }
    }

    private static void gradientQuad(BufferBuilder b, Matrix4f m,
                                     float ax, float ay, float az, float bx, float by, float bz,
                                     float cx, float cy, float cz, float dx, float dy, float dz,
                                     float r0, float g0, float b0, float a0,
                                     float r1, float g1, float b1, float a1) {
        vertex(b, m, ax, ay, az, r0, g0, b0, a0);
        vertex(b, m, bx, by, bz, r0, g0, b0, a0);
        vertex(b, m, cx, cy, cz, r1, g1, b1, a1);
        vertex(b, m, ax, ay, az, r0, g0, b0, a0);
        vertex(b, m, cx, cy, cz, r1, g1, b1, a1);
        vertex(b, m, dx, dy, dz, r1, g1, b1, a1);
    }

    /** Three interleaved 3D wavefront hoops add depth to the main expanding blast. */
    private static void drawPressureCrown(BufferBuilder b, Matrix4f m, float radius, float t, float alpha) {
        if (alpha <= 0.002F) return;
        float safeFront = Math.max(0.0F, Math.min(ROOM_WAVE_RADIUS - 2.0F, radius));
        for (int lane = 0; lane < 3; lane++) {
            float fraction = 0.72F + lane * 0.085F;
            float ringRadius = Math.min(ROOM_WAVE_RADIUS - 2.0F, safeFront * fraction);
            if (ringRadius < 0.8F) continue;
            double phase = t * (0.007D + lane * 0.002D) + lane * 2.0943951D;
            Vec3 normal = new Vec3(Math.cos(phase) * 0.28D,
                    0.88D + 0.08D * Math.sin(phase * 1.6D),
                    Math.sin(phase) * 0.28D).normalize();
            Vec3 center = new Vec3(0.0D, 0.22D + lane * 0.42D, 0.0D);
            float tube = 0.062F - lane * 0.010F;
            float laneAlpha = alpha * (0.72F - lane * 0.14F);
            drawTorus(b, m, center, ringRadius, tube, normal,
                    lane == 0 ? 0.93F : 0.68F,
                    lane == 2 ? 0.74F : 0.42F,
                    1.0F, laneAlpha);
        }
    }

    private static void drawBurstRays(BufferBuilder b, Matrix4f m, float radius, float t, float alpha) {
        radius = Math.max(0.0F, Math.min(radius, ROOM_WAVE_RADIUS - 1.0F));
        int rayCount = detail(10, 16, 22);
        for (int i = 0; i < rayCount; i++) {
            float a = i * (float) (Math.PI * 2.0D / rayCount) + t * 0.013F;
            float inner = 1.6F + (i % 4) * 0.22F;
            float outer = radius * (0.78F + 0.17F * (float) Math.sin(i * 2.1F + t * 0.04F));
            float x0 = (float) Math.cos(a) * inner, z0 = (float) Math.sin(a) * inner;
            float x1 = (float) Math.cos(a) * outer, z1 = (float) Math.sin(a) * outer;
            float x2 = (float) Math.cos(a + 0.035F) * outer * 0.96F;
            float z2 = (float) Math.sin(a + 0.035F) * outer * 0.96F;
            float peakY = 0.55F + 2.8F * (0.5F + 0.5F * (float) Math.sin(t * 0.08F + i));
            vertex(b,m,x0,0.25F,z0,1.0F,0.88F,1.0F,alpha);
            vertex(b,m,x1,0.08F,z1,0.58F,0.18F,1.0F,alpha*0.25F);
            vertex(b,m,(x1+x2)*0.5F,peakY,(z1+z2)*0.5F,0.94F,0.70F,1.0F,alpha*0.7F);
        }
    }

    /** Draws a real 3D torus, oriented by its normal vector. */
    private static void drawTorus(BufferBuilder b, Matrix4f m, Vec3 center, float majorRadius,
                                  float tubeRadius, Vec3 normal, float red, float green, float blue, float alpha) {
        Vec3 n = normal.normalize();
        Vec3 helper = Math.abs(n.y) < 0.90D ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 u = helper.cross(n).normalize();
        Vec3 v = n.cross(u).normalize();
        final int majorSegments = detail(32, 48, 64);
        final int tubeSegments = detail(6, 7, 8);
        for (int i = 0; i < majorSegments; i++) {
            double a0 = Math.PI * 2.0D * i / majorSegments;
            double a1 = Math.PI * 2.0D * (i + 1) / majorSegments;
            for (int j = 0; j < tubeSegments; j++) {
                double b0 = Math.PI * 2.0D * j / tubeSegments;
                double b1 = Math.PI * 2.0D * (j + 1) / tubeSegments;
                Vec3 p00 = torusPoint(center,u,v,n,majorRadius,tubeRadius,a0,b0);
                Vec3 p10 = torusPoint(center,u,v,n,majorRadius,tubeRadius,a1,b0);
                Vec3 p11 = torusPoint(center,u,v,n,majorRadius,tubeRadius,a1,b1);
                Vec3 p01 = torusPoint(center,u,v,n,majorRadius,tubeRadius,a0,b1);
                vertex(b,m,p00,red,green,blue,alpha);
                vertex(b,m,p10,red,green,blue,alpha);
                vertex(b,m,p11,red,green,blue,alpha);
                vertex(b,m,p00,red,green,blue,alpha);
                vertex(b,m,p11,red,green,blue,alpha);
                vertex(b,m,p01,red,green,blue,alpha);
            }
        }
    }

    private static Vec3 torusPoint(Vec3 c, Vec3 u, Vec3 v, Vec3 n, float major, float tube,
                                   double around, double cross) {
        double ring = major + tube * Math.cos(cross);
        return c.add(u.scale(ring * Math.cos(around)))
                .add(v.scale(ring * Math.sin(around)))
                .add(n.scale(tube * Math.sin(cross)));
    }

    private static void drawEllipsoid(BufferBuilder b, Matrix4f m, float x, float y, float z,
                                      float rx, float ry, float rz, float r, float g, float bl, float alpha) {
        int latitude = detail(8, 11, 14), longitude = detail(16, 22, 28);
        for (int i = 0; i < latitude; i++) {
            double p0 = -Math.PI / 2.0D + Math.PI * i / latitude;
            double p1 = -Math.PI / 2.0D + Math.PI * (i + 1) / latitude;
            for (int j = 0; j < longitude; j++) {
                double q0 = Math.PI * 2.0D * j / longitude;
                double q1 = Math.PI * 2.0D * (j + 1) / longitude;
                Vec3 pA = ellipsoidPoint(x,y,z,rx,ry,rz,p0,q0);
                Vec3 pB = ellipsoidPoint(x,y,z,rx,ry,rz,p1,q0);
                Vec3 pC = ellipsoidPoint(x,y,z,rx,ry,rz,p1,q1);
                Vec3 pD = ellipsoidPoint(x,y,z,rx,ry,rz,p0,q1);
                vertex(b,m,pA,r,g,bl,alpha); vertex(b,m,pB,r,g,bl,alpha); vertex(b,m,pC,r,g,bl,alpha);
                vertex(b,m,pA,r,g,bl,alpha); vertex(b,m,pC,r,g,bl,alpha); vertex(b,m,pD,r,g,bl,alpha);
            }
        }
    }

    private static Vec3 ellipsoidPoint(float x,float y,float z,float rx,float ry,float rz,double p,double q) {
        return new Vec3(x + Math.cos(p)*Math.cos(q)*rx,
                y + Math.sin(p)*ry, z + Math.cos(p)*Math.sin(q)*rz);
    }

    private static void quad(BufferBuilder b, Matrix4f m,
                             float ax,float ay,float az, float bx,float by,float bz,
                             float cx,float cy,float cz, float dx,float dy,float dz,
                             float r,float g,float bl,float alpha) {
        vertex(b,m,ax,ay,az,r,g,bl,alpha); vertex(b,m,bx,by,bz,r,g,bl,alpha); vertex(b,m,cx,cy,cz,r,g,bl,alpha);
        vertex(b,m,ax,ay,az,r,g,bl,alpha); vertex(b,m,cx,cy,cz,r,g,bl,alpha); vertex(b,m,dx,dy,dz,r,g,bl,alpha);
    }

    /** Camera-independent thin ribbon between two world-space points. */
    private static void segment(BufferBuilder b, Matrix4f m, Vec3 start, Vec3 end, double width,
                                float red, float green, float blue, float alpha) {
        Vec3 direction = end.subtract(start);
        if (direction.lengthSqr() < 1.0E-8D) return;
        Vec3 side = direction.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (side.lengthSqr() < 1.0E-7D) side = direction.cross(new Vec3(1.0D, 0.0D, 0.0D));
        side = side.normalize().scale(width);
        Vec3 a = start.add(side), b0 = start.subtract(side);
        Vec3 c = end.subtract(side), d = end.add(side);
        quad(b, m, (float)a.x, (float)a.y, (float)a.z,
                (float)b0.x, (float)b0.y, (float)b0.z,
                (float)c.x, (float)c.y, (float)c.z,
                (float)d.x, (float)d.y, (float)d.z,
                red, green, blue, alpha);
    }

    private static void vertex(BufferBuilder b, Matrix4f m, Vec3 p, float r, float g, float bl, float a) {
        vertex(b,m,(float)p.x,(float)p.y,(float)p.z,r,g,bl,a);
    }
    private static void vertex(BufferBuilder b, Matrix4f m, float x,float y,float z,float r,float g,float bl,float a) {
        b.vertex(m,x,y,z).color(r,g,bl,a).endVertex();
    }
    private static float smooth(float x) { x=Math.max(0.0F,Math.min(1.0F,x)); return x*x*(3.0F-2.0F*x); }
    private AtomicRenderer() {}
}
