package io.github.suunxh.housingteleporthelper.core;

/** Tracks active practice mode and 1-slot checkpoints for Real and Local practice. */
public final class PracticeSession {
    public enum VirtualAction { NONE, SAVE_CHECKPOINT, RETURN_CHECKPOINT }

    private PracticeMode mode = PracticeMode.NONE;
    private Checkpoint realCheckpoint;
    private Checkpoint localCheckpoint;

    public PracticeMode mode() { return mode; }

    public boolean isReal() { return mode == PracticeMode.REAL; }

    public boolean isLocal() { return mode == PracticeMode.LOCAL; }

    public PracticeMode toggleReal(Checkpoint entryPose) {
        if (mode == PracticeMode.REAL) {
            mode = PracticeMode.NONE;
        } else {
            mode = PracticeMode.REAL;
            realCheckpoint = entryPose;
        }
        return mode;
    }

    public PracticeMode toggleLocal(Checkpoint entryPose) {
        if (mode == PracticeMode.LOCAL) {
            mode = PracticeMode.NONE;
        } else {
            mode = PracticeMode.LOCAL;
            localCheckpoint = entryPose;
        }
        return mode;
    }

    public void exit() {
        mode = PracticeMode.NONE;
    }

    public void resetSession() {
        mode = PracticeMode.NONE;
        realCheckpoint = null;
        localCheckpoint = null;
    }

    public void saveActiveCheckpoint(Checkpoint pose) {
        if (mode == PracticeMode.REAL) realCheckpoint = pose;
        else if (mode == PracticeMode.LOCAL) localCheckpoint = pose;
    }

    public Checkpoint activeCheckpoint() {
        if (mode == PracticeMode.REAL) return realCheckpoint;
        if (mode == PracticeMode.LOCAL) return localCheckpoint;
        return null;
    }

    public VirtualAction actionForHotbarSlot(int selectedSlotZeroBased, int emeraldSlotOneBased, int redDyeSlotOneBased) {
        if (mode == PracticeMode.NONE) return VirtualAction.NONE;
        if (selectedSlotZeroBased == emeraldSlotOneBased - 1) return VirtualAction.SAVE_CHECKPOINT;
        if (selectedSlotZeroBased == redDyeSlotOneBased - 1) return VirtualAction.RETURN_CHECKPOINT;
        return VirtualAction.NONE;
    }
}
