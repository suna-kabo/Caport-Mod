package io.github.suunxh.housingteleporthelper.core;

/** Shared client runtime controller for keybinds, teleports, plate search, and practice modes. */
public final class CaportEngine {
    public enum Sound { SAVE, LOCAL_TP, MODE_ON, MODE_OFF }

    public interface ConfigView {
        double targetRange(); double plateRange(); double coneHalfAngle();
        int precision(); int cooldownTicks(); boolean integerOnly();
        String commandTemplate(); int emeraldSlot(); int redDyeSlot(); boolean corrected();
        default int slimeballSlot() { return PracticeHudConfig.DEFAULT_SLIMEBALL_SLOT; }
        boolean localFlightEnabled(); void setLocalFlightEnabled(boolean enabled);
        default double freecamSpeed() { return PracticeHudConfig.DEFAULT_FREECAM_SPEED; }
    }

    public interface Host {
        ConfigView config();
        Object worldKey(); Object playerKey(); Object connectionKey();
        boolean isInGameFocus(); boolean hasScreen();
        WorldView createWorldView();
        Checkpoint realPose(); Vec3d realEye(); Vec3d realLook(); Vec3d realPos();
        float realYaw(); float playerWidth(); float playerHeight();
        boolean isDead(); boolean checkAndClearServerTeleport();
        int realHotbarSlot(); void setRealHotbarSlot(int slot);
        int[] keyCodes(boolean hotbar); boolean[] keysDown(boolean hotbar);
        int moveMask();
        default LocalPracticeSimulator.Modifiers playerPhysicsModifiers() { return LocalPracticeSimulator.Modifiers.DEFAULT; }
        void onWorldChanged(Object newWorld);
        void onEnterLocal(); void onExitLocal(); void syncLocalCamera(boolean positionOnly);
        void openConfigScreen(); void sendCommand(String command);
        void message(PracticeMode tag, String text, boolean green);
        void messageModeToggle(PracticeMode mode, String tail);
        void playSound(Sound sound);
    }

    public final PressGate gate = new PressGate(8), hotbarGate = new PressGate(9);
    public final BlockTargetService targetService = new BlockTargetService();
    public final WorldJoinNotice joinNotice = new WorldJoinNotice();
    public final PracticeSession session = new PracticeSession();
    public final LocalPracticeSimulator localSim = new LocalPracticeSimulator();
    public final PressurePlateIndex plateIndex = new PressurePlateIndex();
    private final TeleportPreparation preparation = new TeleportPreparation();
    private final CommandDelivery delivery = new CommandDelivery();

    private PlateSearch search;
    private Object searchWorld, searchPlayer, previousWorld;
    private WorldView searchView;
    private DestinationValidator searchValidator;
    private Vec3d searchOrigin;
    private String searchActionLabel;
    private float searchWidth, searchHeight;
    private long ticks, searchStarted;
    private boolean launchIntroShown, configWarningShown, pendingOpenConfig, freecam, hasSavedPreRealSlot;
    private int localSelectedSlot, savedRealHotbarSlot, savedPreRealHotbarSlot;

    public void requestOpenConfig() { pendingOpenConfig = true; }
    public int localSelectedSlot() { return localSelectedSlot; }
    public boolean isFreecamActive() { return freecam; }
    public boolean isCameraDetached() { return session.isLocal() || freecam; }
    public void cancelSearch() {
        search = null; searchWorld = searchPlayer = null;
        searchView = null; searchValidator = null; searchOrigin = null; searchActionLabel = null;
    }

    public boolean isHoldingVirtualTool(Host host) {
        if (host.playerKey() == null || session.mode() == PracticeMode.NONE) return false;
        int slot = session.isLocal() ? localSelectedSlot : host.realHotbarSlot();
        return session.actionForHotbarSlot(slot, host.config().emeraldSlot(), host.config().redDyeSlot(), host.config().slimeballSlot()) != PracticeSession.VirtualAction.NONE;
    }

    public boolean handleMouseWheel(int dwheel) {
        if (!session.isLocal() || dwheel == 0) return false;
        localSelectedSlot = (localSelectedSlot + (dwheel > 0 ? -1 : 1) + 9) % 9;
        return true;
    }

    public void setLocalFlight(Host host, boolean enabled) {
        host.config().setLocalFlightEnabled(enabled);
        if (!enabled) localSim.stopFlying();
        host.message(PracticeMode.NONE, "Local Flight " + (enabled ? "enabled." : "disabled."), enabled);
        host.playSound(enabled ? Sound.MODE_ON : Sound.MODE_OFF);
    }

