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
                case 0 -> "CHAOS BREAKER  •  " + Math.min(100, (int)(fx.age() * 20)) + "%";
                case 1 -> "COSMIC MANIFESTATION";
                case 2 -> "COSMIC GRAVITY";
                case 3 -> "COLLAPSE";
                case 5 -> "AFTERMATH";
                default -> "CHAOS BREAKER";
            };
            int w = mc.getWindow().getGuiScaledWidth();
            int h = mc.getWindow().getGuiScaledHeight();
            event.getGuiGraphics().drawCenteredString(mc.font, Component.literal(label),
                    w / 2, h - 58, 0xFFD58BFF);
            break;
        }
    }
    private CinematicHud() {}
}
