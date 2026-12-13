package io.github.suunxh.caport.fabric;

import io.github.suunxh.housingteleporthelper.core.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class CaportConfigScreen extends Screen {
    public static final int HUD_HEIGHT = 16;
    private final Screen parent;
    private final FabricConfiguration config;
    private boolean draggingHud;
    private int dragOffsetX, dragOffsetY;

    public CaportConfigScreen(Screen parent, FabricConfiguration config) {
        super(Component.literal("Caport Settings"));
        this.parent = parent; this.config = config;
    }

    @Override public boolean isPauseScreen() { return false; }

    private String label(int id) {
        return PracticeHudConfig.settingLabel(id, config.emeraldSlot, config.redDyeSlot, config.hudEnabled,
                config.targetRange, config.localHudColor, config.realHudColor, config.cooldownTicks, config.localFlightEnabled, config.freecamSpeed, config.slimeballSlot);
    }

    private void toggle(int id, Button b) {
        switch (id) {
            case 0 -> config.emeraldSlot = PracticeHudConfig.nextDistinctSlot(config.emeraldSlot, config.redDyeSlot, config.slimeballSlot);
            case 1 -> config.redDyeSlot = PracticeHudConfig.nextDistinctSlot(config.redDyeSlot, config.emeraldSlot, config.slimeballSlot);
            case 2 -> config.hudEnabled = !config.hudEnabled;
            case 3 -> config.targetRange = PracticeHudConfig.cycleTargetRange(config.targetRange);
            case 4 -> config.localHudColor = PracticeHudConfig.cycleColor(config.localHudColor);
            case 5 -> config.realHudColor = PracticeHudConfig.cycleColor(config.realHudColor);
            case 6 -> config.cooldownTicks = PracticeHudConfig.cycleCooldown(config.cooldownTicks);
            case 7 -> config.localFlightEnabled = !config.localFlightEnabled;
            case 8 -> config.freecamSpeed = PracticeHudConfig.cycleFreecamSpeed(config.freecamSpeed);
            default -> config.slimeballSlot = PracticeHudConfig.nextDistinctSlot(config.slimeballSlot, config.emeraldSlot, config.redDyeSlot);
        }
        b.setMessage(Component.literal(label(id)));
    }

    @Override protected void init() {
        int left = width / 2 - 155, right = width / 2 + 5, top = height / 6 + 24;
        for (int i = 0; i < 10; i++) {
            final int id = i;
            addRenderableWidget(Button.builder(Component.literal(label(i)), b -> toggle(id, b)).bounds((i & 1) == 0 ? left : right, top + (i >> 1) * 26, 150, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(width / 2 - 100, top + 130, 200, 20).build());
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
        super.extractRenderState(g, mx, my, pt);
        g.centeredText(font, "Caport Settings", width / 2, height / 6 - 4, 0xFFFFFFFF);
        g.centeredText(font, "Drag the HUD preview box to reposition it. Keybinds are in Options -> Controls.", width / 2, height / 6 + 10, 0xFFAAAAAA);
        if (config.hudEnabled) drawPracticeHud(g, font, PracticeMode.LOCAL.label(), config.localHudColor, config.hudX, config.hudY, width, height, true);
    }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (e.button() == 0 && config.hudEnabled) {
            int bw = hudWidth(font, PracticeMode.LOCAL.label()), hx = PracticeHudConfig.pixelCoord(config.hudX, width, bw), hy = PracticeHudConfig.pixelCoord(config.hudY, height, HUD_HEIGHT);
            if (e.x() >= hx && e.x() <= hx + bw && e.y() >= hy && e.y() <= hy + HUD_HEIGHT) {
                draggingHud = true; dragOffsetX = (int) e.x() - hx; dragOffsetY = (int) e.y() - hy; return true;
            }
        }
        return super.mouseClicked(e, dbl);
    }

    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (draggingHud) {
            config.hudX = PracticeHudConfig.toNormalized((int) e.x() - dragOffsetX, width, hudWidth(font, PracticeMode.LOCAL.label()));
            config.hudY = PracticeHudConfig.toNormalized((int) e.y() - dragOffsetY, height, HUD_HEIGHT);
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override public boolean mouseReleased(MouseButtonEvent e) { if (draggingHud) { draggingHud = false; config.save(); return true; } return super.mouseReleased(e); }
    @Override public void onClose() { config.save(); if (minecraft != null) minecraft.gui.setScreen(parent); }
    public static int hudWidth(Font font, String label) { return Math.max(88, font.width(label) + 14); }

    public static void drawPracticeHud(GuiGraphicsExtractor g, Font font, String label, int rgb, double nx, double ny, int sw, int sh, boolean preview) {
        int bw = hudWidth(font, label), x = PracticeHudConfig.pixelCoord(nx, sw, bw), y = PracticeHudConfig.pixelCoord(ny, sh, HUD_HEIGHT), argb = 0xFF000000 | (rgb & 0xFFFFFF);
        g.fill(x, y, x + bw, y + HUD_HEIGHT, preview ? 0xCC181820 : 0xAA101016); g.fill(x, y, x + 3, y + HUD_HEIGHT, argb); g.text(font, label, x + 7, y + 4, argb, true);
    }
}
