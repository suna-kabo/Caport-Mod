package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.*;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.*;
import net.minecraft.util.*;
import net.minecraft.world.IWorldAccess;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.*;
import org.lwjgl.input.*;

public final class KeybindHandler implements CaportEngine.Host {
    public static final String PREFIX = "\u00a7b[Caport] \u00a7r";
    private final KeyBinding[] keys = {
        new KeyBinding("key.housingteleporthelper.target", Keyboard.KEY_H, "key.categories.housingteleporthelper"),
        new KeyBinding("key.housingteleporthelper.target_into", Keyboard.KEY_J, "key.categories.housingteleporthelper"),
        new KeyBinding("key.housingteleporthelper.plate", Keyboard.KEY_Z, "key.categories.housingteleporthelper"),
        new KeyBinding("key.housingteleporthelper.config", 0, "key.categories.housingteleporthelper"),
        new KeyBinding("key.housingteleporthelper.real_practice", Keyboard.KEY_O, "key.categories.housingteleporthelper"),
        new KeyBinding("key.housingteleporthelper.local_practice", Keyboard.KEY_I, "key.categories.housingteleporthelper"),
        new KeyBinding("key.housingteleporthelper.local_flight", 0, "key.categories.housingteleporthelper"),
        new KeyBinding("key.housingteleporthelper.freecam", Keyboard.KEY_K, "key.categories.housingteleporthelper")
    };
    private final Minecraft mc = Minecraft.getMinecraft();
    private final ModConfiguration config;
    private final CaportEngine engine = new CaportEngine();
    private PlateTracker cacheTracker;
    private LocalPracticeCameraEntity cameraEntity;
    private MovementInput savedMovementInput;
    private int savedRealHotbarSlot;
    private Vec3d lastRealPos;
    private boolean renderLockActive;
    private float savedRealYaw, savedRealPitch, savedRealPrevYaw, savedRealPrevPitch;

    public KeybindHandler(ModConfiguration config) { this.config = config; for (KeyBinding kb : keys) ClientRegistry.registerKeyBinding(kb); }
    public void requestOpenConfig() { engine.requestOpenConfig(); }
    public void setLocalFlight(Boolean enabled) { if (enabled == null) engine.toggleLocalFlight(this); else engine.setLocalFlight(this, enabled); }
    public PracticeMode activeMode() { return engine.session.mode(); }
    public boolean isFreecamActive() { return engine.isFreecamActive(); }
    public boolean isCameraDetached() { return engine.isCameraDetached(); }
    public int localSelectedSlot() { return engine.localSelectedSlot(); }
    public boolean isHoldingVirtualTool() { return engine.isHoldingVirtualTool(this); }
    public boolean handleMouseWheel(int dwheel) { return engine.handleMouseWheel(dwheel); }
    public boolean handlePracticeRightClick() { return engine.handleRightClick(this); }

    @SubscribeEvent public void onKeyInput(InputEvent.KeyInputEvent e) {
        if (!engine.isCameraDetached() || mc.thePlayer == null || mc.currentScreen != null || !mc.inGameHasFocus) return;
        if (engine.session.isLocal()) for (KeyBinding kb : mc.gameSettings.keyBindsHotbar) while (kb.isPressed()) { }
        while (mc.gameSettings.keyBindAttack.isPressed()) { }
        while (mc.gameSettings.keyBindPickBlock.isPressed()) { }
        while (mc.gameSettings.keyBindDrop.isPressed()) { }
        while (mc.gameSettings.keyBindUseItem.isPressed()) if (mc.gameSettings.keyBindUseItem.getKeyCode() > 0) engine.handleRightClick(this);
    }

