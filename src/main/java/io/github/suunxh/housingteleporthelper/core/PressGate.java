package io.github.suunxh.housingteleporthelper.core;

/** Physical rising edges for N keybinds; still records held keys while a GUI or missing world blocks actions. */
public final class PressGate {
    private final boolean[] held;
    private final int[] previousCodes;

    public static final class Presses {
        public final boolean targetOnto, targetInto, plate, conflict;
        private Presses(boolean targetOnto, boolean targetInto, boolean plate, boolean conflict) {
            this.targetOnto = targetOnto;
            this.targetInto = targetInto;
            this.plate = plate;
            this.conflict = conflict;
        }
    }

    public PressGate() {
        this(3);
    }

    public PressGate(int actionCount) {
        this.held = new boolean[actionCount];
        this.previousCodes = new int[actionCount];
        for (int i = 0; i < actionCount; i++) previousCodes[i] = Integer.MIN_VALUE;
    }

    public boolean[] updateMany(int[] codes, boolean[] down, boolean enabled, boolean[] conflictOut) {
        int n = held.length;
        boolean[] triggers = new boolean[n];
        for (int i = 0; i < n; i++) {
            boolean changed = previousCodes[i] != Integer.MIN_VALUE && codes[i] != previousCodes[i];
            boolean rising = enabled && !changed && codes[i] != 0 && down[i] && !held[i];
            triggers[i] = rising;
            held[i] = codes[i] != 0 && down[i];
            previousCodes[i] = codes[i];
        }
        boolean anyConflict = false;
        for (int i = 0; i < n; i++) {
            if (codes[i] == 0) continue;
            for (int j = i + 1; j < n; j++) {
                if (codes[i] == codes[j] && (triggers[i] || triggers[j])) {
                    anyConflict = true;
                    triggers[i] = false;
                    triggers[j] = false;
                }
            }
        }
        if (conflictOut != null && conflictOut.length > 0) conflictOut[0] = anyConflict;
        return triggers;
    }

    public Presses update(int ontoCode, int intoCode, int plateCode,
                          boolean ontoDown, boolean intoDown, boolean plateDown, boolean enabled) {
        boolean[] conflict = new boolean[1];
        boolean[] t = updateMany(
                new int[] { ontoCode, intoCode, plateCode },
                new boolean[] { ontoDown, intoDown, plateDown },
                enabled, conflict);
        return new Presses(t[0], t[1], t[2], conflict[0]);
    }
}