    public void toggleLocalFlight(Host host) { setLocalFlight(host, !host.config().localFlightEnabled()); }

    public boolean handleRightClick(Host host) {
        if (host.playerKey() == null || host.worldKey() == null || host.hasScreen() || !host.isInGameFocus()) return false;
        ConfigView cfg = host.config();
        if (session.isLocal()) {
            PracticeSession.VirtualAction act = session.actionForHotbarSlot(localSelectedSlot, cfg.emeraldSlot(), cfg.redDyeSlot(), cfg.slimeballSlot());
            if (act == PracticeSession.VirtualAction.SAVE_CHECKPOINT) {
                session.saveActiveCheckpoint(localSim.currentCheckpoint());
                host.message(PracticeMode.LOCAL, "Checkpoint saved.", true); host.playSound(Sound.SAVE);
            } else if (act == PracticeSession.VirtualAction.RETURN_CHECKPOINT && session.activeCheckpoint() != null) {
                localSim.resetTo(session.activeCheckpoint(), host.createWorldView());
                host.syncLocalCamera(false);
                host.message(PracticeMode.LOCAL, "Teleported to checkpoint.", false); host.playSound(Sound.LOCAL_TP);
            } else if (act == PracticeSession.VirtualAction.EXIT_PRACTICE) {
                cancelSearch();
                exitLocal(host, "disabled.", true);
            }
            return true;
        }
        if (session.mode() != PracticeMode.REAL) return freecam;
        PracticeSession.VirtualAction act = session.actionForHotbarSlot(host.realHotbarSlot(), cfg.emeraldSlot(), cfg.redDyeSlot());
        if (act == PracticeSession.VirtualAction.NONE) return freecam;
        if (act == PracticeSession.VirtualAction.SAVE_CHECKPOINT) {
            session.saveActiveCheckpoint(host.realPose());
            host.message(PracticeMode.REAL, "Checkpoint saved.", true); host.playSound(Sound.SAVE);
            return true;
        }
        Checkpoint cp = session.activeCheckpoint();
        if (cp != null) {
            try {
                String cmd = cp.formatTeleportCommand(cfg.commandTemplate(), cfg.precision(), cfg.integerOnly());
                if (delivery.deliver(cmd, ticks, cfg.cooldownTicks(), c -> host.sendCommand(c)) == CommandDelivery.Outcome.SENT)
                    host.message(PracticeMode.REAL, "Teleported to checkpoint.", false);
            } catch (IllegalArgumentException e) { host.message(PracticeMode.NONE, "Invalid command configuration.", false); }
        }
        return true;
    }

    public void startTick(Host host) { if (session.isLocal() && host.playerKey() != null) host.setRealHotbarSlot(savedRealHotbarSlot); }

