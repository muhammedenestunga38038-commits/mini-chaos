package com.example.minichaos.client;

import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.SelectAbilityPacket;
import com.example.minichaos.registry.ModItems;
import com.example.minichaos.client.ClientAbilityState;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Cosmic ability matrix. Retired powers are replaced by empty future ability slots. */
public final class AbilityMenuScreen extends Screen {
    private int panelX, panelY, panelW, panelH;
    private int clearX, clearY, clearW, clearH;
    private float scale;
    private int atomicX, atomicY, atomicW, atomicH;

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

        // I AM ATOMIC is the only active card. The two retired powers remain empty.
        int slotW = (panelW - Math.round(48 * scale)) / 2;
        int slotH = Math.round(82 * scale);
        int slotGap = Math.round(12 * scale);
        int slotX1 = panelX + Math.round(18 * scale);
        int slotX2 = slotX1 + slotW + slotGap;
        int slotY1 = panelY + Math.round(82 * scale);
        int slotY2 = slotY1 + slotH + slotGap;
        drawAtomicCard(g, slotX1, slotY1, slotW, slotH, mouseX, mouseY);
        drawEmptySlot(g, slotX2, slotY1, slotW, slotH);
        drawEmptySlot(g, slotX1, slotY2, panelW - Math.round(36 * scale), slotH);
        this.atomicX = slotX1; this.atomicY = slotY1; this.atomicW = slotW; this.atomicH = slotH;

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

    private void drawAtomicCard(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        boolean selected = ClientAbilityState.selectedId() == 0;
        int border = selected ? 0xFFE7A7FF : hover ? 0xFFB36BFF : 0xFF6579C9;
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, selected ? 0xFF302044 : 0xFF151D3A);
        g.fill(x + 4, y + 4, x + w - 4, y + 6, 0xFFB477FF);
        g.renderItem(new net.minecraft.world.item.ItemStack(ModItems.CHAOS_ORB.get()), x + 12, y + 26);
        g.drawCenteredString(font, Component.translatable("ability.mini_chaos.atomic.name"),
                x + w / 2 + 8, y + 17, 0xFFF5DFFF);
        g.drawCenteredString(font, Component.translatable("ability.mini_chaos.atomic.description"),
                x + w / 2 + 8, y + 34, 0xFFB9C8F0);
        int remaining = ClientAbilityState.cooldown(0);
        String status = remaining > 0
                ? Component.translatable("screen.mini_chaos.abilities.cooldown",
                    (remaining + 19) / 20).getString()
                : Component.translatable("screen.mini_chaos.abilities.ready").getString();
        g.drawCenteredString(font, status, x + w / 2, y + h - 20,
                remaining > 0 ? 0xFFFFA4C8 : 0xFF80F2D2);
    }

    private void drawEmptySlot(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF30314F);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xE5101832);
        g.fill(x + 3, y + 3, x + w - 3, y + 5, 0xFF48527D);
        g.drawCenteredString(font, Component.translatable("screen.mini_chaos.abilities.empty_slot"),
                x + w / 2, y + h / 2 - 4, 0xFF8794BA);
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
        if (inside(mouseX, mouseY, clearX, clearY, clearW, clearH)) {
            ClientAbilityState.clearSelection();
            ModNetwork.CHANNEL.sendToServer(new SelectAbilityPacket(-1));
        } else if (inside(mouseX, mouseY, atomicX, atomicY, atomicW, atomicH)) {
            ClientAbilityState.selectLocally(0);
            ModNetwork.CHANNEL.sendToServer(new SelectAbilityPacket(0));
            if (minecraft != null) minecraft.setScreen(null);
        }
        return true;
    }

    @Override public void onClose() { if (minecraft != null) minecraft.setScreen(null); }
    @Override public boolean isPauseScreen() { return false; }
}
