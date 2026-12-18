package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * I AM ATOMIC cinematic geometry. Its visual language is an original anime-style
 * arcane ascension: overhead halo, vertical ritual arrays, spiralling energy ribbons,
 * a brief compressed core, then a single huge white-violet release and fading rings.
 * All effects are world-space 3D geometry; no billboard textures or vanilla particles.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AtomicRenderer {
    private static final double MAX_RENDER_DISTANCE_SQ = 112.0D * 112.0D;

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Map<Integer, AtomicVfx.Effect> active = AtomicVfx.active();
        if (active.isEmpty()) return;

        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
        List<AtomicVfx.Effect> visible = new ArrayList<>();
        for (AtomicVfx.Effect fx : active.values()) {
            Vec3 point = new Vec3(fx.x, fx.y, fx.z);
            if (cameraPos.distanceToSqr(point) <= MAX_RENDER_DISTANCE_SQ) visible.add(fx);
        }
        visible.sort(Comparator.comparingDouble(fx -> cameraPos.distanceToSqr(new Vec3(fx.x, fx.y, fx.z))));
        // Keep simultaneous multiplayer casts bounded on mid-range machines.
        if (visible.size() > 2) visible = new ArrayList<>(visible.subList(0, 2));
        if (visible.isEmpty()) return;

        PoseStack pose = event.getPoseStack();
        Tesselator tessellator = Tesselator.getInstance();
        BufferBuilder buffer = tessellator.getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        try {
            for (AtomicVfx.Effect fx : visible) {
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
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
        }
    }

    /** Long, controlled power-up: ground seal, crown halo, vertical rings and three ribbons. */
    private static void drawAscension(BufferBuilder b, Matrix4f m, float t) {
        float charge = smooth(t / 100.0F);
        float pulse = 1.0F + 0.035F * (float) Math.sin(t * 0.21F);
        float alpha = 0.28F + 0.58F * charge;
        float compressed = smooth((t - 72.0F) / 25.0F);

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
        drawTorus(b, m, new Vec3(0, 1.42D, 0), 0.78F + charge * 0.45F,
                0.045F, new Vec3(0.25D, 0.88D, 0.39D), 0.95F, 0.64F, 1.0F, 0.82F);

        // Three interwoven 3D ribbons orbit the body, widening as the charge climbs.
        for (int lane = 0; lane < 3; lane++) {
            drawHelixRibbon(b, m, lane, 1.1F + 0.62F * charge, 3.5F + 1.1F * charge,
                    t, 0.72F + 0.23F * charge);
        }
        drawFloatingShards(b, m, t, 0.55F + 0.3F * charge);

        // The final half-second visually compresses the entire array before release.
        if (compressed > 0.0F) {
            float beamAlpha = smooth(compressed) * 0.82F;
            drawTorus(b, m, new Vec3(0, 2.7D, 0), 4.2F - 1.5F * compressed,
                    0.09F, new Vec3(0.18D, 0.93D, 0.31D), 0.98F, 0.83F, 1.0F, beamAlpha);
            drawVerticalLance(b, m, 0.72F + 0.24F * (1.0F - compressed), 5.8F, beamAlpha);
        }
    }

    /** One decisive release: hard white core, volumetric shell and a huge ground wave. */
    private static void drawAtomicRelease(BufferBuilder b, Matrix4f m, float t) {
        float p = smooth(Math.min(1.0F, t / 46.0F));
        float flash = 1.0F - smooth(t / 8.0F);
        float radius = 1.8F + 24.0F * p;
        float alpha = 1.0F - 0.72F * p;

        // Three nested volumetric shells create a hot white nucleus, violet corona and dark outer veil.
        float coreScale = 1.0F + 2.6F * flash;
        drawEllipsoid(b, m, 0.0F, 1.35F, 0.0F,
                1.42F * coreScale, 1.72F * coreScale, 1.42F * coreScale,
                0.34F, 0.08F, 0.82F, 0.16F + 0.28F * flash);
        drawEllipsoid(b, m, 0.0F, 1.35F, 0.0F,
                1.15F + 2.3F * flash, 1.45F + 2.7F * flash, 1.15F + 2.3F * flash,
                0.78F, 0.48F, 1.0F, 0.22F + 0.58F * flash);
        drawEllipsoid(b, m, 0.0F, 1.35F, 0.0F,
                0.72F + 1.1F * flash, 0.90F + 1.5F * flash, 0.72F + 1.1F * flash,
                1.0F, 0.96F, 1.0F, 0.18F + 0.82F * flash);
        // A fast inner ring and a slower outer ring give the detonation readable depth and timing.
        float innerWave = 2.0F + 15.0F * smooth(Math.min(1.0F, t / 30.0F));
        drawTorus(b, m, new Vec3(0, 1.35D, 0), innerWave, 0.22F,
                new Vec3(0.16D, 0.97D, 0.12D), 1.0F, 0.90F, 1.0F, 0.78F * alpha);
        drawTorus(b, m, new Vec3(0, 1.35D, 0), innerWave * 0.72F, 0.10F,
                new Vec3(0.62D, 0.71D, 0.33D), 0.68F, 0.30F, 1.0F, 0.62F * alpha);

        // Expanding spherical and ground shock fronts are separate 3D shells.
        drawTorus(b, m, new Vec3(0, 0.13D, 0), radius, 0.34F,
                new Vec3(0, 1, 0), 0.88F, 0.63F, 1.0F, 0.94F * alpha);
        drawTorus(b, m, new Vec3(0, 0.21D, 0), radius * 0.78F, 0.15F,
                new Vec3(0, 1, 0), 0.99F, 0.89F, 1.0F, 0.68F * alpha);
        drawTorus(b, m, new Vec3(0, 1.2D, 0), radius * 0.68F, 0.18F,
                new Vec3(0.22D, 0.94D, 0.26D), 0.55F, 0.15F, 0.97F, 0.62F * alpha);
        drawTorus(b, m, new Vec3(0, 1.2D, 0), radius * 0.52F, 0.12F,
                new Vec3(0.78D, 0.38D, 0.49D), 0.93F, 0.77F, 1.0F, 0.56F * alpha);
        drawBurstRays(b, m, 2.4F + radius, t, 0.82F * alpha);
        drawVerticalLance(b, m, 0.8F + 0.6F * (1.0F - p), 7.0F * (1.0F - p), 0.72F * flash);
    }

    /** The finale retains broken orbit arcs and a few sparks instead of cutting to nothing. */
    private static void drawAfterglow(BufferBuilder b, Matrix4f m, float t) {
        float fade = 1.0F - smooth(Math.min(1.0F, t / 56.0F));
        float radius = 24.0F + 3.0F * smooth(t / 56.0F);
        drawTorus(b, m, new Vec3(0, 0.11D, 0), radius, 0.10F,
                new Vec3(0, 1, 0), 0.47F, 0.18F, 0.92F, 0.62F * fade);
        drawTorus(b, m, new Vec3(0, 2.1D, 0), radius * 0.63F, 0.07F,
                new Vec3(0.35D, 0.92D, 0.18D), 0.75F, 0.40F, 1.0F, 0.42F * fade);
        drawFloatingShards(b, m, t + 120.0F, 0.28F * fade);
        drawEllipsoid(b, m, 0, 1.0F, 0, 5.0F * fade, 3.0F * fade, 5.0F * fade,
                0.38F, 0.11F, 0.85F, 0.05F * fade);
    }

    private static void drawGroundTicks(BufferBuilder b, Matrix4f m, float radius, float t, float alpha) {
        int count = 32;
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
        final int segments = 84;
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
        for (int i = 0; i < 10; i++) {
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
        for (int i = 0; i < 12; i++) {
            float a = i * (float) (Math.PI * 2.0D / 12.0D);
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            float x0 = c * radius, z0 = s * radius;
            float x1 = c * (radius + 0.08F), z1 = s * (radius + 0.08F);
            vertex(b,m,x0,0.25F,z0,0.9F,0.65F,1.0F,alpha);
            vertex(b,m,x1,0.25F,z1,0.56F,0.24F,1.0F,alpha*0.4F);
            vertex(b,m,c*0.06F,height,s*0.06F,1.0F,0.92F,1.0F,alpha*0.88F);
        }
    }

    private static void drawBurstRays(BufferBuilder b, Matrix4f m, float radius, float t, float alpha) {
        for (int i = 0; i < 42; i++) {
            float a = i * (float) (Math.PI * 2.0D / 42.0D) + t * 0.013F;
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
        final int majorSegments = 64;
        final int tubeSegments = 8;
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
        int latitude = 14, longitude = 28;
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

    private static void vertex(BufferBuilder b, Matrix4f m, Vec3 p, float r, float g, float bl, float a) {
        vertex(b,m,(float)p.x,(float)p.y,(float)p.z,r,g,bl,a);
    }
    private static void vertex(BufferBuilder b, Matrix4f m, float x,float y,float z,float r,float g,float bl,float a) {
        b.vertex(m,x,y,z).color(r,g,bl,a).endVertex();
    }
    private static float smooth(float x) { x=Math.max(0.0F,Math.min(1.0F,x)); return x*x*(3.0F-2.0F*x); }
    private AtomicRenderer() {}
}
