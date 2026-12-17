package com.example.minichaos.client;

import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.SelectAbilityPacket;
import com.example.minichaos.registry.ModItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Custom cosmic ability selector. Selection arms a skill; left-click casts it afterwards. */
public final class AbilityMenuScreen extends Screen {
    private static final int METEOR_RAIN = 0;
    private static final int SPEED = 1;
    private static final int JUMP = 2;
    private static final int LEVITATION = 3;
    private static final int MAGIC_BURST = 4;
    private static final int FIREWORKS = 5;
    private static final int CELESTIAL_JUDGMENT = 6;
    private static final ItemStack[] ICONS = {
            new ItemStack(Items.MAGMA_BLOCK),
            new ItemStack(Items.SUGAR),
            new ItemStack(Items.RABBIT_FOOT),
            new ItemStack(Items.PHANTOM_MEMBRANE),
            new ItemStack(Items.ENDER_EYE),
            new ItemStack(Items.FIREWORK_ROCKET),
            new ItemStack(ModItems.CHAOS_ORB.get())
    };

    private int panelX, panelY, panelW, panelH;
    private int cardW, cardH, gridX, gridY, gap;
    private float scale;

    public AbilityMenuScreen() {
        super(Component.translatable("screen.mini_chaos.abilities.title"));
    }

    @Override
    protected void init() {
        super.init();
        scale = (float) Math.min(1.0, Math.min((width - 20.0) / 560.0, (height - 20.0) / 390.0));
        scale = Math.max(0.72F, scale);
        panelW = Math.min(width - 16, Math.round(560 * scale));
        panelH = Math.min(height - 16, Math.round(390 * scale));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        gap = Math.max(6, Math.round(8 * scale));
        gridX = panelX + Math.round(16 * scale);
        gridY = panelY + Math.round(67 * scale);
        cardW = (panelW - Math.round(32 * scale) - gap * 2) / 3;
        cardH = Math.max(48, Math.round(58 * scale));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xB8070918);
        drawStars(graphics);

