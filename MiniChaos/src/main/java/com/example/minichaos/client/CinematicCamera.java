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

    @SubscribeEvent
    public static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!enabled) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        CinematicVfx.Effect fx = CinematicVfx.effects().get(mc.player.getId());
        if (fx == null) return;
        float t = fx.age();
        float intensity = switch (fx.stage) {
            case 0 -> 0.15F;
            case 2 -> 0.25F;
            case 3 -> 0.8F;
            case 5 -> Math.max(0.0F, 0.65F * (1.0F - t / 2.5F));
            default -> 0.08F;
        } * shakeScale;
        float wave = (float)Math.sin(t * 19.0F) * intensity;
        event.setRoll(event.getRoll() + wave * 0.55F);
        event.setPitch(event.getPitch() + wave * 0.25F);
    }

    private CinematicCamera() {}
}
