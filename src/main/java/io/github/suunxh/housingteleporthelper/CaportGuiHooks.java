package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.PracticeHudConfig;
import io.github.suunxh.housingteleporthelper.core.PracticeMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class CaportGuiHooks {
    public static final int PAUSE_BUTTON_ID = 42069;
    public static final int HUD_HEIGHT = 16;

    private final ModConfiguration config;
    private final KeybindHandler handler;
    private final ItemStack virtualEmerald = new ItemStack(Items.emerald);
    private final ItemStack virtualRedDye = new ItemStack(Items.dye, 1, 1);

    public CaportGuiHooks(ModConfiguration config, KeybindHandler handler) {
        this.config = config;
        this.handler = handler;
    }

    @SubscribeEvent public void onInitGui(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.gui instanceof GuiIngameMenu) {
            event.buttonList.add(new GuiButton(PAUSE_BUTTON_ID,
                    event.gui.width / 2 + 104, event.gui.height / 4 + 24 - 16, 70, 20, "Caport"));
        } else if (event.gui instanceof GuiOptions) {
            event.buttonList.add(new GuiButton(PAUSE_BUTTON_ID,
                    event.gui.width - 78, 8, 70, 20, "Caport"));
        }
    }

    @SubscribeEvent public void onActionPerformed(GuiScreenEvent.ActionPerformedEvent.Post event) {
        if ((event.gui instanceof GuiIngameMenu || event.gui instanceof GuiOptions)
                && event.button.id == PAUSE_BUTTON_ID) {
            Minecraft.getMinecraft().displayGuiScreen(new CaportConfigScreen(event.gui, config));
        }
    }

    @SubscribeEvent public void onMouseInput(MouseEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        int useCode = mc.gameSettings.keyBindUseItem.getKeyCode();
        boolean isUseMouse = (useCode < 0 && event.button == useCode + 100) || event.button == 1;
        if (handler.activeMode() == PracticeMode.LOCAL && mc.currentScreen == null && mc.inGameHasFocus) {
            if (event.dwheel != 0 && handler.handleMouseWheel(event.dwheel)) {
                event.setCanceled(true);
                return;
            }
            int attackCode = mc.gameSettings.keyBindAttack.getKeyCode();
            int pickCode = mc.gameSettings.keyBindPickBlock.getKeyCode();
            boolean isAttackMouse = (attackCode < 0 && event.button == attackCode + 100) || event.button == 0;
            boolean isPickMouse = (pickCode < 0 && event.button == pickCode + 100) || event.button == 2;
            if (isUseMouse || isAttackMouse || isPickMouse) {
                if (isUseMouse && event.buttonstate) {
                    handler.handlePracticeRightClick();
                }
                event.setCanceled(true);
            }
            return;
        }
        if (isUseMouse && event.buttonstate && handler.handlePracticeRightClick()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.entityPlayer == Minecraft.getMinecraft().thePlayer
                && (handler.activeMode() == PracticeMode.LOCAL
                || (handler.activeMode() == PracticeMode.REAL && handler.isHoldingVirtualTool()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public void onRenderOverlay(RenderGameOverlayEvent.Text event) {
        PracticeMode mode = handler.activeMode();
        if (!config.hudEnabled || mode == PracticeMode.NONE) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen instanceof CaportConfigScreen) return;
        ScaledResolution res = event.resolution;
        int color = mode == PracticeMode.LOCAL ? config.localHudColor : config.realHudColor;
        drawPracticeHud(mc.fontRendererObj, mode, color, config.hudX, config.hudY,
                res.getScaledWidth(), res.getScaledHeight(), false);
    }

    @SubscribeEvent public void onRenderHotbarPost(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.HOTBAR) return;
        PracticeMode mode = handler.activeMode();
        if (mode == PracticeMode.NONE) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;
        ScaledResolution res = event.resolution;
        int baseX = res.getScaledWidth() / 2 - 91;
        int y = res.getScaledHeight() - 19;
        drawVirtualHotbarItem(mc, baseX + 3 + (config.emeraldSlot - 1) * 20, y, virtualEmerald, 0xFF55FF55);
        drawVirtualHotbarItem(mc, baseX + 3 + (config.redDyeSlot - 1) * 20, y, virtualRedDye, 0xFFFF5555);
        if (mode == PracticeMode.LOCAL) {
            int sx = baseX + 2 + handler.localSelectedSlot() * 20;
            int color = 0xFF000000 | (config.localHudColor & 0xFFFFFF);
            Gui.drawRect(sx, y - 2, sx + 18, y - 1, color);
            Gui.drawRect(sx, y + 17, sx + 18, y + 18, color);
        }
    }

    private static void drawVirtualHotbarItem(Minecraft mc, int x, int y, ItemStack stack, int accentArgb) {
        Gui.drawRect(x - 1, y - 1, x + 17, y + 17, 0x88101016);
        Gui.drawRect(x - 1, y - 1, x + 17, y, accentArgb);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        RenderHelper.enableGUIStandardItemLighting();
        GlStateManager.enableRescaleNormal();
        mc.getRenderItem().renderItemAndEffectIntoGUI(stack, x, y);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
    }

    public static int hudWidth(FontRenderer font, PracticeMode mode) {
        return Math.max(88, font.getStringWidth(mode.label()) + 14);
    }

    public static void drawPracticeHud(FontRenderer font, PracticeMode mode, int rgb,
                                       double normX, double normY, int screenW, int screenH, boolean preview) {
        String label = mode.label();
        int boxW = hudWidth(font, mode);
        int x = PracticeHudConfig.pixelCoord(normX, screenW, boxW);
        int y = PracticeHudConfig.pixelCoord(normY, screenH, HUD_HEIGHT);
        int argb = 0xFF000000 | (rgb & 0xFFFFFF);
        Gui.drawRect(x, y, x + boxW, y + HUD_HEIGHT, preview ? 0xCC181820 : 0xAA101016);
        Gui.drawRect(x, y, x + 3, y + HUD_HEIGHT, argb);
        font.drawStringWithShadow(label, x + 7, y + 4, argb);
    }
}
