package io.github.suunxh.housingteleporthelper.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class PracticeHudConfigTest {
    @Test public void titleCaseModeLabelsAreNeverAllCaps() {
        assertEquals("", PracticeMode.NONE.label());
        assertEquals("Real Practice", PracticeMode.REAL.label());
        assertEquals("Local Practice", PracticeMode.LOCAL.label());
        assertNotEquals(PracticeMode.REAL.label().toUpperCase(), PracticeMode.REAL.label());
        assertNotEquals(PracticeMode.LOCAL.label().toUpperCase(), PracticeMode.LOCAL.label());
    }

    @Test public void slotValidationAndCollisionResolutionKeepDistinctHotbarSlots() {
        assertEquals(1, PracticeHudConfig.clampSlot(0, 1));
        assertEquals(9, PracticeHudConfig.clampSlot(9, 1));
        assertEquals(2, PracticeHudConfig.clampSlot(10, 2));
        assertEquals(2, PracticeHudConfig.resolveDistinctSlot(1, 1));
        assertEquals(3, PracticeHudConfig.nextDistinctSlot(1, 2));
        assertEquals(1, PracticeHudConfig.nextDistinctSlot(9, 2));
        assertEquals(2, PracticeHudConfig.nextDistinctSlot(9, 1));
        assertEquals(3, PracticeHudConfig.resolveDistinctSlot(1, 1, 2));
        assertEquals(3, PracticeHudConfig.resolveDistinctSlot(2, 1, 2));
        assertEquals(3, PracticeHudConfig.resolveDistinctSlot(0, 1, 2));
        assertEquals(4, PracticeHudConfig.nextDistinctSlot(1, 2, 3));
        assertEquals(3, PracticeHudConfig.nextDistinctSlot(9, 1, 2));
    }

    @Test public void hudCoordinatesClampAndRoundTripCleanly() {
        assertEquals(0.0, PracticeHudConfig.clampNormalized(-0.5, 0.02), 0);
        assertEquals(1.0, PracticeHudConfig.clampNormalized(1.5, 0.02), 0);
        assertEquals(0.02, PracticeHudConfig.clampNormalized(Double.NaN, 0.02), 0);
        int px = PracticeHudConfig.pixelCoord(0.5, 400, 100);
        assertEquals(150, px);
        assertEquals(0.5, PracticeHudConfig.toNormalized(px, 400, 100), 1e-6);
    }

    @Test public void brightPaletteAndPresetsCyclePredictably() {
        assertEquals("Aqua", PracticeHudConfig.colorName(PracticeHudConfig.DEFAULT_LOCAL_COLOR));
        assertEquals("Gold", PracticeHudConfig.colorName(PracticeHudConfig.DEFAULT_REAL_COLOR));
        int next = PracticeHudConfig.cycleColor(PracticeHudConfig.DEFAULT_LOCAL_COLOR);
        assertEquals(0xFFAA00, next);
        assertEquals(PracticeHudConfig.DEFAULT_LOCAL_COLOR, PracticeHudConfig.sanitizeColor(0x123456, PracticeHudConfig.DEFAULT_LOCAL_COLOR));
        assertEquals(160.0, PracticeHudConfig.cycleTargetRange(128.0), 0);
        assertEquals(32.0, PracticeHudConfig.cycleTargetRange(256.0), 0);
        assertEquals(4, PracticeHudConfig.cycleCooldown(2));
        assertEquals(0, PracticeHudConfig.cycleCooldown(20));
        assertEquals(1.5, PracticeHudConfig.cycleFreecamSpeed(1.0), 0);
        assertEquals(0.5, PracticeHudConfig.cycleFreecamSpeed(3.0), 0);
        assertEquals("Freecam Speed: 1.5x", PracticeHudConfig.settingLabel(8, 1, 2, true, 128, 0x55FFFF, 0xFFAA00, 2, true, 1.5));
        assertEquals("Slimeball Slot: 3", PracticeHudConfig.settingLabel(9, 1, 2, true, 128, 0x55FFFF, 0xFFAA00, 2, true, 1.0, 3));
        assertEquals("Freecam", PracticeHudConfig.hudLabel(PracticeMode.NONE, true));
        assertEquals("Real Practice · Freecam", PracticeHudConfig.hudLabel(PracticeMode.REAL, true));
        assertEquals("Local Practice", PracticeHudConfig.hudLabel(PracticeMode.LOCAL, true));
    }

    @Test public void helpLinesIncludeCommandsAndControlsHint() {
        String joined = String.join("\n", PracticeHudConfig.helpLines());
        assertTrue(joined.contains("/caport"));
        assertTrue(joined.contains("/caport help"));
        assertTrue(joined.contains("K (Freecam)"));
        assertTrue(joined.contains("Controls"));
    }
}
