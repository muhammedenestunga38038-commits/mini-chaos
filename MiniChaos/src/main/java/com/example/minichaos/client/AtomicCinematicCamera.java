package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.IdentityHashMap;
import java.util.Map;

/** Local camera rail and reversible full-body caster choreography for Cosmic Atomic. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AtomicCinematicCamera {
    private record Angles(float x, float y, float z) {
        static Angles of(net.minecraft.client.model.geom.ModelPart p) { return new Angles(p.xRot, p.yRot, p.zRot); }
        void apply(net.minecraft.client.model.geom.ModelPart p) { p.xRot=x; p.yRot=y; p.zRot=z; }
    }
    private record ModelPose(Angles head, Angles body, Angles leftArm, Angles rightArm,
                             Angles leftLeg, Angles rightLeg) {
        static ModelPose capture(PlayerModel<?> m) {
            return new ModelPose(Angles.of(m.head), Angles.of(m.body), Angles.of(m.leftArm),
                    Angles.of(m.rightArm), Angles.of(m.leftLeg), Angles.of(m.rightLeg));
        }
        void restore(PlayerModel<?> m) {
            head.apply(m.head); body.apply(m.body); leftArm.apply(m.leftArm); rightArm.apply(m.rightArm);
            leftLeg.apply(m.leftLeg); rightLeg.apply(m.rightLeg);
        }
    }

    private static Entity previousCamera;
    private static CameraType previousType;
    private static Marker anchor;
    private static Vec3 smoothPos;
    private static boolean active;
    private static long lastNanos;
    private static int restoreTicks = -1;
    private static Vec3 restoreStart;
    private static Vec3 restoreTarget;
    private static float fovMultiplier = 1.0F;
    private static final Map<PlayerModel<?>, ModelPose> MODEL_POSES = new IdentityHashMap<>();

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { restore(mc); return; }
        AtomicVfx.Effect fx = AtomicVfx.active().get(mc.player.getId());
        if (fx == null) {
            if (active) tickReturn(mc);
            else restore(mc);
            return;
        }
        restoreTicks = -1;
        restoreStart = null;
        restoreTarget = null;

        Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
        double yaw = Math.toRadians(fx.yaw);
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 right = new Vec3(forward.z, 0, -forward.x);
        float t = fx.ageTicks();
        Vec3 desired, look;
        if (fx.stage == 0) {
            // Four deliberate anime-style shots: establishing, low-angle orbit, face/hand detail,
            // then a pullback that shows the complete caster and the gathering field.
            float establish = smooth(t / 40.0F);
            float orbitBlend = smooth((t - 40.0F) / 65.0F);
            float detailBlend = smooth((t - 105.0F) / 45.0F);
            float releasePrep = smooth((t - 155.0F) / 35.0F);
            double orbitAngle = -0.34D + t * 0.0052D;
            double orbitSide = Math.sin(orbitAngle) * (3.0D + 2.0D * orbitBlend);
            double frontDistance = 10.8D - 2.0D * detailBlend + 3.0D * releasePrep;
            double height = 3.0D + 1.0D * orbitBlend + 0.8D * detailBlend + 0.8D * releasePrep;
            desired = origin.add(forward.scale(frontDistance * (1.0D - 0.18D * establish)))
                    .add(right.scale(3.2D + orbitSide)).add(0.0D, height, 0.0D);
            // The gaze shifts from the full pose to the chest core, then returns to full-body framing.
            double lookY = 1.55D + 0.25D * detailBlend - 0.15D * releasePrep;
            look = origin.add(0.0D, lookY, 0.0D);
        } else if (fx.stage == 1) {
            // A sustained eased crane-back reveals the full expanding blast instead of cropping it.
            float expand = smooth(t / 200.0F);
            double distance = 26.0D + 42.0D * expand;
            desired = origin.add(forward.scale(distance)).add(right.scale(10.0D + 8.0D * expand))
                    .add(0.0D, 13.0D + 18.0D * expand, 0.0D);
            look = origin.add(forward.scale(1.0D)).add(0.0D, 2.0D, 0.0D);
        } else {
            // A wide aftermath shot slowly descends into a composed hero shot.
            float settle = smooth(t / 100.0F);
            desired = origin.add(forward.scale(34.0D - 22.0D * settle)
                    .add(right.scale(15.0D - 10.0D * settle)).add(0.0D, 15.0D - 9.0D * settle, 0.0D));
            look = origin.add(0.0D, 1.55D, 0.0D);
        }
        if (!active) {
            previousCamera = mc.getCameraEntity();
            previousType = mc.options.getCameraType();
            anchor = new Marker(EntityType.MARKER, mc.level);
            smoothPos = mc.gameRenderer.getMainCamera().getPosition();
            active = true;
            lastNanos = System.nanoTime();
            // Third-person mode deliberately keeps the complete player avatar and both arms visible.
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.setCameraEntity(anchor);
        }
        long now = System.nanoTime();
        float dt = (float) Math.max(0.001D, Math.min(0.10D, (now - lastNanos) / 1_000_000_000.0D));
        lastNanos = now;
        float follow = 1.0F - (float) Math.exp(-dt * (fx.stage == 1 ? 4.8F : 5.8F));
        smoothPos = smoothPos.lerp(desired, follow);
        Vec3 delta = look.subtract(smoothPos);
        float camYaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float camPitch = (float) -Math.toDegrees(Math.atan2(delta.y,
                Math.max(0.001D, Math.sqrt(delta.x * delta.x + delta.z * delta.z))));
        anchor.setOldPosAndRot();
        anchor.setPos(smoothPos.x, smoothPos.y, smoothPos.z);
        anchor.setYRot(camYaw);
        anchor.setXRot(camPitch);
    }

    /** Eased 24-tick camera rail back to the player's original view after the last frame. */
    private static void tickReturn(Minecraft mc) {
        if (mc.player == null || mc.level == null || anchor == null) { restore(mc); return; }
        if (restoreTicks < 0) {
            restoreTicks = 0;
            restoreStart = smoothPos == null ? mc.gameRenderer.getMainCamera().getPosition() : smoothPos;
            Vec3 forward = mc.player.getLookAngle().normalize();
            Vec3 eye = mc.player.getEyePosition();
            CameraType wanted = previousType == null ? CameraType.FIRST_PERSON : previousType;
            restoreTarget = switch (wanted) {
                case THIRD_PERSON_BACK -> eye.subtract(forward.scale(4.0D)).add(0.0D, 0.15D, 0.0D);
                case THIRD_PERSON_FRONT -> eye.add(forward.scale(4.0D)).add(0.0D, 0.15D, 0.0D);
                default -> eye.add(0.0D, -0.05D, 0.0D);
            };
        }
        restoreTicks++;
        float amount = smooth(restoreTicks / 24.0F);
        smoothPos = restoreStart.lerp(restoreTarget, amount);
        Vec3 look = mc.player.getEyePosition();
        Vec3 delta = look.subtract(smoothPos);
        float camYaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float camPitch = (float) -Math.toDegrees(Math.atan2(delta.y,
                Math.max(0.001D, Math.sqrt(delta.x * delta.x + delta.z * delta.z))));
        anchor.setOldPosAndRot();
        anchor.setPos(smoothPos.x, smoothPos.y, smoothPos.z);
        anchor.setYRot(camYaw);
        anchor.setXRot(camPitch);
        fovMultiplier = lerp(fovMultiplier, 1.0F, 0.24F);
        if (restoreTicks >= 24) {
            restore(mc);
        }
    }

    /** Pose both arms, shoulders, head and legs; restore the renderer's original angles in Post. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void animateCaster(RenderPlayerEvent.Pre event) {
        if (event.isCanceled()) return;
        AtomicVfx.Effect fx = AtomicVfx.active().get(event.getEntity().getId());
        if (fx == null) return;
        PlayerModel<?> model = event.getRenderer().getModel();
        MODEL_POSES.putIfAbsent(model, ModelPose.capture(model));

        float t = fx.ageTicks();
        float raise = fx.stage == 0 ? smooth(t / 65.0F) : 1.0F;
        float gesture = (float) Math.sin(t * 0.075F) * 0.055F;
        float breath = (float) Math.sin(t * 0.105F) * 0.025F;
        if (fx.stage == 0) {
            // The caster begins composed, draws both hands inward, then opens into the release pose.
            float gather = smooth(t / 85.0F);
            float open = smooth((t - 110.0F) / 55.0F);
            float armX = lerp(-0.18F, -1.78F, gather);
            armX = lerp(armX, -2.58F, open);
            float spread = lerp(0.12F, 0.34F, gather);
            spread = lerp(spread, 0.78F, open);
            model.rightArm.xRot = armX + gesture;
            model.leftArm.xRot = armX - gesture;
            model.rightArm.yRot = lerp(-0.12F, -0.30F, open);
            model.leftArm.yRot = lerp(0.12F, 0.30F, open);
            model.rightArm.zRot = -spread;
            model.leftArm.zRot = spread;
            model.body.xRot = -0.045F * gather + 0.035F * open + breath;
            model.body.yRot = (float) Math.sin(t * 0.022F) * 0.035F;
            model.head.xRot = lerp(0.08F, -0.16F, gather) + 0.035F * (float)Math.sin(t * 0.04F);
            model.head.yRot = 0.045F * (float)Math.sin(t * 0.027F);
            model.rightLeg.xRot = -0.035F * gather;
            model.leftLeg.xRot = -0.035F * gather;
        } else if (fx.stage == 1) {
            // A strong open-chest release silhouette; both arms remain fully rendered.
            float recoil = 1.0F - smooth(t / 36.0F);
            model.rightArm.xRot = -2.34F - gesture * 0.35F;
            model.leftArm.xRot = -2.34F + gesture * 0.35F;
            model.rightArm.yRot = -0.34F;
            model.leftArm.yRot = 0.34F;
            model.rightArm.zRot = -0.92F - 0.12F * recoil;
            model.leftArm.zRot = 0.92F + 0.12F * recoil;
            model.body.xRot = 0.055F * recoil;
            model.body.yRot = (float)Math.sin(t * 0.11F) * 0.025F;
            model.head.xRot = -0.12F;
            model.head.yRot = 0.0F;
            model.rightLeg.xRot = -0.10F * recoil;
            model.leftLeg.xRot = -0.10F * recoil;
        } else {
            float lower = smooth(t / 100.0F);
            float armX = lerp(-2.34F, -0.10F, lower);
            float spread = lerp(0.92F, 0.12F, lower);
            model.rightArm.xRot = armX + gesture * (1.0F - lower);
            model.leftArm.xRot = armX - gesture * (1.0F - lower);
            model.rightArm.yRot = -0.12F * (1.0F - lower);
            model.leftArm.yRot = 0.12F * (1.0F - lower);
            model.rightArm.zRot = -spread;
            model.leftArm.zRot = spread;
            model.body.xRot = 0.035F * (1.0F - lower);
            model.body.yRot = 0.0F;
            model.head.xRot = lerp(-0.12F, 0.025F, lower);
            model.head.yRot = 0.0F;
            model.rightLeg.xRot = lerp(-0.10F, 0.0F, lower);
            model.leftLeg.xRot = lerp(-0.10F, 0.0F, lower);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void restoreCaster(RenderPlayerEvent.Post event) {
        PlayerModel<?> model = event.getRenderer().getModel();
        ModelPose old = MODEL_POSES.remove(model);
        if (old != null) old.restore(model);
    }

    @SubscribeEvent
    public static void cameraShake(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        AtomicVfx.Effect fx = AtomicVfx.active().get(mc.player.getId());
        if (fx == null) return;
        float t = fx.ageTicks();
        float strength = fx.stage == 0 ? 0.025F + 0.035F * smooth(t / 200.0F)
                : fx.stage == 1 ? 1.35F * (1.0F - smooth(t / 45.0F))
                : 0.14F * (1.0F - smooth(t / 100.0F));
        float pulse = (float) Math.sin((fx.elapsed + t) * 1.17F) * strength;
        event.setRoll(event.getRoll() + pulse * 0.70F);
        event.setYaw(event.getYaw() + pulse * 0.10F);
        event.setPitch(event.getPitch() + pulse * 0.08F);
    }

    @SubscribeEvent
    public static void cinematicFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        AtomicVfx.Effect fx = AtomicVfx.active().get(mc.player.getId());
        if (fx == null) {
            if (active || Math.abs(fovMultiplier - 1.0F) > 0.0005F) {
                fovMultiplier = lerp(fovMultiplier, 1.0F, 0.24F);
                event.setFOV(event.getFOV() * fovMultiplier);
            }
            return;
        }
        float t = fx.ageTicks();
        float target = fx.stage == 0 ? lerp(0.98F, 0.82F, smooth(t / 200.0F))
                : fx.stage == 1 ? lerp(1.28F, 1.02F, smooth(t / 200.0F))
                : lerp(1.05F, 1.0F, smooth(t / 100.0F));
        fovMultiplier = lerp(fovMultiplier, target, 0.34F);
        event.setFOV(event.getFOV() * fovMultiplier);
    }

    private static void restore(Minecraft mc) {
        if (!active && MODEL_POSES.isEmpty()) return;
        if (mc != null && active) {
            Entity target = previousCamera;
            if (target == null || target.isRemoved() || target.level() != mc.level) target = mc.player;
            if (target != null) mc.setCameraEntity(target);
            if (previousType != null) mc.options.setCameraType(previousType);
        }
        // If a renderer callback was interrupted by a world change, restore every saved model pose.
        MODEL_POSES.forEach((model, old) -> old.restore(model));
        MODEL_POSES.clear();
        previousCamera = null; previousType = null; anchor = null; smoothPos = null;
        active = false; lastNanos = 0L;
        restoreTicks = -1; restoreStart = null; restoreTarget = null; fovMultiplier = 1.0F;
    }

    private static float smooth(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    private AtomicCinematicCamera() {}
}
