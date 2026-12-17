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

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            restore(mc);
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
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.setCameraEntity(cameraAnchor);
        }

        Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
        double yaw = Math.toRadians(fx.yaw);
        Vec3 forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        Vec3 right = new Vec3(forward.z, 0.0, -forward.x);
        float t = fx.stageAgeTicks();

        Vec3 desired;
        Vec3 target;
        switch (fx.stage) {
            case 0 -> {
                desired = origin.subtract(forward.scale(10.0)).add(right.scale(3.0)).add(0.0, 3.4, 0.0);
                target = origin.subtract(forward.scale(3.0)).add(0.0, 1.7, 0.0);
            }
            case 1 -> {
                desired = origin.subtract(forward.scale(6.8)).add(right.scale(5.3)).add(0.0, 0.8, 0.0);
                target = origin.subtract(forward.scale(1.0)).add(0.0, 2.6, 0.0);
            }
            case 2 -> {
                desired = origin.add(forward.scale(1.4)).add(right.scale(3.2)).add(0.0, 2.8, 0.0);
                target = origin.subtract(forward.scale(1.0)).add(0.0, 2.7, 0.0);
            }
            case 3 -> {
                desired = origin.add(forward.scale(7.0)).add(right.scale(8.0)).add(0.0, 5.4, 0.0);
                target = origin.add(forward.scale(18.0)).add(0.0, 1.6, 0.0);
            }
            case 4 -> {
                desired = origin.subtract(forward.scale(10.5)).add(right.scale(12.0)).add(0.0, 9.0, 0.0);
                target = origin.add(forward.scale(29.0)).add(0.0, 1.4, 0.0);
            }
            case 5 -> {
                desired = origin.subtract(forward.scale(8.0)).add(right.scale(3.0)).add(0.0, 4.2, 0.0);
                target = origin.add(0.0, 1.2, 0.0);
            }
            default -> {
                desired = origin.subtract(forward.scale(8.0)).add(0.0, 3.0, 0.0);
                target = origin;
            }
        }

        // Smooth camera rail between authored shot positions; no hard camera teleport on cuts.
        float follow = fx.stage == 2 ? 0.105F : 0.16F;
        smoothedPosition = smoothedPosition.lerp(desired, follow);
        smoothedTarget = smoothedTarget.lerp(target, Math.min(0.24F, follow * 1.45F));
        Vec3 look = smoothedTarget.subtract(smoothedPosition);
        double horizontal = Math.sqrt(look.x * look.x + look.z * look.z);
        float cameraYaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float cameraPitch = (float) -Math.toDegrees(Math.atan2(look.y, Math.max(0.0001, horizontal)));

        cameraAnchor.setPos(smoothedPosition.x, smoothedPosition.y, smoothedPosition.z);
        cameraAnchor.setYRot(cameraYaw);
        cameraAnchor.setXRot(cameraPitch);
        cameraAnchor.setOldPosAndRot();
    }

    @SubscribeEvent
    public static void cameraShake(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (!captured || mc.player == null) return;
        CinematicVfx.Effect fx = CinematicVfx.effects().get(mc.player.getId());
        if (fx == null) return;
        float t = fx.stageAgeTicks();
        float strength = switch (fx.stage) {
            case 1 -> 0.22F;
            case 2 -> 0.10F;
            case 3 -> 0.46F;
            case 4 -> Math.max(0.0F, 1.4F * (1.0F - t / 34.0F));
            default -> 0.0F;
        };
        float pulse = (float) Math.sin((fx.elapsedTicks + t) * 0.88F) * strength;
        event.setRoll(event.getRoll() + pulse * 0.75F);
        event.setYaw(event.getYaw() + pulse * 0.12F);
        event.setPitch(event.getPitch() + pulse * 0.08F);
    }

    @SubscribeEvent
    public static void cinematicFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (!captured || mc.player == null) return;
        CinematicVfx.Effect fx = CinematicVfx.effects().get(mc.player.getId());
        if (fx == null) return;

        float t = fx.stageAgeTicks();
        double multiplier = switch (fx.stage) {
            case 0 -> lerp(1.0F, 0.88F, smooth(t / 100.0F));
            case 1 -> lerp(0.82F, 0.96F, smooth(t / 60.0F));
            case 2 -> 0.77 + 0.035 * Math.sin(t * 0.06F);
            case 3 -> lerp(0.76F, 1.08F, smooth(t / 38.0F));
            case 4 -> lerp(1.16F, 0.92F, smooth(t / 34.0F));
            case 5 -> lerp(0.90F, 1.0F, smooth(t / 70.0F));
            default -> 1.0;
        };
        event.setFOV(event.getFOV() * multiplier);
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
