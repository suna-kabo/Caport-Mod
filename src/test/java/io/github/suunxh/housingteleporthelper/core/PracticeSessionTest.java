package io.github.suunxh.housingteleporthelper.core;

import java.util.Locale;
import org.junit.Test;
import static org.junit.Assert.*;

public class PracticeSessionTest {
    @Test public void checkpointFormatsTeleportCommandIndependentlyOfLocale() {
        Checkpoint cp = new Checkpoint(12.5, 64.0, -3.25, 270.0F, -15.5F);
        Locale before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertEquals("/tp 12.5 64 -3.25", cp.formatTeleportCommand("/tp {x} {y} {z}", 5, false));
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test public void realPracticeToggleInitializesAndOverwritesSingleSlot() {
        PracticeSession session = new PracticeSession();
        Checkpoint entry = new Checkpoint(1, 64, 1, 0, 0);
        assertEquals(PracticeMode.REAL, session.toggleReal(entry));
        assertSame(entry, session.activeCheckpoint());

        Checkpoint updated = new Checkpoint(5, 70, 8, 45, 10);
        session.saveActiveCheckpoint(updated);
        assertSame(updated, session.activeCheckpoint());

        assertEquals(PracticeMode.NONE, session.toggleReal(entry));
        assertNull(session.activeCheckpoint());
    }

    @Test public void hotbarSlotMappingRespectsModeAndConfiguredSlots() {
        PracticeSession session = new PracticeSession();
        assertEquals(PracticeSession.VirtualAction.NONE, session.actionForHotbarSlot(0, 1, 2));

        session.toggleReal(new Checkpoint(0, 64, 0, 0, 0));
        assertEquals(PracticeSession.VirtualAction.SAVE_CHECKPOINT, session.actionForHotbarSlot(0, 1, 2));
        assertEquals(PracticeSession.VirtualAction.RETURN_CHECKPOINT, session.actionForHotbarSlot(1, 1, 2));
        assertEquals(PracticeSession.VirtualAction.NONE, session.actionForHotbarSlot(2, 1, 2));
        assertEquals(PracticeSession.VirtualAction.SAVE_CHECKPOINT, session.actionForHotbarSlot(8, 9, 5));
        assertEquals(PracticeSession.VirtualAction.NONE, session.actionForHotbarSlot(2, 1, 2, 3));

        session.toggleLocal(new Checkpoint(0, 64, 0, 0, 0));
        assertEquals(PracticeSession.VirtualAction.EXIT_PRACTICE, session.actionForHotbarSlot(2, 1, 2, 3));

        session.resetSession();
        assertEquals(PracticeMode.NONE, session.mode());
        assertEquals(PracticeSession.VirtualAction.NONE, session.actionForHotbarSlot(0, 1, 2));
        assertEquals(PracticeSession.VirtualAction.NONE, session.actionForHotbarSlot(2, 1, 2, 3));
    }

    @Test public void checkpointSavePlaysSoundInBothModesAndRealTpPlaysNoModSound() {
        CaportEngine engine = new CaportEngine();
        FakeHost host = new FakeHost();
        host.actionsDown = new boolean[] { false, false, false, false, true, false };
        engine.endTick(host); // enable Real mode
        host.actionsDown = new boolean[6];
        engine.endTick(host);
        assertEquals(java.util.Collections.singletonList(CaportEngine.Sound.MODE_ON), host.sounds);

        host.sounds.clear();
        host.hotbarSlot = 0; // Emerald
        assertTrue(engine.handleRightClick(host));
        assertEquals(java.util.Collections.singletonList(CaportEngine.Sound.SAVE), host.sounds);

        host.sounds.clear();
        host.hotbarSlot = 1; // Red Dye (Real TP -> command sent, NO mod sound)
        assertTrue(engine.handleRightClick(host));
        assertTrue(host.sounds.isEmpty());
        assertEquals(1, host.commands.size());

        host.actionsDown = new boolean[] { false, false, false, false, false, true };
        engine.endTick(host); // switch to Local mode (auto-selects Red Dye slot 1)
        host.actionsDown = new boolean[6];
        engine.endTick(host);
        host.sounds.clear();
        assertEquals(1, engine.localSelectedSlot());

        assertTrue(engine.handleMouseWheel(1)); // Move virtual hotbar 1 -> 0 (Emerald)
        assertTrue(engine.handleRightClick(host)); // Emerald in Local
        assertEquals(java.util.Collections.singletonList(CaportEngine.Sound.SAVE), host.sounds);

        host.sounds.clear();
        assertTrue(engine.handleMouseWheel(-1)); // Move virtual hotbar 0 -> 1 (Red Dye)
        assertTrue(engine.handleRightClick(host));
        assertEquals(java.util.Collections.singletonList(CaportEngine.Sound.LOCAL_TP), host.sounds);

        host.sounds.clear();
        assertTrue(host.flightEnabled);
        engine.toggleLocalFlight(host);
        assertFalse(host.flightEnabled);
        assertEquals(java.util.Collections.singletonList(CaportEngine.Sound.MODE_OFF), host.sounds);

        // Freecam is blocked inside Local Mode
        host.sounds.clear();
        host.actionsDown = new boolean[] { false, false, false, false, false, false, false, true };
        engine.endTick(host);
        host.actionsDown = new boolean[8];
        engine.endTick(host);
        assertFalse("Freecam must not activate in Local Mode", engine.isFreecamActive());
        assertTrue(host.lastMessage != null && host.lastMessage.contains("unavailable"));

        // Exit Local Mode -> Freecam activates in No Mode, and Real Mode toggles alongside Freecam
        host.actionsDown = new boolean[] { false, false, false, false, false, true, false, false };
        engine.endTick(host);
        host.actionsDown = new boolean[8];
        engine.endTick(host);
        assertFalse(engine.session.isLocal());

        host.actionsDown = new boolean[] { false, false, false, false, false, false, false, true };
        engine.endTick(host);
        host.actionsDown = new boolean[8];
        engine.endTick(host);
        assertTrue("Freecam must activate outside Local Mode", engine.isFreecamActive());
        assertFalse("Scroll must not be captured in Freecam", engine.handleMouseWheel(1));

        host.actionsDown = new boolean[] { false, false, false, false, true, false, false, false };
        engine.endTick(host);
        host.actionsDown = new boolean[8];
        engine.endTick(host);
        assertTrue("Real Mode + Freecam work together", engine.session.isReal() && engine.isFreecamActive());
    }

    @Test public void localSlimeballExitsAndSlotSwitchingRestoresOriginalHotbarSlot() {
        CaportEngine engine = new CaportEngine();
        FakeHost host = new FakeHost();
        host.hotbarSlot = 6;

        // Real Mode auto-selects Red Dye (slot 2 -> index 1) and restores original slot on exit
        pressAction(engine, host, 4);
        assertEquals(PracticeMode.REAL, engine.session.mode());
        assertEquals(1, host.hotbarSlot);
        pressAction(engine, host, 4);
        assertEquals(PracticeMode.NONE, engine.session.mode());
        assertEquals(6, host.hotbarSlot);

        // Local Mode auto-selects Red Dye virtually while keeping real slot 6; right-clicking Slimeball exits
        pressAction(engine, host, 5);
        assertEquals(PracticeMode.LOCAL, engine.session.mode());
        assertEquals(1, engine.localSelectedSlot());
        assertEquals(6, host.hotbarSlot);
        host.sounds.clear();
        assertTrue(engine.handleMouseWheel(-1)); // 1 (Red Dye) -> 2 (Slimeball)
        assertEquals(2, engine.localSelectedSlot());
        assertTrue(engine.handleRightClick(host));
        assertEquals(PracticeMode.NONE, engine.session.mode());
        assertEquals(6, host.hotbarSlot);
        assertEquals(java.util.Collections.singletonList(CaportEngine.Sound.MODE_OFF), host.sounds);

        // Real -> Local -> No Mode restores original slot 5
        host.hotbarSlot = 5;
        pressAction(engine, host, 4);
        assertEquals(1, host.hotbarSlot);
        pressAction(engine, host, 5);
        assertEquals(PracticeMode.LOCAL, engine.session.mode());
        assertEquals(1, engine.localSelectedSlot());
        assertEquals(5, host.hotbarSlot);
        pressAction(engine, host, 5);
        assertEquals(PracticeMode.NONE, engine.session.mode());
        assertEquals(5, host.hotbarSlot);

        // Local -> Real -> No Mode restores original slot 4
        host.hotbarSlot = 4;
        pressAction(engine, host, 5);
        assertEquals(1, engine.localSelectedSlot());
        pressAction(engine, host, 4);
        assertEquals(PracticeMode.REAL, engine.session.mode());
        assertEquals(1, host.hotbarSlot);
        pressAction(engine, host, 4);
        assertEquals(PracticeMode.NONE, engine.session.mode());
        assertEquals(4, host.hotbarSlot);

        // Real Mode + Freecam: exiting Real restores original slot, exiting Freecam preserves it;
        // and exiting Freecam while staying in Real keeps Red Dye slot
        host.hotbarSlot = 7;
        pressAction(engine, host, 4); // Real ON -> slot 1
        assertEquals(1, host.hotbarSlot);
        pressAction(engine, host, 7); // Freecam ON
        assertTrue(engine.session.isReal() && engine.isFreecamActive());
        pressAction(engine, host, 7); // Freecam OFF while still Real -> stays on slot 1
        assertEquals(1, host.hotbarSlot);
        pressAction(engine, host, 7); // Freecam ON again
        pressAction(engine, host, 4); // Real OFF while in Freecam -> restores slot 7
        assertEquals(PracticeMode.NONE, engine.session.mode());
        assertEquals(7, host.hotbarSlot);
        pressAction(engine, host, 7); // Freecam OFF -> keeps slot 7
        assertFalse(engine.isFreecamActive());
        assertEquals(7, host.hotbarSlot);
    }

    private static void pressAction(CaportEngine engine, FakeHost host, int index) {
        host.actionsDown = new boolean[8];
        host.actionsDown[index] = true;
        engine.endTick(host);
        host.actionsDown = new boolean[8];
        engine.endTick(host);
    }

    private static final class FakeHost implements CaportEngine.Host, CaportEngine.ConfigView {
        final java.util.List<CaportEngine.Sound> sounds = new java.util.ArrayList<CaportEngine.Sound>();
        final java.util.List<String> commands = new java.util.ArrayList<String>();
        final FakeWorld world = new FakeWorld().solid(0, 63, 0);
        final Object player = new Object(), conn = new Object();
        boolean[] actionsDown = new boolean[8];
        boolean flightEnabled = true;
        int hotbarSlot;
        String lastMessage;

        @Override public CaportEngine.ConfigView config() { return this; }
        @Override public double targetRange() { return 128; }
        @Override public double plateRange() { return 64; }
        @Override public double coneHalfAngle() { return 30; }
        @Override public int precision() { return 5; }
        @Override public int cooldownTicks() { return 0; }
        @Override public boolean integerOnly() { return false; }
        @Override public String commandTemplate() { return "/tp {x} {y} {z}"; }
        @Override public int emeraldSlot() { return 1; }
        @Override public int redDyeSlot() { return 2; }
        @Override public boolean corrected() { return false; }
        @Override public boolean localFlightEnabled() { return flightEnabled; }
        @Override public void setLocalFlightEnabled(boolean enabled) { flightEnabled = enabled; }
        @Override public Object worldKey() { return world; }
        @Override public Object playerKey() { return player; }
        @Override public Object connectionKey() { return conn; }
        @Override public boolean isInGameFocus() { return true; }
        @Override public boolean hasScreen() { return false; }
        @Override public WorldView createWorldView() { return world; }
        @Override public Checkpoint realPose() { return new Checkpoint(0.5, 64, 0.5, 0, 0); }
        @Override public Vec3d realEye() { return new Vec3d(0.5, 65.62, 0.5); }
        @Override public Vec3d realLook() { return new Vec3d(0, 0, 1); }
        @Override public Vec3d realPos() { return new Vec3d(0.5, 64, 0.5); }
        @Override public float realYaw() { return 0; }
        @Override public float playerWidth() { return 0.6F; }
        @Override public float playerHeight() { return 1.8F; }
        @Override public boolean isDead() { return false; }
        @Override public boolean checkAndClearServerTeleport() { return false; }
        @Override public int realHotbarSlot() { return hotbarSlot; }
        @Override public void setRealHotbarSlot(int slot) { hotbarSlot = slot; }
        @Override public int[] keyCodes(boolean hotbar) { return hotbar ? new int[] {2,3,4,5,6,7,8,9,10} : new int[] {35,36,44,25,24,23,33,37}; }
        @Override public boolean[] keysDown(boolean hotbar) {
            if (hotbar) return new boolean[9];
            return actionsDown.length == 8 ? actionsDown : java.util.Arrays.copyOf(actionsDown, 8);
        }
        @Override public int moveMask() { return 0; }
        @Override public void onWorldChanged(Object newWorld) { }
        @Override public void onEnterLocal() { }
        @Override public void onExitLocal() { }
        @Override public void syncLocalCamera(boolean positionOnly) { }
        @Override public void openConfigScreen() { }
        @Override public void sendCommand(String command) { commands.add(command); }
        @Override public void message(PracticeMode tag, String text, boolean green) { lastMessage = text; }
        @Override public void messageModeToggle(PracticeMode mode, String tail) { }
        @Override public void playSound(CaportEngine.Sound sound) { sounds.add(sound); }
    }
}
