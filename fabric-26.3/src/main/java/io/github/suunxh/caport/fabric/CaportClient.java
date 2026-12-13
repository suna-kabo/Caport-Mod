package io.github.suunxh.caport.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.suunxh.housingteleporthelper.core.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.PowderSnowBlock;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.sdl.SDLMouse;
import java.nio.FloatBuffer;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public final class CaportClient implements ClientModInitializer, CaportEngine.Host {
    public static CaportClient instance;
    private final CaportEngine engine = new CaportEngine();
    private FabricConfiguration config;
    private KeyMapping[] keys;
    private ItemStack virtualEmerald, virtualRedDye, virtualSlimeball;
    private boolean pendingServerTeleportExit;
    private int smokeTicks;
    private Class<?> smokeScreen;

    @Override public void onInitializeClient() {
        instance = this;
        config = new FabricConfiguration(FabricLoader.getInstance().getConfigDir().resolve("caport.properties"));
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("caport", "controls"));
        keys = new KeyMapping[] {
            reg("key.caport.target", InputConstants.KEY_H, cat), reg("key.caport.target_into", InputConstants.KEY_J, cat),
            reg("key.caport.plate", InputConstants.KEY_Z, cat), reg("key.caport.config", InputConstants.UNKNOWN.getValue(), cat),
            reg("key.caport.real_practice", InputConstants.KEY_O, cat), reg("key.caport.local_practice", InputConstants.KEY_I, cat),
            reg("key.caport.local_flight", InputConstants.UNKNOWN.getValue(), cat),
            reg("key.caport.freecam", InputConstants.KEY_K, cat)
        };
        ClientTickEvents.START_CLIENT_TICK.register(mc -> engine.startTick(this));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientChunkEvents.CHUNK_LOAD.register((w, c) -> { if (w == mc().level) engine.plateIndex.invalidateChunk(c.getPos().x(), c.getPos().z()); });
        ClientChunkEvents.CHUNK_UNLOAD.register((w, c) -> { if (w == mc().level) engine.plateIndex.invalidateChunk(c.getPos().x(), c.getPos().z()); });
        ClientCommandRegistrationCallback.EVENT.register((d, ctx) -> d.register(literal("caport").executes(c -> { engine.requestOpenConfig(); return 1; })
                .then(literal("flight").executes(c -> { engine.toggleLocalFlight(this); return 1; })
                        .then(literal("on").executes(c -> { engine.setLocalFlight(this, true); return 1; }))
                        .then(literal("off").executes(c -> { engine.setLocalFlight(this, false); return 1; })))
                .then(literal("help").executes(c -> {
                    for (String line : PracticeHudConfig.helpLines())
                        c.getSource().sendFeedback(Component.literal("[Caport] ").withStyle(ChatFormatting.AQUA).append(Component.literal(line).withStyle(ChatFormatting.WHITE)));
                    return 1;
                }))));
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen instanceof PauseScreen || screen instanceof OptionsScreen)
                Screens.getWidgets(screen).add(Button.builder(Component.literal("Caport"), b -> mc.gui.setScreen(new CaportConfigScreen(screen, config)))
                        .bounds(screen instanceof PauseScreen ? w / 2 + 104 : w - 78, screen instanceof PauseScreen ? h / 4 + 8 : 8, 70, 20).build());
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("caport", "practice_hud"), (g, dt) -> {
            PracticeMode m = engine.session.mode(); boolean fc = engine.isFreecamActive();
            if (!config.hudEnabled || (m == PracticeMode.NONE && !fc) || mc().gui.screen() instanceof CaportConfigScreen) return;
            int color = m == PracticeMode.LOCAL ? config.localHudColor : m == PracticeMode.REAL ? config.realHudColor : PracticeHudConfig.DEFAULT_FREECAM_COLOR;
            CaportConfigScreen.drawPracticeHud(g, mc().font, PracticeHudConfig.hudLabel(m, fc), color, config.hudX, config.hudY, g.guiWidth(), g.guiHeight(), false);
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("caport", "practice_hotbar"), (g, dt) -> {
            PracticeMode m = engine.session.mode();
            if (m == PracticeMode.NONE || mc().player == null) return;
            if (virtualEmerald == null) { virtualEmerald = new ItemStack(Items.EMERALD); virtualRedDye = new ItemStack(Items.DYE.red()); virtualSlimeball = new ItemStack(Items.SLIME_BALL); }
            int bx = g.guiWidth() / 2 - 91, y = g.guiHeight() - 19;
            drawHotbarItem(g, bx + 3 + (config.emeraldSlot - 1) * 20, y, virtualEmerald, 0xFF55FF55);
            drawHotbarItem(g, bx + 3 + (config.redDyeSlot - 1) * 20, y, virtualRedDye, 0xFFFF5555);
            if (m == PracticeMode.LOCAL) {
                drawHotbarItem(g, bx + 3 + (config.slimeballSlot - 1) * 20, y, virtualSlimeball, 0xFF88FF55);
                int sx = bx + 2 + engine.localSelectedSlot() * 20, c = 0xFF000000 | (config.localHudColor & 0xFFFFFF);
                g.fill(sx, y - 2, sx + 18, y - 1, c); g.fill(sx, y + 17, sx + 18, y + 18, c);
            }
        });
        org.slf4j.LoggerFactory.getLogger("caport").info("caport 2.1.1 Fabric 26.3 initialized");
    }

    private static KeyMapping reg(String id, int key, KeyMapping.Category cat) { return KeyMappingHelper.registerKeyMapping(new KeyMapping(id, InputConstants.Type.KEYBOARD, key, cat)); }
    private static void drawHotbarItem(GuiGraphicsExtractor g, int x, int y, ItemStack stack, int accent) { g.fill(x - 1, y - 1, x + 17, y + 17, 0x88101016); g.fill(x - 1, y - 1, x + 17, y, accent); g.fakeItem(stack, x, y); }
    public boolean isLocalPracticeActive() { return engine.session.isLocal(); }
    public boolean isFreecamActive() { return engine.isFreecamActive(); }
    public boolean isCameraDetached() { return engine.isCameraDetached(); }
    public Vec3d localEyePosition(float pt) { return engine.localSim.eyePosition(pt); }
    public float localYaw(float pt) { return engine.localSim.interpolatedYaw(pt); }
    public float localPitch(float pt) { return engine.localSim.interpolatedPitch(pt); }
    public void turnLocalPractice(float dy, float dp) { engine.localSim.turn(dy, dp); }
    public boolean onLocalScroll(double v) { return engine.handleMouseWheel(v > 0 ? 1 : v < 0 ? -1 : 0); }
    public void onServerTeleport() { if (engine.isCameraDetached()) pendingServerTeleportExit = true; }
    public boolean onRightClickUseItem() { return engine.handleRightClick(this); }
    public void blockChanged(ClientLevel world, int x, int y, int z) { if (world == mc().level) engine.plateIndex.invalidate(x, y, z); }

    private void tick(Minecraft mc) {
        if (Boolean.getBoolean("caport.smokeTest")) {
            if (mc.gui.screen() != null && mc.gui.screen().getClass() != smokeScreen) {
                smokeScreen = mc.gui.screen().getClass();
                org.slf4j.LoggerFactory.getLogger("caport").info("caport smoke screen: {}", smokeScreen.getSimpleName());
            }
            if (mc.gui.overlay() == null && mc.gui.screen() instanceof AccessibilityOnboardingScreen ob) ob.onClose();
            if (mc.gui.screen() instanceof TitleScreen && mc.gui.overlay() == null && ++smokeTicks >= 5) {
                org.slf4j.LoggerFactory.getLogger("caport").info("caport client smoke: title screen reached"); mc.stop(); return;
            }
        }
        for (KeyMapping kb : keys) while (kb.consumeClick()) { }
        engine.endTick(this);
    }

    private static Minecraft mc() { return Minecraft.getInstance(); }
    private static Vec3d vec(Vec3 v) { return new Vec3d(v.x, v.y, v.z); }
    @Override public CaportEngine.ConfigView config() { return config; }
    @Override public Object worldKey() { return mc().level; }
    @Override public Object playerKey() { return mc().player; }
    @Override public Object connectionKey() { return mc().level == null ? null : (mc().getConnection() != null ? mc().getConnection() : mc()); }
    @Override public boolean isInGameFocus() { return mc().isWindowActive(); }
    @Override public boolean hasScreen() { return mc().gui.screen() != null; }
    @Override public WorldView createWorldView() { return new FabricWorldView(mc().level, mc().player); }
    @Override public Checkpoint realPose() { var p = mc().player; return new Checkpoint(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()); }
    @Override public Vec3d realEye() { return vec(mc().player.getEyePosition()); }
    @Override public Vec3d realLook() { return vec(mc().player.getViewVector(1)); }
    @Override public Vec3d realPos() { return vec(mc().player.position()); }
    @Override public float realYaw() { return mc().player.getYRot(); }
    @Override public float playerWidth() { return mc().player.getBbWidth(); }
    @Override public float playerHeight() { return mc().player.getBbHeight(); }
    @Override public boolean isDead() { return mc().player.isDeadOrDying(); }
    @Override public boolean checkAndClearServerTeleport() { boolean b = pendingServerTeleportExit; pendingServerTeleportExit = false; return b; }
    @Override public int realHotbarSlot() { return mc().player.getInventory().getSelectedSlot(); }
    @Override public void setRealHotbarSlot(int slot) { mc().player.getInventory().setSelectedSlot(slot); }
    @Override public void onWorldChanged(Object newWorld) { pendingServerTeleportExit = false; }
    private static void clearLocalActionKeys() {
        Options o = mc().options;
        for (KeyMapping kb : o.keyHotbarSlots) while (kb.consumeClick()) { }
        for (KeyMapping kb : new KeyMapping[] { o.keyDrop, o.keySwapOffhand, o.keyAttack, o.keyUse, o.keyPickItem })
            while (kb.consumeClick()) { }
        for (KeyMapping kb : new KeyMapping[] { o.keyAttack, o.keyUse, o.keyPickItem }) kb.setDown(false);
    }

    @Override public void onEnterLocal() { pendingServerTeleportExit = false; clearLocalActionKeys(); }
    @Override public void onExitLocal() { pendingServerTeleportExit = false; clearLocalActionKeys(); }
    @Override public void syncLocalCamera(boolean positionOnly) { }
    @Override public void openConfigScreen() { mc().gui.setScreen(new CaportConfigScreen(null, config)); }
    @Override public void sendCommand(String cmd) { if (mc().getConnection() != null) mc().getConnection().sendCommand(cmd.substring(1)); }

    @Override public int moveMask() {
        Options o = mc().options;
        return (down(o.keyUp) ? 1 : 0) | (down(o.keyDown) ? 2 : 0) | (down(o.keyLeft) ? 4 : 0) | (down(o.keyRight) ? 8 : 0)
                | (down(o.keyJump) ? 16 : 0) | (down(o.keyShift) ? 32 : 0)
                | ((down(o.keySprint) || o.keySprint.isDown() || mc().player.isSprinting()) ? 64 : 0);
    }
    @Override public LocalPracticeSimulator.Modifiers playerPhysicsModifiers() {
        var p = mc().player;
        if (p == null) return LocalPracticeSimulator.Modifiers.DEFAULT;
        double spd = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        if (p.isSprinting()) spd /= 1.3;
        var jb = p.getEffect(MobEffects.JUMP_BOOST);
        var lev = p.getEffect(MobEffects.LEVITATION);
        return new LocalPracticeSimulator.Modifiers((float) spd, (float) p.getAttributeValue(Attributes.JUMP_STRENGTH),
                jb != null ? (jb.getAmplifier() + 1) * 0.1F : 0.0F, p.getAttributeValue(Attributes.GRAVITY),
                p.hasEffect(MobEffects.SLOW_FALLING), lev != null ? lev.getAmplifier() : -1,
                (float) p.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY), p.hasEffect(MobEffects.DOLPHINS_GRACE),
                (float) p.getAttributeValue(Attributes.SNEAKING_SPEED), PowderSnowBlock.canEntityWalkOnPowderSnow(p));
    }
    @Override public int[] keyCodes(boolean hotbar) {
        KeyMapping[] src = hotbar ? mc().options.keyHotbarSlots : keys;
        int[] c = new int[src.length]; for (int i = 0; i < src.length; i++) c[i] = code(src[i]); return c;
    }
    @Override public boolean[] keysDown(boolean hotbar) {
        KeyMapping[] src = hotbar ? mc().options.keyHotbarSlots : keys;
        boolean[] d = new boolean[src.length]; for (int i = 0; i < src.length; i++) d[i] = down(src[i]); return d;
    }
    @Override public void message(PracticeMode tag, String text, boolean green) {
        if (!config.feedback || mc().player == null) return;
        var body = Component.literal(text).withStyle(green ? ChatFormatting.GREEN : ChatFormatting.WHITE);
        var full = tag == PracticeMode.LOCAL ? Component.literal("[Local] ").withStyle(ChatFormatting.AQUA).append(body)
                : tag == PracticeMode.REAL ? Component.literal("[Real] ").withStyle(ChatFormatting.GOLD).append(body) : body;
        mc().gui.hud.getChat().addClientSystemMessage(Component.literal("[Caport] ").withStyle(ChatFormatting.AQUA).append(full));
    }
    @Override public void messageModeToggle(PracticeMode mode, String tail) {
        if (!config.feedback || mc().player == null) return;
        var label = mode == PracticeMode.REAL ? Component.literal("Real Practice ").withStyle(ChatFormatting.GOLD)
                : Component.literal("Local Practice ").withStyle(ChatFormatting.AQUA);
        mc().gui.hud.getChat().addClientSystemMessage(Component.literal("[Caport] ").withStyle(ChatFormatting.AQUA)
                .append(label).append(Component.literal(tail).withStyle(ChatFormatting.WHITE)));
    }
    @Override public void playSound(CaportEngine.Sound s) {
        SoundEvent e = s == CaportEngine.Sound.SAVE ? SoundEvents.ARROW_HIT_PLAYER
                : s == CaportEngine.Sound.LOCAL_TP ? SoundEvents.ENDERMAN_TELEPORT : SoundEvents.EXPERIENCE_ORB_PICKUP;
        float pitch = s == CaportEngine.Sound.SAVE ? 1.4F : s == CaportEngine.Sound.MODE_ON ? 1.2F : s == CaportEngine.Sound.MODE_OFF ? 0.8F : 1.0F;
        mc().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, s == CaportEngine.Sound.SAVE ? 0.85F : 0.7F));
    }
    private static int code(KeyMapping m) {
        InputConstants.Key k = KeyMappingHelper.getBoundKeyOf(m);
        return k.equals(InputConstants.UNKNOWN) ? 0 : k.getType() == InputConstants.Type.MOUSE ? -100 - k.getValue() : k.getValue();
    }
    private static boolean down(KeyMapping m) {
        InputConstants.Key k = KeyMappingHelper.getBoundKeyOf(m);
        return !k.equals(InputConstants.UNKNOWN) && (k.getType() == InputConstants.Type.MOUSE
                ? (SDLMouse.SDL_GetMouseState((FloatBuffer) null, (FloatBuffer) null) & (1 << (k.getValue() - 1))) != 0
                : InputConstants.isKeyDown(k.getValue()));
    }
}