    @SubscribeEvent public void onRenderTick(TickEvent.RenderTickEvent e) {
        if (!engine.isCameraDetached() || mc.thePlayer == null) { renderLockActive = false; return; }
        if (e.phase == TickEvent.Phase.START) {
            savedRealYaw = mc.thePlayer.rotationYaw; savedRealPitch = mc.thePlayer.rotationPitch;
            savedRealPrevYaw = mc.thePlayer.prevRotationYaw; savedRealPrevPitch = mc.thePlayer.prevRotationPitch;
            renderLockActive = true;
            if (mc.inGameHasFocus && mc.currentScreen == null) {
                mc.mouseHelper.mouseXYChange();
                float f = mc.gameSettings.mouseSensitivity * 0.6F + 0.2F, mul = f * f * f * 8.0F * 0.15F;
                float dy = mc.mouseHelper.deltaX * mul, dp = -mc.mouseHelper.deltaY * mul * (mc.gameSettings.invertMouse ? -1.0F : 1.0F);
                mc.mouseHelper.deltaX = mc.mouseHelper.deltaY = 0;
                if (dy != 0.0F || dp != 0.0F) engine.localSim.turn(dy, dp);
                if (cameraEntity != null) cameraEntity.syncRotationFrom(engine.localSim);
            }
        } else if (renderLockActive) {
            mc.thePlayer.rotationYaw = savedRealYaw; mc.thePlayer.rotationPitch = savedRealPitch;
            mc.thePlayer.prevRotationYaw = savedRealPrevYaw; mc.thePlayer.prevRotationPitch = savedRealPrevPitch;
            renderLockActive = false;
        }
    }

    private void clearLocalActionKeys() {
        net.minecraft.client.settings.GameSettings g = mc.gameSettings;
        for (KeyBinding kb : g.keyBindsHotbar) while (kb.isPressed()) { }
        for (KeyBinding kb : new KeyBinding[] { g.keyBindAttack, g.keyBindUseItem, g.keyBindPickBlock, g.keyBindDrop })
            while (kb.isPressed()) { }
        for (KeyBinding kb : new KeyBinding[] { g.keyBindAttack, g.keyBindUseItem, g.keyBindPickBlock })
            if (kb.getKeyCode() != 0) KeyBinding.setKeyBindState(kb.getKeyCode(), false);
    }

