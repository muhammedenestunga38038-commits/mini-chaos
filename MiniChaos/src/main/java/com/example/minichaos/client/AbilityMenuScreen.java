package com.example.minichaos.client;

import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.SelectAbilityPacket;
import com.example.minichaos.registry.ModItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Custom two-power cosmic selector. Choosing a card only arms the power; left-click casts it. */
public final class AbilityMenuScreen extends Screen {
    private static final int METEOR_RAIN = 0;
    private static final int CELESTIAL_JUDGMENT = 1;
    private static final ItemStack METEOR_ICON = new ItemStack(Items.MAGMA_BLOCK);
    private static final ItemStack ULTIMATE_ICON = new ItemStack(ModItems.CHAOS_ORB.get());

    private int panelX, panelY, panelW, panelH;
    private int cardX1, cardX2, cardY, cardW, cardH;
    private int clearX, clearY, clearW, clearH;
    private float scale;

    public AbilityMenuScreen() {
        super(Component.translatable("screen.mini_chaos.abilities.title"));
    }

    @Override
    protected void init() {
        super.init();
        scale = Math.min(1.0F, Math.min((width - 24.0F) / 600.0F, (height - 24.0F) / 330.0F));
        scale = Math.max(0.62F, scale);
        panelW = Math.min(width - 20, Math.round(600 * scale));
        panelH = Math.min(height - 20, Math.round(330 * scale));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        int pad = Math.round(18 * scale);
        int gap = Math.round(14 * scale);
        cardW = (panelW - pad * 2 - gap) / 2;
        cardH = Math.round(154 * scale);
        cardY = panelY + Math.round(78 * scale);
        cardX1 = panelX + pad;
        cardX2 = cardX1 + cardW + gap;

        clearW = Math.round(92 * scale);
        clearH = Math.round(22 * scale);
        clearX = panelX + panelW - clearW - pad;
        clearY = panelY + panelH - clearH - Math.round(12 * scale);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xC9070816);
        drawStars(g);
        g.fill(panelX - 2, panelY - 2, panelX + panelW + 2, panelY + panelH + 2, 0xFF743CC2);
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xF20B1027);
        g.fill(panelX + 2, panelY + 2, panelX + panelW - 2, panelY + 4, 0xFFB477FF);
        g.fill(panelX + 2, panelY + 5, panelX + panelW - 2, panelY + 6, 0xFF294E9D);

        g.drawCenteredString(font, Component.translatable("screen.mini_chaos.abilities.title"),
                width / 2, panelY + Math.round(17 * scale), 0xFFF1E5FF);
        g.drawCenteredString(font, Component.translatable("screen.mini_chaos.abilities.subtitle"),
                width / 2, panelY + Math.round(40 * scale), 0xFF9DB7ED);

        drawAbilityCard(g, METEOR_RAIN, cardX1, cardY, cardW, cardH, mouseX, mouseY, false);
        drawAbilityCard(g, CELESTIAL_JUDGMENT, cardX2, cardY, cardW, cardH, mouseX, mouseY, true);

        int footerY = panelY + panelH - Math.round(40 * scale);
        g.drawString(font, Component.translatable("screen.mini_chaos.abilities.cast_hint"),
                panelX + Math.round(20 * scale), footerY + 7, 0xFFC2CEED, false);
        boolean hover = inside(mouseX, mouseY, clearX, clearY, clearW, clearH);
        g.fill(clearX, clearY, clearX + clearW, clearY + clearH,
                hover ? 0xFF57357D : 0xFF251A3D);
        g.drawCenteredString(font, Component.translatable("screen.mini_chaos.abilities.clear"),
                clearX + clearW / 2, clearY + (clearH - 8) / 2, 0xFFE8D9FF);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawAbilityCard(GuiGraphics g, int id, int x, int y, int w, int h,
                                 int mouseX, int mouseY, boolean ultimate) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        boolean selected = ClientAbilityState.selectedId() == id;
        int cooldown = ClientAbilityState.cooldown(id);
        int edge = selected ? 0xFFE4C6FF : (ultimate ? 0xFF9E58EE : 0xFF536FB2);
        if (hover) edge = 0xFFFFD8FF;
        g.fill(x, y, x + w, y + h, edge);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2,
                cooldown > 0 ? 0xF21A1A32 : (hover ? 0xF52A2451 : 0xF5121937));
        g.fill(x + 3, y + 3, x + w - 3, y + 5, ultimate ? 0xFFC17BFF : 0xFF5D83D2);

        ItemStack icon = id == METEOR_RAIN ? METEOR_ICON : ULTIMATE_ICON;
        g.pose().pushPose();
        float iconScale = Math.max(1.35F, 1.9F * scale);
        g.pose().translate(x + w * 0.5 - 8 * iconScale, y + Math.round(23 * scale), 0);
        g.pose().scale(iconScale, iconScale, 1.0F);
        g.renderItem(icon, 0, 0);
        g.pose().popPose();

        String title = id == METEOR_RAIN ? "screen.mini_chaos.abilities.meteor.name"
                : "screen.mini_chaos.abilities.celestial.name";
        String desc = id == METEOR_RAIN ? "screen.mini_chaos.abilities.meteor.desc"
                : "screen.mini_chaos.abilities.celestial.desc";
        int nameY = y + Math.round(76 * scale);
        g.drawCenteredString(font, Component.translatable(title), x + w / 2, nameY,
                ultimate ? 0xFFFFD7FF : 0xFFE2EAFF);
        g.drawCenteredString(font, Component.translatable(desc), x + w / 2, nameY + Math.round(17 * scale),
                0xFFAABBE0);

        int statusY = y + h - Math.round(31 * scale);
        String status = cooldown > 0
                ? Component.translatable("screen.mini_chaos.abilities.cooldown", (cooldown + 19) / 20).getString()
                : Component.translatable("screen.mini_chaos.abilities.ready").getString();
        g.drawCenteredString(font, Component.literal(status), x + w / 2, statusY,
                cooldown > 0 ? 0xFFFFB6D6 : 0xFF91E9D1);

        int barX = x + Math.round(18 * scale);
        int barY = y + h - Math.round(13 * scale);
        int barW = w - Math.round(36 * scale);
        g.fill(barX, barY, barX + barW, barY + 3, 0xFF21172F);
        if (cooldown > 0) {
            int total = id == CELESTIAL_JUDGMENT ? 900 : 600;
            int fill = (int) (barW * Math.min(1.0, cooldown / (double) total));
            g.fill(barX, barY, barX + fill, barY + 3, ultimate ? 0xFFB85CFA : 0xFF658AE8);
        }
    }

    private void drawStars(GuiGraphics g) {
        for (int i = 0; i < 42; i++) {
            int x = Math.floorMod(i * 97 + 31, Math.max(1, width));
            int y = Math.floorMod(i * 53 + 17, Math.max(1, height));
            int color = (i % 5 == 0) ? 0x776B8FEA : 0x553A3F86;
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Consume every click so the world never receives a simultaneous attack/use input.
        if (button != 0) return true;
        if (inside(mouseX, mouseY, cardX1, cardY, cardW, cardH)) {
            select(METEOR_RAIN);
            return true;
        }
        if (inside(mouseX, mouseY, cardX2, cardY, cardW, cardH)) {
            select(CELESTIAL_JUDGMENT);
            return true;
        }
        if (inside(mouseX, mouseY, clearX, clearY, clearW, clearH)) {
            ClientAbilityState.clearSelection();
            ModNetwork.CHANNEL.sendToServer(new SelectAbilityPacket(-1));
        }
        return true;
    }

    private void select(int id) {
        int cooldown = ClientAbilityState.cooldown(id);
        if (cooldown > 0) {
            ClientAbilityState.clearSelection();
            ModNetwork.CHANNEL.sendToServer(new SelectAbilityPacket(-1));
            if (minecraft != null && minecraft.player != null) {
                minecraft.player.displayClientMessage(Component.translatable(
                        "screen.mini_chaos.abilities.cooldown_message", (cooldown + 19) / 20), true);
            }
            return;
        }
        ClientAbilityState.selectLocally(id);
        ModNetwork.CHANNEL.sendToServer(new SelectAbilityPacket(id));
        onClose();
    }

    @Override public void onClose() { if (minecraft != null) minecraft.setScreen(null); }
    @Override public boolean isPauseScreen() { return false; }
}
