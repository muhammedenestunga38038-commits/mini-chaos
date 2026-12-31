package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.ability.AbilitySelectionManager;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.RequestAbilityMenuStatePacket;
import com.example.minichaos.network.SelectAbilityPacket;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

/** Circular technique wheel. Add a name and colour to the arrays to add a technique. */
public final class AbilityMenuScreen extends Screen {
    private static final String[] ABILITIES = {"hollow_purple", "unlimited_blade_works", "tengai_shinsei", "phoenix", "atomic"};
    private static final int[] IDS = {1, 2, 3, 4, 0};
    private static final int[] ACCENTS = {0xFFB57BFF, 0xFFE0474A, 0xFFFF8A2A, 0xFFFFC233, 0xFF8FB4FF};

    private final float[] hover = new float[ABILITIES.length];
    private long lastFrame = System.nanoTime();
    private int ticks, pointed = -1;

    public AbilityMenuScreen() {
        super(Component.translatable("screen.mini_chaos.abilities.title"));
    }

    private float radius() {
        return Math.min(height * 0.34F, width * 0.24F);
    }

    private float slotX(int i) {
        return width / 2.0F + (float) Math.sin(i * Math.PI * 2.0D / ABILITIES.length) * radius();
    }

    private float slotY(int i) {
        return height / 2.0F - (float) Math.cos(i * Math.PI * 2.0D / ABILITIES.length) * radius() - 6.0F;
    }

    /** The technique in the mouse's direction; none while the pointer rests on the centre orb. */
    private int sector(double mx, double my) {
        double dx = mx - width / 2.0D, dy = my - height / 2.0D;
        if (dx * dx + dy * dy < 20 * 20) return -1;
        double angle = Math.atan2(dx, -dy);
        int n = ABILITIES.length;
        return Math.floorMod((int) Math.round(angle / (Math.PI * 2.0D / n)), n);
    }