    public void endTick(Host host) {
        ticks++;
        if (joinNotice.shouldShow(host.connectionKey(), host.playerKey() != null)) {
            host.message(PracticeMode.NONE, launchIntroShown ? "Caport loaded."
                    : "Caport loaded. Use /caport for settings, /caport help for commands, and Options -> Controls for keybinds.", false);
            launchIntroShown = true;
        }
        Object world = host.worldKey(), player = host.playerKey();
        if (world != previousWorld) {
            exitLocal(host, null, false); exitFreecam(host, null, false); cancelSearch(); delivery.reset(); plateIndex.clear(); session.resetSession();
            hasSavedPreRealSlot = false;
            host.onWorldChanged(world); previousWorld = world;
        }
        if (session.isLocal()) {
            if (player == null || world == null) { exitLocal(host, null, false); session.resetSession(); }
            else if (host.isDead()) exitLocal(host, "exited (player died).", true);
            else if (host.checkAndClearServerTeleport()) exitLocal(host, "exited (server teleport).", true);
        } else if (freecam) {
            if (player == null || world == null) exitFreecam(host, null, false);
            else if (host.isDead()) exitFreecam(host, "Freecam exited (player died).", true);
            else if (host.checkAndClearServerTeleport()) exitFreecam(host, "Freecam exited (server teleport).", true);
        }
        if (pendingOpenConfig && player != null && !host.hasScreen()) { pendingOpenConfig = false; host.openConfigScreen(); return; }
        ConfigView cfg = host.config();
        boolean enabled = player != null && world != null && !host.hasScreen() && host.isInGameFocus();
        if (player != null && world != null && search == null) {
            WorldView warm = host.createWorldView();
            plateIndex.prepare(warm, isCameraDetached() ? localSim.position() : host.realPos(), cfg.plateRange());
            plateIndex.advance(warm, 8192, 2_000_000L);
        }
        if (session.isLocal() && player != null) {
            boolean[] ht = hotbarGate.updateMany(host.keyCodes(true), host.keysDown(true), enabled, null);
            for (int i = 0; i < 9; i++) if (ht[i]) localSelectedSlot = i;
            host.setRealHotbarSlot(savedRealHotbarSlot);
        }
        boolean[] conflictOut = new boolean[1];
        boolean[] tr = gate.updateMany(host.keyCodes(false), host.keysDown(false), enabled, conflictOut);
        if (enabled && cfg.corrected() && !configWarningShown) {
            host.message(PracticeMode.NONE, "Invalid configuration values were restored to safe defaults.", false); configWarningShown = true;
        }
        if (conflictOut[0]) { cancelSearch(); host.message(PracticeMode.NONE, "Actions share a key. Assign different keys in Controls.", false); }
        if (tr[3]) { cancelSearch(); host.openConfigScreen(); return; }
        if (tr[4]) {
            cancelSearch();
            if (session.isLocal()) exitLocal(host, null, false);
            PracticeMode next = session.toggleReal(host.realPose());
            if (next == PracticeMode.REAL) {
                savedPreRealHotbarSlot = host.realHotbarSlot();
                hasSavedPreRealSlot = true;
                host.setRealHotbarSlot(cfg.redDyeSlot() - 1);
            } else {
                if (hasSavedPreRealSlot && host.playerKey() != null) host.setRealHotbarSlot(savedPreRealHotbarSlot);
                hasSavedPreRealSlot = false;
            }
            host.messageModeToggle(PracticeMode.REAL, next == PracticeMode.REAL
                    ? "enabled. Right-click Emerald (slot " + cfg.emeraldSlot() + ") to save, Red Dye (slot " + cfg.redDyeSlot() + ") to return."
                    : "disabled.");
            host.playSound(next == PracticeMode.REAL ? Sound.MODE_ON : Sound.MODE_OFF);
        }
        if (tr[5]) {
            cancelSearch();
            if (session.isLocal()) exitLocal(host, "disabled.", true);
            else { if (freecam) exitFreecam(host, null, false); enterLocal(host); }
        }
        if (tr[6]) toggleLocalFlight(host);
        if (tr[7]) {
            cancelSearch();
            if (session.isLocal()) host.message(PracticeMode.NONE, "Freecam is unavailable in Local Practice Mode.", false);
            else if (freecam) exitFreecam(host, "Freecam disabled.", true);
            else enterFreecam(host);
        }
        if (session.isLocal() && player != null && world != null) {
            int m = enabled ? host.moveMask() : 0;
            localSim.tick(host.createWorldView(), (m & 1) != 0, (m & 2) != 0, (m & 4) != 0, (m & 8) != 0,
                    (m & 16) != 0, (m & 32) != 0, (m & 64) != 0, cfg.localFlightEnabled(), host.playerPhysicsModifiers());
            host.syncLocalCamera(true);
        } else if (freecam && player != null && world != null) {
            int m = enabled ? host.moveMask() : 0;
            localSim.tickFreecam((m & 1) != 0, (m & 2) != 0, (m & 4) != 0, (m & 8) != 0,
                    (m & 16) != 0, (m & 32) != 0, (m & 64) != 0, cfg.freecamSpeed());
            host.syncLocalCamera(true);
        }
        if (tr[0] || tr[1] || tr[2]) {
            cancelSearch();
            WorldView view = host.createWorldView();
            boolean detached = isCameraDetached();
            DestinationValidator val = new DestinationValidator(host.playerWidth(), session.isLocal() ? (float) localSim.height() : host.playerHeight());
            Vec3d eye = detached ? localSim.eyePosition(1.0F) : host.realEye(), look = detached ? localSim.lookVector() : host.realLook();
            Vec3d origin = detached ? localSim.position() : host.realPos();
            float yaw = detached ? localSim.yaw() : host.realYaw();
            if (tr[0] || tr[1]) {
                BlockTargetService.Result res = targetService.target(view, eye, look, cfg.targetRange(), val,
                        tr[1] ? BlockTargetService.TargetMode.INTO : BlockTargetService.TargetMode.ONTO);
                if (res.destination != null) applyTeleport(host, res.destination, view, val, tr[1] ? "Teleported into block." : "Teleported onto block.");
                else host.message(PracticeMode.NONE, res.failure == BlockTargetService.Failure.UNLOADED ? "Destination in unloaded chunk."
                        : res.failure == BlockTargetService.Failure.UNSAFE ? "Unsafe destination." : "No target block found within range.", false);
            } else {
                searchWorld = world; searchPlayer = player; searchView = view; searchValidator = val;
                searchOrigin = origin; searchActionLabel = "Teleported to pressure plate."; searchStarted = ticks;
                searchWidth = host.playerWidth(); searchHeight = host.playerHeight();
                search = plateIndex.search(view, val, origin, yaw, cfg.plateRange(), cfg.coneHalfAngle(), eye, look);
            }
        }
        if (search == null) return;
        Vec3d cur = isCameraDetached() ? localSim.position() : host.realPos();
        if (!enabled || world != searchWorld || player != searchPlayer || ticks - searchStarted > 200
                || (!isCameraDetached() && searchOrigin.distanceSquared(cur) > 0.25)
                || Math.abs(host.playerWidth() - searchWidth) > 0.01 || Math.abs(host.playerHeight() - searchHeight) > 0.01) {
            cancelSearch(); if (enabled) host.message(PracticeMode.NONE, "Pressure plate search cancelled. Stand still and press again.", false);
            return;
        }
        searchView.beginTick(); search.advance(8192, 2_000_000L);
        if (search.isDone()) {
            Destination dest = search.result(); WorldView view = searchView; DestinationValidator val = searchValidator; String lbl = searchActionLabel;
            cancelSearch();
            if (dest == null) host.message(PracticeMode.NONE, "No pressure plate found in range and facing cone.", false);
            else applyTeleport(host, dest, view, val, lbl);
        }
    }

