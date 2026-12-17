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
        CinematicVfx.Effect fx = CinematicVfx.effects().get(mc.player.getId());
        if (fx == null) return;

        String label = switch (fx.stage) {
            case 0 -> "CELESTIAL JUDGMENT  /  AWAKENING";
            case 1 -> "THE CELESTIAL DRAGON HAS ARRIVED";
            case 2 -> "COSMIC CORE — MAXIMUM CHARGE";
            case 3 -> "CELESTIAL JUDGMENT";
            case 4 -> "REALITY SHATTER";
            case 5 -> "THE HEAVENS FALL SILENT";
            default -> "CELESTIAL JUDGMENT";
        };

        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        var gui = event.getGuiGraphics();
        float fade = fx.stage == 5 ? Math.max(0.0F, 1.0F - fx.stageAgeTicks() / 70.0F) : 1.0F;
        int barAlpha = ((int) (185 * fade)) << 24;
        int accent = ((int) (220 * fade) << 24) | 0x00D58CFF;
        int barHeight = Math.max(14, height / 18);
        gui.fill(0, 0, width, barHeight, barAlpha);
        gui.fill(0, height - barHeight, width, height, barAlpha);
        gui.fill(width / 2 - 52, height - barHeight - 4, width / 2 + 52, height - barHeight - 2, accent);
        gui.drawCenteredString(mc.font, Component.literal(label), width / 2, height - barHeight - 17, 0xFFF2D9FF);
    }

    private CinematicHud() {}
}
