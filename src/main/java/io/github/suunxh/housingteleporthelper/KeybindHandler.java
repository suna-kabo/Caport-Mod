package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.MovementInput;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public final class KeybindHandler {
    private final KeyBinding targetOntoKey = new KeyBinding("key.housingteleporthelper.target", Keyboard.KEY_H, "key.categories.housingteleporthelper");
    private final KeyBinding targetIntoKey = new KeyBinding("key.housingteleporthelper.target_into", Keyboard.KEY_J, "key.categories.housingteleporthelper");
    private final KeyBinding plateKey = new KeyBinding("key.housingteleporthelper.plate", Keyboard.KEY_Z, "key.categories.housingteleporthelper");
    private final KeyBinding configKey = new KeyBinding("key.housingteleporthelper.config", 0, "key.categories.housingteleporthelper");
    private final KeyBinding realPracticeKey = new KeyBinding("key.housingteleporthelper.real_practice", Keyboard.KEY_O, "key.categories.housingteleporthelper");
    private final KeyBinding localPracticeKey = new KeyBinding("key.housingteleporthelper.local_practice", Keyboard.KEY_I, "key.categories.housingteleporthelper");
    private final ModConfiguration config;
    private final ChatFeedback feedback;
    private final CommandExecutionService execution;
    private final PressGate gate = new PressGate(6);
    private final PressGate hotbarGate = new PressGate(9);
    private final BlockTargetService targetService = new BlockTargetService();
    private final WorldJoinNotice joinNotice = new WorldJoinNotice();
    private final PracticeSession session = new PracticeSession();
    private final LocalPracticeSimulator localSim = new LocalPracticeSimulator();
    private PlateSearch search;
    private final PressurePlateIndex plateIndex = new PressurePlateIndex();
    private PlateCacheTracker cacheTracker;
    private WorldClient searchWorld, previousWorld;
    private EntityPlayerSP searchPlayer;
    private MinecraftWorldView searchView;
    private DestinationValidator searchValidator;
    private Vec3d searchOrigin;
    private String searchActionLabel;
    private long ticks, searchStarted;
    private boolean configWarningShown, pendingOpenConfig, launchIntroShown;

    private LocalPracticeCameraEntity cameraEntity;
    private MovementInput savedMovementInput;
    private int savedRealHotbarSlot;
    private int localSelectedSlot;
    private Vec3d lastRealPos;
    private boolean renderLockActive;
    private float savedRealYaw, savedRealPitch, savedRealPrevYaw, savedRealPrevPitch;

    public KeybindHandler(ModConfiguration config) {
        this.config = config;
        this.feedback = new ChatFeedback(config);
        this.execution = new CommandExecutionService(config, feedback);
        ClientRegistry.registerKeyBinding(targetOntoKey);
        ClientRegistry.registerKeyBinding(targetIntoKey);
        ClientRegistry.registerKeyBinding(plateKey);
        ClientRegistry.registerKeyBinding(configKey);
        ClientRegistry.registerKeyBinding(realPracticeKey);
        ClientRegistry.registerKeyBinding(localPracticeKey);
    }

    public void requestOpenConfig() { pendingOpenConfig = true; }
    public PracticeMode activeMode() { return session.mode(); }
    public int localSelectedSlot() { return localSelectedSlot; }

    public boolean isHoldingVirtualTool() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || session.mode() == PracticeMode.NONE) return false;
        int slot = session.isLocal() ? localSelectedSlot : mc.thePlayer.inventory.currentItem;
        return session.actionForHotbarSlot(slot, config.emeraldSlot, config.redDyeSlot)
                != PracticeSession.VirtualAction.NONE;
    }

    public boolean handleMouseWheel(int dwheel) {
        if (!session.isLocal() || dwheel == 0) return false;
        int dir = dwheel > 0 ? -1 : 1;
        localSelectedSlot = (localSelectedSlot + dir + 9) % 9;
        return true;
    }

    public boolean handlePracticeRightClick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null || !mc.inGameHasFocus) return false;
        if (session.isLocal()) {
            PracticeSession.VirtualAction action = session.actionForHotbarSlot(
                    localSelectedSlot, config.emeraldSlot, config.redDyeSlot);
            if (action == PracticeSession.VirtualAction.SAVE_CHECKPOINT) {
                session.saveActiveCheckpoint(localSim.currentCheckpoint());
                feedback.show("\u00a7b[Local] \u00a7aCheckpoint saved.");
                playSound(mc, "note.harp", 1.8F);
            } else if (action == PracticeSession.VirtualAction.RETURN_CHECKPOINT) {
                Checkpoint cp = session.activeCheckpoint();
                if (cp != null) {
                    localSim.resetTo(cp, new MinecraftWorldView(mc.theWorld, mc.thePlayer));
                    if (cameraEntity != null) cameraEntity.syncAllFrom(localSim);
                    feedback.show("\u00a7b[Local] \u00a7fTeleported to checkpoint.");
                    playSound(mc, "mob.endermen.portal", 1.0F);
                }
            }
            return true;
        }
        if (session.mode() != PracticeMode.REAL) return false;
        PracticeSession.VirtualAction action = session.actionForHotbarSlot(
                mc.thePlayer.inventory.currentItem, config.emeraldSlot, config.redDyeSlot);
        if (action == PracticeSession.VirtualAction.NONE) return false;
        if (action == PracticeSession.VirtualAction.SAVE_CHECKPOINT) {
            session.saveActiveCheckpoint(poseOf(mc.thePlayer));
            feedback.show("\u00a76[Real] \u00a7aCheckpoint saved.");
            playSound(mc, "note.harp", 1.8F);
            return true;
        }
        Checkpoint cp = session.activeCheckpoint();
        if (cp != null) {
            try {
                String cmd = cp.formatTeleportCommand(config.commandTemplate, config.precision, config.integerOnly);
                if (execution.executeRawCommand(cmd, ticks)) {
                    feedback.show("\u00a76[Real] \u00a7fTeleported to checkpoint.");
                    playSound(mc, "mob.endermen.portal", 1.0F);
                }
            } catch (IllegalArgumentException e) {
                feedback.show("Invalid command configuration.");
            }
        }
        return true;
    }

    @SubscribeEvent public void onKeyInput(InputEvent.KeyInputEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!session.isLocal() || mc.thePlayer == null || mc.currentScreen != null || !mc.inGameHasFocus) return;
        for (KeyBinding kb : mc.gameSettings.keyBindsHotbar) {
            while (kb.isPressed()) { }
        }
        while (mc.gameSettings.keyBindAttack.isPressed()) { }
        while (mc.gameSettings.keyBindUseItem.isPressed()) { }
        while (mc.gameSettings.keyBindPickBlock.isPressed()) { }
        while (mc.gameSettings.keyBindDrop.isPressed()) { }
    }

    @SubscribeEvent public void onRenderTick(TickEvent.RenderTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!session.isLocal() || mc.thePlayer == null) {
            renderLockActive = false;
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            savedRealYaw = mc.thePlayer.rotationYaw;
            savedRealPitch = mc.thePlayer.rotationPitch;
            savedRealPrevYaw = mc.thePlayer.prevRotationYaw;
            savedRealPrevPitch = mc.thePlayer.prevRotationPitch;
            renderLockActive = true;
            if (mc.inGameHasFocus && mc.currentScreen == null) {
                mc.mouseHelper.mouseXYChange();
                float f = mc.gameSettings.mouseSensitivity * 0.6F + 0.2F;
                float f1 = f * f * f * 8.0F;
                float dYaw = mc.mouseHelper.deltaX * f1 * 0.15F;
                float dPitch = -mc.mouseHelper.deltaY * f1 * 0.15F * (mc.gameSettings.invertMouse ? -1.0F : 1.0F);
                mc.mouseHelper.deltaX = 0;
                mc.mouseHelper.deltaY = 0;
                if (dYaw != 0.0F || dPitch != 0.0F) {
                    localSim.turn(dYaw, dPitch);
                }
                if (cameraEntity != null) cameraEntity.syncRotationFrom(localSim);
            }
        } else if (renderLockActive) {
            mc.thePlayer.rotationYaw = savedRealYaw;
            mc.thePlayer.rotationPitch = savedRealPitch;
            mc.thePlayer.prevRotationYaw = savedRealPrevYaw;
            mc.thePlayer.prevRotationPitch = savedRealPrevPitch;
            renderLockActive = false;
        }
    }

    @SubscribeEvent public void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase == TickEvent.Phase.START) {
            if (session.isLocal() && mc.thePlayer != null) {
                for (KeyBinding kb : mc.gameSettings.keyBindsHotbar) {
                    while (kb.isPressed()) { }
                }
                mc.thePlayer.inventory.currentItem = savedRealHotbarSlot;
            }
            return;
        }
        if (event.phase != TickEvent.Phase.END) return;
        ticks++;
        Object connectionKey = mc.theWorld == null ? null : (mc.getNetHandler() != null ? mc.getNetHandler() : mc);
        if (joinNotice.shouldShow(connectionKey, mc.thePlayer != null)) {
            if (!launchIntroShown) {
                feedback.show("Caport loaded. Use /caport for settings, /caport help for commands, and Options -> Controls for keybinds.");
                launchIntroShown = true;
            } else {
                feedback.show("Caport loaded.");
            }
        }
        if (mc.theWorld != previousWorld) {
            exitLocalPractice(mc, null, false);
            cancelSearch(); execution.reset(); plateIndex.clear(); session.resetSession();
            if (cacheTracker != null) cacheTracker.close();
            cacheTracker = mc.theWorld == null ? null : new PlateCacheTracker(mc.theWorld, plateIndex);
            previousWorld = mc.theWorld;
        }
        if (session.isLocal()) {
            if (mc.thePlayer == null || mc.theWorld == null) {
                exitLocalPractice(mc, null, false);
                session.resetSession();
            } else if (mc.thePlayer.isDead || mc.thePlayer.getHealth() <= 0.0F) {
                exitLocalPractice(mc, "\u00a7bLocal Practice\u00a7r exited (player died).", true);
            } else {
                Vec3d curReal = new Vec3d(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
                if (lastRealPos != null && curReal.distanceSquared(lastRealPos) > 9.0) {
                    exitLocalPractice(mc, "\u00a7bLocal Practice\u00a7r exited (server teleport).", true);
                } else {
                    lastRealPos = curReal;
                }
            }
        }
        if (pendingOpenConfig && mc.thePlayer != null && mc.currentScreen == null) {
            pendingOpenConfig = false;
            mc.displayGuiScreen(new CaportConfigScreen(null, config));
            return;
        }
        boolean enabled = mc.thePlayer != null && mc.theWorld != null && mc.currentScreen == null && mc.inGameHasFocus;
        if (mc.thePlayer != null && mc.theWorld != null && search == null) {
            MinecraftWorldView cacheView = new MinecraftWorldView(mc.theWorld, mc.thePlayer);
            Vec3d warmOrigin = session.isLocal() ? localSim.position()
                    : new Vec3d(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
            plateIndex.prepare(cacheView, warmOrigin, config.plateRange);
            plateIndex.advance(cacheView, 8192, 2_000_000L);
        }
        if (session.isLocal() && mc.thePlayer != null) {
            int[] hotbarCodes = new int[9];
            boolean[] hotbarDown = new boolean[9];
            for (int i = 0; i < 9; i++) {
                int c = mc.gameSettings.keyBindsHotbar[i].getKeyCode();
                hotbarCodes[i] = c;
                hotbarDown[i] = down(c);
            }
            boolean[] hotbarTriggers = hotbarGate.updateMany(hotbarCodes, hotbarDown, enabled, null);
            for (int i = 0; i < 9; i++) {
                if (hotbarTriggers[i]) localSelectedSlot = i;
            }
            mc.thePlayer.inventory.currentItem = savedRealHotbarSlot;
        }
        while (targetOntoKey.isPressed()) { }
        while (targetIntoKey.isPressed()) { }
        while (plateKey.isPressed()) { }
        while (configKey.isPressed()) { }
        while (realPracticeKey.isPressed()) { }
        while (localPracticeKey.isPressed()) { }
        boolean[] conflictOut = new boolean[1];
        boolean[] triggers = gate.updateMany(
                new int[] { targetOntoKey.getKeyCode(), targetIntoKey.getKeyCode(), plateKey.getKeyCode(),
                        configKey.getKeyCode(), realPracticeKey.getKeyCode(), localPracticeKey.getKeyCode() },
                new boolean[] { down(targetOntoKey.getKeyCode()), down(targetIntoKey.getKeyCode()), down(plateKey.getKeyCode()),
                        down(configKey.getKeyCode()), down(realPracticeKey.getKeyCode()), down(localPracticeKey.getKeyCode()) },
                enabled, conflictOut);
        boolean pressOnto = triggers[0], pressInto = triggers[1], pressPlate = triggers[2],
                pressConfig = triggers[3], pressReal = triggers[4], pressLocal = triggers[5];
        if (enabled && config.corrected && !configWarningShown) {
            feedback.show("Invalid configuration values were restored to safe defaults."); configWarningShown = true;
        }
        if (conflictOut[0]) { cancelSearch(); feedback.show("Actions share a key. Assign different keys in Controls."); }
        if (pressConfig) {
            cancelSearch();
            mc.displayGuiScreen(new CaportConfigScreen(null, config));
            return;
        }
        if (pressReal) {
            cancelSearch();
            if (session.isLocal()) exitLocalPractice(mc, null, false);
            PracticeMode next = session.toggleReal(poseOf(mc.thePlayer));
            if (next == PracticeMode.REAL) {
                feedback.show("\u00a76Real Practice\u00a7r enabled. Right-click Emerald (slot " + config.emeraldSlot
                        + ") to save, Red Dye (slot " + config.redDyeSlot + ") to return.");
                playSound(mc, "random.orb", 1.2F);
            } else {
                feedback.show("\u00a76Real Practice\u00a7r disabled.");
                playSound(mc, "random.orb", 0.8F);
            }
        }
        if (pressLocal) {
            cancelSearch();
            if (session.isLocal()) {
                exitLocalPractice(mc, "\u00a7bLocal Practice\u00a7r disabled.", true);
            } else {
                enterLocalPractice(mc);
            }
        }
        if (session.isLocal() && mc.thePlayer != null && mc.theWorld != null) {
            boolean fwd = enabled && down(mc.gameSettings.keyBindForward.getKeyCode());
            boolean back = enabled && down(mc.gameSettings.keyBindBack.getKeyCode());
            boolean left = enabled && down(mc.gameSettings.keyBindLeft.getKeyCode());
            boolean right = enabled && down(mc.gameSettings.keyBindRight.getKeyCode());
            boolean jump = enabled && down(mc.gameSettings.keyBindJump.getKeyCode());
            boolean sneak = enabled && down(mc.gameSettings.keyBindSneak.getKeyCode());
            boolean sprint = enabled && (down(mc.gameSettings.keyBindSprint.getKeyCode())
                    || mc.gameSettings.keyBindSprint.isKeyDown()
                    || mc.thePlayer.isSprinting());
            localSim.tick(new MinecraftWorldView(mc.theWorld, mc.thePlayer), fwd, back, left, right, jump, sneak, sprint);
            if (cameraEntity != null) cameraEntity.syncPositionFrom(localSim);
        }
        if (pressOnto || pressInto || pressPlate) {
            cancelSearch();
            MinecraftWorldView view = new MinecraftWorldView(mc.theWorld, mc.thePlayer);
            DestinationValidator validator = new DestinationValidator(mc.thePlayer.width, mc.thePlayer.height);
            Vec3d eye = session.isLocal() ? localSim.eyePosition(1.0F) : vector(mc.thePlayer.getPositionEyes(1.0F));
            Vec3d look = session.isLocal() ? localSim.lookVector() : vector(mc.thePlayer.getLook(1.0F));
            Vec3d origin = session.isLocal() ? localSim.position() : new Vec3d(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
            float yaw = session.isLocal() ? localSim.yaw() : mc.thePlayer.rotationYaw;
            if (pressOnto || pressInto) {
                BlockTargetService.TargetMode mode = pressInto
                        ? BlockTargetService.TargetMode.INTO : BlockTargetService.TargetMode.ONTO;
                String actionLabel = pressInto ? "Teleported into block." : "Teleported onto block.";
                BlockTargetService.Result result = targetService.target(view, eye, look, config.targetRange, validator, mode);
                if (result.destination != null) applyTeleport(result.destination, view, validator, actionLabel);
                else if (result.failure == BlockTargetService.Failure.UNLOADED) feedback.show("Destination in unloaded chunk.");
                else if (result.failure == BlockTargetService.Failure.UNSAFE) feedback.show("Unsafe destination.");
                else feedback.show("No target block found within range.");
            } else {
                searchWorld = mc.theWorld; searchPlayer = mc.thePlayer; searchView = view; searchValidator = validator;
                searchOrigin = origin;
                searchActionLabel = "Teleported to pressure plate.";
                searchStarted = ticks;
                search = plateIndex.search(view, validator, searchOrigin, yaw,
                        config.plateRange, config.coneHalfAngle, eye, look);
            }
        }
        if (search == null) return;
        Vec3d currentOrigin = session.isLocal() ? localSim.position()
                : new Vec3d(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
        if (!enabled || mc.theWorld != searchWorld || mc.thePlayer != searchPlayer || ticks - searchStarted > 200
                || (!session.isLocal() && searchOrigin.distanceSquared(currentOrigin) > 0.25)
                || Math.abs(mc.thePlayer.width - 0.6F) > 0.01 || Math.abs(mc.thePlayer.height - 1.8F) > 0.01) {
            cancelSearch(); if (enabled) feedback.show("Pressure plate search cancelled. Stand still and press again."); return;
        }
        searchView.beginTick();
        search.advance(8192, 2_000_000L);
        if (search.isDone()) {
            Destination destination = search.result();
            MinecraftWorldView view = searchView;
            DestinationValidator validator = searchValidator;
            String actionLabel = searchActionLabel;
            cancelSearch();
            if (destination == null) feedback.show("No pressure plate found in range and facing cone.");
            else applyTeleport(destination, view, validator, actionLabel);
        }
    }

    private void applyTeleport(Destination destination, MinecraftWorldView view, DestinationValidator validator, String actionLabel) {
        if (session.isLocal()) {
            if (!validator.unchanged(view, destination)) {
                feedback.show("Unsafe destination: the target changed.");
                return;
            }
            localSim.teleportLocal(destination.feet, view);
            if (cameraEntity != null) cameraEntity.syncAllFrom(localSim);
            feedback.show("\u00a7b[Local] \u00a7f" + actionLabel);
            return;
        }
        if (execution.execute(destination, view, validator, ticks)) {
            if (session.mode() == PracticeMode.REAL) feedback.show("\u00a76[Real] \u00a7f" + actionLabel);
            else feedback.show(actionLabel);
        }
    }

    private void enterLocalPractice(Minecraft mc) {
        Checkpoint entry = poseOf(mc.thePlayer);
        session.toggleLocal(entry);
        localSim.resetTo(entry, new MinecraftWorldView(mc.theWorld, mc.thePlayer));
        localSelectedSlot = config.emeraldSlot - 1;
        savedRealHotbarSlot = mc.thePlayer.inventory.currentItem;
        lastRealPos = new Vec3d(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
        savedMovementInput = mc.thePlayer.movementInput;
        mc.thePlayer.movementInput = new MovementInput() {
            @Override public void updatePlayerMoveState() {
                moveStrafe = 0.0F;
                moveForward = 0.0F;
                jump = false;
                sneak = false;
            }
        };
        cameraEntity = new LocalPracticeCameraEntity(mc.theWorld);
        cameraEntity.syncAllFrom(localSim);
        mc.setRenderViewEntity(cameraEntity);
        feedback.show("\u00a7bLocal Practice\u00a7r enabled. Right-click Emerald (slot " + config.emeraldSlot
                + ") to save, Red Dye (slot " + config.redDyeSlot + ") to reset.");
        playSound(mc, "random.orb", 1.2F);
    }

    private void exitLocalPractice(Minecraft mc, String reason, boolean withSound) {
        if (!session.isLocal() && cameraEntity == null && savedMovementInput == null) return;
        if (session.isLocal()) session.exit();
        if (mc.thePlayer != null) {
            if (savedMovementInput != null) {
                mc.thePlayer.movementInput = savedMovementInput;
            }
            mc.thePlayer.inventory.currentItem = savedRealHotbarSlot;
            if (mc.getRenderViewEntity() == cameraEntity) {
                mc.setRenderViewEntity(mc.thePlayer);
            }
        }
        savedMovementInput = null;
        cameraEntity = null;
        lastRealPos = null;
        renderLockActive = false;
        KeyBinding.unPressAllKeys();
        if (reason != null) feedback.show(reason);
        if (withSound && mc.thePlayer != null) playSound(mc, "random.orb", 0.8F);
    }

    private static void playSound(Minecraft mc, String name, float pitch) {
        mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation(name), pitch));
    }

    private static Checkpoint poseOf(EntityPlayerSP p) {
        return new Checkpoint(p.posX, p.posY, p.posZ, p.rotationYaw, p.rotationPitch);
    }

    private void cancelSearch() { search = null; searchWorld = null; searchPlayer = null; searchView = null; searchValidator = null; searchOrigin = null; searchActionLabel = null; }
    private static Vec3d vector(Vec3 v) { return new Vec3d(v.xCoord, v.yCoord, v.zCoord); }
    private static boolean down(int code) {
        if (code == 0) return false;
        if (code < 0) { int button = code + 100; return Mouse.isCreated() && button >= 0 && button < Mouse.getButtonCount() && Mouse.isButtonDown(button); }
        return Keyboard.isCreated() && code < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(code);
    }
}
