package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT)
public final class CinematicCamera {
    public static boolean enabled = true;
    public static float shakeScale = 0.55F;

    private static float smoothPulse(CinematicVfx.Effect fx) {
        float t = fx.age();
        return (float) Math.max(0.0, Math.min(1.0, Math.sin(Math.min(1.0, t / 1.2) * Math.PI)));
    }

    @SubscribeEvent
    public static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!enabled) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        CinematicVfx.Effect fx = CinematicVfx.effects().get(mc.player.getId());
        if (fx == null) return;
        float t = fx.age();
        float intensity = switch (fx.stage) {
            case 0 -> 0.12F;
            case 1 -> 0.25F;
            case 2 -> 0.30F;
            case 3 -> 1.05F;
            case 4 -> 2.0F;
            case 5 -> Math.max(0.0F, 0.55F * (1.0F - t / 2.5F));
            default -> 0.0F;
        } * shakeScale;
        float wave = (float) Math.sin(t * 22.0F) * intensity;
        event.setRoll(event.getRoll() + wave * 0.65F);
        event.setPitch(event.getPitch() + wave * 0.28F);
        event.setYaw(event.getYaw() + (float)Math.cos(t * 17.0F) * intensity * 0.16F);
    }

    @SubscribeEvent
    public static void cinematicFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled || mc.player == null) return;
        CinematicVfx.Effect fx = CinematicVfx.effects().get(mc.player.getId());
        if (fx == null) return;
        float t = fx.age();
        double amount = switch (fx.stage) {
            case 0 -> 1.0 - 0.12 * smoothPulse(fx);
            case 1 -> 0.88;
            case 2 -> 0.93 + 0.04 * Math.sin(t * 2.0);
            case 3 -> 0.72 + 0.08 * Math.min(1.0, t / 0.35);
            case 4 -> 1.16;
            case 5 -> 0.92 + 0.08 * Math.min(1.0, t / 1.5);
            default -> 1.0;
        };
        event.setFOV(event.getFOV() * amount);
    }

    @SubscribeEvent
    public static void purpleFog(ViewportEvent.ComputeFogColor event) {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled || mc.player == null) return;
        CinematicVfx.Effect fx = CinematicVfx.effects().get(mc.player.getId());
        if (fx == null) return;
        float mix = switch (fx.stage) {
            case 0, 1 -> 0.20F;
            case 2 -> 0.34F;
            case 3 -> 0.58F;
            case 4 -> 0.82F;
            case 5 -> 0.22F;
            default -> 0.0F;
        };
        event.setRed(event.getRed() * (1.0F - mix) + 0.34F * mix);
        event.setGreen(event.getGreen() * (1.0F - mix) + 0.035F * mix);
        event.setBlue(event.getBlue() * (1.0F - mix) + 0.72F * mix);
    }

    private CinematicCamera() {}
}
