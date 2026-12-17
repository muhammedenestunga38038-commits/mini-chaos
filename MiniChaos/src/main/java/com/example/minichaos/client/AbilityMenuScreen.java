package com.example.minichaos.client;

import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.SelectAbilityPacket;
import com.example.minichaos.registry.ModItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Cosmic three-power selector. Selection only arms a power; world left-click casts it. */
public final class AbilityMenuScreen extends Screen {
    private static final int METEOR_RAIN = 0;
    private static final int CELESTIAL_JUDGMENT = 1;
    private static final int ECLIPSE_HOWL = 2;
    private static final ItemStack METEOR_ICON = new ItemStack(Items.MAGMA_BLOCK);
    private static final ItemStack ULTIMATE_ICON = new ItemStack(ModItems.CHAOS_ORB.get());
    private static final ItemStack HOWL_ICON = new ItemStack(Items.ECHO_SHARD);

    private int panelX, panelY, panelW, panelH;
    private int cardX1, cardX2, cardX3, cardY1, cardY2, cardW, cardH;
    private int clearX, clearY, clearW, clearH;
    private float scale;

    public AbilityMenuScreen() {
        super(Component.translatable("screen.mini_chaos.abilities.title"));
    }

    @Override
    protected void init() {
        super.init();
        scale = Math.min(1.0F, Math.min((width - 24.0F) / 650.0F, (height - 24.0F) / 370.0F));
        scale = Math.max(0.58F, scale);
        panelW = Math.min(width - 20, Math.round(650 * scale));
        panelH = Math.min(height - 20, Math.round(370 * scale));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        int pad = Math.round(18 * scale);
        int gap = Math.round(12 * scale);
        cardW = (panelW - pad * 2 - gap) / 2;
        cardH = Math.round(112 * scale);
        cardY1 = panelY + Math.round(70 * scale);
        cardY2 = cardY1 + cardH + Math.round(12 * scale);
        cardX1 = panelX + pad;
        cardX2 = cardX1 + cardW + gap;
        cardX3 = panelX + pad;

        clearW = Math.round(92 * scale);
        clearH = Math.round(22 * scale);
        clearX = panelX + panelW - clearW - pad;
        clearY = panelY + panelH - clearH - Math.round(10 * scale);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xD0070818);
        drawStars(g);
        g.fill(panelX - 2, panelY - 2, panelX + panelW + 2, panelY + panelH + 2, 0xFF743CC2);
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xF20B1027);
        g.fill(panelX + 2, panelY + 2, panelX + panelW - 2, panelY + 4, 0xFFB477FF);
        g.fill(panelX + 2, panelY + 5, panelX + panelW - 2, panelY + 6, 0xFF294E9D);

        g.drawCenteredString(font, Component.translatable("screen.mini_chaos.abilities.title"),
                width / 2, panelY + Math.round(15 * scale), 0xFFF1E5FF);
        g.drawCenteredString(font, Component.translatable("screen.mini_chaos.abilities.subtitle"),
                width / 2, panelY + Math.round(38 * scale), 0xFF9DB7ED);

        drawAbilityCard(g, METEOR_RAIN, cardX1, cardY1, cardW, cardH, mouseX, mouseY);
        drawAbilityCard(g, CELESTIAL_JUDGMENT, cardX2, cardY1, cardW, cardH, mouseX, mouseY);
        drawAbilityCard(g, ECLIPSE_HOWL, cardX3, cardY2, panelW - Math.round(36 * scale), cardH,
                mouseX, mouseY);

        int footerY = panelY + panelH - Math.round(39 * scale);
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
                                 int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        boolean selected = ClientAbilityState.selectedId() == id;
        int cooldown = ClientAbilityState.cooldown(id);
        boolean celestial = id == CELESTIAL_JUDGMENT;
        boolean howl = id == ECLIPSE_HOWL;
        int edge = selected ? 0xFFE4C6FF : celestial ? 0xFF9E58EE : howl ? 0xFF657BE5 : 0xFF536FB2;
        if (hover) edge = 0xFFFFD8FF;
        g.fill(x, y, x + w, y + h, edge);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2,
                cooldown > 0 ? 0xF21A1A32 : (hover ? 0xF52A2451 : 0xF5121937));
        g.fill(x + 3, y + 3, x + w - 3, y + 5,
                celestial ? 0xFFC17BFF : howl ? 0xFF8C9DFF : 0xFF5D83D2);

        ItemStack icon = id == METEOR_RAIN ? METEOR_ICON : celestial ? ULTIMATE_ICON : HOWL_ICON;
        g.pose().pushPose();
        float iconScale = Math.max(1.25F, 1.75F * scale);
        g.pose().translate(x + Math.round(23 * scale), y + Math.round(24 * scale), 0);
        g.pose().scale(iconScale, iconScale, 1.0F);
        g.renderItem(icon, 0, 0);
        g.pose().popPose();

        String title = switch (id) {
            case METEOR_RAIN -> "screen.mini_chaos.abilities.meteor.name";
            case CELESTIAL_JUDGMENT -> "screen.mini_chaos.abilities.celestial.name";
            default -> "screen.mini_chaos.abilities.howl.name";
        };
        String desc = switch (id) {
            case METEOR_RAIN -> "screen.mini_chaos.abilities.meteor.desc";
            case CELESTIAL_JUDGMENT -> "screen.mini_chaos.abilities.celestial.desc";
            default -> "screen.mini_chaos.abilities.howl.desc";
        };
        int textLeft = x + Math.round(58 * scale);
        int textRight = x + w - Math.round(14 * scale);
        int center = (textLeft + textRight) / 2;
        int nameY = y + Math.round(25 * scale);
        g.drawCenteredString(font, Component.translatable(title), center, nameY,
                celestial ? 0xFFFFD7FF : howl ? 0xFFDDE4FF : 0xFFE2EAFF);
        g.drawCenteredString(font, Component.translatable(desc), center, nameY + Math.round(18 * scale),
                0xFFAABBE0);

        int statusY = y + h - Math.round(25 * scale);
        Component status = cooldown > 0
                ? Component.translatable("screen.mini_chaos.abilities.cooldown", (cooldown + 19) / 20)
                : Component.translatable("screen.mini_chaos.abilities.ready");
        g.drawString(font, status, textLeft, statusY, cooldown > 0 ? 0xFFFFB6D6 : 0xFF91E9D1, false);

        int barX = textLeft;
        int barY = y + h - Math.round(12 * scale);
        int barW = textRight - textLeft;
        g.fill(barX, barY, barX + barW, barY + 3, 0xFF21172F);
        if (cooldown > 0) {
            int total = cooldownTotal(id);
            int fill = (int) (barW * Math.min(1.0, cooldown / (double) total));
            int color = celestial ? 0xFFB85CFA : howl ? 0xFF7C8FFF : 0xFF658AE8;
            g.fill(barX, barY, barX + fill, barY + 3, color);
        }
    }

    private static int cooldownTotal(int id) {
        return switch (id) {
            case METEOR_RAIN -> 600;
            case CELESTIAL_JUDGMENT -> 900;
            default -> 1200;
        };
    }

    private void drawStars(GuiGraphics g) {
        for (int i = 0; i < 48; i++) {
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
        if (button != 0) return true;
        if (inside(mouseX, mouseY, cardX1, cardY1, cardW, cardH)) {
            select(METEOR_RAIN);
            return true;
        }
        if (inside(mouseX, mouseY, cardX2, cardY1, cardW, cardH)) {
            select(CELESTIAL_JUDGMENT);
            return true;
        }
        if (inside(mouseX, mouseY, cardX3, cardY2, panelW - Math.round(36 * scale), cardH)) {
            select(ECLIPSE_HOWL);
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
