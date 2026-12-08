package io.github.suunxh.housingteleporthelper.core;

/** Tracks active practice mode and 1-slot checkpoints for Real and Local practice. */
public final class PracticeSession {
    public enum VirtualAction { NONE, SAVE_CHECKPOINT, RETURN_CHECKPOINT }
    private PracticeMode mode = PracticeMode.NONE;
    private Checkpoint realCheckpoint, localCheckpoint;

    public PracticeMode mode() { return mode; }
    public boolean isReal() { return mode == PracticeMode.REAL; }
    public boolean isLocal() { return mode == PracticeMode.LOCAL; }
    public void exit() { mode = PracticeMode.NONE; }
    public void resetSession() { mode = PracticeMode.NONE; realCheckpoint = localCheckpoint = null; }

    public PracticeMode toggleReal(Checkpoint entry) {
        mode = mode == PracticeMode.REAL ? PracticeMode.NONE : PracticeMode.REAL;
        if (mode == PracticeMode.REAL) realCheckpoint = entry;
        return mode;
    }

    public PracticeMode toggleLocal(Checkpoint entry) {
        mode = mode == PracticeMode.LOCAL ? PracticeMode.NONE : PracticeMode.LOCAL;
        if (mode == PracticeMode.LOCAL) localCheckpoint = entry;
        return mode;
    }

    public void saveActiveCheckpoint(Checkpoint pose) {
        if (mode == PracticeMode.REAL) realCheckpoint = pose; else if (mode == PracticeMode.LOCAL) localCheckpoint = pose;
    }

    public Checkpoint activeCheckpoint() { return mode == PracticeMode.REAL ? realCheckpoint : mode == PracticeMode.LOCAL ? localCheckpoint : null; }

    public VirtualAction actionForHotbarSlot(int slotZero, int emeraldSlotOne, int redDyeSlotOne) {
        if (mode == PracticeMode.NONE) return VirtualAction.NONE;
        return slotZero == emeraldSlotOne - 1 ? VirtualAction.SAVE_CHECKPOINT
                : slotZero == redDyeSlotOne - 1 ? VirtualAction.RETURN_CHECKPOINT : VirtualAction.NONE;
    }
}
