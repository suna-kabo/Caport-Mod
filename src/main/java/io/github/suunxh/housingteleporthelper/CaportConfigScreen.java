package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.*;
import net.minecraft.client.gui.*;
import java.io.IOException;

public final class CaportConfigScreen extends GuiScreen {
    private final GuiScreen parent;
    private final ModConfiguration config;
    private boolean draggingHud;
    private int dragOffsetX, dragOffsetY;

    public CaportConfigScreen(GuiScreen parent, ModConfiguration config) { this.parent = parent; this.config = config; }
    @Override public boolean doesGuiPauseGame() { return false; }

    private String label(int id) {
        return PracticeHudConfig.settingLabel(id, config.emeraldSlot, config.redDyeSlot, config.hudEnabled,
                config.targetRange, config.localHudColor, config.realHudColor, config.cooldownTicks, config.localFlightEnabled, config.freecamSpeed, config.slimeballSlot);
    }

    @Override public void initGui() {
        buttonList.clear();
        int left = width / 2 - 155, right = width / 2 + 5, top = height / 6 + 24;
        for (int i = 0; i < 10; i++) buttonList.add(new GuiButton(i, (i & 1) == 0 ? left : right, top + (i >> 1) * 26, 150, 20, label(i)));
        buttonList.add(new GuiButton(10, width / 2 - 100, top + 130, 200, 20, "Done"));
    }

    @Override protected void actionPerformed(GuiButton b) {
        switch (b.id) {
            case 0: config.emeraldSlot = PracticeHudConfig.nextDistinctSlot(config.emeraldSlot, config.redDyeSlot, config.slimeballSlot); break;
            case 1: config.redDyeSlot = PracticeHudConfig.nextDistinctSlot(config.redDyeSlot, config.emeraldSlot, config.slimeballSlot); break;
            case 2: config.hudEnabled = !config.hudEnabled; break;
            case 3: config.targetRange = PracticeHudConfig.cycleTargetRange(config.targetRange); break;
            case 4: config.localHudColor = PracticeHudConfig.cycleColor(config.localHudColor); break;
            case 5: config.realHudColor = PracticeHudConfig.cycleColor(config.realHudColor); break;
            case 6: config.cooldownTicks = PracticeHudConfig.cycleCooldown(config.cooldownTicks); break;
            case 7: config.localFlightEnabled = !config.localFlightEnabled; break;
            case 8: config.freecamSpeed = PracticeHudConfig.cycleFreecamSpeed(config.freecamSpeed); break;
            case 9: config.slimeballSlot = PracticeHudConfig.nextDistinctSlot(config.slimeballSlot, config.emeraldSlot, config.redDyeSlot); break;
            case 10: config.save(); mc.displayGuiScreen(parent); return;
            default: return;
        }
        b.displayString = label(b.id);
    }

    @Override public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, "Caport Settings", width / 2, height / 6 - 4, 0xFFFFFF);
        drawCenteredString(fontRendererObj, "Drag the HUD preview box to reposition it. Keybinds are in Options -> Controls.", width / 2, height / 6 + 10, 0xAAAAAA);
        super.drawScreen(mx, my, pt);
        if (config.hudEnabled) CaportGuiHooks.drawPracticeHud(fontRendererObj, PracticeMode.LOCAL.label(), config.localHudColor, config.hudX, config.hudY, width, height, true);
    }

    @Override protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (btn == 0 && config.hudEnabled) {
            int bw = CaportGuiHooks.hudWidth(fontRendererObj, PracticeMode.LOCAL.label()), bh = CaportGuiHooks.HUD_HEIGHT;
            int hx = PracticeHudConfig.pixelCoord(config.hudX, width, bw), hy = PracticeHudConfig.pixelCoord(config.hudY, height, bh);
            if (mx >= hx && mx <= hx + bw && my >= hy && my <= hy + bh) { draggingHud = true; dragOffsetX = mx - hx; dragOffsetY = my - hy; return; }
        }
        super.mouseClicked(mx, my, btn);
    }

    @Override protected void mouseClickMove(int mx, int my, int btn, long t) {
        if (draggingHud) {
            int bw = CaportGuiHooks.hudWidth(fontRendererObj, PracticeMode.LOCAL.label());
            config.hudX = PracticeHudConfig.toNormalized(mx - dragOffsetX, width, bw);
            config.hudY = PracticeHudConfig.toNormalized(my - dragOffsetY, height, CaportGuiHooks.HUD_HEIGHT);
            return;
        }
        super.mouseClickMove(mx, my, btn, t);
    }

    @Override protected void mouseReleased(int mx, int my, int st) { if (draggingHud) { draggingHud = false; config.save(); } super.mouseReleased(mx, my, st); }
    @Override public void onGuiClosed() { config.save(); }
}
