package com.example.minichaos.client.cinematic;

import com.example.minichaos.MiniChaos;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The one local camera for every ability: smoothing, cuts, wall avoidance, shake, FOV and restore. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CinematicDirector {
    private static Marker anchor;
    private static CameraType previousType;
    private static Vec3 eye, look;
    private static int shotId;
    private static float fov = 1.0F, shake;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.player.isAlive()) {
            restoreNow();
            return;
        }
        if (mc.isPaused()) return;
        CinematicScripts.Shot shot = CinematicScripts.current(mc.player);
        if (shot == null) {
            restoreNow();
            return;
        }
        if (anchor != null && (anchor.level() != mc.level || anchor.isRemoved())) restoreNow();

        boolean cut = anchor == null || shot.id() != shotId;
        if (anchor == null) {
            previousType = mc.options.getCameraType();
            anchor = new Marker(EntityType.MARKER, mc.level);
            anchor.setPos(mc.gameRenderer.getMainCamera().getPosition());
            eye = shot.eye();
            look = shot.look();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.setCameraEntity(anchor);
        }
        shotId = shot.id();
        eye = cut ? shot.eye() : eye.lerp(shot.eye(), shot.follow());
        look = cut ? shot.look() : look.lerp(shot.look(), Math.min(1.0F, shot.follow() * 1.3F));
        fov = cut ? shot.fov() : Mth.lerp(0.2F, fov, shot.fov());
        shake = shot.shake();

        Vec3 position = clip(mc, look, eye);
        Vec3 direction = look.subtract(position);
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, Math.max(0.001D, direction.horizontalDistance())));
        // Keep yaw continuous so interpolation never spins the long way round.
        yaw = anchor.getYRot() + Mth.wrapDegrees(yaw - anchor.getYRot());
        anchor.setOldPosAndRot();
        anchor.setPos(position.x, position.y, position.z);
        anchor.setYRot(yaw);
        anchor.setXRot(pitch);
        if (cut) anchor.setOldPosAndRot();
    }

    /** Pull the camera in front of terrain that would hide the subject. */
    private static Vec3 clip(Minecraft mc, Vec3 from, Vec3 to) {
        HitResult hit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceTo(from) < 1.5D) return to;
        Vec3 back = from.subtract(hit.getLocation());
        return hit.getLocation().add(back.normalize().scale(0.4D));
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles event) {
        if (anchor == null || shake <= 0.001F) return;
        float t = (System.nanoTime() % 1_000_000_000_000L) / 1.0e9F;
        event.setYaw(event.getYaw() + shake * (float) (Math.sin(t * 47.0F) * 0.6 + Math.sin(t * 29.0F) * 0.4));
        event.setPitch(event.getPitch() + shake * (float) Math.sin(t * 53.0F) * 0.7F);
        event.setRoll(event.getRoll() + shake * (float) Math.sin(t * 37.0F) * 0.8F);
    }

    @SubscribeEvent
    public static void fieldOfView(ViewportEvent.ComputeFov event) {
        if (anchor != null) event.setFOV(event.getFOV() * fov);
    }

    /** Safe to call at any time; hands the camera and perspective back to the player. */
    public static void restoreNow() {
        if (anchor == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.setCameraEntity(mc.player);
        else mc.setCameraEntity((Entity) null);
        if (previousType != null) mc.options.setCameraType(previousType);
        anchor = null;
        previousType = null;
        eye = look = null;
        shake = 0.0F;
        fov = 1.0F;
    }

    private CinematicDirector() {}
}
