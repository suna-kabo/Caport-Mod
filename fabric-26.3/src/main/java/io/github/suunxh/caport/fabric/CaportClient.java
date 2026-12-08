package io.github.suunxh.caport.fabric;

import io.github.suunxh.housingteleporthelper.core.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.command.v2.*;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.ChatFormatting;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.sdl.SDLMouse;
import java.nio.FloatBuffer;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public final class CaportClient implements ClientModInitializer {
    public static CaportClient instance;
    private FabricConfiguration config;
    private KeyMapping targetOntoKey, targetIntoKey, plateKey, configKey, realPracticeKey, localPracticeKey;
    private final PressGate gate = new PressGate(6);
    private final PressGate hotbarGate = new PressGate(9);
    private final PressurePlateIndex index = new PressurePlateIndex();
    private final CommandDelivery delivery = new CommandDelivery();
    private final TeleportPreparation preparation = new TeleportPreparation();
    private final WorldJoinNotice joinNotice = new WorldJoinNotice();
    private final PracticeSession session = new PracticeSession();
    private final LocalPracticeSimulator localSim = new LocalPracticeSimulator();
    private ClientLevel previousWorld, searchWorld;
    private net.minecraft.client.player.LocalPlayer searchPlayer;
    private PlateSearch search;
    private FabricWorldView searchView;
    private float searchWidth, searchHeight;
    private Vec3d searchOrigin;
    private String searchActionLabel;
    private long ticks, searchStarted;
    private boolean pendingOpenConfig, launchIntroShown;
    private int localSelectedSlot, savedRealHotbarSlot;
    private boolean pendingServerTeleportExit;
    private ItemStack virtualEmerald, virtualRedDye;
    private int smokeTicks;
    private Class<?> smokeScreen;

    @Override public void onInitializeClient() {
        instance = this;
        config = new FabricConfiguration(FabricLoader.getInstance().getConfigDir().resolve("caport.properties"));
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("caport", "controls"));
        targetOntoKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.caport.target", InputConstants.Type.KEYBOARD, InputConstants.KEY_H, category));
        targetIntoKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.caport.target_into", InputConstants.Type.KEYBOARD, InputConstants.KEY_J, category));
        plateKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.caport.plate", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, category));
        configKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.caport.config", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        realPracticeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.caport.real_practice", InputConstants.Type.KEYBOARD, InputConstants.KEY_O, category));
        localPracticeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.caport.local_practice", InputConstants.Type.KEYBOARD, InputConstants.KEY_I, category));
        ClientTickEvents.START_CLIENT_TICK.register(this::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> { if (world == Minecraft.getInstance().level) index.invalidateChunk(chunk.getPos().x(), chunk.getPos().z()); });
        ClientChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> { if (world == Minecraft.getInstance().level) index.invalidateChunk(chunk.getPos().x(), chunk.getPos().z()); });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(literal("caport")
            .executes(c -> { pendingOpenConfig = true; return 1; })
            .then(literal("help").executes(c -> help(c.getSource())))));
        ScreenEvents.AFTER_INIT.register((mc, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof PauseScreen) {
                Screens.getWidgets(screen).add(Button.builder(Component.literal("Caport"),
                        b -> mc.gui.setScreen(new CaportConfigScreen(screen, config)))
                        .bounds(scaledWidth / 2 + 104, scaledHeight / 4 + 24 - 16, 70, 20).build());
            } else if (screen instanceof OptionsScreen) {
                Screens.getWidgets(screen).add(Button.builder(Component.literal("Caport"),
                        b -> mc.gui.setScreen(new CaportConfigScreen(screen, config)))
                        .bounds(scaledWidth - 78, 8, 70, 20).build());
            }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("caport", "practice_hud"), (graphics, deltaTracker) -> {
            Minecraft mc = Minecraft.getInstance();
            PracticeMode mode = session.mode();
            if (!config.hudEnabled || mode == PracticeMode.NONE) return;
            if (mc.gui.screen() instanceof CaportConfigScreen) return;
            int color = mode == PracticeMode.LOCAL ? config.localHudColor : config.realHudColor;
            CaportConfigScreen.drawPracticeHud(graphics, mc.font, mode, color,
                    config.hudX, config.hudY, graphics.guiWidth(), graphics.guiHeight(), false);
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("caport", "practice_hotbar"), (graphics, deltaTracker) -> {
            Minecraft mc = Minecraft.getInstance();
            PracticeMode mode = session.mode();
            if (mode == PracticeMode.NONE || mc.player == null) return;
            if (virtualEmerald == null) virtualEmerald = new ItemStack(Items.EMERALD);
            if (virtualRedDye == null) virtualRedDye = new ItemStack(Items.DYE.red());
            int baseX = graphics.guiWidth() / 2 - 91;
            int y = graphics.guiHeight() - 19;
            drawVirtualHotbarItem(graphics, baseX + 3 + (config.emeraldSlot - 1) * 20, y, virtualEmerald, 0xFF55FF55);
            drawVirtualHotbarItem(graphics, baseX + 3 + (config.redDyeSlot - 1) * 20, y, virtualRedDye, 0xFFFF5555);
            if (mode == PracticeMode.LOCAL) {
                int sx = baseX + 2 + localSelectedSlot * 20;
                int color = 0xFF000000 | (config.localHudColor & 0xFFFFFF);
                graphics.fill(sx, y - 2, sx + 18, y - 1, color);
                graphics.fill(sx, y + 17, sx + 18, y + 18, color);
            }
        });
        org.slf4j.LoggerFactory.getLogger("caport").info("caport 2.0.1 Fabric 26.3 initialized");
    }

    private static void drawVirtualHotbarItem(GuiGraphicsExtractor graphics, int x, int y, ItemStack stack, int accentArgb) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0x88101016);
        graphics.fill(x - 1, y - 1, x + 17, y, accentArgb);
        graphics.fakeItem(stack, x, y);
    }

    public boolean isLocalPracticeActive() { return session.isLocal(); }
    public Vec3d localEyePosition(float pt) { return localSim.eyePosition(pt); }
    public float localYaw(float pt) { return localSim.interpolatedYaw(pt); }
    public float localPitch(float pt) { return localSim.interpolatedPitch(pt); }
    public void turnLocalPractice(float dyaw, float dpitch) { localSim.turn(dyaw, dpitch); }

    public boolean onLocalScroll(double vertical) {
        if (!session.isLocal() || vertical == 0.0) return false;
        int dir = vertical > 0 ? -1 : 1;
        localSelectedSlot = (localSelectedSlot + dir + 9) % 9;
        return true;
    }

    public void onServerTeleport() {
        if (session.isLocal()) pendingServerTeleportExit = true;
    }

    public boolean onRightClickUseItem() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gui.screen() != null) return false;
        if (session.isLocal()) {
            PracticeSession.VirtualAction action = session.actionForHotbarSlot(
                    localSelectedSlot, config.emeraldSlot, config.redDyeSlot);
            if (action == PracticeSession.VirtualAction.SAVE_CHECKPOINT) {
                session.saveActiveCheckpoint(localSim.currentCheckpoint());
                messageMode(PracticeMode.LOCAL, "Checkpoint saved.", ChatFormatting.GREEN);
                playSound(mc, SoundEvents.NOTE_BLOCK_PLING.value(), 1.5F, 1.0F);
            } else if (action == PracticeSession.VirtualAction.RETURN_CHECKPOINT) {
                Checkpoint cp = session.activeCheckpoint();
                if (cp != null) {
                    localSim.resetTo(cp, new FabricWorldView(mc.level, mc.player));
                    messageMode(PracticeMode.LOCAL, "Teleported to checkpoint.", ChatFormatting.WHITE);
                    playSound(mc, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.7F);
                }
            }
            return true;
        }
        if (session.mode() != PracticeMode.REAL) return false;
        PracticeSession.VirtualAction action = session.actionForHotbarSlot(
                mc.player.getInventory().getSelectedSlot(), config.emeraldSlot, config.redDyeSlot);
        if (action == PracticeSession.VirtualAction.NONE) return false;
        if (action == PracticeSession.VirtualAction.SAVE_CHECKPOINT) {
            session.saveActiveCheckpoint(poseOf(mc.player));
            messageMode(PracticeMode.REAL, "Checkpoint saved.", ChatFormatting.GREEN);
            playSound(mc, SoundEvents.NOTE_BLOCK_PLING.value(), 1.5F, 1.0F);
            return true;
        }
        Checkpoint cp = session.activeCheckpoint();
        if (cp != null && mc.getConnection() != null) {
            try {
                String cmd = cp.formatTeleportCommand(config.commandTemplate, config.precision, config.integerOnly);
                if (delivery.deliver(cmd, ticks, config.cooldownTicks,
                        text -> mc.getConnection().sendCommand(text.substring(1))) == CommandDelivery.Outcome.SENT) {
                    messageMode(PracticeMode.REAL, "Teleported to checkpoint.", ChatFormatting.WHITE);
                    playSound(mc, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.7F);
                }
            } catch (IllegalArgumentException e) {
                message("Invalid command configuration.");
            }
        }
        return true;
    }

    private int help(FabricClientCommandSource source) {
        for (String line : PracticeHudConfig.helpLines()) {
            commandMessage(source, line);
        }
        return 1;
    }

    private void commandMessage(FabricClientCommandSource source, String text) {
        source.sendFeedback(Component.literal("[Caport] ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(text).withStyle(ChatFormatting.WHITE)));
    }

    private void message(String text) {
        messageComponent(Component.literal(text).withStyle(ChatFormatting.WHITE));
    }

    private void messageComponent(Component body) {
        Minecraft mc = Minecraft.getInstance();
        if (config.feedback && mc.player != null) {
            mc.gui.hud.getChat().addClientSystemMessage(
                    Component.literal("[Caport] ").withStyle(ChatFormatting.AQUA).append(body));
        }
    }

    private void messageMode(PracticeMode mode, String actionText, ChatFormatting actionColor) {
        if (mode == PracticeMode.LOCAL) {
            messageComponent(Component.literal("[Local] ").withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(actionText).withStyle(actionColor)));
        } else if (mode == PracticeMode.REAL) {
            messageComponent(Component.literal("[Real] ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(actionText).withStyle(actionColor)));
        } else {
            messageComponent(Component.literal(actionText).withStyle(actionColor));
        }
    }

    private static void playSound(Minecraft mc, SoundEvent sound, float pitch, float volume) {
        mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    public void blockChanged(ClientLevel world, int x, int y, int z) {
        if (world == Minecraft.getInstance().level) index.invalidate(x, y, z);
    }

    private Vec3d vector(Vec3 v) { return new Vec3d(v.x, v.y, v.z); }

    private static Checkpoint poseOf(net.minecraft.client.player.LocalPlayer p) {
        return new Checkpoint(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot());
    }

    private int code(KeyMapping mapping) {
        InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(mapping);
        return key.equals(InputConstants.UNKNOWN) ? 0 : key.getType() == InputConstants.Type.MOUSE ? -100 - key.getValue() : key.getValue();
    }

    private boolean down(KeyMapping mapping) {
        InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(mapping);
        if (key.equals(InputConstants.UNKNOWN)) return false;
        if (key.getType() == InputConstants.Type.MOUSE)
            return (SDLMouse.SDL_GetMouseState((FloatBuffer) null, (FloatBuffer) null) & (1 << (key.getValue() - 1))) != 0;
        return InputConstants.isKeyDown(key.getValue());
    }

    private void cancelSearch() { search = null; searchWorld = null; searchPlayer = null; searchView = null; searchOrigin = null; searchActionLabel = null; }

    private void startTick(Minecraft mc) {
        if (session.isLocal() && mc.player != null) {
            mc.player.getInventory().setSelectedSlot(savedRealHotbarSlot);
        }
    }

    private void tick(Minecraft mc) {
        ticks++;
        Object connectionKey = mc.level == null ? null : (mc.getConnection() != null ? mc.getConnection() : mc);
        if (joinNotice.shouldShow(connectionKey, mc.player != null)) {
            if (!launchIntroShown) {
                message("Caport loaded. Use /caport for settings, /caport help for commands, and Options -> Controls for keybinds.");
                launchIntroShown = true;
            } else {
                message("Caport loaded.");
            }
        }
        if (Boolean.getBoolean("caport.smokeTest")) {
            if (mc.gui.screen() != null && mc.gui.screen().getClass() != smokeScreen) {
                smokeScreen = mc.gui.screen().getClass();
                org.slf4j.LoggerFactory.getLogger("caport").info("caport smoke screen: {}", smokeScreen.getSimpleName());
            }
            if (mc.gui.overlay() == null && mc.gui.screen() instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen onboarding)
                onboarding.onClose();
            if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen && mc.gui.overlay() == null && ++smokeTicks >= 5) {
                org.slf4j.LoggerFactory.getLogger("caport").info("caport client smoke: title screen reached");
                mc.stop();
                return;
            }
        }
        if (mc.level != previousWorld) {
            exitLocalPractice(mc, null, false);
            cancelSearch(); index.clear(); delivery.reset(); session.resetSession();
            previousWorld = mc.level;
        }
        if (session.isLocal()) {
            if (mc.player == null || mc.level == null) {
                exitLocalPractice(mc, null, false);
                session.resetSession();
            } else if (mc.player.isDeadOrDying()) {
                exitLocalPractice(mc, "exited (player died).", true);
            } else if (pendingServerTeleportExit) {
                exitLocalPractice(mc, "exited (server teleport).", true);
            }
        }
        pendingServerTeleportExit = false;

        if (pendingOpenConfig && mc.player != null && mc.gui.screen() == null) {
            pendingOpenConfig = false;
            mc.gui.setScreen(new CaportConfigScreen(null, config));
            return;
        }
        boolean enabled = mc.player != null && mc.level != null && mc.gui.screen() == null && mc.isWindowActive();
        if (mc.player != null && mc.level != null && search == null) {
            FabricWorldView view = new FabricWorldView(mc.level, mc.player);
            Vec3d warmOrigin = session.isLocal() ? localSim.position() : vector(mc.player.position());
            index.prepare(view, warmOrigin, config.plateRange);
            index.advance(view, 8192, 2_000_000L);
        }
        if (session.isLocal() && mc.player != null) {
            int[] hotbarCodes = new int[9];
            boolean[] hotbarDown = new boolean[9];
            for (int i = 0; i < 9; i++) {
                hotbarCodes[i] = code(mc.options.keyHotbarSlots[i]);
                hotbarDown[i] = down(mc.options.keyHotbarSlots[i]);
            }
            boolean[] hotbarTriggers = hotbarGate.updateMany(hotbarCodes, hotbarDown, enabled, null);
            for (int i = 0; i < 9; i++) {
                if (hotbarTriggers[i]) localSelectedSlot = i;
            }
            mc.player.getInventory().setSelectedSlot(savedRealHotbarSlot);
        }
        while (targetOntoKey.consumeClick()) { }
        while (targetIntoKey.consumeClick()) { }
        while (plateKey.consumeClick()) { }
        while (configKey.consumeClick()) { }
        while (realPracticeKey.consumeClick()) { }
        while (localPracticeKey.consumeClick()) { }
        boolean[] conflictOut = new boolean[1];
        boolean[] triggers = gate.updateMany(
                new int[] { code(targetOntoKey), code(targetIntoKey), code(plateKey),
                        code(configKey), code(realPracticeKey), code(localPracticeKey) },
                new boolean[] { down(targetOntoKey), down(targetIntoKey), down(plateKey),
                        down(configKey), down(realPracticeKey), down(localPracticeKey) },
                enabled, conflictOut);
        boolean pressOnto = triggers[0], pressInto = triggers[1], pressPlate = triggers[2],
                pressConfig = triggers[3], pressReal = triggers[4], pressLocal = triggers[5];
        if (conflictOut[0]) { cancelSearch(); message("Actions share a key. Assign different keys in Controls."); }
        if (pressConfig) {
            cancelSearch();
            mc.gui.setScreen(new CaportConfigScreen(null, config));
            return;
        }
        if (pressReal) {
            cancelSearch();
            if (session.isLocal()) exitLocalPractice(mc, null, false);
            PracticeMode next = session.toggleReal(poseOf(mc.player));
            if (next == PracticeMode.REAL) {
                messageComponent(Component.literal("Real Practice").withStyle(ChatFormatting.GOLD)
                        .append(Component.literal(" enabled. Right-click Emerald (slot " + config.emeraldSlot
                                + ") to save, Red Dye (slot " + config.redDyeSlot + ") to return.").withStyle(ChatFormatting.WHITE)));
                playSound(mc, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F, 0.7F);
            } else {
                messageComponent(Component.literal("Real Practice").withStyle(ChatFormatting.GOLD)
                        .append(Component.literal(" disabled.").withStyle(ChatFormatting.WHITE)));
                playSound(mc, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F, 0.7F);
            }
        }
        if (pressLocal) {
            cancelSearch();
            if (session.isLocal()) {
                exitLocalPractice(mc, "disabled.", true);
            } else {
                enterLocalPractice(mc);
            }
        }
        if (session.isLocal() && mc.player != null && mc.level != null) {
            boolean fwd = enabled && down(mc.options.keyUp);
            boolean back = enabled && down(mc.options.keyDown);
            boolean left = enabled && down(mc.options.keyLeft);
            boolean right = enabled && down(mc.options.keyRight);
            boolean jump = enabled && down(mc.options.keyJump);
            boolean sneak = enabled && down(mc.options.keyShift);
            boolean sprint = enabled && (down(mc.options.keySprint)
                    || mc.options.keySprint.isDown()
                    || mc.player.isSprinting());
            localSim.tick(new FabricWorldView(mc.level, mc.player), fwd, back, left, right, jump, sneak, sprint);
        }
        if (pressOnto || pressInto || pressPlate) {
            cancelSearch();
            FabricWorldView view = new FabricWorldView(mc.level, mc.player);
            DestinationValidator validator = new DestinationValidator(mc.player.getBbWidth(), mc.player.getBbHeight());
            Vec3d eye = session.isLocal() ? localSim.eyePosition(1.0F) : vector(mc.player.getEyePosition());
            Vec3d look = session.isLocal() ? localSim.lookVector() : vector(mc.player.getViewVector(1));
            Vec3d origin = session.isLocal() ? localSim.position() : vector(mc.player.position());
            float yaw = session.isLocal() ? localSim.yaw() : mc.player.getYRot();
            if (pressOnto || pressInto) {
                BlockTargetService.TargetMode mode = pressInto
                        ? BlockTargetService.TargetMode.INTO : BlockTargetService.TargetMode.ONTO;
                String actionLabel = pressInto ? "Teleported into block." : "Teleported onto block.";
                BlockTargetService.Result result = new BlockTargetService().target(view, eye, look, config.targetRange, validator, mode);
                if (result.destination != null) applyTeleport(result.destination, view, validator, mc, actionLabel);
                else if (result.failure == BlockTargetService.Failure.UNLOADED) message("Destination in unloaded chunk.");
                else if (result.failure == BlockTargetService.Failure.UNSAFE) message("Unsafe destination.");
                else message("No loaded target block found within range.");
            } else {
                searchWorld = mc.level; searchPlayer = mc.player; searchView = view;
                searchOrigin = origin; searchActionLabel = "Teleported to pressure plate."; searchStarted = ticks;
                searchWidth = mc.player.getBbWidth(); searchHeight = mc.player.getBbHeight();
                search = index.search(view, validator, searchOrigin, yaw,
                        config.plateRange, config.coneHalfAngle, eye, look);
            }
        }
        if (search == null) return;
        Vec3d currentOrigin = session.isLocal() ? localSim.position() : vector(mc.player.position());
        if (!enabled || mc.level != searchWorld || mc.player != searchPlayer || ticks - searchStarted > 200
                || (!session.isLocal() && searchOrigin.distanceSquared(currentOrigin) > .25)
                || mc.player.getBbWidth() != searchWidth || mc.player.getBbHeight() != searchHeight) { cancelSearch(); return; }
        searchView.beginTick();
        search.advance(8192, 2_000_000L);
        if (search.isDone()) {
            Destination d = search.result();
            String actionLabel = searchActionLabel;
            cancelSearch();
            if (d == null) message("No pressure plate found in range and facing cone.");
            else applyTeleport(d, new FabricWorldView(mc.level, mc.player), new DestinationValidator(mc.player.getBbWidth(), mc.player.getBbHeight()), mc, actionLabel);
        }
    }

    private void applyTeleport(Destination d, FabricWorldView view, DestinationValidator validator, Minecraft mc, String actionLabel) {
        if (session.isLocal()) {
            if (!validator.unchanged(view, d)) { message("Unsafe destination: the target changed."); return; }
            localSim.teleportLocal(d.feet, view);
            messageMode(PracticeMode.LOCAL, actionLabel, ChatFormatting.WHITE);
            return;
        }
        if (execute(d, view, validator, mc)) {
            messageMode(session.mode(), actionLabel, ChatFormatting.WHITE);
        }
    }

    private void enterLocalPractice(Minecraft mc) {
        Checkpoint entry = poseOf(mc.player);
        session.toggleLocal(entry);
        localSim.resetTo(entry, new FabricWorldView(mc.level, mc.player));
        localSelectedSlot = config.emeraldSlot - 1;
        savedRealHotbarSlot = mc.player.getInventory().getSelectedSlot();
        pendingServerTeleportExit = false;
        messageComponent(Component.literal("Local Practice").withStyle(ChatFormatting.AQUA)
                .append(Component.literal(" enabled. Right-click Emerald (slot " + config.emeraldSlot
                        + ") to save, Red Dye (slot " + config.redDyeSlot + ") to reset.").withStyle(ChatFormatting.WHITE)));
        playSound(mc, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F, 0.7F);
    }

    private void exitLocalPractice(Minecraft mc, String reasonTail, boolean withSound) {
        if (!session.isLocal()) return;
        session.exit();
        pendingServerTeleportExit = false;
        if (mc.player != null) {
            mc.player.getInventory().setSelectedSlot(savedRealHotbarSlot);
        }
        KeyMapping.releaseAll();
        if (reasonTail != null) {
            messageComponent(Component.literal("Local Practice").withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(" " + reasonTail).withStyle(ChatFormatting.WHITE)));
        }
        if (withSound && mc.player != null) {
            playSound(mc, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F, 0.7F);
        }
    }

    private boolean execute(Destination d, FabricWorldView view, DestinationValidator validator, Minecraft mc) {
        if (!validator.unchanged(view, d)) { message("Unsafe destination: the target changed."); return false; }
        TeleportCommandFormatter.Formatted command;
        try { command = preparation.prepare(view, validator, d, config.commandTemplate, config.precision, config.integerOnly); }
        catch (TeleportPreparation.UnsafeCoordinatesException e) { message("Destination unavailable after rounding. Use decimal coordinates or more precision."); return false; }
        catch (IllegalArgumentException e) { message("Invalid command configuration."); return false; }
        return delivery.deliver(command.command, ticks, config.cooldownTicks, new CommandDelivery.Sink() {
            @Override public void send(String text) { mc.getConnection().sendCommand(text.substring(1)); }
        }) == CommandDelivery.Outcome.SENT;
    }
}
