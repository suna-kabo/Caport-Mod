package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.PracticeHudConfig;
import io.github.suunxh.housingteleporthelper.core.PracticeMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.*;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class CaportGuiHooks {
    public static final int PAUSE_BUTTON_ID = 42069;
    public static final int HUD_HEIGHT = 16;
    private final ModConfiguration config;
    private final KeybindHandler handler;
    private final ItemStack virtualEmerald = new ItemStack(Items.emerald), virtualRedDye = new ItemStack(Items.dye, 1, 1), virtualSlimeball = new ItemStack(Items.slime_ball);

    public CaportGuiHooks(ModConfiguration config, KeybindHandler handler) { this.config = config; this.handler = handler; }

    @SubscribeEvent public void onInitGui(GuiScreenEvent.InitGuiEvent.Post e) {
        if (e.gui instanceof GuiIngameMenu) e.buttonList.add(new GuiButton(PAUSE_BUTTON_ID, e.gui.width / 2 + 104, e.gui.height / 4 + 8, 70, 20, "Caport"));
        else if (e.gui instanceof GuiOptions) e.buttonList.add(new GuiButton(PAUSE_BUTTON_ID, e.gui.width - 78, 8, 70, 20, "Caport"));
    }

    @SubscribeEvent public void onActionPerformed(GuiScreenEvent.ActionPerformedEvent.Post e) {
        if ((e.gui instanceof GuiIngameMenu || e.gui instanceof GuiOptions) && e.button.id == PAUSE_BUTTON_ID)
            Minecraft.getMinecraft().displayGuiScreen(new CaportConfigScreen(e.gui, config));
    }

    @SubscribeEvent public void onMouseInput(MouseEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        int use = mc.gameSettings.keyBindUseItem.getKeyCode();
        boolean isUse = (use < 0 && e.button == use + 100) || e.button == 1;
        if (handler.isCameraDetached() && mc.currentScreen == null && mc.inGameHasFocus) {
            if (handler.activeMode() == PracticeMode.LOCAL && e.dwheel != 0 && handler.handleMouseWheel(e.dwheel)) { e.setCanceled(true); return; }
            int atk = mc.gameSettings.keyBindAttack.getKeyCode(), pick = mc.gameSettings.keyBindPickBlock.getKeyCode();
            boolean isAtk = (atk < 0 && e.button == atk + 100) || e.button == 0;
            boolean isPick = (pick < 0 && e.button == pick + 100) || e.button == 2;
            if (isUse || isAtk || isPick) { if (isUse && e.buttonstate) handler.handlePracticeRightClick(); e.setCanceled(true); }
            return;
        }
        if (isUse && e.buttonstate && handler.handlePracticeRightClick()) e.setCanceled(true);
    }

    @SubscribeEvent public void onPlayerInteract(PlayerInteractEvent e) {
        if (e.entityPlayer == Minecraft.getMinecraft().thePlayer && (handler.isCameraDetached()
                || (handler.activeMode() == PracticeMode.REAL && handler.isHoldingVirtualTool()))) e.setCanceled(true);
    }

    @SubscribeEvent public void onRenderOverlay(RenderGameOverlayEvent.Text e) {
        PracticeMode mode = handler.activeMode(); boolean fc = handler.isFreecamActive();
        if (!config.hudEnabled || (mode == PracticeMode.NONE && !fc) || Minecraft.getMinecraft().currentScreen instanceof CaportConfigScreen) return;
        int color = mode == PracticeMode.LOCAL ? config.localHudColor : mode == PracticeMode.REAL ? config.realHudColor : PracticeHudConfig.DEFAULT_FREECAM_COLOR;
        drawPracticeHud(Minecraft.getMinecraft().fontRendererObj, PracticeHudConfig.hudLabel(mode, fc), color,
                config.hudX, config.hudY, e.resolution.getScaledWidth(), e.resolution.getScaledHeight(), false);
    }

    @SubscribeEvent public void onRenderHotbarPost(RenderGameOverlayEvent.Post e) {
        Minecraft mc = Minecraft.getMinecraft();
        PracticeMode mode = handler.activeMode();
        if (e.type != RenderGameOverlayEvent.ElementType.HOTBAR || mode == PracticeMode.NONE || mc.thePlayer == null) return;
        int baseX = e.resolution.getScaledWidth() / 2 - 91, y = e.resolution.getScaledHeight() - 19;
        drawVirtualHotbarItem(mc, baseX + 3 + (config.emeraldSlot - 1) * 20, y, virtualEmerald, 0xFF55FF55);
        drawVirtualHotbarItem(mc, baseX + 3 + (config.redDyeSlot - 1) * 20, y, virtualRedDye, 0xFFFF5555);
        if (mode == PracticeMode.LOCAL) {
            drawVirtualHotbarItem(mc, baseX + 3 + (config.slimeballSlot - 1) * 20, y, virtualSlimeball, 0xFF88FF55);
            int sx = baseX + 2 + handler.localSelectedSlot() * 20, color = 0xFF000000 | (config.localHudColor & 0xFFFFFF);
            Gui.drawRect(sx, y - 2, sx + 18, y - 1, color);
            Gui.drawRect(sx, y + 17, sx + 18, y + 18, color);
        }
    }

    private static void drawVirtualHotbarItem(Minecraft mc, int x, int y, ItemStack stack, int accent) {
        Gui.drawRect(x - 1, y - 1, x + 17, y + 17, 0x88101016);
        Gui.drawRect(x - 1, y - 1, x + 17, y, accent);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        RenderHelper.enableGUIStandardItemLighting();
        GlStateManager.enableRescaleNormal();
        mc.getRenderItem().renderItemAndEffectIntoGUI(stack, x, y);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
    }

    public static int hudWidth(FontRenderer font, String label) { return Math.max(88, font.getStringWidth(label) + 14); }

    public static void drawPracticeHud(FontRenderer font, String label, int rgb, double nx, double ny, int sw, int sh, boolean preview) {
        int boxW = hudWidth(font, label), x = PracticeHudConfig.pixelCoord(nx, sw, boxW), y = PracticeHudConfig.pixelCoord(ny, sh, HUD_HEIGHT);
        int argb = 0xFF000000 | (rgb & 0xFFFFFF);
        Gui.drawRect(x, y, x + boxW, y + HUD_HEIGHT, preview ? 0xCC181820 : 0xAA101016);
        Gui.drawRect(x, y, x + 3, y + HUD_HEIGHT, argb);
        font.drawStringWithShadow(label, x + 7, y + 4, argb);
    }
}