    @SubscribeEvent public void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.START) {
            if (engine.isCameraDetached() && mc.thePlayer != null) { clearLocalActionKeys(); engine.startTick(this); }
            return;
        }
        if (e.phase != TickEvent.Phase.END) return;
        for (KeyBinding kb : keys) while (kb.isPressed()) { }
        engine.endTick(this);
    }

    @Override public CaportEngine.ConfigView config() { return config; }
    @Override public Object worldKey() { return mc.theWorld; }
    @Override public Object playerKey() { return mc.thePlayer; }
    @Override public Object connectionKey() { return mc.theWorld == null ? null : (mc.getNetHandler() != null ? mc.getNetHandler() : mc); }
    @Override public boolean isInGameFocus() { return mc.inGameHasFocus; }
    @Override public boolean hasScreen() { return mc.currentScreen != null; }
    @Override public WorldView createWorldView() { return new MinecraftWorldView(mc.theWorld, mc.thePlayer); }
    @Override public Checkpoint realPose() { EntityPlayerSP p = mc.thePlayer; return new Checkpoint(p.posX, p.posY, p.posZ, p.rotationYaw, p.rotationPitch); }
    @Override public Vec3d realEye() { Vec3 v = mc.thePlayer.getPositionEyes(1.0F); return new Vec3d(v.xCoord, v.yCoord, v.zCoord); }
    @Override public Vec3d realLook() { Vec3 v = mc.thePlayer.getLook(1.0F); return new Vec3d(v.xCoord, v.yCoord, v.zCoord); }
    @Override public Vec3d realPos() { return new Vec3d(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ); }
    @Override public float realYaw() { return mc.thePlayer.rotationYaw; }
    @Override public float playerWidth() { return mc.thePlayer.width; }
    @Override public float playerHeight() { return mc.thePlayer.height; }
    @Override public boolean isDead() { return mc.thePlayer.isDead || mc.thePlayer.getHealth() <= 0.0F; }
    @Override public int realHotbarSlot() { return mc.thePlayer.inventory.currentItem; }
    @Override public void setRealHotbarSlot(int slot) { mc.thePlayer.inventory.currentItem = slot; }
    @Override public void openConfigScreen() { mc.displayGuiScreen(new CaportConfigScreen(null, config)); }
    @Override public void sendCommand(String cmd) { mc.thePlayer.sendChatMessage(cmd); }

    @Override public int moveMask() {
        net.minecraft.client.settings.GameSettings g = mc.gameSettings;
        return (down(g.keyBindForward.getKeyCode()) ? 1 : 0) | (down(g.keyBindBack.getKeyCode()) ? 2 : 0)
                | (down(g.keyBindLeft.getKeyCode()) ? 4 : 0) | (down(g.keyBindRight.getKeyCode()) ? 8 : 0)
                | (down(g.keyBindJump.getKeyCode()) ? 16 : 0) | (down(g.keyBindSneak.getKeyCode()) ? 32 : 0)
                | ((down(g.keyBindSprint.getKeyCode()) || g.keyBindSprint.isKeyDown() || mc.thePlayer.isSprinting()) ? 64 : 0);
    }
    @Override public LocalPracticeSimulator.Modifiers playerPhysicsModifiers() {
        EntityPlayerSP p = mc.thePlayer;
        if (p == null) return LocalPracticeSimulator.Modifiers.DEFAULT;
        double spd = p.getEntityAttribute(SharedMonsterAttributes.movementSpeed).getAttributeValue();
        if (p.isSprinting()) spd /= 1.3D;
        PotionEffect jb = p.getActivePotionEffect(Potion.jump);
        float jumpBoost = jb != null ? (jb.getAmplifier() + 1) * 0.1F : 0.0F;
        float waterEff = Math.min(3, Math.max(0, EnchantmentHelper.getDepthStriderModifier(p))) / 3.0F;
        return new LocalPracticeSimulator.Modifiers((float) spd, 0.42F, jumpBoost, 0.08D, false, -1, waterEff, false, 0.3F, false);
    }
    @Override public int[] keyCodes(boolean hotbar) {
        KeyBinding[] src = hotbar ? mc.gameSettings.keyBindsHotbar : keys;
        int[] c = new int[src.length]; for (int i = 0; i < src.length; i++) c[i] = src[i].getKeyCode(); return c;
    }
    @Override public boolean[] keysDown(boolean hotbar) {
        KeyBinding[] src = hotbar ? mc.gameSettings.keyBindsHotbar : keys;
        boolean[] d = new boolean[src.length]; for (int i = 0; i < src.length; i++) d[i] = down(src[i].getKeyCode()); return d;
    }
    @Override public boolean checkAndClearServerTeleport() {
        Vec3d cur = realPos();
        if (lastRealPos != null && cur.distanceSquared(lastRealPos) > 9.0) return true;
        lastRealPos = cur; return false;
    }
    @Override public void onWorldChanged(Object newWorld) {
        if (cacheTracker != null) cacheTracker.close();
        cacheTracker = newWorld instanceof WorldClient ? new PlateTracker((WorldClient) newWorld) : null;
        onExitLocal();
    }
    @Override public void onEnterLocal() {
        savedRealHotbarSlot = mc.thePlayer.inventory.currentItem; lastRealPos = realPos(); savedMovementInput = mc.thePlayer.movementInput;
        mc.thePlayer.movementInput = new MovementInput() { @Override public void updatePlayerMoveState() { moveStrafe = moveForward = 0.0F; jump = sneak = false; } };
        cameraEntity = new LocalPracticeCameraEntity(mc.theWorld); cameraEntity.syncAllFrom(engine.localSim);
        mc.setRenderViewEntity(cameraEntity);
        clearLocalActionKeys();
    }
    @Override public void onExitLocal() {
        if (cameraEntity == null && savedMovementInput == null) return;
        if (mc.thePlayer != null) {
            if (savedMovementInput != null) mc.thePlayer.movementInput = savedMovementInput;
            mc.thePlayer.inventory.currentItem = savedRealHotbarSlot;
            if (mc.getRenderViewEntity() == cameraEntity) mc.setRenderViewEntity(mc.thePlayer);
        }
        savedMovementInput = null; cameraEntity = null; lastRealPos = null; renderLockActive = false;
        clearLocalActionKeys();
    }
    @Override public void syncLocalCamera(boolean positionOnly) {
        if (cameraEntity != null) { if (positionOnly) cameraEntity.syncPositionFrom(engine.localSim); else cameraEntity.syncAllFrom(engine.localSim); }
    }
    @Override public void message(PracticeMode tag, String text, boolean green) {
        if (!config.feedback || mc.thePlayer == null) return;
        String modeTag = tag == PracticeMode.LOCAL ? "\u00a7b[Local] " : tag == PracticeMode.REAL ? "\u00a76[Real] " : "";
        mc.thePlayer.addChatMessage(new ChatComponentText(PREFIX + modeTag + (green ? "\u00a7a" : "\u00a7f") + text));
    }
    @Override public void messageModeToggle(PracticeMode mode, String tail) {
        if (config.feedback && mc.thePlayer != null)
            mc.thePlayer.addChatMessage(new ChatComponentText(PREFIX + (mode == PracticeMode.REAL ? "\u00a76Real Practice\u00a7r " : "\u00a7bLocal Practice\u00a7r ") + tail));
    }
    @Override public void playSound(CaportEngine.Sound s) {
        String name = s == CaportEngine.Sound.SAVE ? "random.successful_hit" : s == CaportEngine.Sound.LOCAL_TP ? "mob.endermen.portal" : "random.orb";
        float p = s == CaportEngine.Sound.SAVE ? 1.4F : s == CaportEngine.Sound.MODE_ON ? 1.2F : s == CaportEngine.Sound.MODE_OFF ? 0.8F : 1.0F;
        float vol = s == CaportEngine.Sound.SAVE ? 0.85F : 0.7F;
        mc.getSoundHandler().playSound(new PositionedSound(new ResourceLocation(name)) {{
            this.volume = vol; this.pitch = p; this.attenuationType = ISound.AttenuationType.NONE;
        }});
    }
    private static boolean down(int code) {
        if (code == 0) return false;
        if (code < 0) { int b = code + 100; return Mouse.isCreated() && b >= 0 && b < Mouse.getButtonCount() && Mouse.isButtonDown(b); }
        return Keyboard.isCreated() && code < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(code);
    }

    private final class PlateTracker implements IWorldAccess {
        private final WorldClient world;
        PlateTracker(WorldClient w) { this.world = w; w.addWorldAccess(this); MinecraftForge.EVENT_BUS.register(this); }
        void close() { world.removeWorldAccess(this); MinecraftForge.EVENT_BUS.unregister(this); }
        @SubscribeEvent public void load(ChunkEvent.Load e) { if (e.world == world) engine.plateIndex.invalidateChunk(e.getChunk().xPosition, e.getChunk().zPosition); }
        @SubscribeEvent public void unload(ChunkEvent.Unload e) { if (e.world == world) engine.plateIndex.invalidateChunk(e.getChunk().xPosition, e.getChunk().zPosition); }
        @Override public void markBlockForUpdate(BlockPos p) { engine.plateIndex.invalidate(p.getX(), p.getY(), p.getZ()); }
        @Override public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
            for (int x = x1 >> 4; x <= x2 >> 4; x++) for (int z = z1 >> 4; z <= z2 >> 4; z++)
                for (int y = Math.max(0, y1 >> 4); y <= Math.min(15, y2 >> 4); y++) engine.plateIndex.invalidate(x << 4, y << 4, z << 4);
        }
        @Override public void notifyLightSet(BlockPos p) { } @Override public void playSound(String n, double x, double y, double z, float v, float p) { }
        @Override public void playSoundToNearExcept(EntityPlayer pl, String n, double x, double y, double z, float v, float p) { }
        @Override public void spawnParticle(int id, boolean i, double x, double y, double z, double dx, double dy, double dz, int... params) { }
        @Override public void onEntityAdded(Entity e) { } @Override public void onEntityRemoved(Entity e) { }
        @Override public void playRecord(String n, BlockPos p) { } @Override public void broadcastSound(int id, BlockPos p, int d) { }
        @Override public void playAuxSFX(EntityPlayer pl, int t, BlockPos p, int d) { } @Override public void sendBlockBreakProgress(int id, BlockPos p, int pr) { }
    }
}
