package io.github.suunxh.housingteleporthelper.core;

import java.util.Locale;
import org.junit.Test;
import static org.junit.Assert.*;

public class CommandAndKeybindTest {
    private final TeleportCommandFormatter formatter = new TeleportCommandFormatter();

    @Test public void positiveDecimalCoordinates() {
        assertEquals("/tp 100.5 65 200.5", formatter.format("/tp {x} {y} {z}", new Vec3d(100.5, 65, 200.5), 5, false).command);
    }

    @Test public void negativeDecimalCoordinates() {
        assertEquals("/tp -100.5 -65 -200.5", formatter.format("/tp {x} {y} {z}", new Vec3d(-100.5, -65, -200.5), 5, false).command);
    }

    @Test public void negativeIntegerCoordinatesUseFloor() {
        assertEquals("/tp -2 64 -3", formatter.format("/tp {x} {y} {z}", new Vec3d(-1.5, 64, -2.5), 5, true).command);
    }

    @Test public void precisionAndNoScientificNotation() {
        assertEquals("/tp 0.00001 65 10000000", formatter.format("/tp {x} {y} {z}", new Vec3d(0.00001, 65, 10000000), 5, false).command);
    }

    @Test public void localeIndependent() {
        Locale before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertEquals("/tp 1.25 64 0", formatter.format("/tp {x} {y} {z}", new Vec3d(1.25, 64, 0), 5, false).command);
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test public void invalidTemplates() {
        for (String s : new String[] {"tp {x} {y} {z}", "/tp {x} {y}", "/tp {x} {y} {z} {x}", "/tp {x} {y} {unknown}", "/tp {x} {y} {z}\n/op me", "/tp {x}{y}{z}"})
            assertFalse(s, TeleportCommandFormatter.validTemplate(s));
    }

    @Test(expected = IllegalArgumentException.class) public void badPrecisionRejected() {
        formatter.format("/tp {x} {y} {z}", new Vec3d(0, 64, 0), 9, false);
    }

    @Test(expected = IllegalArgumentException.class) public void nonFiniteRejected() {
        formatter.format("/tp {x} {y} {z}", new Vec3d(Double.NaN, 64, 0), 5, false);
    }

    @Test public void oneActionPerPhysicalPress() {
        PressGate g = new PressGate();
        assertTrue(g.update(34, 36, 35, true, false, false, true).targetOnto);
        assertFalse(g.update(34, 36, 35, true, false, false, true).targetOnto);
        g.update(34, 36, 35, false, false, false, true);
        assertTrue(g.update(34, 36, 35, true, false, false, true).targetOnto);
        assertTrue(g.update(34, 36, 35, false, true, false, true).targetInto);
        assertFalse(g.update(34, 36, 35, false, true, false, true).targetInto);
    }

    @Test public void heldWhileTypingDoesNotFireWhenGuiCloses() {
        PressGate g = new PressGate();
        assertFalse(g.update(34, 36, 35, false, false, true, false).plate);
        assertFalse(g.update(34, 36, 35, false, false, true, true).plate);
        g.update(34, 36, 35, false, false, false, true);
        assertTrue(g.update(34, 36, 35, false, false, true, true).plate);
    }

    @Test public void missingWorldOrPlayerDisablesAllActions() {
        PressGate.Presses p = new PressGate().update(34, 36, 35, true, true, true, false);
        assertFalse(p.targetOnto); assertFalse(p.targetInto); assertFalse(p.plate);
    }

    @Test public void conflictingAssignmentsCauseNeitherAction() {
        PressGate.Presses p = new PressGate().update(34, 34, 35, true, true, false, true);
        assertTrue(p.conflict); assertFalse(p.targetOnto); assertFalse(p.targetInto);
    }

    @Test public void unboundKeysNeverConflictOrTrigger() {
        PressGate.Presses p = new PressGate().update(0, 0, 35, true, true, true, true);
        assertFalse(p.conflict); assertFalse(p.targetOnto); assertFalse(p.targetInto); assertTrue(p.plate);
    }

    @Test public void customizedKeyboardOrMouseBindsWork() {
        assertTrue(new PressGate().update(-100, 36, 42, true, false, false, true).targetOnto);
        assertTrue(new PressGate().update(-100, 36, 42, false, true, false, true).targetInto);
        assertTrue(new PressGate().update(-100, 36, 42, false, false, true, true).plate);
    }

    @Test public void rebindingHeldKeyDoesNotTriggerAction() {
        PressGate g = new PressGate();
        g.update(34, 36, 35, false, false, false, true);
        assertFalse(g.update(42, 36, 35, true, false, false, true).targetOnto);
    }

    private static final class RecordingSink implements CommandDelivery.Sink {
        int sent;
        String last;
        @Override public void send(String text) { sent++; last = text; }
    }

    @Test public void directDeliverySendsImmediatelyAndHonorsCooldown() {
        RecordingSink sink = new RecordingSink();
        CommandDelivery delivery = new CommandDelivery();
        int cooldown = CommandDelivery.DEFAULT_COOLDOWN_TICKS;
        assertEquals(2, cooldown);
        assertEquals(CommandDelivery.Outcome.SENT, delivery.deliver("/tp 1.5 65 2.5", 10, cooldown, sink));
        assertEquals("/tp 1.5 65 2.5", sink.last);
        assertEquals(CommandDelivery.Outcome.COOLDOWN, delivery.deliver("/tp 3.5 64 4.5", 11, cooldown, sink));
        assertEquals(CommandDelivery.Outcome.SENT, delivery.deliver("/tp 3.5 64 4.5", 12, cooldown, sink));
        delivery.reset();
        assertEquals(CommandDelivery.Outcome.SENT, delivery.deliver("/tp 5 64 5", 12, cooldown, sink));
        assertEquals(3, sink.sent);
    }
}