        // Main glass-like panel and layered purple/blue frame.
        graphics.fill(panelX - 2, panelY - 2, panelX + panelW + 2, panelY + panelH + 2, 0xFF6A36B8);
        graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xF20B1027);
        graphics.fill(panelX + 2, panelY + 2, panelX + panelW - 2, panelY + 3, 0xFF9B67FF);
        graphics.fill(panelX + 2, panelY + 4, panelX + panelW - 2, panelY + 5, 0xFF254C91);

        graphics.drawCenteredString(font, Component.translatable("screen.mini_chaos.abilities.title"),
                width / 2, panelY + Math.round(15 * scale), 0xFFE9D8FF);
        graphics.drawCenteredString(font, Component.translatable("screen.mini_chaos.abilities.subtitle"),
                width / 2, panelY + Math.round(34 * scale), 0xFF9AB4E8);

        // Six standard ability cards, preserving all five original Orb abilities individually.
        int[] ids = {METEOR_RAIN, SPEED, JUMP, LEVITATION, MAGIC_BURST, FIREWORKS};
        for (int i = 0; i < ids.length; i++) {
            int col = i % 3;
            int row = i / 3;
            int x = gridX + col * (cardW + gap);
            int y = gridY + row * (cardH + gap);
            drawAbilityCard(graphics, ids[i], x, y, cardW, cardH, mouseX, mouseY, false);
        }

        // Ultimate gets a dedicated full-width frame and accent treatment.
        int ultimateY = gridY + 2 * (cardH + gap) + Math.round(4 * scale);
        drawAbilityCard(graphics, CELESTIAL_JUDGMENT, gridX, ultimateY,
                panelW - Math.round(32 * scale), Math.round(57 * scale), mouseX, mouseY, true);

        int emptyY = ultimateY + Math.round(65 * scale);
        int emptyW = (panelW - Math.round(40 * scale)) / 2;
        drawEmptySlot(graphics, gridX, emptyY, emptyW, Math.round(36 * scale), mouseX, mouseY);
        drawEmptySlot(graphics, gridX + emptyW + Math.round(8 * scale), emptyY,
                emptyW, Math.round(36 * scale), mouseX, mouseY);

        int footerY = panelY + panelH - Math.round(25 * scale);
        graphics.drawString(font, Component.translatable("screen.mini_chaos.abilities.cast_hint"),
                gridX + 2, footerY + 4, 0xFFB9C8EA, false);
        int clearX = panelX + panelW - Math.round(104 * scale);
        int clearW = Math.round(88 * scale);
        boolean clearHover = inside(mouseX, mouseY, clearX, footerY, clearW, Math.round(18 * scale));
        graphics.fill(clearX, footerY, clearX + clearW, footerY + Math.round(18 * scale),
                clearHover ? 0xFF563477 : 0xFF241B3C);
        graphics.drawCenteredString(font, Component.translatable("screen.mini_chaos.abilities.clear"),
                clearX + clearW / 2, footerY + 5, 0xFFE8D9FF);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawAbilityCard(GuiGraphics g, int id, int x, int y, int w, int h,
                                 int mouseX, int mouseY, boolean ultimate) {
        boolean hovered = inside(mouseX, mouseY, x, y, w, h);
        boolean selected = ClientAbilityState.selectedId() == id;
        int cooldown = ClientAbilityState.cooldown(id);
        int border = selected ? 0xFFB8A0FF : (ultimate ? 0xFF9C55FF : 0xFF4B5E9D);
        if (hovered) border = 0xFFD6B4FF;
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1,
                cooldown > 0 ? 0xF21A1B32 : (hovered ? 0xF52A2350 : 0xF5151B36));
        if (ultimate) {
            g.fill(x + 2, y + 2, x + w - 2, y + 4, 0xFFB56BFF);
        }

        ItemStack icon = iconFor(id);
        g.renderItem(icon, x + 9, y + Math.max(6, (h - 16) / 2));
        int textX = x + 34;
        int nameColor = ultimate ? 0xFFFFD8FF : 0xFFE3E9FF;
        g.drawString(font, Component.translatable(nameKey(id)), textX, y + 8, nameColor, false);
        g.drawString(font, Component.translatable(descriptionKey(id)), textX, y + 21,
                0xFF9BAED5, false);

        if (cooldown > 0) {
            String cd = Component.translatable("screen.mini_chaos.abilities.cooldown",
                    (cooldown + 19) / 20).getString();
            g.drawString(font, cd, textX, y + h - 13, 0xFFFFB6D6, false);
            int barX = textX;
            int barY = y + h - 3;
            int barW = Math.max(20, w - (textX - x) - 8);
            g.fill(barX, barY, barX + barW, barY + 2, 0xFF24152E);
            int total = id == CELESTIAL_JUDGMENT ? 900 : (id == METEOR_RAIN ? 600 : 60);
            int filled = (int) (barW * Math.min(1.0, cooldown / (double) total));
            g.fill(barX, barY, barX + filled, barY + 2, 0xFFB34BDF);
        } else {
            g.drawString(font, Component.translatable("screen.mini_chaos.abilities.ready"),
                    textX, y + h - 12, 0xFF91E9D1, false);
        }
    }

    private void drawEmptySlot(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, h);
        g.fill(x, y, x + w, y + h, hover ? 0xFF46547C : 0xFF27304D);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xB60D142A);
        g.drawCenteredString(font, Component.translatable("screen.mini_chaos.abilities.empty"),
                x + w / 2, y + (h - 8) / 2, 0xFF66769F);
    }

    private void drawStars(GuiGraphics g) {
        // Deterministic sparse stars: no random allocations or per-frame RNG.
        for (int i = 0; i < 34; i++) {
            int x = Math.floorMod(i * 97 + 31, Math.max(1, width));
            int y = Math.floorMod(i * 53 + 17, Math.max(1, height));
            int color = (i % 4 == 0) ? 0x665B8EEA : 0x553A3F86;
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private ItemStack iconFor(int id) {
        return id >= 0 && id < ICONS.length ? ICONS[id] : ItemStack.EMPTY;
    }

    private static String nameKey(int id) {
        return "screen.mini_chaos.abilities." + switch (id) {
            case METEOR_RAIN -> "meteor.name";
            case SPEED -> "speed.name";
            case JUMP -> "jump.name";
            case LEVITATION -> "levitation.name";
            case MAGIC_BURST -> "magic.name";
            case FIREWORKS -> "fireworks.name";
            default -> "celestial.name";
        };
    }

    private static String descriptionKey(int id) {
        return "screen.mini_chaos.abilities." + switch (id) {
            case METEOR_RAIN -> "meteor.desc";
            case SPEED -> "speed.desc";
            case JUMP -> "jump.desc";
            case LEVITATION -> "levitation.desc";
            case MAGIC_BURST -> "magic.desc";
            case FIREWORKS -> "fireworks.desc";
            default -> "celestial.desc";
        };
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // The screen consumes every mouse button while open, so world attack/use never leaks through.
        if (button != 0) return true;

        int[] ids = {METEOR_RAIN, SPEED, JUMP, LEVITATION, MAGIC_BURST, FIREWORKS};
        for (int i = 0; i < ids.length; i++) {
            int col = i % 3;
            int row = i / 3;
            int x = gridX + col * (cardW + gap);
            int y = gridY + row * (cardH + gap);
            if (inside(mouseX, mouseY, x, y, cardW, cardH)) {
                select(ids[i]);
                return true;
            }
        }

        int ultimateY = gridY + 2 * (cardH + gap) + Math.round(4 * scale);
        int ultimateW = panelW - Math.round(32 * scale);
        int ultimateH = Math.round(57 * scale);
        if (inside(mouseX, mouseY, gridX, ultimateY, ultimateW, ultimateH)) {
            select(CELESTIAL_JUDGMENT);
            return true;
        }

        int footerY = panelY + panelH - Math.round(25 * scale);
        int clearX = panelX + panelW - Math.round(104 * scale);
        int clearW = Math.round(88 * scale);
        if (inside(mouseX, mouseY, clearX, footerY, clearW, Math.round(18 * scale))) {
            ClientAbilityState.clearSelection();
            ModNetwork.CHANNEL.sendToServer(new SelectAbilityPacket(-1));
            return true;
        }
        return true;
    }

    private void select(int id) {
        int cooldown = ClientAbilityState.cooldown(id);
        if (cooldown > 0) {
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

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(null);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
