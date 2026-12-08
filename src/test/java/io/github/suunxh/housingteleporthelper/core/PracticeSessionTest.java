package io.github.suunxh.housingteleporthelper.core;

import java.util.Locale;
import org.junit.Test;
import static org.junit.Assert.*;

public class PracticeSessionTest {
    @Test public void checkpointFormatsWithAndWithoutYawPitchIndependentlyOfLocale() {
        Checkpoint cp = new Checkpoint(12.5, 64.0, -3.25, 270.0F, -15.5F);
        Locale before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertEquals("/tp 12.5 64 -3.25", cp.formatTeleportCommand("/tp {x} {y} {z}", 5, false, false));
            assertEquals("/tp 12.5 64 -3.25 -90 -15.5", cp.formatTeleportCommand("/tp {x} {y} {z}", 5, false, true));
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

        session.resetSession();
        assertEquals(PracticeMode.NONE, session.mode());
        assertEquals(PracticeSession.VirtualAction.NONE, session.actionForHotbarSlot(0, 1, 2));
    }
}