    private void applyTeleport(Host host, Destination dest, WorldView view, DestinationValidator val, String label) {
        if (!val.unchanged(view, dest)) { host.message(PracticeMode.NONE, "Unsafe destination: the target changed.", false); return; }
        if (session.isLocal()) {
            localSim.teleportLocal(dest.feet, view); host.syncLocalCamera(false); host.message(PracticeMode.LOCAL, label, false); return;
        }
        ConfigView cfg = host.config();
        try {
            TeleportCommandFormatter.Formatted cmd = preparation.prepare(view, val, dest, cfg.commandTemplate(), cfg.precision(), cfg.integerOnly());
            if (delivery.deliver(cmd.command, ticks, cfg.cooldownTicks(), c -> host.sendCommand(c)) == CommandDelivery.Outcome.SENT)
                host.message(session.mode(), label, false);
        } catch (TeleportPreparation.UnsafeCoordinatesException e) {
            host.message(PracticeMode.NONE, "Destination unavailable after coordinate rounding. Use decimal coordinates or more precision.", false);
        } catch (IllegalArgumentException e) { host.message(PracticeMode.NONE, "Invalid command configuration.", false); }
    }

    private void enterLocal(Host host) {
        if (session.isReal()) {
            if (hasSavedPreRealSlot && host.playerKey() != null) host.setRealHotbarSlot(savedPreRealHotbarSlot);
            hasSavedPreRealSlot = false;
        }
        Checkpoint entry = host.realPose();
        session.toggleLocal(entry); localSim.resetTo(entry, host.createWorldView());
        localSelectedSlot = host.config().redDyeSlot() - 1; savedRealHotbarSlot = host.realHotbarSlot();
        host.onEnterLocal();
        host.messageModeToggle(PracticeMode.LOCAL, "enabled. Right-click Emerald (slot " + host.config().emeraldSlot()
                + ") to save, Red Dye (slot " + host.config().redDyeSlot() + ") to reset, Slimeball (slot "
                + host.config().slimeballSlot() + ") to exit.");
        host.playSound(Sound.MODE_ON);
    }

    public void exitLocal(Host host, String reasonTail, boolean withSound) {
        if (!session.isLocal()) return;
        session.exit();
        if (host.playerKey() != null) host.setRealHotbarSlot(savedRealHotbarSlot);
        host.onExitLocal();
        if (reasonTail != null) host.messageModeToggle(PracticeMode.LOCAL, reasonTail);
        if (withSound && host.playerKey() != null) host.playSound(Sound.MODE_OFF);
    }

    private void enterFreecam(Host host) {
        freecam = true;
        localSim.resetTo(host.realPose());
        host.onEnterLocal();
        host.message(PracticeMode.NONE, "Freecam enabled.", true);
        host.playSound(Sound.MODE_ON);
    }

    public void exitFreecam(Host host, String message, boolean withSound) {
        if (!freecam) return;
        freecam = false;
        host.onExitLocal();
        if (message != null) host.message(PracticeMode.NONE, message, false);
        if (withSound && host.playerKey() != null) host.playSound(Sound.MODE_OFF);
    }
}
