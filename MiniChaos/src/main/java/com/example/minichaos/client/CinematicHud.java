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

        Component label = switch (fx.stage) {
            case 0 -> Component.translatable("hud.mini_chaos.celestial.awakening");
            case 1 -> Component.translatable("hud.mini_chaos.celestial.arrival");
            case 2 -> Component.translatable("hud.mini_chaos.celestial.charge");
            case 3 -> Component.translatable("hud.mini_chaos.celestial.judgment");
            case 4 -> Component.translatable("hud.mini_chaos.celestial.impact");
            case 5 -> Component.translatable("hud.mini_chaos.celestial.final");
            case 6 -> Component.translatable("hud.mini_chaos.eclipse.inhale");
            case 7 -> Component.translatable("hud.mini_chaos.eclipse.first");
            case 8 -> Component.translatable("hud.mini_chaos.eclipse.second");
            case 9 -> Component.translatable("hud.mini_chaos.eclipse.final");
            default -> Component.translatable("hud.mini_chaos.celestial.judgment");
        };

        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        var gui = event.getGuiGraphics();
        boolean howl = fx.stage >= 6;
        float fade = (fx.stage == 5 || fx.stage == 9)
                ? Math.max(0.0F, 1.0F - fx.stageAgeTicks() / (howl ? 76.0F : 70.0F)) : 1.0F;
        int barAlpha = ((int) (185 * fade)) << 24;
        int accent = ((int) (220 * fade) << 24) | 0x00D58CFF;
        int barHeight = Math.max(14, height / 18);
        gui.fill(0, 0, width, barHeight, barAlpha);
        gui.fill(0, height - barHeight, width, height, barAlpha);
        int progressWidth = Math.min(220, Math.max(96, width - 40));
        int progressLeft = (width - progressWidth) / 2;
        int progressY = height - barHeight - 4;
        gui.fill(progressLeft, progressY, progressLeft + progressWidth, progressY + 3,
                ((int) (100 * fade) << 24) | 0x002D1642);
        int stageDuration = switch (fx.stage) {
            case 0 -> 100;
            case 1 -> 60;
            case 2 -> 60;
            case 3 -> 44;
            case 4 -> 62;
            case 5 -> 70;
            case 6 -> 52;
            case 7 -> 30;
            case 8 -> 34;
            case 9 -> 76;
            default -> 1;
        };
        float progress = Math.max(0.0F, Math.min(1.0F, fx.stageAgeTicks() / stageDuration));
        int filled = Math.round(progressWidth * progress);
        if (filled > 0) gui.fill(progressLeft, progressY, progressLeft + filled, progressY + 3, accent);

        // Six small phase markers turn the progress strip into a clear cinematic timeline.
        int markerY = progressY - 5;
        int markerCount = howl ? 4 : 6;
        int markerStage = howl ? fx.stage - 6 : fx.stage;
        for (int i = 0; i < markerCount; i++) {
            int markerX = progressLeft + Math.round((progressWidth - 4) * (i / (float) Math.max(1, markerCount - 1)));
            int markerColor = i < markerStage ? 0xFFE9C8FF
                    : i == markerStage ? 0xFFFFF2FF : 0x887B5798;
            gui.fill(markerX, markerY, markerX + 4, markerY + 4, markerColor);
        }
        gui.drawCenteredString(mc.font, Component.literal(howl ? "ECLIPSE HOWL" : "CELESTIAL JUDGMENT"), width / 2, 8,
                ((int) (210 * fade) << 24) | (howl ? 0x00AABEFF : 0x00E4C5FF));
        gui.drawCenteredString(mc.font, label, width / 2, height - barHeight - 17, 0xFFF2D9FF);
        gui.drawString(mc.font, (markerStage + 1) + " / " + markerCount, progressLeft + progressWidth + 8,
                progressY - 5, 0xFFD9B8F5, false);
    }

    private CinematicHud() {}
}
