package io.github.suunxh.housingteleporthelper.core;

/** Direct teleport command delivery with shared cooldown; testable without a Minecraft client. */
public final class CommandDelivery {
    public static final int DEFAULT_COOLDOWN_TICKS = 2;

    public interface Sink {
        void send(String command);
    }

    public enum Outcome { COOLDOWN, SENT }

    private long lastDirectTick = Long.MIN_VALUE;

    public void reset() { lastDirectTick = Long.MIN_VALUE; }

    public Outcome deliver(String command, long tick, int cooldownTicks, Sink sink) {
        if (lastDirectTick != Long.MIN_VALUE && tick - lastDirectTick < cooldownTicks) return Outcome.COOLDOWN;
        lastDirectTick = tick;
        sink.send(command);
        return Outcome.SENT;
    }
}
