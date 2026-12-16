package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT)
public final class CinematicHud {
    @SubscribeEvent
    public static void render(RenderGuiOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        for (CinematicVfx.Effect fx : CinematicVfx.effects().values()) {
            if (fx.entityId != mc.player.getId()) continue;
            String label = switch (fx.stage) {
                case 0 -> "CHAOS BREAKER  •  AWAKENING";
                case 1 -> "THE ORB HAS AWAKENED";
                case 2 -> "DIMENSIONAL VORTEX";
                case 3 -> "COLLAPSE THE VOID";
                case 4 -> "CHAOS BREAKER — DETONATION";
                case 5 -> "AFTERMATH";
                default -> "CHAOS BREAKER";
            };
            int w = mc.getWindow().getGuiScaledWidth();
            int h = mc.getWindow().getGuiScaledHeight();
            var gui = event.getGuiGraphics();
            // Anime-style letterbox bars, fading during the aftermath.
            float fade = fx.stage == 5 ? Math.max(0.0F, 1.0F - fx.age() / 2.5F) : 1.0F;
            int alpha = (int)(150 * fade) << 24;
            gui.fill(0, 0, w, 12, alpha);
            gui.fill(0, h - 12, w, h, alpha);
            gui.drawCenteredString(mc.font, Component.literal(label), w / 2, h - 38, 0xFFF0B8FF);
            break;
        }
    }
    private CinematicHud() {}
}
