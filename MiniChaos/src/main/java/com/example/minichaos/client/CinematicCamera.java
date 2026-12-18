package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Local-only virtual camera. The anchor is never added to the world or synced. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT)
public final class CinematicCamera {
    private static Entity previousCamera;
    private static CameraType previousCameraType;
    private static Marker cameraAnchor;
    private static Vec3 smoothedPosition;
    private static Vec3 smoothedTarget;
    private static boolean captured;
    private static float smoothedFovMultiplier = 1.0F;
    private static long lastUpdateNanos;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            restore(mc);
            CinematicVfx.clearAll();
            return;
        }

        CinematicVfx.Effect fx = CinematicVfx.effects().get(mc.player.getId());
        if (fx == null) {
            restore(mc);
            return;
        }

        if (!captured) {
            previousCamera = mc.getCameraEntity();
            previousCameraType = mc.options.getCameraType();
            cameraAnchor = new Marker(EntityType.MARKER, mc.level);
            smoothedPosition = mc.gameRenderer.getMainCamera().getPosition();
            smoothedTarget = mc.player.getEyePosition();
            captured = true;
            lastUpdateNanos = System.nanoTime();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.setCameraEntity(cameraAnchor);
        }

        Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
        double yaw = Math.toRadians(fx.yaw);
        Vec3 forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        Vec3 right = new Vec3(forward.z, 0.0, -forward.x);
        float t = fx.stageAgeTicks();
        long now = System.nanoTime();
        float deltaSeconds = Math.max(0.001F, Math.min(0.10F,
                (now - (lastUpdateNanos == 0L ? now : lastUpdateNanos)) / 1_000_000_000.0F));
        lastUpdateNanos = now;
        float targetFov = targetFovMultiplier(fx.stage, t);
        float fovEase = 1.0F - (float) Math.exp(-deltaSeconds * 7.2F);
        smoothedFovMultiplier = lerp(smoothedFovMultiplier, targetFov, fovEase);

        Vec3 desired;
        Vec3 target;
        switch (fx.stage) {
            case 0 -> {
                // Establishing shot from in front of the player; the gate stays behind them.
                desired = origin.add(forward.scale(9.0)).add(right.scale(7.0)).add(0.0, 4.4, 0.0);
                target = origin.add(0.0, 1.35, 0.0);
            }
            case 1 -> {
                // Wide hero shot: player foreground, complete dragon silhouette in the background.
                desired = origin.add(forward.scale(12.5)).add(right.scale(15.5)).add(0.0, 9.2, 0.0);
                target = origin.subtract(forward.scale(6.8)).add(0.0, 3.55, 0.0);
            }
            case 2 -> {
                // Orbit around the dragon's head without pushing the wings/body out of every frame.
                Vec3 dragonHead = origin.subtract(forward.scale(3.85)).add(0.0, 3.0, 0.0);
                double orbit = Math.sin(t * 0.030) * 2.0;
                desired = dragonHead.add(forward.scale(8.2)).add(right.scale(7.8 + orbit)).add(0.0, 2.7, 0.0);
                target = dragonHead.add(0.0, 0.2, 0.0);
            }
            case 3 -> {
                // Side tracking view follows the beam, not the dragon's shoulder.
                desired = origin.add(forward.scale(10.0)).add(right.scale(15.0)).add(0.0, 9.5, 0.0);
                target = origin.add(forward.scale(19.0)).add(0.0, 2.7, 0.0);
            }
            case 4 -> {
                // A pulled-back impact shot keeps the impact and the expanding shockwave in frame.
                desired = origin.add(forward.scale(23.0)).add(right.scale(23.0)).add(0.0, 17.0, 0.0);
                target = origin.add(forward.scale(33.0)).add(0.0, 1.3, 0.0);
            }
            case 5 -> {
                // Final wide shot returns to the player/dragon composition before the gate closes.
                desired = origin.add(forward.scale(12.0)).add(right.scale(14.0)).add(0.0, 9.0, 0.0);
                target = origin.subtract(forward.scale(6.0)).add(0.0, 3.4, 0.0);
            }
            case 6 -> {
                // Low three-quarter establishing angle: show the dragon inhaling behind the caster.
                desired = origin.add(forward.scale(8.5)).add(right.scale(10.5)).add(0.0, 6.2, 0.0);
                target = origin.subtract(forward.scale(5.6)).add(0.0, 3.7, 0.0);
            }
            case 7 -> {
                // Roar close-up, but offset enough to keep both horns and the open jaw in frame.
                desired = origin.add(forward.scale(5.5)).add(right.scale(9.5)).add(0.0, 5.2, 0.0);
                target = origin.subtract(forward.scale(5.1)).add(0.0, 4.0, 0.0);
            }
            case 8 -> {
                // Side-following shot reveals the second, wider pressure front moving downrange.
                desired = origin.add(forward.scale(17.0)).add(right.scale(16.0)).add(0.0, 8.8, 0.0);
                target = origin.add(forward.scale(17.0)).add(0.0, 1.4, 0.0);
            }
            case 9 -> {
                // Final wide shot frames the full shock front and the cracked reality curtain.
                desired = origin.add(forward.scale(26.0)).add(right.scale(20.0)).add(0.0, 16.0, 0.0);
                target = origin.add(forward.scale(27.0)).add(0.0, 2.4, 0.0);
            }
            default -> {
                desired = origin.subtract(forward.scale(8.0)).add(0.0, 3.0, 0.0);
                target = origin;
            }
        }

        // A subtle authored camera rail adds motion inside each shot, rather than leaving
        // the camera parked at one coordinate for an entire phase.
        float phase = t * 0.035F;
        switch (fx.stage) {
            case 0 -> desired = desired.add(right.scale((float) Math.sin(phase) * 0.32F))
                    .add(0.0, smooth(t / 90.0F) * 0.48F, 0.0);
            case 1 -> desired = desired.add(right.scale((float) Math.sin(phase * 0.72F) * 0.62F))
                    .add(0.0, smooth(t / 58.0F) * 0.58F, 0.0);
            case 2 -> desired = desired.add(right.scale((float) Math.sin(phase * 0.9F) * 0.48F));
            case 3 -> desired = desired.add(right.scale(smooth(t / 42.0F) * 0.9F))
                    .add(0.0, (float) Math.sin(phase) * 0.18F, 0.0);
            case 4 -> desired = desired.add(right.scale((float) Math.sin(phase * 0.6F) * 0.45F));
            case 5 -> desired = desired.add(right.scale((float) Math.sin(phase * 0.7F) * 0.35F))
                    .add(0.0, (1.0F - smooth(t / 70.0F)) * 0.22F, 0.0);
            case 6 -> desired = desired.add(right.scale((float) Math.sin(phase) * 0.30F));
            case 7, 8 -> desired = desired.add(right.scale((float) Math.sin(phase * 0.8F) * 0.55F));
            case 9 -> desired = desired.add(right.scale((float) Math.sin(phase * 0.6F) * 0.38F));
            default -> { }
        }

        // Frame-rate-independent exponential easing: the camera follows authored rails
        // consistently on 30/60/120 FPS displays and does not snap between phase shots.
        float followRate = fx.stage == 2 ? 6.2F : (fx.stage == 1 || fx.stage == 4 ? 7.0F : 6.5F);
        float follow = 1.0F - (float) Math.exp(-deltaSeconds * followRate);
        smoothedPosition = smoothedPosition.lerp(desired, follow);
        smoothedTarget = smoothedTarget.lerp(target, Math.min(0.95F, follow * 1.18F));
        Vec3 look = smoothedTarget.subtract(smoothedPosition);
        double horizontal = Math.sqrt(look.x * look.x + look.z * look.z);
        float cameraYaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float cameraPitch = (float) -Math.toDegrees(Math.atan2(look.y, Math.max(0.0001, horizontal)));

        // Snapshot the prior tick first, then assign this tick's transform. The renderer
        // interpolates the camera entity using partialTick, removing visible 20 Hz stepping.
        cameraAnchor.setOldPosAndRot();
        cameraAnchor.setPos(smoothedPosition.x, smoothedPosition.y, smoothedPosition.z);
        cameraAnchor.setYRot(cameraYaw);
        cameraAnchor.setXRot(cameraPitch);
    }

    @SubscribeEvent
    public static void cameraShake(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (!captured || mc.player == null) return;
        CinematicVfx.Effect fx = CinematicVfx.effects().get(mc.player.getId());
        if (fx == null) return;
        float t = fx.stageAgeTicks();
        float strength = switch (fx.stage) {
            case 1 -> 0.24F;
            case 2 -> 0.12F;
            case 3 -> 0.58F;
            case 4 -> Math.max(0.0F, 1.65F * (1.0F - t / 62.0F));
            case 6 -> 0.10F + 0.06F * (float) Math.sin(t * 0.16F);
            case 7 -> 0.52F * (float) Math.min(1.0F, t / 8.0F);
            case 8 -> 0.92F * (float) Math.min(1.0F, t / 10.0F);
            case 9 -> Math.max(0.0F, 1.55F * (1.0F - t / 76.0F));
            default -> 0.0F;
        };
        float time = fx.elapsedTicks + t;
        float pulse = (float) Math.sin(time * 0.92F) * strength;
        float secondary = (float) Math.sin(time * 1.73F + 0.7F) * strength * 0.34F;
        event.setRoll(event.getRoll() + pulse * 0.66F + secondary * 0.35F);
        event.setYaw(event.getYaw() + pulse * 0.11F + secondary * 0.05F);
        event.setPitch(event.getPitch() + pulse * 0.08F - secondary * 0.035F);
    }

    @SubscribeEvent
    public static void cinematicFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (!captured || mc.player == null) return;
        CinematicVfx.Effect fx = CinematicVfx.effects().get(mc.player.getId());
        if (fx == null) return;

        event.setFOV(event.getFOV() * smoothedFovMultiplier);
    }

    private static void restore(Minecraft mc) {
        if (!captured) return;
        if (mc != null) {
            Entity restoreTarget = previousCamera;
            if (restoreTarget == null || restoreTarget.isRemoved() || restoreTarget.level() != mc.level) {
                restoreTarget = mc.player;
            }
            if (restoreTarget != null) mc.setCameraEntity(restoreTarget);
            if (previousCameraType != null) mc.options.setCameraType(previousCameraType);
        }
        previousCamera = null;
        previousCameraType = null;
        cameraAnchor = null;
        smoothedPosition = null;
        smoothedTarget = null;
        captured = false;
        lastUpdateNanos = 0L;
        smoothedFovMultiplier = 1.0F;
    }

    private static float targetFovMultiplier(int stage, float t) {
        return switch (stage) {
            case 0 -> lerp(1.0F, 0.92F, smooth(t / 100.0F));
            case 1 -> lerp(1.02F, 1.10F, smooth(t / 60.0F));
            case 2 -> 0.91F + 0.015F * (float) Math.sin(t * 0.06F);
            case 3 -> lerp(0.92F, 1.16F, smooth(t / 44.0F));
            case 4 -> lerp(1.28F, 1.04F, smooth(t / 62.0F));
            case 5 -> lerp(1.08F, 1.0F, smooth(t / 70.0F));
            case 6 -> lerp(1.04F, 0.92F, smooth(t / 52.0F));
            case 7 -> lerp(0.94F, 1.04F, smooth(t / 30.0F));
            case 8 -> lerp(1.00F, 1.13F, smooth(t / 34.0F));
            case 9 -> lerp(1.22F, 1.02F, smooth(t / 76.0F));
            default -> 1.0F;
        };
    }

    private static float smooth(float v) {
        float t = Math.max(0.0F, Math.min(1.0F, v));
        return t * t * (3.0F - 2.0F * t);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * Math.max(0.0F, Math.min(1.0F, t));
    }

    private CinematicCamera() {}
}
