package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.PracticeHudConfig;
import io.github.suunxh.housingteleporthelper.core.PracticeMode;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import java.io.IOException;

public final class CaportConfigScreen extends GuiScreen {
    private static final int BTN_EMERALD = 1;
    private static final int BTN_RED_DYE = 2;
    private static final int BTN_HUD_ENABLED = 3;
    private static final int BTN_LOCAL_COLOR = 4;
    private static final int BTN_REAL_COLOR = 5;
    private static final int BTN_TARGET_RANGE = 6;
    private static final int BTN_COOLDOWN = 7;
    private static final int BTN_YAW_PITCH = 8;
    private static final int BTN_DONE = 9;

    private final GuiScreen parent;
    private final ModConfiguration config;
    private boolean draggingHud;
    private int dragOffsetX, dragOffsetY;

    public CaportConfigScreen(GuiScreen parent, ModConfiguration config) {
        this.parent = parent;
        this.config = config;
    }

    @Override public boolean doesGuiPauseGame() { return false; }

    @Override public void initGui() {
        buttonList.clear();
        int left = width / 2 - 155;
        int right = width / 2 + 5;
        int top = height / 6 + 24;
        buttonList.add(new GuiButton(BTN_EMERALD, left, top, 150, 20, emeraldText()));
        buttonList.add(new GuiButton(BTN_RED_DYE, right, top, 150, 20, redDyeText()));
        buttonList.add(new GuiButton(BTN_HUD_ENABLED, left, top + 26, 150, 20, hudText()));
        buttonList.add(new GuiButton(BTN_YAW_PITCH, right, top + 26, 150, 20, yawPitchText()));
        buttonList.add(new GuiButton(BTN_LOCAL_COLOR, left, top + 52, 150, 20, localColorText()));
        buttonList.add(new GuiButton(BTN_REAL_COLOR, right, top + 52, 150, 20, realColorText()));
        buttonList.add(new GuiButton(BTN_TARGET_RANGE, left, top + 78, 150, 20, rangeText()));
        buttonList.add(new GuiButton(BTN_COOLDOWN, right, top + 78, 150, 20, cooldownText()));
        buttonList.add(new GuiButton(BTN_DONE, width / 2 - 100, top + 118, 200, 20, "Done"));
    }

    @Override protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case BTN_EMERALD:
                config.emeraldSlot = PracticeHudConfig.nextDistinctSlot(config.emeraldSlot, config.redDyeSlot);
                button.displayString = emeraldText();
                break;
            case BTN_RED_DYE:
                config.redDyeSlot = PracticeHudConfig.nextDistinctSlot(config.redDyeSlot, config.emeraldSlot);
                button.displayString = redDyeText();
                break;
            case BTN_HUD_ENABLED:
                config.hudEnabled = !config.hudEnabled;
                button.displayString = hudText();
                break;
            case BTN_LOCAL_COLOR:
                config.localHudColor = PracticeHudConfig.cycleColor(config.localHudColor);
                button.displayString = localColorText();
                break;
            case BTN_REAL_COLOR:
                config.realHudColor = PracticeHudConfig.cycleColor(config.realHudColor);
                button.displayString = realColorText();
                break;
            case BTN_TARGET_RANGE:
                config.targetRange = PracticeHudConfig.cycleTargetRange(config.targetRange);
                button.displayString = rangeText();
                break;
            case BTN_COOLDOWN:
                config.cooldownTicks = PracticeHudConfig.cycleCooldown(config.cooldownTicks);
                button.displayString = cooldownText();
                break;
            case BTN_YAW_PITCH:
                config.includeYawPitch = !config.includeYawPitch;
                button.displayString = yawPitchText();
                break;
            case BTN_DONE:
                config.save();
                mc.displayGuiScreen(parent);
                break;
            default:
                break;
        }
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, "Caport Settings", width / 2, height / 6 - 4, 0xFFFFFF);
        drawCenteredString(fontRendererObj, "Drag the HUD preview box to reposition it. Keybinds are in Options -> Controls.", width / 2, height / 6 + 10, 0xAAAAAA);
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (config.hudEnabled) {
            CaportGuiHooks.drawPracticeHud(fontRendererObj, PracticeMode.LOCAL, config.localHudColor,
                    config.hudX, config.hudY, width, height, true);
        }
    }

    @Override protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0 && config.hudEnabled) {
            int boxW = CaportGuiHooks.hudWidth(fontRendererObj, PracticeMode.LOCAL);
            int boxH = CaportGuiHooks.HUD_HEIGHT;
            int hx = PracticeHudConfig.pixelCoord(config.hudX, width, boxW);
            int hy = PracticeHudConfig.pixelCoord(config.hudY, height, boxH);
            if (mouseX >= hx && mouseX <= hx + boxW && mouseY >= hy && mouseY <= hy + boxH) {
                draggingHud = true;
                dragOffsetX = mouseX - hx;
                dragOffsetY = mouseY - hy;
                return;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (draggingHud) {
            int boxW = CaportGuiHooks.hudWidth(fontRendererObj, PracticeMode.LOCAL);
            int boxH = CaportGuiHooks.HUD_HEIGHT;
            config.hudX = PracticeHudConfig.toNormalized(mouseX - dragOffsetX, width, boxW);
            config.hudY = PracticeHudConfig.toNormalized(mouseY - dragOffsetY, height, boxH);
            return;
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (draggingHud) {
            draggingHud = false;
            config.save();
        }
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override public void onGuiClosed() {
        config.save();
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
