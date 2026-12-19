package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Local-only, eased camera rail for the Reality Marble transition.
 * The caster's movement remains free; the camera follows their current position.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class UnlimitedBladeWorksCinematicCamera {
    private static Entity previousCamera;
    private static CameraType previousType;
    private static Marker anchor;
    private static Vec3 smoothPosition;
    private static boolean active;
    private static long lastNanos;
    private static final float OPENING_TICKS = 116.0F;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            restore(mc);
            return;
        }

        UnlimitedBladeWorksVfx.Effect fx = UnlimitedBladeWorksVfx.active().get(mc.player.getId());
        if (fx == null) {
            restore(mc);
            return;
        }
        if (active && (anchor == null || anchor.level() != mc.level || anchor.isRemoved())) restore(mc);

        Vec3 player = mc.player.position();
        double yaw = Math.toRadians(mc.player.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
        Vec3 right = new Vec3(forward.z, 0.0D, -forward.x);
        float age = fx.ageTicks();
        Vec3 desired;
        Vec3 look;

        if (age < OPENING_TICKS) {
            float reveal = smooth(age / 88.0F);
            double distance = 10.5D + 1.8D * Math.sin(age * 0.012D) - reveal * 1.2D;
            double side = 2.2D + 2.0D * Math.sin(age * 0.008D);
            double height = 3.4D + reveal * 1.6D;
            desired = player.subtract(forward.scale(distance)).add(right.scale(side)).add(0.0D, height, 0.0D);
            look = player.add(forward.scale(3.0D)).add(0.0D, 1.75D, 0.0D);
        } else if (age < 520.0F) {
            double orbit = (age - 88.0D) * 0.0044D;
            double distance = 15.0D + 1.4D * Math.sin(age * 0.009D);
            double side = Math.sin(orbit) * 8.5D;
            double height = 6.2D + Math.sin(orbit * 0.7D) * 1.2D;
            desired = player.subtract(forward.scale(distance)).add(right.scale(side)).add(0.0D, height, 0.0D);
            look = player.add(forward.scale(4.0D)).add(0.0D, 2.5D, 0.0D);
        } else {
            float close = smooth((age - 520.0F) / 80.0F);
            double distance = 17.0D - close * 8.5D;
            double height = 8.0D - close * 4.2D;
            double side = 7.5D * (1.0D - close);
            desired = player.subtract(forward.scale(distance)).add(right.scale(side)).add(0.0D, height, 0.0D);
            look = player.add(0.0D, 1.65D, 0.0D);
        }

        if (!active) {
            previousCamera = mc.getCameraEntity();
            previousType = mc.options.getCameraType();
            anchor = new Marker(EntityType.MARKER, mc.level);
            smoothPosition = mc.gameRenderer.getMainCamera().getPosition();
            active = true;
            lastNanos = System.nanoTime();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.setCameraEntity(anchor);
        }

        long now = System.nanoTime();
        float dt = (float)Math.max(0.001D, Math.min(0.10D, (now - lastNanos) / 1_000_000_000.0D));
        lastNanos = now;
        float blend = 1.0F - (float)Math.exp(-dt * 4.6F);
        smoothPosition = smoothPosition.lerp(desired, blend);
        Vec3 direction = look.subtract(smoothPosition);
        float cameraYaw = (float)Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float cameraPitch = (float)-Math.toDegrees(Math.atan2(direction.y,
                Math.max(0.001D, Math.sqrt(direction.x * direction.x + direction.z * direction.z))));
        anchor.setOldPosAndRot();
        anchor.setPos(smoothPosition.x, smoothPosition.y, smoothPosition.z);
        anchor.setYRot(cameraYaw);
        anchor.setXRot(cameraPitch);
    }

    public static void restoreNow() {
        restore(Minecraft.getInstance());
    }

    private static void restore(Minecraft mc) {
        if (!active && anchor == null) return;
        if (mc != null && active) {
            Entity target = previousCamera;
            if (target == null || target.isRemoved() || mc.level == null || target.level() != mc.level) {
                target = mc.player;
            }
            if (target != null) mc.setCameraEntity(target);
            if (previousType != null) mc.options.setCameraType(previousType);
        }
        previousCamera = null;
        previousType = null;
        anchor = null;
        smoothPosition = null;
        active = false;
        lastNanos = 0L;
    }

    private static float smooth(float value) {
        float t = Math.max(0.0F, Math.min(1.0F, value));
        return t * t * (3.0F - 2.0F * t);
    }

    private UnlimitedBladeWorksCinematicCamera() {}

}
