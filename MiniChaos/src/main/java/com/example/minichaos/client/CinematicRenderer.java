package com.example.minichaos.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * Procedural, multipart 3D dragon and Celestial Judgment effects.
 * Uses Minecraft's position/color pipeline as a shader-independent fallback;
 * geometry is volumetric and is not a billboard or a flat dragon image.
 */
@Mod.EventBusSubscriber(value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CinematicRenderer {
    private static final float DARK_R = 0.055F;
    private static final float DARK_G = 0.025F;
    private static final float DARK_B = 0.16F;

    @SubscribeEvent
    public static void renderWorld(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var effects = CinematicVfx.effects();
        if (effects.isEmpty()) return;

        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
        PoseStack pose = event.getPoseStack();
        Tesselator tessellator = Tesselator.getInstance();
        BufferBuilder buffer = tessellator.getBuilder();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

        for (CinematicVfx.Effect fx : effects.values()) {
            Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
            if (cameraPos.distanceToSqr(origin) > 72.0 * 72.0) continue;

            double yaw = Math.toRadians(fx.yaw);
            Vec3 forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
            Vec3 dragonRoot = origin.subtract(forward.scale(4.2)).add(0.0, 1.6, 0.0);

            pose.pushPose();
            pose.translate(dragonRoot.x - cameraPos.x, dragonRoot.y - cameraPos.y, dragonRoot.z - cameraPos.z);
            pose.mulPose(Axis.YP.rotationDegrees(-fx.yaw));
            Matrix4f matrix = pose.last().pose();

            float t = fx.stageAgeTicks();
            float gateOpen = gateProgress(fx.stage, t);
            if (gateOpen > 0.015F) drawGate(buffer, matrix, gateOpen, t);

            if (fx.stage >= 1) {
                float emergence = fx.stage == 1 ? smooth(t / 30.0F) : 1.0F;
                pose.pushPose();
                pose.translate(0.0, -1.1 * (1.0F - emergence), -0.35 * (1.0F - emergence));
                drawDragon(buffer, pose, fx.stage, t, emergence);
                pose.popPose();
            }

            if (fx.stage == 2) drawCharge(buffer, matrix, t);
            if (fx.stage == 3) drawBeam(buffer, matrix, t);
            if (fx.stage == 4) drawImpact(buffer, matrix, t);
            if (fx.stage == 5) drawDeparture(buffer, matrix, t);
            pose.popPose();
        }

        BufferUploader.drawWithShader(buffer.end());
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static void drawDragon(BufferBuilder b, PoseStack pose, int stage, float t, float emergence) {
        Matrix4f m = pose.last().pose();
        float wingFold;
        if (stage == 1) wingFold = lerp(72.0F, 5.0F, smooth(t / 34.0F));
        else if (stage == 5) wingFold = lerp(5.0F, 78.0F, smooth(t / 65.0F));
        else wingFold = 5.0F + (float) Math.sin(t * 0.12F) * (stage == 2 ? 7.5F : 3.0F);

        float neckLift = stage == 1 ? (float) Math.sin(Math.min(1.0F, t / 60.0F) * Math.PI) * 0.22F : 0.0F;
        float jawOpen = stage == 1 && t > 18.0F && t < 42.0F ? 0.22F : (stage == 2 ? 0.12F : 0.0F);
        float tailWave = (float) Math.sin(t * 0.075F) * 0.18F;

        // Main torso: overlapping volumes give the silhouette a plated, muscular form.
        ellipsoid(b, m, 0, 0.0, -0.15, 1.05, 0.82, 1.45, 0.30F, 0.12F, 0.58F, 1.0F);
        ellipsoid(b, m, 0, -0.08, 0.12, 0.93, 0.63, 1.27, 0.12F, 0.07F, 0.32F, 1.0F);
        ellipsoid(b, m, 0, -0.02, 0.82, 0.65, 0.58, 0.70, 0.23F, 0.12F, 0.56F, 1.0F);
        ellipsoid(b, m, 0, -0.02, -0.78, 0.63, 0.53, 0.73, 0.10F, 0.05F, 0.28F, 1.0F);

        // Neck is built from separate articulated segments, not a single blob.
        for (int i = 0; i < 5; i++) {
            float f = i / 4.0F;
            double z = 0.78 + f * 1.45;
            double y = 0.12 + f * (0.32 + neckLift);
            double radius = 0.53 - f * 0.13;
            ellipsoid(b, m, 0, 0.0, y, z, radius, radius * 0.91, 0.43,
                    0.13F + f * 0.12F, 0.07F + f * 0.07F, 0.34F + f * 0.28F, 1.0F);
            ellipsoid(b, m, 0, 0.0, y + radius * 0.56, z, radius * 0.40, 0.09, 0.31,
                    0.45F, 0.20F, 0.82F, 0.98F);
        }

        // Skull, cheek plates, muzzle and a separate moving jaw.
        ellipsoid(b, m, 0, 0.0, 0.40 + neckLift, 2.22, 0.67, 0.58, 0.78, 0.12F, 0.07F, 0.34F, 1.0F);
        ellipsoid(b, m, 0, 0.0, 0.13 + neckLift, 2.77, 0.49, 0.30, 0.67, 0.18F, 0.09F, 0.48F, 1.0F);
        ellipsoid(b, m, 0, 0.0, -0.02 - jawOpen * 0.46F + neckLift, 2.65, 0.43, 0.15, 0.60,
                0.055F, 0.025F, 0.17F, 1.0F);
        ellipsoid(b, m, 0, 0.0, 0.29 + neckLift, 3.14, 0.37, 0.22, 0.42, 0.075F, 0.04F, 0.23F, 1.0F);

        // Glowing eyes, brow ridges and four swept horns.
        for (int side : new int[]{-1, 1}) {
            ellipsoid(b, m, side * 0.43, 0.48 + neckLift, 2.60, 0.105, 0.10, 0.15, 0.78F, 0.23F, 1.0F, 1.0F);
            ellipsoid(b, m, side * 0.45, 0.48 + neckLift, 2.66, 0.045, 0.055, 0.08, 1.0F, 0.93F, 1.0F, 1.0F);
            tube(b, m, new Vec3(side * 0.42, 0.72 + neckLift, 2.13), new Vec3(side * 0.77, 1.04 + neckLift, 2.35), 0.105, 0.16F, 0.07F, 0.43F, 1.0F);
            cone(b, m, new Vec3(side * 0.22, 0.78 + neckLift, 1.98), new Vec3(side * 0.48, 1.46 + neckLift, 1.70), 0.19, 0.0, 0.10F, 0.05F, 0.28F, 1.0F);
            cone(b, m, new Vec3(side * 0.50, 0.64 + neckLift, 2.05), new Vec3(side * 0.92, 1.13 + neckLift, 1.85), 0.15, 0.0, 0.16F, 0.07F, 0.42F, 1.0F);
            // Upper/lower fangs.
            cone(b, m, new Vec3(side * 0.25, 0.03, 3.03), new Vec3(side * 0.23, -0.15 - jawOpen, 3.13), 0.075, 0.0, 0.82F, 0.73F, 1.0F, 1.0F);
        }

        // Articulated legs with shoulder, forearm, wrist and curved claws.
        for (int side : new int[]{-1, 1}) {
            drawLeg(b, m, side, 0.86, 0.47, stage, t);
            drawLeg(b, m, side, -0.93, 0.45, stage, t);
        }

        // Long, segmented tail with independent sinusoidal sway.
        Vec3 tailStart = new Vec3(0.0, -0.02, -1.15);
        Vec3 previous = tailStart;
        for (int i = 1; i <= 7; i++) {
            double f = i / 7.0;
            Vec3 next = new Vec3(tailWave * f * 2.2, -0.12 - 0.28 * f, -1.15 - f * 3.35);
            double r = 0.39 * (1.0 - f) + 0.055;
            tube(b, m, previous, next, r, 0.12F, 0.06F, 0.32F, 1.0F);
            ellipsoid(b, m, next.x, next.y, next.z, r * 1.02, r * 0.88, r * 0.80,
                    0.16F, 0.07F, 0.42F, 1.0F);
            previous = next;
        }
        cone(b, m, previous, previous.add(0.0, -0.1, -0.55), 0.15, 0.0,
                0.20F, 0.09F, 0.48F, 1.0F);

        // Small overlapping armored scales wrap the back and shoulders.
        for (int row = -2; row <= 2; row++) {
            double angle = row * 0.34;
            for (int col = 0; col < 8; col++) {
                double z = -1.02 + col * 0.30;
                double zFactor = Math.sqrt(Math.max(0.18, 1.0 - Math.pow(z / 1.42, 2.0)));
                double x = Math.sin(angle) * 0.78 * zFactor;
                double y = 0.12 + Math.cos(angle) * 0.61 * zFactor;
                float shade = ((row + col) & 1) == 0 ? 0.18F : 0.105F;
                ellipsoid(b, m, x, y, z, 0.135, 0.075, 0.175,
                        shade, 0.065F, 0.35F + shade * 0.8F, 1.0F);
            }
        }
        // Neck scale rows follow the articulated segments.
        for (int row = 0; row < 4; row++) {
            double z = 1.02 + row * 0.32;
            for (int side : new int[]{-1, 1}) {
                ellipsoid(b, m, side * 0.43, 0.33, z, 0.13, 0.115, 0.16,
                        0.22F, 0.105F, 0.53F, 1.0F);
            }
        }

        // A row of overlapping dorsal crystal plates and glowing spinal veins.
        for (int i = 0; i < 11; i++) {
            double z = -1.24 + i * 0.36;
            double y = 0.56 + (z > 1.0 ? 0.12 : 0.0);
            double scale = 0.25 - Math.max(0.0, z - 1.4) * 0.035;
            cone(b, m, new Vec3(0.0, y, z), new Vec3(0.0, y + 0.34, z - 0.05), scale, 0.02,
                    0.22F, 0.12F, 0.62F, 1.0F);
        }
        tube(b, m, new Vec3(0.0, 0.54, -1.2), new Vec3(0.0, 0.83, 2.3), 0.026,
                0.78F, 0.28F, 1.0F, 0.92F);
        for (int side : new int[]{-1, 1}) {
            tube(b, m, new Vec3(side * 0.62, 0.20, -0.85), new Vec3(side * 0.42, 0.43, 1.84), 0.025,
                    0.54F, 0.20F, 1.0F, 0.88F);
        }

        drawWing(b, m, -1, wingFold, stage, t);
        drawWing(b, m, 1, wingFold, stage, t);

        // A bright charge core appears inside the throat before the beam fires.
        if (stage == 2) {
            float charge = smooth(t / 60.0F);
            float pulse = 0.88F + 0.12F * (float) Math.sin(t * 0.5F);
            double radius = 0.12 + charge * 0.34 * pulse;
            ellipsoid(b, m, 0.0, 0.20 + neckLift, 3.34, radius, radius, radius * 0.85,
                    0.80F, 0.42F, 1.0F, 0.95F);
            ellipsoid(b, m, 0.0, 0.20 + neckLift, 3.37, radius * 0.48, radius * 0.48, radius * 0.48,
                    1.0F, 0.97F, 1.0F, 1.0F);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4.0 + t * 0.06;
                Vec3 p1 = new Vec3(Math.cos(a) * (0.55 + charge * 0.30), 0.20 + Math.sin(a) * (0.42 + charge * 0.2), 3.34);
                Vec3 p2 = new Vec3(Math.cos(a + 0.34) * (0.30 + charge * 0.18), 0.20 + Math.sin(a + 0.34) * (0.24 + charge * 0.18), 3.40);
                tube(b, m, p1, p2, 0.022, 0.88F, 0.33F, 1.0F, 0.95F);
            }
        }
    }

    private static void drawLeg(BufferBuilder b, Matrix4f m, int side, double z, double phase, int stage, float t) {
        double swing = stage == 1 ? Math.sin(t * 0.12 + phase) * 0.08 : 0.0;
        Vec3 hip = new Vec3(side * 0.60, -0.45, z);
        Vec3 knee = new Vec3(side * 0.76, -1.02 + swing, z + 0.12);
        Vec3 ankle = new Vec3(side * 0.76, -1.28 + swing, z + 0.38);
        tube(b, m, hip, knee, 0.31, 0.12F, 0.06F, 0.31F, 1.0F);
        ellipsoid(b, m, knee.x, knee.y, knee.z, 0.26, 0.28, 0.27, 0.17F, 0.08F, 0.43F, 1.0F);
        tube(b, m, knee, ankle, 0.19, 0.10F, 0.05F, 0.28F, 1.0F);
        ellipsoid(b, m, side * 0.77, -1.31 + swing, z + 0.53, 0.32, 0.13, 0.43,
                0.13F, 0.06F, 0.33F, 1.0F);
        for (int claw = -1; claw <= 1; claw++) {
            double x = side * 0.77 + claw * 0.18;
            cone(b, m, new Vec3(x, -1.34 + swing, z + 0.78), new Vec3(x + claw * 0.035, -1.38 + swing, z + 1.08),
                    0.09, 0.015, 0.68F, 0.47F, 0.94F, 1.0F);
        }
    }

    private static void drawWing(BufferBuilder b, Matrix4f m, int side, float fold, int stage, float t) {
        PoseStack wingPose = new PoseStack();
        wingPose.last().pose().set(m);
        wingPose.translate(side * 0.62, 0.52, -0.34);
        wingPose.mulPose(Axis.ZP.rotationDegrees(side * fold));
        Matrix4f wm = wingPose.last().pose();

        double s = side;
        Vec3 root = new Vec3(0.0, 0.0, 0.0);
        Vec3 inner = new Vec3(s * 1.85, 1.05, -0.25);
        Vec3 tip = new Vec3(s * 4.15, 1.10, -1.35);
        Vec3 outer = new Vec3(s * 3.60, -1.38, 1.24);
        Vec3 rear = new Vec3(s * 1.55, -0.86, 1.18);

        // Triangulated, double-sided 3D wing membrane.
        triangleDouble(b, wm, root, inner, rear, 0.14F, 0.055F, 0.34F, 0.76F);
        triangleDouble(b, wm, inner, tip, outer, 0.18F, 0.07F, 0.47F, 0.82F);
        triangleDouble(b, wm, inner, outer, rear, 0.10F, 0.035F, 0.26F, 0.78F);
        triangleDouble(b, wm, root, rear, new Vec3(s * 0.70, -0.38, 0.62), 0.12F, 0.04F, 0.28F, 0.78F);

        // Articulated finger bones and luminous membrane veins.
        tube(b, wm, root, inner, 0.14, 0.13F, 0.06F, 0.40F, 1.0F);
        tube(b, wm, inner, tip, 0.105, 0.16F, 0.08F, 0.48F, 1.0F);
        tube(b, wm, root, rear, 0.10, 0.15F, 0.07F, 0.40F, 1.0F);
        tube(b, wm, rear, outer, 0.085, 0.16F, 0.07F, 0.42F, 1.0F);
        tube(b, wm, inner, outer, 0.055, 0.65F, 0.23F, 0.94F, 0.94F);
        tube(b, wm, root, new Vec3(s * 2.65, -0.18, 0.34), 0.045, 0.62F, 0.19F, 0.88F, 0.92F);
        tube(b, wm, new Vec3(s * 2.65, -0.18, 0.34), outer, 0.04, 0.62F, 0.19F, 0.88F, 0.92F);
    }

    private static void drawGate(BufferBuilder b, Matrix4f m, float open, float t) {
        float scale = 0.25F + 0.75F * open;
        double z = -2.72;
        ellipsoid(b, m, 0.0, 0.15, z, 1.72 * scale, 2.63 * scale, 0.075,
                0.035F, 0.008F, 0.12F, 0.82F * open);
        ellipseTube(b, m, 0.0, 0.15, z - 0.03, 2.05 * scale, 2.95 * scale, 0.10,
                0.57F, 0.14F, 1.0F, 0.95F, t * 0.012);
        ellipseTube(b, m, 0.0, 0.15, z + 0.04, 1.72 * scale, 2.62 * scale, 0.055,
                0.88F, 0.55F, 1.0F, 0.92F, -t * 0.017);
        ellipseTube(b, m, 0.0, 0.15, z - 0.11, 2.25 * scale, 3.18 * scale, 0.035,
                0.35F, 0.08F, 0.9F, 0.74F, t * 0.022);

        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0 + t * 0.014;
            double innerX = Math.cos(a) * 1.45 * scale;
            double innerY = 0.15 + Math.sin(a) * 2.20 * scale;
            double outerX = Math.cos(a + 0.11) * (2.20 + 0.22 * Math.sin(t * 0.08 + i)) * scale;
            double outerY = 0.15 + Math.sin(a + 0.11) * (3.20 + 0.22 * Math.cos(t * 0.07 + i)) * scale;
            tube(b, m, new Vec3(innerX, innerY, z), new Vec3(outerX, outerY, z + 0.05), 0.035,
                    0.60F, 0.16F, 1.0F, 0.9F);
        }
    }

    private static void drawCharge(BufferBuilder b, Matrix4f m, float t) {
        float charge = smooth(t / 60.0F);
        double radius = 0.3 + charge * 1.2;
        double pulse = 1.0 + 0.055 * Math.sin(t * 0.6);
        ellipsoid(b, m, 0.0, 0.20, 3.52, radius * 0.52 * pulse, radius * 0.52 * pulse, radius * 0.82,
                0.75F, 0.31F, 1.0F, 0.24F + charge * 0.32F);
        ellipsoid(b, m, 0.0, 0.20, 3.56, radius * 0.22, radius * 0.22, radius * 0.34,
                0.96F, 0.82F, 1.0F, 0.92F);
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI * 2.0 / 9.0 + t * 0.09;
            Vec3 p1 = new Vec3(Math.cos(a) * radius * 1.20, 0.20 + Math.sin(a) * radius * 0.82, 3.20 + Math.sin(a * 2.0) * 0.13);
            Vec3 p2 = new Vec3(Math.cos(a + 0.38) * radius * 0.42, 0.20 + Math.sin(a + 0.38) * radius * 0.35, 3.52);
            tube(b, m, p1, p2, 0.025, 0.82F, 0.34F, 1.0F, 0.95F);
        }
    }

    private static void drawBeam(BufferBuilder b, Matrix4f m, float t) {
        float grow = smooth(t / 10.0F);
        float length = 2.5F + grow * 27.5F;
        double radius = 0.35 + Math.sin(Math.min(1.0F, t / 38.0F) * Math.PI) * 0.30;
        Vec3 start = new Vec3(0.0, 0.20, 3.55);
        Vec3 end = new Vec3(0.0, 0.20, 3.55 + length);
        tube(b, m, start, end, radius * 1.75, 0.30F, 0.07F, 0.82F, 0.16F);
        tube(b, m, start, end, radius, 0.72F, 0.32F, 1.0F, 0.48F);
        tube(b, m, start, end, radius * 0.40, 0.96F, 0.88F, 1.0F, 0.92F);

        // Twisting energy filaments give the beam visible depth and motion.
        for (int strand = 0; strand < 6; strand++) {
            Vec3 previous = start;
            for (int i = 1; i <= 16; i++) {
                double f = i / 16.0;
                double angle = f * 9.0 + t * 0.18 + strand * Math.PI / 3.0;
                double r = radius * (0.75 + 0.15 * Math.sin(t * 0.16 + strand));
                Vec3 next = new Vec3(Math.cos(angle) * r, 0.20 + Math.sin(angle) * r, 3.55 + length * f);
                tube(b, m, previous, next, 0.035, 0.76F, 0.38F, 1.0F, 0.85F);
                previous = next;
            }
        }
    }

    private static void drawImpact(BufferBuilder b, Matrix4f m, float t) {
        float p = Math.min(1.0F, t / 19.0F);
        double radius = 0.45 + p * 3.8;
        double z = 3.55 + 30.0;
        ellipsoid(b, m, 0.0, 0.20, z, radius * 0.86, radius * 0.86, radius * 0.62,
                0.70F, 0.22F, 1.0F, 0.18F);
        ellipsoid(b, m, 0.0, 0.20, z, radius * 0.36, radius * 0.36, radius * 0.30,
                0.96F, 0.83F, 1.0F, 0.75F * (1.0F - p * 0.35F));
        ellipseTube(b, m, 0.0, 0.20, z, radius * 1.25, radius * 1.25, 0.09,
                0.84F, 0.37F, 1.0F, 0.88F, t * 0.055);
        ellipseTube(b, m, 0.0, 0.20, z - 0.2, radius * 1.70, radius * 1.70, 0.045,
                0.47F, 0.12F, 0.96F, 0.72F, -t * 0.04);

        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0 + t * 0.012;
            double r1 = radius * 0.8;
            double r2 = radius * (1.55 + 0.25 * Math.sin(i * 2.3 + t * 0.07));
            Vec3 p1 = new Vec3(Math.cos(a) * r1, 0.20 + Math.sin(a) * r1, z);
            Vec3 p2 = new Vec3(Math.cos(a + 0.10) * r2, 0.20 + Math.sin(a + 0.10) * r2, z + 0.05);
            Vec3 p3 = new Vec3(Math.cos(a + 0.18) * r2 * 1.12, 0.20 + Math.sin(a + 0.18) * r2 * 1.12, z - 0.08);
            tube(b, m, p1, p2, 0.055, 0.70F, 0.32F, 1.0F, 0.85F);
            tube(b, m, p2, p3, 0.025, 0.88F, 0.65F, 1.0F, 0.72F);
        }
    }

    private static void drawDeparture(BufferBuilder b, Matrix4f m, float t) {
        float fade = 1.0F - smooth(t / 70.0F);
        if (fade <= 0.01F) return;
        ellipsoid(b, m, 0.0, 0.1, -2.7, 1.7 * fade, 2.6 * fade, 0.06,
                DARK_R, DARK_G, DARK_B, 0.48F * fade);
        ellipseTube(b, m, 0.0, 0.1, -2.75, 2.1 * fade, 2.95 * fade, 0.07,
                0.70F, 0.25F, 1.0F, 0.84F * fade, -t * 0.02);
        if (t < 40.0F) {
            ellipsoid(b, m, 0.0, 0.0, 0.0, 1.1 * fade, 0.75 * fade, 2.7 * fade,
                    0.12F, 0.06F, 0.32F, 0.25F * fade);
        }
    }

    private static float gateProgress(int stage, float t) {
        if (stage == 0) return smooth((t - 12.0F) / 78.0F);
        if (stage == 1 || stage == 2 || stage == 3 || stage == 4) return 1.0F;
        if (stage == 5) return 1.0F - smooth(t / 70.0F);
        return 0.0F;
    }

    private static void ellipsoid(BufferBuilder b, Matrix4f m, double cx, double cy, double cz,
                                  double rx, double ry, double rz,
                                  float cr, float cg, float cb, float alpha) {
        int latitudes = 10;
        int longitudes = 18;
        for (int lat = 0; lat < latitudes; lat++) {
            double p1 = -Math.PI / 2.0 + Math.PI * lat / latitudes;
            double p2 = -Math.PI / 2.0 + Math.PI * (lat + 1) / latitudes;
            for (int lon = 0; lon < longitudes; lon++) {
                double a1 = Math.PI * 2.0 * lon / longitudes;
                double a2 = Math.PI * 2.0 * (lon + 1) / longitudes;
                Vec3 v1 = spherePoint(cx, cy, cz, rx, ry, rz, p1, a1);
                Vec3 v2 = spherePoint(cx, cy, cz, rx, ry, rz, p2, a1);
                Vec3 v3 = spherePoint(cx, cy, cz, rx, ry, rz, p2, a2);
                Vec3 v4 = spherePoint(cx, cy, cz, rx, ry, rz, p1, a2);
                triangle(b, m, v1, v2, v3, cr, cg, cb, alpha);
                triangle(b, m, v1, v3, v4, cr, cg, cb, alpha);
            }
        }
    }

    private static Vec3 spherePoint(double cx, double cy, double cz, double rx, double ry, double rz,
                                    double latitude, double longitude) {
        double ring = Math.cos(latitude);
        return new Vec3(cx + Math.cos(longitude) * ring * rx,
                cy + Math.sin(latitude) * ry,
                cz + Math.sin(longitude) * ring * rz);
    }

    private static void tube(BufferBuilder b, Matrix4f m, Vec3 start, Vec3 end, double radius,
                             float cr, float cg, float cb, float alpha) {
        Vec3 axis = end.subtract(start);
        double length = axis.length();
        if (length < 0.0001 || radius <= 0.0) return;
        axis = axis.scale(1.0 / length);
        Vec3 reference = Math.abs(axis.y) < 0.88 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 u = axis.cross(reference).normalize();
        Vec3 v = axis.cross(u).normalize();
        int segments = 7;
        for (int i = 0; i < segments; i++) {
            double a1 = i * Math.PI * 2.0 / segments;
            double a2 = (i + 1) * Math.PI * 2.0 / segments;
            Vec3 p1 = start.add(u.scale(Math.cos(a1) * radius)).add(v.scale(Math.sin(a1) * radius));
            Vec3 p2 = start.add(u.scale(Math.cos(a2) * radius)).add(v.scale(Math.sin(a2) * radius));
            Vec3 p3 = end.add(u.scale(Math.cos(a2) * radius)).add(v.scale(Math.sin(a2) * radius));
            Vec3 p4 = end.add(u.scale(Math.cos(a1) * radius)).add(v.scale(Math.sin(a1) * radius));
            triangle(b, m, p1, p2, p3, cr, cg, cb, alpha);
            triangle(b, m, p1, p3, p4, cr, cg, cb, alpha);
        }
    }

    private static void cone(BufferBuilder b, Matrix4f m, Vec3 base, Vec3 tip, double baseRadius, double tipRadius,
                             float cr, float cg, float cb, float alpha) {
        Vec3 axis = tip.subtract(base);
        if (axis.lengthSqr() < 0.0001) return;
        axis = axis.normalize();
        Vec3 reference = Math.abs(axis.y) < 0.88 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 u = axis.cross(reference).normalize();
        Vec3 v = axis.cross(u).normalize();
        int segments = 9;
        for (int i = 0; i < segments; i++) {
            double a1 = i * Math.PI * 2.0 / segments;
            double a2 = (i + 1) * Math.PI * 2.0 / segments;
            Vec3 p1 = base.add(u.scale(Math.cos(a1) * baseRadius)).add(v.scale(Math.sin(a1) * baseRadius));
            Vec3 p2 = base.add(u.scale(Math.cos(a2) * baseRadius)).add(v.scale(Math.sin(a2) * baseRadius));
            Vec3 p3 = tip.add(u.scale(Math.cos(a2) * tipRadius)).add(v.scale(Math.sin(a2) * tipRadius));
            Vec3 p4 = tip.add(u.scale(Math.cos(a1) * tipRadius)).add(v.scale(Math.sin(a1) * tipRadius));
            triangle(b, m, p1, p2, p3, cr, cg, cb, alpha);
            triangle(b, m, p1, p3, p4, cr, cg, cb, alpha);
        }
    }

    private static void ellipseTube(BufferBuilder b, Matrix4f m, double cx, double cy, double cz,
                                    double rx, double ry, double thickness, float cr, float cg, float cb,
                                    float alpha, double rotation) {
        int segments = 58;
        Vec3 previous = new Vec3(cx + Math.cos(rotation) * rx, cy + Math.sin(rotation) * ry, cz);
        for (int i = 1; i <= segments; i++) {
            double a = rotation + Math.PI * 2.0 * i / segments;
            Vec3 next = new Vec3(cx + Math.cos(a) * rx, cy + Math.sin(a) * ry, cz);
            tube(b, m, previous, next, thickness, cr, cg, cb, alpha);
            previous = next;
        }
    }

    private static void triangleDouble(BufferBuilder b, Matrix4f m, Vec3 a, Vec3 c, Vec3 d,
                                       float r, float g, float blue, float alpha) {
        triangle(b, m, a, c, d, r, g, blue, alpha);
    }

    private static void triangle(BufferBuilder b, Matrix4f m, Vec3 a, Vec3 c, Vec3 d,
                                 float r, float g, float blue, float alpha) {
        vertex(b, m, a, r, g, blue, alpha);
        vertex(b, m, c, r, g, blue, alpha);
        vertex(b, m, d, r, g, blue, alpha);
    }

    private static void vertex(BufferBuilder b, Matrix4f m, Vec3 p, float r, float g, float blue, float alpha) {
        b.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(r, g, blue, alpha).endVertex();
    }

    private static float smooth(float v) {
        float t = Math.max(0.0F, Math.min(1.0F, v));
        return t * t * (3.0F - 2.0F * t);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * Math.max(0.0F, Math.min(1.0F, t));
    }

    private CinematicRenderer() {}
}
