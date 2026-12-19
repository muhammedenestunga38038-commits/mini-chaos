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

/** Caster-only cinematic rail for the golden treasury sequence. */
@Mod.EventBusSubscriber(modid=MiniChaos.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class GateOfBabylonCinematicCamera {
    private record Pose(float hx,float hy,float bx,float by,float lx,float ly,float lz,float rx,float ry,float rz,float ll,float rl) {
        static Pose capture(PlayerModel<?> m) { return new Pose(m.head.xRot,m.head.yRot,m.body.xRot,m.body.yRot,
                m.leftArm.xRot,m.leftArm.yRot,m.leftArm.zRot,m.rightArm.xRot,m.rightArm.yRot,m.rightArm.zRot,
                m.leftLeg.xRot,m.rightLeg.xRot); }
        void restore(PlayerModel<?> m) { m.head.xRot=hx; m.head.yRot=hy; m.body.xRot=bx; m.body.yRot=by;
            m.leftArm.xRot=lx; m.leftArm.yRot=ly; m.leftArm.zRot=lz; m.rightArm.xRot=rx; m.rightArm.yRot=ry;
            m.rightArm.zRot=rz; m.leftLeg.xRot=ll; m.rightLeg.xRot=rl; }
    }
    private static final Map<PlayerModel<?>,Pose> POSES = new IdentityHashMap<>();
    private static boolean active;
    private static Entity previous;
    private static CameraType previousType;
    private static Marker anchor;
    private static Vec3 smoothPosition;
    private static long lastNanos;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { restore(mc); return; }
        GateOfBabylonVfx.Effect fx = GateOfBabylonVfx.active().get(mc.player.getId());
        if (fx == null) { restore(mc); return; }

        float t = fx.ageTicks();
        Vec3 origin = new Vec3(fx.x, fx.y, fx.z);
        double yaw = Math.toRadians(fx.yaw), pitch = Math.toRadians(fx.pitch);
        Vec3 forward = new Vec3(-Math.sin(yaw)*Math.cos(pitch), -Math.sin(pitch),
                Math.cos(yaw)*Math.cos(pitch)).normalize();
        Vec3 right = new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw)).normalize();
        Vec3 up = forward.cross(right).normalize();
        Vec3 desired;
        Vec3 look;

        if (t < 72.0F) {
            // Low three-quarter hero shot: reveal the player before the gold apertures bloom.
            double orbit = t * 0.010D;
            desired = origin.add(forward.scale(7.8D + Math.sin(orbit) * 0.45D))
                    .add(right.scale(4.4D + Math.cos(orbit) * 0.55D))
                    .add(up.scale(2.65D + Math.sin(orbit * 0.7D) * 0.18D));
            look = origin.add(up.scale(1.65D));
        } else if (t < 150.0F) {
            // Dolly out and sideways as the full 32-gate treasury fan unfolds in its arched arrangement.
            float reveal = smooth((t - 72.0F) / 78.0F);
            Vec3 start = origin.add(forward.scale(10.5D)).add(right.scale(5.0D)).add(up.scale(4.0D));
            Vec3 end = origin.add(forward.scale(20.5D)).add(right.scale(-10.5D)).add(up.scale(8.4D));
            desired = start.lerp(end, reveal);
            look = origin.add(forward.scale(-0.4D)).add(up.scale(3.8D));
        } else if (t < 270.0F) {
            // Tracking orbit holds player and the complete golden constellation in the frame.
            double orbit = (t - 150.0F) * 0.009D;
            desired = origin.add(forward.scale(19.0D + Math.sin(orbit) * 0.9D))
                    .add(right.scale(-9.8D + Math.cos(orbit) * 0.9D))
                    .add(up.scale(8.0D + Math.sin(orbit * 0.75D) * 0.38D));
            look = origin.add(forward.scale(1.5D)).add(up.scale(3.65D));
        } else {
            // Wide closing shot, then return to the player's normal view.
            float close = smooth((t - 270.0F) / 50.0F);
            Vec3 wide = origin.add(forward.scale(20.0D)).add(right.scale(-9.0D)).add(up.scale(8.6D));
            Vec3 finish = origin.add(forward.scale(5.5D)).add(right.scale(1.6D)).add(up.scale(2.1D));
            desired = wide.lerp(finish, close);
            look = origin.add(up.scale(1.65D));
        }

        if (!active) {
            previous = mc.getCameraEntity();
            previousType = mc.options.getCameraType();
            anchor = new Marker(EntityType.MARKER, mc.level);
            smoothPosition = mc.gameRenderer.getMainCamera().getPosition();
            active = true;
            lastNanos = System.nanoTime();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.setCameraEntity(anchor);
        }
        long now = System.nanoTime();
        float dt = (float)Math.max(0.001D, Math.min(0.1D, (now - lastNanos) / 1.0E9D));
        lastNanos = now;
        smoothPosition = smoothPosition.lerp(desired, 1.0F - (float)Math.exp(-dt * 4.2F));
        Vec3 direction = look.subtract(smoothPosition);
        float cameraYaw = (float)Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float cameraPitch = (float)-Math.toDegrees(Math.atan2(direction.y,
                Math.max(0.001D, Math.sqrt(direction.x * direction.x + direction.z * direction.z))));
        anchor.setOldPosAndRot();
        anchor.setPos(smoothPosition.x, smoothPosition.y, smoothPosition.z);
        anchor.setYRot(cameraYaw);
        anchor.setXRot(cameraPitch);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void pose(RenderPlayerEvent.Pre event) {
        if (event.isCanceled()) return;
        GateOfBabylonVfx.Effect fx = GateOfBabylonVfx.active().get(event.getEntity().getId());
        if (fx == null) return;
        PlayerModel<?> model = event.getRenderer().getModel();
        POSES.putIfAbsent(model, Pose.capture(model));
        float t = fx.ageTicks();
        float raise = smooth(t / 76.0F) * (1.0F - smooth((t - 270.0F) / 44.0F));
        float sway = (float)Math.sin(t * 0.035D) * 0.025F;
        model.leftArm.xRot = -0.18F - 1.08F * raise + sway;
        model.rightArm.xRot = -0.18F - 1.08F * raise - sway;
        model.leftArm.yRot = 0.22F; model.rightArm.yRot = -0.22F;
        model.leftArm.zRot = 0.43F * raise; model.rightArm.zRot = -0.43F * raise;
        model.body.xRot = -0.035F * raise;
        model.body.yRot = (float)Math.sin(t * 0.016D) * 0.018F;
        model.head.yRot = (float)Math.sin(t * 0.013D) * 0.025F;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void restorePose(RenderPlayerEvent.Post event) {
        Pose pose = POSES.remove(event.getRenderer().getModel());
        if (pose != null) pose.restore(event.getRenderer().getModel());
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        GateOfBabylonVfx.Effect fx = GateOfBabylonVfx.active().get(mc.player.getId());
        if (fx == null) return;
        float t = fx.ageTicks();
        float multiplier = t < 150.0F ? 0.95F + 0.04F * smooth(t / 150.0F)
                : t < 270.0F ? 1.01F : 1.01F - 0.055F * smooth((t - 270.0F) / 50.0F);
        event.setFOV(event.getFOV() * multiplier);
    }

    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        GateOfBabylonVfx.Effect fx = GateOfBabylonVfx.active().get(mc.player.getId());
        if (fx == null) return;
        float t = fx.ageTicks();
        float openingPulse = t < 24.0F ? 0.012F * (1.0F - smooth(t / 24.0F)) : 0.0F;
        float pulse = openingPulse + 0.009F * (float)Math.sin(t * 0.105F);
        event.setRoll(event.getRoll() + pulse);
        event.setYaw(event.getYaw() + pulse * 0.18F);
    }

    private static void restore(Minecraft mc) {
        if (!active && POSES.isEmpty()) return;
        if (mc != null && active) {
            Entity target = previous;
            if (target == null || target.isRemoved() || target.level() != mc.level) target = mc.player;
            if (target != null) mc.setCameraEntity(target);
            if (previousType != null) mc.options.setCameraType(previousType);
        }
        POSES.forEach((model, pose) -> pose.restore(model));
        POSES.clear(); previous = null; previousType = null; anchor = null;
        smoothPosition = null; active = false; lastNanos = 0L;
    }

    private static float smooth(float value) {
        value = Math.max(0.0F, Math.min(1.0F, value));
        return value * value * (3.0F - 2.0F * value);
    }
    private GateOfBabylonCinematicCamera() {}
}
