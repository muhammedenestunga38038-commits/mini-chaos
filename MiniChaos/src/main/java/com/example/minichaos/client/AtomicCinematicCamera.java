package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** Local-only camera rail and reversible caster pose for I AM ATOMIC. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AtomicCinematicCamera {
    private static Entity previousCamera;
    private static CameraType previousType;
    private static Marker anchor;
    private static Vec3 smoothPos;
    private static boolean active;
    private static long lastNanos;
    private static final Set<PoseStack> ACTIVE_POSE_STACKS =
            Collections.newSetFromMap(new IdentityHashMap<>());

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { restore(mc); return; }
        AtomicVfx.Effect fx = AtomicVfx.active().get(mc.player.getId());
        if (fx == null) { restore(mc); return; }

        Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
        double yaw = Math.toRadians(fx.yaw);
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 right = new Vec3(forward.z, 0, -forward.x);
        float t = fx.ageTicks();
        Vec3 desired, look;
        if (fx.stage == 0) {
            double orbit = Math.sin(t * 0.025) * 1.7;
            desired = origin.add(forward.scale(7.0)).add(right.scale(3.8 + orbit)).add(0, 2.6, 0);
            look = origin.add(0, 1.2, 0);
        } else if (fx.stage == 1) {
            desired = origin.add(forward.scale(17.0)).add(right.scale(10.0)).add(0, 8.0, 0);
            look = origin.add(forward.scale(2.0)).add(0, 1.1, 0);
        } else {
            desired = origin.add(forward.scale(10.0)).add(right.scale(8.0)).add(0, 5.0, 0);
            look = origin.add(0, 1.1, 0);
        }
        if (!active) {
            previousCamera = mc.getCameraEntity();
            previousType = mc.options.getCameraType();
            anchor = new Marker(EntityType.MARKER, mc.level);
            smoothPos = mc.gameRenderer.getMainCamera().getPosition();
            active = true;
            lastNanos = System.nanoTime();
            // Third-person mode is intentional: it renders the complete player avatar and both arms.
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.setCameraEntity(anchor);
        }
        long now = System.nanoTime();
        float dt = (float) Math.max(0.001D, Math.min(0.10D, (now - lastNanos) / 1_000_000_000.0D));
        lastNanos = now;
        float follow = 1.0F - (float) Math.exp(-dt * 5.8F);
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

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void animateCaster(RenderPlayerEvent.Pre event) {
        if (event.isCanceled()) return;
        AtomicVfx.Effect fx = AtomicVfx.active().get(event.getEntity().getId());
        if (fx == null) return;
        PoseStack pose = event.getPoseStack();
        float t = fx.ageTicks();
        float charge = fx.stage == 0 ? smooth(Math.min(1.0F, t / 58.0F))
                : fx.stage == 1 ? 1.0F : 1.0F - smooth(Math.min(1.0F, t / 48.0F));
        float lean = (float) Math.sin(t * 0.055F) * 1.8F + 6.0F * charge;
        float twist = (float) Math.sin(t * 0.032F) * 1.1F;
        // A reversible full-body power stance; hand gestures are synchronized by the server.
        pose.pushPose();
        pose.translate(0.0D, 0.92D, 0.0D);
        pose.mulPose(Axis.ZP.rotationDegrees(lean));
        pose.mulPose(Axis.YP.rotationDegrees(twist));
        pose.translate(0.0D, -0.92D, 0.0D);
        ACTIVE_POSE_STACKS.add(pose);
    }

    @SubscribeEvent
    public static void restoreCaster(RenderPlayerEvent.Post event) {
        PoseStack pose = event.getPoseStack();
        if (ACTIVE_POSE_STACKS.remove(pose)) pose.popPose();
    }

    @SubscribeEvent
    public static void cameraShake(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        AtomicVfx.Effect fx = AtomicVfx.active().get(mc.player.getId());
        if (fx == null) return;
        float t = fx.ageTicks();
        float strength = fx.stage == 0 ? 0.025F + 0.06F * smooth(t / 100.0F)
                : fx.stage == 1 ? 0.9F * (1.0F - smooth(t / 28.0F))
                : 0.10F * (1.0F - smooth(t / 48.0F));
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
        if (fx == null) return;
        float t = fx.ageTicks();
        float multiplier = fx.stage == 0 ? lerp(0.96F, 0.88F, smooth(t / 100.0F))
                : fx.stage == 1 ? lerp(1.18F, 1.04F, smooth(t / 28.0F))
                : lerp(1.04F, 1.0F, smooth(t / 48.0F));
        event.setFOV(event.getFOV() * multiplier);
    }

    private static void restore(Minecraft mc) {
        if (!active) return;
        if (mc != null) {
            Entity target = previousCamera;
            if (target == null || target.isRemoved() || target.level() != mc.level) target = mc.player;
            if (target != null) mc.setCameraEntity(target);
            if (previousType != null) mc.options.setCameraType(previousType);
        }
        // Render callbacks normally restore their own pose stack in Post.
        ACTIVE_POSE_STACKS.clear();
        previousCamera = null; previousType = null; anchor = null; smoothPos = null;
        active = false; lastNanos = 0L;
    }
    private static float smooth(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    private AtomicCinematicCamera() {}
}