    @Override
    public void tick() {
        if (++ticks % 10 == 0) ModNetwork.CHANNEL.sendToServer(new RequestAbilityMenuStatePacket());
        // The player keeps walking while the wheel is open.
        long window = minecraft.getWindow().getWindow();
        KeyMapping[] movement = {minecraft.options.keyUp, minecraft.options.keyDown, minecraft.options.keyLeft,
                minecraft.options.keyRight, minecraft.options.keyJump, minecraft.options.keySprint,
                minecraft.options.keyShift};
        for (KeyMapping key : movement) {
            InputConstants.Key bound = key.getKey();
            if (bound.getType() == InputConstants.Type.KEYSYM && bound.getValue() > 0) {
                key.setDown(InputConstants.isKeyDown(window, bound.getValue()));
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        float dt = Math.min(0.1F, (now - lastFrame) / 1.0e9F);
        lastFrame = now;
        float spin = (float) ((now / 1.0e9D) % 360.0D);
        pointed = sector(mouseX, mouseY);
        g.fillGradient(0, 0, width, height, 0x70070214, 0x90150830);
        RenderSystem.enableBlend();

        // rotating wheel of rings and runes
        float size = radius() * 2.75F;
        g.pose().pushPose();
        g.pose().translate(width / 2.0F, height / 2.0F - 6.0F, 0.0F);
        g.pose().mulPose(Axis.ZP.rotationDegrees(spin * 4.0F));
        g.blit(texture("wheel"), (int) (-size / 2), (int) (-size / 2), (int) size, (int) size, 0.0F, 0.0F, 512, 512, 512, 512);
        g.pose().popPose();

        int selected = ClientAbilityState.selectedId();
        for (int i = 0; i < ABILITIES.length; i++) {
            int id = IDS[i];
            boolean active = pointed == i, chosen = selected == id;
            hover[i] += ((active ? 1.0F : chosen ? 0.55F : 0.0F) - hover[i]) * Math.min(1.0F, dt * 14.0F);
            int remaining = ClientAbilityState.cooldown(id);
            int icon = Math.round(radius() * (0.36F + 0.13F * hover[i]));
            int x = Math.round(slotX(i)), y = Math.round(slotY(i));
            if (hover[i] > 0.05F) {
                for (int ring = 3; ring >= 1; ring--) {
                    int half = icon / 2 + ring * 3, alpha = (int) (hover[i] * (80 - ring * 20));
                    g.fill(x - half, y - half + 3, x + half, y + half - 3, (alpha << 24) | (ACCENTS[i] & 0xFFFFFF));
                }
            }
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, remaining > 0 ? 0.4F : 1.0F);
            g.blit(texture("ability_" + ABILITIES[i]), x - icon / 2, y - icon / 2, icon, icon, 0.0F, 0.0F, 256, 256, 256, 256);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            Component name = name(i);
            int w = font.width(name) / 2 + 6, top = y + icon / 2 + 2;
            g.fill(x - w, top, x + w, top + 12, 0xD0140A28);
            g.renderOutline(x - w, top, w * 2, 12, active || chosen ? ACCENTS[i] : 0x806A4AA0);
            g.drawCenteredString(font, name, x, top + 2, 0xFFF4EFFF);
            if (remaining > 0) {
                g.drawCenteredString(font, Component.translatable("screen.mini_chaos.abilities.cooldown", (remaining + 19) / 20),
                        x, top + 13, 0xFFB7AFC8);
            }
        }

        panel(g, 8, 8, 150, 52);
        g.drawString(font, "Chaos Glove", 16, 14, 0xFFEFE4FF);
        g.drawString(font, Component.translatable("screen.mini_chaos.wheel.select"), 16, 28, 0xFFB59BE0);
        g.drawString(font, Component.translatable("screen.mini_chaos.wheel.close"), 16, 40, 0xFFB59BE0);

        int shown = pointed;
        if (shown < 0) for (int i = 0; i < IDS.length; i++) if (IDS[i] == selected) shown = i;
        if (shown >= 0) {
            int w = 132, px = width - w - 8, py = height - 62;
            panel(g, px, py, w, 46);
            g.drawString(font, Component.translatable("screen.mini_chaos.wheel.selected"), px + 8, py + 6, 0xFFB59BE0);
            g.blit(texture("ability_" + ABILITIES[shown]), px + 6, py + 18, 22, 22, 0.0F, 0.0F, 256, 256, 256, 256);
            g.drawString(font, font.plainSubstrByWidth(name(shown).getString(), w - 38), px + 32, py + 25, 0xFFFFFFFF);
            int left = ClientAbilityState.cooldown(IDS[shown]);
            float charge = 1.0F - Math.min(1.0F, left / (float) AbilitySelectionManager.cooldownLength(IDS[shown]));
            g.fill(px + 32, py + 37, px + w - 8, py + 39, 0xFF2A2338);
            g.fill(px + 32, py + 37, px + 32 + Math.round((w - 40) * charge), py + 39, ACCENTS[shown]);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private static ResourceLocation texture(String file) {
        return new ResourceLocation(MiniChaos.MOD_ID, "textures/gui/" + file + ".png");
    }

    private static Component name(int i) {
        return Component.translatable("ability.mini_chaos." + ABILITIES[i] + ".name");
    }

    private static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xD0120828);
        g.renderOutline(x, y, w, h, 0xC09A6CFF);
    }

    private void choose(int slot) {
        ClientAbilityState.selectLocally(IDS[slot]);
        ModNetwork.CHANNEL.sendToServer(new SelectAbilityPacket(IDS[slot]));
        onClose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int slot = sector(mouseX, mouseY);
        if (slot >= 0 && (button == 0 || button == 1)) {
            choose(slot);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key >= GLFW.GLFW_KEY_1 && key < GLFW.GLFW_KEY_1 + ABILITIES.length) {
            choose(key - GLFW.GLFW_KEY_1);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
