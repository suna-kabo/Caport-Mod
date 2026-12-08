package io.github.suunxh.caport.fabric;

import io.github.suunxh.housingteleporthelper.core.PracticeHudConfig;
import io.github.suunxh.housingteleporthelper.core.PracticeMode;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
        this.parent = parent;
        this.config = config;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int top = this.height / 6 + 24;

        addRenderableWidget(Button.builder(Component.literal(emeraldText()), b -> {
            config.emeraldSlot = PracticeHudConfig.nextDistinctSlot(config.emeraldSlot, config.redDyeSlot);
            b.setMessage(Component.literal(emeraldText()));
        }).bounds(left, top, 150, 20).build());

        addRenderableWidget(Button.builder(Component.literal(redDyeText()), b -> {
            config.redDyeSlot = PracticeHudConfig.nextDistinctSlot(config.redDyeSlot, config.emeraldSlot);
            b.setMessage(Component.literal(redDyeText()));
        }).bounds(right, top, 150, 20).build());

        addRenderableWidget(Button.builder(Component.literal(hudText()), b -> {
            config.hudEnabled = !config.hudEnabled;
            b.setMessage(Component.literal(hudText()));
        }).bounds(left, top + 26, 150, 20).build());

        addRenderableWidget(Button.builder(Component.literal(yawPitchText()), b -> {
            config.includeYawPitch = !config.includeYawPitch;
            b.setMessage(Component.literal(yawPitchText()));
        }).bounds(right, top + 26, 150, 20).build());

        addRenderableWidget(Button.builder(Component.literal(localColorText()), b -> {
            config.localHudColor = PracticeHudConfig.cycleColor(config.localHudColor);
            b.setMessage(Component.literal(localColorText()));
        }).bounds(left, top + 52, 150, 20).build());

        addRenderableWidget(Button.builder(Component.literal(realColorText()), b -> {
            config.realHudColor = PracticeHudConfig.cycleColor(config.realHudColor);
            b.setMessage(Component.literal(realColorText()));
        }).bounds(right, top + 52, 150, 20).build());

        addRenderableWidget(Button.builder(Component.literal(rangeText()), b -> {
            config.targetRange = PracticeHudConfig.cycleTargetRange(config.targetRange);
            b.setMessage(Component.literal(rangeText()));
        }).bounds(left, top + 78, 150, 20).build());

        addRenderableWidget(Button.builder(Component.literal(cooldownText()), b -> {
            config.cooldownTicks = PracticeHudConfig.cycleCooldown(config.cooldownTicks);
            b.setMessage(Component.literal(cooldownText()));
        }).bounds(right, top + 78, 150, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(this.width / 2 - 100, top + 118, 200, 20).build());
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, "Caport Settings", this.width / 2, this.height / 6 - 4, 0xFFFFFFFF);
        graphics.centeredText(this.font, "Drag the HUD preview box to reposition it. Keybinds are in Options -> Controls.",
                this.width / 2, this.height / 6 + 10, 0xFFAAAAAA);
        if (config.hudEnabled) {
            drawPracticeHud(graphics, this.font, PracticeMode.LOCAL, config.localHudColor,
                    config.hudX, config.hudY, this.width, this.height, true);
        }
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && config.hudEnabled) {
            int boxW = hudWidth(this.font, PracticeMode.LOCAL);
            int hx = PracticeHudConfig.pixelCoord(config.hudX, this.width, boxW);
            int hy = PracticeHudConfig.pixelCoord(config.hudY, this.height, HUD_HEIGHT);
            if (event.x() >= hx && event.x() <= hx + boxW && event.y() >= hy && event.y() <= hy + HUD_HEIGHT) {
                draggingHud = true;
                dragOffsetX = (int) event.x() - hx;
                dragOffsetY = (int) event.y() - hy;
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingHud) {
            int boxW = hudWidth(this.font, PracticeMode.LOCAL);
            config.hudX = PracticeHudConfig.toNormalized((int) event.x() - dragOffsetX, this.width, boxW);
            config.hudY = PracticeHudConfig.toNormalized((int) event.y() - dragOffsetY, this.height, HUD_HEIGHT);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingHud) {
            draggingHud = false;
            config.save();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override public void onClose() {
        config.save();
        if (this.minecraft != null) this.minecraft.gui.setScreen(this.parent);
    }

    public static int hudWidth(Font font, PracticeMode mode) {
        return Math.max(88, font.width(mode.label()) + 14);
    }

    public static void drawPracticeHud(GuiGraphicsExtractor graphics, Font font, PracticeMode mode, int rgb,
                                       double normX, double normY, int screenW, int screenH, boolean preview) {
        String label = mode.label();
        int boxW = hudWidth(font, mode);
        int x = PracticeHudConfig.pixelCoord(normX, screenW, boxW);
        int y = PracticeHudConfig.pixelCoord(normY, screenH, HUD_HEIGHT);
        int argb = 0xFF000000 | (rgb & 0xFFFFFF);
        graphics.fill(x, y, x + boxW, y + HUD_HEIGHT, preview ? 0xCC181820 : 0xAA101016);
        graphics.fill(x, y, x + 3, y + HUD_HEIGHT, argb);
        graphics.text(font, label, x + 7, y + 4, argb, true);
    }

    private String emeraldText() { return "Emerald Slot: " + config.emeraldSlot; }
    private String redDyeText() { return "Red Dye Slot: " + config.redDyeSlot; }
    private String hudText() { return "Practice HUD: " + (config.hudEnabled ? "ON" : "OFF"); }
    private String localColorText() { return "Local Color: " + PracticeHudConfig.colorName(config.localHudColor); }
    private String realColorText() { return "Real Color: " + PracticeHudConfig.colorName(config.realHudColor); }
    private String rangeText() { return "TP Max Range: " + (int) config.targetRange; }
    private String cooldownText() { return "TP Cooldown: " + config.cooldownTicks + "t"; }
    private String yawPitchText() { return "/tp Yaw/Pitch: " + (config.includeYawPitch ? "ON" : "OFF"); }
}
