package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * Procedural, multipart 3D dragon and Celestial Judgment effects.
 * Uses Minecraft's position/color pipeline as a shader-independent fallback;
 * geometry is volumetric and is not a billboard or a flat dragon image.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CinematicRenderer {
    private static final float DARK_R = 0.055F;
    private static final float DARK_G = 0.025F;
    private static final float DARK_B = 0.16F;

    @SubscribeEvent
    public static void renderWorld(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var effects = CinematicVfx.effects();
        var meteors = MeteorVfx.active();
        if (effects.isEmpty() && meteors.isEmpty()) return;

        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
        // Keep the local owner at full detail and use a lightweight mesh LOD for remote scenes.
        // The nearest two remote scenes remain visible so multiplayer spectators still see the attack.
        List<CinematicVfx.Effect> visibleEffects = new ArrayList<>();
        for (CinematicVfx.Effect fx : effects.values()) {
            Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
            if (cameraPos.distanceToSqr(origin) <= 72.0 * 72.0) visibleEffects.add(fx);
        }
        int localPlayerId = Minecraft.getInstance().player == null
                ? Integer.MIN_VALUE : Minecraft.getInstance().player.getId();
        visibleEffects.sort(Comparator
                .comparing((CinematicVfx.Effect fx) -> fx.entityId != localPlayerId)
                .thenComparingDouble(fx -> cameraPos.distanceToSqr(new Vec3(fx.x, fx.y, fx.z))));
        if (visibleEffects.size() > 3) visibleEffects = new ArrayList<>(visibleEffects.subList(0, 3));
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
        for (CinematicVfx.Effect fx : visibleEffects) {
            Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
            double distanceSq = cameraPos.distanceToSqr(origin);
            boolean reducedDetail = fx.entityId != localPlayerId || distanceSq > 40.0 * 40.0;
            double yaw = Math.toRadians(fx.yaw);
            Vec3 forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
            Vec3 dragonRoot = origin.subtract(forward.scale(8.5)).add(0.0, 2.55, 0.0);

            pose.pushPose();
            pose.translate(dragonRoot.x - cameraPos.x, dragonRoot.y - cameraPos.y, dragonRoot.z - cameraPos.z);
            pose.mulPose(Axis.YP.rotationDegrees(-fx.yaw));
            Matrix4f matrix = pose.last().pose();

            float t = fx.stageAgeTicks();
            float gateOpen = gateProgress(fx.stage, t);
            if (gateOpen > 0.015F) drawGate(buffer, matrix, gateOpen, t);
            if (fx.stage == 0 || (fx.stage == 1 && t < 18.0F)) {
                pose.pushPose();
                pose.translate(0.0, -2.48, 8.5);
                float sigilFade = fx.stage == 0 ? smooth(t / 34.0F) : 1.0F - smooth(t / 18.0F);
                drawAwakeningSigil(buffer, pose.last().pose(), t, sigilFade);
                pose.popPose();
            }

            if (fx.stage >= 1) {
                float emergence = fx.stage == 1 ? smooth(t / 30.0F) : 1.0F;
                pose.pushPose();
                pose.translate(0.0, -1.1 * (1.0F - emergence), -0.35 * (1.0F - emergence));
                if (!DragonMesh.draw(buffer, pose, fx.stage, t, reducedDetail)) {
                    drawDragon(buffer, pose, fx.stage, t, emergence);
                }
                pose.popPose();
            }

            if (fx.stage == 2) drawCharge(buffer, matrix, t);
            if (fx.stage == 3) drawBeam(buffer, matrix, t);
            if (fx.stage == 4) drawImpact(buffer, matrix, t);
            if (fx.stage == 5) drawDeparture(buffer, matrix, t);
            pose.popPose();
        }

        // Meteor meshes are rendered independently, so Meteor Rain works even without an active Ultimate.
        for (MeteorVfx.Meteor meteor : meteors) {
            Vec3 target = meteor.target();
            if (cameraPos.distanceToSqr(target) > 112.0 * 112.0) continue;
            if (meteor.impacted()) {
                drawMeteorImpact(buffer, cameraPos, meteor);
            } else {
                float age = meteor.fallAgeTicks();
                if (age >= 0.0F && age <= 25.0F) drawMeteor(buffer, cameraPos, meteor, age);
            }
        }

        BufferUploader.drawWithShader(buffer.end());
        } finally {
            // Restore shared renderer state even if a malformed effect fails during drawing.
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
        }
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

        // Layered ventral armor: overlapping scutes make the torso read as a plated creature.
        for (int i = 0; i < 8; i++) {
            double z = -0.94 + i * 0.31;
            double width = 0.48 - Math.max(0.0, Math.abs(z) - 0.65) * 0.09;
            ellipsoid(b, m, 0.0, -0.585 + 0.035 * Math.cos(i * 0.8), z,
                    width, 0.115, 0.235, 0.19F, 0.105F, 0.43F, 0.98F);
            tube(b, m, new Vec3(-width * 0.78, -0.56, z - 0.13),
                    new Vec3(width * 0.78, -0.56, z - 0.13), 0.018,
                    0.48F, 0.23F, 0.82F, 0.78F);
        }
        // Shoulder and hip plates create a stronger, more readable silhouette at a distance.
        for (int side : new int[]{-1, 1}) {
            ellipsoid(b, m, side * 0.72, 0.18, 0.76, 0.40, 0.48, 0.67,
                    0.075F, 0.035F, 0.24F, 1.0F);
            ellipsoid(b, m, side * 0.66, 0.13, -0.82, 0.36, 0.40, 0.54,
                    0.09F, 0.045F, 0.30F, 1.0F);
            for (int plate = 0; plate < 3; plate++) {
                double z = 0.35 - plate * 0.43;
                cone(b, m, new Vec3(side * 0.91, 0.42, z),
                        new Vec3(side * 1.20, 0.58, z - 0.17), 0.16, 0.015,
                        0.20F, 0.095F, 0.48F, 0.96F);
            }
        }

        // Neck is built from separate articulated segments, not a single blob.
        for (int i = 0; i < 5; i++) {
            float f = i / 4.0F;
            double z = 0.78 + f * 1.45;
            double y = 0.12 + f * (0.32 + neckLift);
            double radius = 0.53 - f * 0.13;
            ellipsoid(b, m, 0.0, y, z, radius, radius * 0.91, 0.43,
                    0.13F + f * 0.12F, 0.07F + f * 0.07F, 0.34F + f * 0.28F, 1.0F);
            ellipsoid(b, m, 0.0, y + radius * 0.56, z, radius * 0.40, 0.09, 0.31,
                    0.45F, 0.20F, 0.82F, 0.98F);
        }

        // Skull, cheek plates, muzzle and a separate moving jaw.
        ellipsoid(b, m, 0.0, 0.40 + neckLift, 2.22, 0.67, 0.58, 0.78, 0.12F, 0.07F, 0.34F, 1.0F);
        ellipsoid(b, m, 0.0, 0.13 + neckLift, 2.77, 0.49, 0.30, 0.67, 0.18F, 0.09F, 0.48F, 1.0F);
        ellipsoid(b, m, 0.0, -0.02 - jawOpen * 0.46F + neckLift, 2.65, 0.43, 0.15, 0.60,
                0.055F, 0.025F, 0.17F, 1.0F);
        ellipsoid(b, m, 0.0, 0.29 + neckLift, 3.14, 0.37, 0.22, 0.42, 0.075F, 0.04F, 0.23F, 1.0F);
        // Jaw hinge, cheek shields and muzzle ridges add a more defined skull profile.
        for (int side : new int[]{-1, 1}) {
            ellipsoid(b, m, side * 0.43, 0.13 + neckLift, 2.34, 0.25, 0.29, 0.38,
                    0.20F, 0.085F, 0.48F, 1.0F);
            ellipsoid(b, m, side * 0.28, 0.20 + neckLift, 3.02, 0.13, 0.085, 0.25,
                    0.43F, 0.20F, 0.78F, 0.92F);
            ellipsoid(b, m, side * 0.31, 0.08 + neckLift, 3.08, 0.055, 0.045, 0.07,
                    0.015F, 0.008F, 0.045F, 1.0F);
            // Multiple teeth along the lower jaw, not just the two large fangs.
            for (int tooth = 0; tooth < 3; tooth++) {
                double x = side * (0.13 + tooth * 0.105);
                double z = 2.82 + tooth * 0.15;
                cone(b, m, new Vec3(x, -0.035 - jawOpen * 0.45, z),
                        new Vec3(x, -0.19 - jawOpen, z + 0.055), 0.045, 0.005,
                        0.78F, 0.72F, 1.0F, 1.0F);
            }
        }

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

        // Crown ridges and small rear spines frame the horns and catch the violet glow.
        for (int side : new int[]{-1, 1}) {
            tube(b, m, new Vec3(side * 0.18, 0.80 + neckLift, 2.10),
                    new Vec3(side * 0.50, 0.92 + neckLift, 1.78), 0.075,
                    0.30F, 0.13F, 0.62F, 1.0F);
            cone(b, m, new Vec3(side * 0.56, 0.49 + neckLift, 1.91),
                    new Vec3(side * 0.76, 0.86 + neckLift, 1.47), 0.14, 0.0,
                    0.13F, 0.055F, 0.36F, 1.0F);
            tube(b, m, new Vec3(side * 0.16, 0.56 + neckLift, 2.84),
                    new Vec3(side * 0.33, 0.60 + neckLift, 3.18), 0.025,
                    0.75F, 0.34F, 1.0F, 0.86F);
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

        // Fine scale bands continue across the tail and flanks for a continuous armored surface.
        for (int segment = 0; segment < 6; segment++) {
            double f = (segment + 1) / 7.0;
            double z = -1.25 - f * 3.15;
            double radius = 0.34 * (1.0 - f) + 0.07;
            for (int side : new int[]{-1, 1}) {
                ellipsoid(b, m, side * radius * 0.68, -0.15 - f * 0.22, z,
                        radius * 0.38, radius * 0.44, 0.13,
                        0.19F, 0.075F, 0.42F, 0.96F);
            }
            cone(b, m, new Vec3(0.0, 0.08 - f * 0.25, z),
                    new Vec3(0.0, 0.34 - f * 0.25, z - 0.13),
                    0.095 * (1.0 - f * 0.65), 0.005,
                    0.23F, 0.10F, 0.58F, 0.98F);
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
            tube(b, m, new Vec3(side * 0.60, 0.22, 0.32), new Vec3(side * 0.95, 0.56, 0.95), 0.021,
                    0.78F, 0.35F, 1.0F, 0.83F);
            tube(b, m, new Vec3(side * 0.95, 0.56, 0.95), new Vec3(side * 0.70, 0.60, 1.48), 0.018,
                    0.66F, 0.23F, 1.0F, 0.82F);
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
        ellipsoid(b, m, side * 0.77, -1.31 + swing, z + 0.53, 0.36, 0.15, 0.46,
                0.13F, 0.06F, 0.33F, 1.0F);
        // Four individually articulated toes with dark knuckles and hooked crystal claws.
        for (int digit = 0; digit < 4; digit++) {
            double toeOffset = (digit - 1.5) * 0.16;
            double x = side * 0.77 + toeOffset;
            ellipsoid(b, m, x, -1.30 + swing, z + 0.72, 0.085, 0.075, 0.19,
                    0.10F, 0.045F, 0.27F, 1.0F);
            Vec3 toeBase = new Vec3(x, -1.34 + swing, z + 0.78);
            Vec3 toeTip = new Vec3(x + toeOffset * 0.10, -1.40 + swing, z + 1.11 - Math.abs(toeOffset) * 0.10);
            tube(b, m, toeBase, toeTip, 0.055, 0.20F, 0.085F, 0.42F, 1.0F);
            cone(b, m, toeTip, toeTip.add(0.0, -0.04, 0.20),
                    0.075, 0.004, 0.72F, 0.56F, 1.0F, 1.0F);
        }
        // Rear dewclaw gives the fore- and hind-feet a more animal-like silhouette.
        cone(b, m, new Vec3(side * 0.66, -1.15 + swing, z + 0.24),
                new Vec3(side * 0.78, -1.08 + swing, z - 0.02), 0.085, 0.005,
                0.38F, 0.20F, 0.70F, 1.0F);
    }

    private static void drawWing(BufferBuilder b, Matrix4f m, int side, float fold, int stage, float t) {
        PoseStack wingPose = new PoseStack();
        wingPose.last().pose().set(m);
        wingPose.translate(side * 0.64, 0.58, -0.38);
        float flap = (float) Math.sin(t * (stage == 1 ? 0.17F : 0.115F) + (side < 0 ? 0.0F : Math.PI))
                * (stage == 1 ? 4.8F : stage == 2 ? 3.4F : 2.2F);
        wingPose.mulPose(Axis.ZP.rotationDegrees(side * (fold + flap)));
        Matrix4f wm = wingPose.last().pose();

        double s = side;
        Vec3 root = new Vec3(0.0, 0.0, 0.0);
        Vec3 shoulder = new Vec3(s * 0.92, 0.34, -0.10);
        Vec3 elbow = new Vec3(s * 1.92, 0.96, -0.42);
        Vec3 wrist = new Vec3(s * 2.88, 1.06, -0.96);
        Vec3 outerTip = new Vec3(s * 4.55, 1.38, -1.82);
        Vec3 outerRear = new Vec3(s * 4.02, -1.46, 1.08);
        Vec3 midRear = new Vec3(s * 2.84, -1.26, 1.52);
        Vec3 innerRear = new Vec3(s * 1.34, -0.75, 1.33);
        Vec3 innerWeb = new Vec3(s * 1.25, 0.03, 0.72);

        // Sculpted membrane panels with a darker outer edge and translucent violet inner surfaces.
        triangleDouble(b, wm, root, shoulder, innerWeb, 0.13F, 0.045F, 0.32F, 0.82F);
        triangleDouble(b, wm, shoulder, elbow, innerWeb, 0.16F, 0.06F, 0.42F, 0.84F);
        triangleDouble(b, wm, elbow, wrist, innerRear, 0.12F, 0.035F, 0.31F, 0.84F);
        triangleDouble(b, wm, wrist, outerTip, outerRear, 0.18F, 0.07F, 0.48F, 0.88F);
        triangleDouble(b, wm, wrist, outerRear, midRear, 0.12F, 0.04F, 0.30F, 0.84F);
        triangleDouble(b, wm, wrist, midRear, innerRear, 0.15F, 0.055F, 0.38F, 0.86F);
        triangleDouble(b, wm, elbow, innerRear, innerWeb, 0.10F, 0.03F, 0.25F, 0.80F);
        triangleDouble(b, wm, root, innerWeb, innerRear, 0.11F, 0.035F, 0.28F, 0.80F);

        // Thick shoulder joint, elbow and wrist provide actual volume beneath the membrane.
        ellipsoid(b, wm, shoulder.x, shoulder.y, shoulder.z, 0.29, 0.24, 0.31,
                0.10F, 0.045F, 0.28F, 1.0F);
        ellipsoid(b, wm, elbow.x, elbow.y, elbow.z, 0.19, 0.18, 0.22,
                0.14F, 0.06F, 0.38F, 1.0F);
        ellipsoid(b, wm, wrist.x, wrist.y, wrist.z, 0.16, 0.15, 0.18,
                0.18F, 0.075F, 0.48F, 1.0F);

        // Main wing bones and four long fingers, segmented at their joints.
        tube(b, wm, root, shoulder, 0.19, 0.13F, 0.055F, 0.38F, 1.0F);
        tube(b, wm, shoulder, elbow, 0.145, 0.15F, 0.065F, 0.43F, 1.0F);
        tube(b, wm, elbow, wrist, 0.115, 0.16F, 0.075F, 0.50F, 1.0F);
        tube(b, wm, wrist, outerTip, 0.095, 0.18F, 0.08F, 0.54F, 1.0F);
        tube(b, wm, root, innerRear, 0.105, 0.13F, 0.05F, 0.34F, 1.0F);
        tube(b, wm, innerRear, midRear, 0.085, 0.15F, 0.065F, 0.40F, 1.0F);
        tube(b, wm, midRear, outerRear, 0.075, 0.16F, 0.07F, 0.45F, 1.0F);
        tube(b, wm, wrist, midRear, 0.075, 0.16F, 0.07F, 0.45F, 1.0F);
        tube(b, wm, elbow, innerRear, 0.065, 0.17F, 0.075F, 0.48F, 1.0F);

        // Raised, glowing membrane veins follow the anatomical finger bones.
        tube(b, wm, shoulder, new Vec3(s * 1.55, -0.05, 0.48), 0.030,
                0.62F, 0.22F, 0.98F, 0.92F);
        tube(b, wm, elbow, new Vec3(s * 2.40, -0.34, 0.88), 0.028,
                0.66F, 0.24F, 1.0F, 0.94F);
        tube(b, wm, wrist, new Vec3(s * 3.53, -0.48, 0.72), 0.026,
                0.62F, 0.20F, 0.98F, 0.90F);
        tube(b, wm, new Vec3(s * 2.40, -0.34, 0.88), midRear, 0.022,
                0.55F, 0.18F, 0.92F, 0.86F);
        tube(b, wm, new Vec3(s * 3.53, -0.48, 0.72), outerRear, 0.022,
                0.60F, 0.20F, 1.0F, 0.90F);

        // Tiny hooked tips finish the three outer wing fingers.
        cone(b, wm, outerTip, outerTip.add(s * 0.22, 0.15, -0.18), 0.105, 0.004,
                0.28F, 0.13F, 0.58F, 1.0F);
        cone(b, wm, outerRear, outerRear.add(s * 0.20, -0.16, 0.14), 0.085, 0.003,
                0.24F, 0.10F, 0.50F, 1.0F);
        cone(b, wm, innerRear, innerRear.add(s * 0.05, -0.18, 0.15), 0.07, 0.002,
                0.22F, 0.09F, 0.46F, 1.0F);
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

    private static void drawAwakeningSigil(BufferBuilder b, Matrix4f m, float t, float fade) {
        if (fade <= 0.01F) return;
        double radius = 1.2 + smooth(t / 42.0F) * 4.9;
        horizontalRing(b, m, 0.0, 0.0, 0.0, radius, radius, 0.065,
                0.63F, 0.18F, 1.0F, 0.86F * fade, t * 0.012, 48);
        horizontalRing(b, m, 0.0, 0.025, 0.0, radius * 0.78, radius * 0.78, 0.035,
                0.95F, 0.72F, 1.0F, 0.72F * fade, -t * 0.018, 40);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0 + t * 0.006;
            double inner = radius * 0.60;
            double outer = radius * (0.91 + 0.06 * Math.sin(t * 0.09 + i));
            Vec3 from = new Vec3(Math.cos(a) * inner, 0.035, Math.sin(a) * inner);
            Vec3 to = new Vec3(Math.cos(a + 0.035) * outer, 0.05, Math.sin(a + 0.035) * outer);
            tube(b, m, from, to, 0.035, 0.70F, 0.26F, 1.0F, 0.84F * fade);
        }
        ellipsoid(b, m, 0.0, 0.08, 0.0, 0.42, 0.12, 0.42,
                0.72F, 0.34F, 1.0F, 0.45F * fade);
    }

    private static void drawCharge(BufferBuilder b, Matrix4f m, float t) {
        float charge = smooth(t / 60.0F);
        double radius = 0.34 + charge * 1.35;
        double pulse = 1.0 + 0.07 * Math.sin(t * 0.58);
        Vec3 core = new Vec3(0.0, 0.78, 3.44);

        // Three nested cores: a diffuse violet shell, bright plasma and a white-hot center.
        ellipsoid(b, m, core.x, core.y, core.z,
                radius * 0.76 * pulse, radius * 0.72 * pulse, radius * 0.93,
                0.57F, 0.17F, 1.0F, 0.20F + charge * 0.34F);
        ellipsoid(b, m, core.x, core.y, core.z + 0.025,
                radius * 0.43, radius * 0.43, radius * 0.60,
                0.86F, 0.52F, 1.0F, 0.52F + charge * 0.25F);
        ellipsoid(b, m, core.x, core.y, core.z + 0.055,
                radius * 0.19, radius * 0.19, radius * 0.30,
                1.0F, 0.96F, 1.0F, 0.98F);

        // Orbiting energy rings precess around the dragon's muzzle in different planes.
        ellipseTube(b, m, core.x, core.y, core.z, radius * 1.08, radius * 0.82, 0.045,
                0.77F, 0.34F, 1.0F, 0.88F, t * 0.075);
        ellipseTube(b, m, core.x, core.y, core.z + 0.06, radius * 0.82, radius * 1.12, 0.032,
                0.95F, 0.68F, 1.0F, 0.76F, -t * 0.061);

        // Twelve small plasma nodes orbit and stream inward as the charge peaks.
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI * 2.0 / 12.0 + t * 0.105;
            double orbit = radius * (1.48 - 0.36 * charge);
            Vec3 node = new Vec3(Math.cos(a) * orbit,
                    core.y + Math.sin(a) * orbit * 0.78,
                    core.z + Math.sin(a * 2.0 + t * 0.04) * 0.28);
            ellipsoid(b, m, node.x, node.y, node.z, 0.075 + charge * 0.055,
                    0.075 + charge * 0.055, 0.11 + charge * 0.06,
                    0.78F, 0.35F, 1.0F, 0.80F);
            Vec3 inward = core.add(node.subtract(core).scale(0.40 - charge * 0.12));
            tube(b, m, node, inward, 0.018 + charge * 0.012,
                    0.83F, 0.45F, 1.0F, 0.72F);
        }

        // Uneven electrical forks keep the charge from looking like a static orb.
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI * 2.0 / 10.0 + t * 0.13;
            double r1 = radius * (0.72 + 0.12 * Math.sin(t * 0.19 + i));
            double r2 = radius * (1.25 + 0.18 * Math.cos(t * 0.14 + i * 1.7));
            Vec3 p1 = new Vec3(Math.cos(a) * r1, core.y + Math.sin(a) * r1 * 0.78, core.z);
            Vec3 p2 = new Vec3(Math.cos(a + 0.13) * r2, core.y + Math.sin(a + 0.13) * r2 * 0.9, core.z + 0.12);
            Vec3 p3 = new Vec3(Math.cos(a + 0.24) * r1 * 0.54, core.y + Math.sin(a + 0.24) * r1 * 0.45, core.z + 0.24);
            tube(b, m, p1, p2, 0.026, 0.91F, 0.55F, 1.0F, 0.90F);
            tube(b, m, p2, p3, 0.018, 1.0F, 0.88F, 1.0F, 0.86F);
        }
    }

    private static void drawBeam(BufferBuilder b, Matrix4f m, float t) {
        final double beamLength = 36.0;
        float grow = smooth(t / 8.0F);
        float fadeOut = 1.0F - smooth((t - 38.0F) / 6.0F);
        float visibility = smooth(t / 2.5F) * fadeOut;
        double length = 2.0 + grow * (beamLength - 2.0);
        double pulse = 0.94 + 0.06 * Math.sin(t * 0.78);
        double radius = (0.90 + 0.25 * Math.sin(Math.min(1.0F, t / 44.0F) * Math.PI)) * pulse;
        Vec3 start = new Vec3(0.0, 0.78, 3.44);
        Vec3 end = new Vec3(0.0, 0.78, 3.44 + length);

        // A tapered, layered beam: broad dark-violet halo, plasma casing and white core.
        taperedTube(b, m, start, end, radius * 0.65, radius * 5.75,
                0.24F, 0.035F, 0.68F, 0.18F * visibility);
        taperedTube(b, m, start, end, radius * 0.43, radius * 4.05,
                0.57F, 0.15F, 1.0F, 0.34F * visibility);
        taperedTube(b, m, start, end, radius * 0.23, radius * 2.35,
                0.84F, 0.57F, 1.0F, 0.68F * visibility);
        taperedTube(b, m, start, end, radius * 0.075, radius * 0.72,
                1.0F, 0.97F, 1.0F, 0.98F * visibility);

        // Four rotating filaments form a visible corkscrew inside the beam.
        for (int strand = 0; strand < 4; strand++) {
            Vec3 previous = start;
            for (int i = 1; i <= 22; i++) {
                double f = i / 22.0;
                double angle = f * 13.0 + t * 0.23 + strand * Math.PI * 0.5;
                double r = radius * (0.52 + f * 0.88) * (0.88 + 0.12 * Math.sin(t * 0.15 + strand));
                Vec3 next = new Vec3(Math.cos(angle) * r, 0.78 + Math.sin(angle) * r,
                        3.44 + length * f);
                tube(b, m, previous, next, 0.048, 0.82F, 0.43F, 1.0F, 0.86F * visibility);
                previous = next;
            }
        }

        // Pulsing transverse hoops travel toward the impact point.
        for (int ring = 0; ring < 5; ring++) {
            double f = (ring + 1) / 6.0;
            double z = 3.44 + length * f;
            double r = radius * (0.82 + f * 3.45) * (1.0 + 0.10 * Math.sin(t * 0.22 + ring));
            ellipseTube(b, m, 0.0, 0.78, z, r, r, 0.050,
                    0.84F, 0.48F, 1.0F, 0.76F * visibility, t * 0.10 + ring * 0.45);
        }

        // White-violet muzzle flash and a charged impact lens at the far end.
        ellipsoid(b, m, 0.0, 0.78, 3.48, radius * 0.62, radius * 0.62, radius * 0.42,
                1.0F, 0.86F, 1.0F, 0.70F * visibility);
        ellipsoid(b, m, 0.0, 0.78, 3.44 + length, radius * 2.2, radius * 2.2, 0.75,
                0.78F, 0.35F, 1.0F, 0.28F * visibility);
    }

    private static void drawImpact(BufferBuilder b, Matrix4f m, float t) {
        // Three timed visual beats: first strike (0-8), major detonation (8-23),
        // then the broad ground shockwave (23-52). All fade out by tick 62.
        float firstProgress = smooth(Math.min(1.0F, t / 8.0F));
        float firstFade = 1.0F - smooth(Math.max(0.0F, (t - 5.0F) / 9.0F));
        float majorProgress = smooth(Math.min(1.0F, Math.max(0.0F, (t - 8.0F) / 19.0F)));
        float majorFade = 1.0F - smooth(Math.max(0.0F, (t - 27.0F) / 16.0F));
        float waveProgress = smooth(Math.min(1.0F, Math.max(0.0F, (t - 23.0F) / 29.0F)));
        float waveFade = 1.0F - smooth(Math.max(0.0F, (t - 47.0F) / 15.0F));
        double z = 3.44 + 36.0;
        double y = 0.78;

        // Beat 1: short, intense white-violet impact flash.
        if (firstFade > 0.01F) {
            double firstRadius = 0.75 + firstProgress * 5.2;
            ellipsoid(b, m, 0.0, y, z, firstRadius * 0.78, firstRadius * 0.78,
                    firstRadius * 0.70, 0.94F, 0.68F, 1.0F, 0.40F * firstFade);
            ellipsoid(b, m, 0.0, y, z, firstRadius * 0.30, firstRadius * 0.30,
                    firstRadius * 0.28, 1.0F, 0.97F, 1.0F, 0.88F * firstFade);
            ellipseTube(b, m, 0.0, y, z, firstRadius * 1.12, firstRadius * 1.12,
                    0.14, 0.98F, 0.70F, 1.0F, 0.95F * firstFade, t * 0.11);
        }

        // Beat 2: the main cosmic detonation expands in layered shells.
        if (majorFade > 0.01F) {
            double radius = 1.1 + majorProgress * 14.2;
            ellipsoid(b, m, 0.0, y, z, radius * 0.95, radius * 0.95, radius * 0.78,
                    0.48F, 0.075F, 0.98F, 0.20F * majorFade);
            ellipsoid(b, m, 0.0, y, z, radius * 0.61, radius * 0.61, radius * 0.58,
                    0.82F, 0.30F, 1.0F, 0.34F * majorFade);
            ellipsoid(b, m, 0.0, y, z, radius * 0.25, radius * 0.25, radius * 0.31,
                    1.0F, 0.94F, 1.0F, 0.78F * majorFade);
            ellipseTube(b, m, 0.0, y, z, radius * 1.18, radius * 1.18, 0.13,
                    0.93F, 0.42F, 1.0F, 0.88F * majorFade, t * 0.06);
            ellipseTube(b, m, 0.0, y, z - 0.30, radius * 1.58, radius * 1.58, 0.085,
                    0.58F, 0.15F, 1.0F, 0.68F * majorFade, -t * 0.047);

            // Radial energy lances accent the detonation without spawning vanilla particles.
            for (int i = 0; i < 20; i++) {
                double a = i * Math.PI * 2.0 / 20.0 + t * 0.018;
                double inner = radius * (0.35 + 0.08 * Math.sin(i * 1.7));
                double outer = radius * (1.10 + 0.18 * Math.sin(i * 2.31 + t * 0.035));
                Vec3 p1 = new Vec3(Math.cos(a) * inner, y + Math.sin(a) * inner, z);
                Vec3 p2 = new Vec3(Math.cos(a + 0.04) * outer, y + Math.sin(a + 0.04) * outer, z + 0.08);
                tube(b, m, p1, p2, 0.052, 0.77F, 0.34F, 1.0F, 0.78F * majorFade);
            }
        }

        // Beat 3: ground-level shockwave runs outward, followed by branching reality cracks.
        if (waveFade > 0.01F) {
            double groundRadius = 1.0 + waveProgress * 20.0;
            horizontalRing(b, m, 0.0, -2.42, z, groundRadius, groundRadius * 0.84, 0.13,
                    0.92F, 0.42F, 1.0F, 0.94F * waveFade, t * 0.033, 64);
            horizontalRing(b, m, 0.0, -2.38, z, groundRadius * 0.70, groundRadius * 0.58, 0.075,
                    0.66F, 0.22F, 1.0F, 0.72F * waveFade, -t * 0.041, 56);
            horizontalRing(b, m, 0.0, -2.34, z, groundRadius * 1.08, groundRadius * 0.94, 0.045,
                    1.0F, 0.83F, 1.0F, 0.61F * waveFade, t * 0.022, 64);

            for (int i = 0; i < 32; i++) {
                double a = i * Math.PI * 2.0 / 32.0 + 0.035 * Math.sin(t * 0.045 + i);
                double inner = groundRadius * (0.18 + 0.035 * Math.sin(i * 2.0));
                double outer = groundRadius * (0.70 + 0.24 * Math.sin(i * 1.31 + t * 0.025));
                Vec3 p1 = new Vec3(Math.cos(a) * inner, -2.39, z + Math.sin(a) * inner * 0.84);
                Vec3 p2 = new Vec3(Math.cos(a + 0.045) * outer * 0.62, -2.36,
                        z + Math.sin(a + 0.045) * outer * 0.52);
                Vec3 p3 = new Vec3(Math.cos(a - 0.025) * outer, -2.33,
                        z + Math.sin(a - 0.025) * outer * 0.84);
                tube(b, m, p1, p2, 0.052, 0.68F, 0.25F, 1.0F, 0.82F * waveFade);
                tube(b, m, p2, p3, 0.026, 0.95F, 0.73F, 1.0F, 0.72F * waveFade);
            }
        }
    }

    private static void drawMeteor(BufferBuilder b, Vec3 cameraPos, MeteorVfx.Meteor meteor, float age) {
        Vec3 target = meteor.target();
        Vec3 direction = meteor.travelDirection();
        Vec3 position = meteor.positionAt(age);
        float pulse = 0.94F + 0.06F * (float) Math.sin(age * 0.55F);
        PoseStack pose = new PoseStack();
        pose.translate(position.x - cameraPos.x, position.y - cameraPos.y, position.z - cameraPos.z);
        // Point the meteor's long energy tail opposite its actual travel direction.
        Vector3f tailAxis = new Vector3f((float) -direction.x, (float) -direction.y, (float) -direction.z);
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), tailAxis));
        pose.mulPose(Axis.YP.rotationDegrees(age * 17.0F));
        pose.mulPose(Axis.XP.rotationDegrees(age * 11.0F));
        Matrix4f m = pose.last().pose();

        // Faceted, volumetric meteor core with a hot violet-white inner mantle.
        ellipsoid(b, m, 0.0, 0.0, 0.0, 0.78 * pulse, 0.92 * pulse, 0.76 * pulse,
                0.075F, 0.025F, 0.22F, 1.0F);
        ellipsoid(b, m, 0.08, 0.08, -0.02, 0.54, 0.68, 0.52,
                0.28F, 0.055F, 0.67F, 0.96F);
        ellipsoid(b, m, -0.04, 0.12, -0.08, 0.28, 0.42, 0.28,
                0.88F, 0.49F, 1.0F, 0.88F);

        // Jagged crystalline plates protrude from the meteor's shell.
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2.0 * i / 8.0 + age * 0.035;
            Vec3 base = new Vec3(Math.cos(a) * 0.48, Math.sin(a * 1.7) * 0.32, Math.sin(a) * 0.48);
            Vec3 tip = base.add(Math.cos(a) * 0.38, 0.20 + 0.12 * Math.sin(age * 0.12 + i), Math.sin(a) * 0.38);
            cone(b, m, base, tip, 0.18, 0.012, 0.20F, 0.045F, 0.52F, 0.95F);
        }

        // Multi-strand ionized tail trails upward behind the falling core.
        for (int strand = 0; strand < 5; strand++) {
            double phase = strand * Math.PI * 2.0 / 5.0 + age * 0.12;
            Vec3 previous = new Vec3(Math.cos(phase) * 0.12, 0.82, Math.sin(phase) * 0.12);
            for (int i = 1; i <= 5; i++) {
                double f = i / 5.0;
                Vec3 next = new Vec3(Math.cos(phase + f * 0.42) * (0.12 + f * 0.14),
                        0.82 + f * (2.2 + 0.35 * Math.sin(age * 0.1 + strand)),
                        Math.sin(phase + f * 0.42) * (0.12 + f * 0.14));
                tube(b, m, previous, next, 0.075 * (1.0 - f * 0.78),
                        strand % 2 == 0 ? 0.78F : 0.42F, 0.16F, 1.0F, (float) (0.78F * (1.0 - f * 0.42)));
                previous = next;
            }
        }
        taperedTube(b, m, new Vec3(0.0, 0.85, 0.0), new Vec3(0.0, 3.0, 0.0),
                0.56, 0.045, 0.30F, 0.06F, 0.72F, 0.34F);
        taperedTube(b, m, new Vec3(0.0, 0.92, 0.0), new Vec3(0.0, 2.5, 0.0),
                0.24, 0.018, 0.94F, 0.55F, 1.0F, 0.58F);
    }

    private static void drawMeteorImpact(BufferBuilder b, Vec3 cameraPos, MeteorVfx.Meteor meteor) {
        float age = meteor.impactAgeTicks();
        if (age < 0.0F || age > 30.0F) return;
        Vec3 target = meteor.target();
        float progress = smooth(age / 22.0F);
        float fade = 1.0F - smooth(age / 30.0F);
        PoseStack pose = new PoseStack();
        pose.translate(target.x - cameraPos.x, target.y - cameraPos.y + 0.08, target.z - cameraPos.z);
        Matrix4f m = pose.last().pose();

        double radius = 0.8 + progress * 5.6;
        ellipsoid(b, m, 0.0, 0.38 * (1.0F - progress), 0.0,
                0.55 + progress * 1.4, 0.42 + progress * 0.18, 0.55 + progress * 1.4,
                0.48F, 0.10F, 0.95F, 0.32F * fade);
        horizontalRing(b, m, 0.0, 0.05, 0.0, radius, radius * 0.88, 0.105 * (1.0 - progress * 0.45),
                0.85F, 0.38F, 1.0F, 0.92F * fade, age * 0.055, 56);
        horizontalRing(b, m, 0.0, 0.09, 0.0, radius * 0.68, radius * 0.68, 0.055,
                0.98F, 0.78F, 1.0F, 0.76F * fade, -age * 0.08, 48);
        ellipsoid(b, m, 0.0, 0.22, 0.0, 0.34 + progress * 0.62, 0.26 + progress * 0.28,
                0.34 + progress * 0.62, 0.94F, 0.61F, 1.0F, 0.78F * fade);

        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2.0 * i / 16.0 + (i % 2 == 0 ? age * 0.008 : -age * 0.006);
            double inner = 0.35 + progress * 0.65;
            double outer = radius * (0.66 + 0.18 * Math.sin(i * 1.9));
            Vec3 from = new Vec3(Math.cos(a) * inner, 0.08, Math.sin(a) * inner);
            Vec3 to = new Vec3(Math.cos(a + 0.045) * outer, 0.025, Math.sin(a + 0.045) * outer);
            tube(b, m, from, to, 0.035 * fade, 0.63F, 0.22F, 1.0F, 0.82F * fade);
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
        int latitudes = 12;
        int longitudes = 20;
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

    private static void taperedTube(BufferBuilder b, Matrix4f m, Vec3 start, Vec3 end,
                                    double startRadius, double endRadius,
                                    float cr, float cg, float cb, float alpha) {
        Vec3 axis = end.subtract(start);
        double length = axis.length();
        if (length < 0.0001 || startRadius <= 0.0 || endRadius <= 0.0) return;
        axis = axis.scale(1.0 / length);
        Vec3 reference = Math.abs(axis.y) < 0.88 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 u = axis.cross(reference).normalize();
        Vec3 v = axis.cross(u).normalize();
        int segments = 22;
        for (int i = 0; i < segments; i++) {
            double a1 = i * Math.PI * 2.0 / segments;
            double a2 = (i + 1) * Math.PI * 2.0 / segments;
            Vec3 s1 = start.add(u.scale(Math.cos(a1) * startRadius)).add(v.scale(Math.sin(a1) * startRadius));
            Vec3 s2 = start.add(u.scale(Math.cos(a2) * startRadius)).add(v.scale(Math.sin(a2) * startRadius));
            Vec3 e1 = end.add(u.scale(Math.cos(a1) * endRadius)).add(v.scale(Math.sin(a1) * endRadius));
            Vec3 e2 = end.add(u.scale(Math.cos(a2) * endRadius)).add(v.scale(Math.sin(a2) * endRadius));
            triangle(b, m, s1, s2, e2, cr, cg, cb, alpha);
            triangle(b, m, s1, e2, e1, cr, cg, cb, alpha);
        }
    }

    private static void horizontalRing(BufferBuilder b, Matrix4f m, double cx, double y, double cz,
                                       double rx, double rz, double thickness,
                                       float cr, float cg, float cb, float alpha,
                                       double rotation, int segments) {
        if (rx <= 0.0 || rz <= 0.0 || segments < 8) return;
        Vec3 previous = new Vec3(cx + Math.cos(rotation) * rx, y,
                cz + Math.sin(rotation) * rz);
        for (int i = 1; i <= segments; i++) {
            double a = rotation + Math.PI * 2.0 * i / segments;
            Vec3 next = new Vec3(cx + Math.cos(a) * rx, y,
                    cz + Math.sin(a) * rz);
            tube(b, m, previous, next, thickness, cr, cg, cb, alpha);
            previous = next;
        }
    }

    private static void ellipseTube(BufferBuilder b, Matrix4f m, double cx, double cy, double cz,
                                    double rx, double ry, double thickness, float cr, float cg, float cb,
                                    float alpha, double rotation) {
        int segments = 44;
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
