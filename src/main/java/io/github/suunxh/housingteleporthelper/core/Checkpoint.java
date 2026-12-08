package io.github.suunxh.housingteleporthelper.core;

/** Immutable saved player position and view direction for practice checkpoints. */
public final class Checkpoint {
    public final double x, y, z;
    public final float yaw, pitch;
    public Checkpoint(double x, double y, double z, float yaw, float pitch) { this.x = x; this.y = y; this.z = z; this.yaw = yaw; this.pitch = pitch; }
    public Vec3d position() { return new Vec3d(x, y, z); }
    public String formatTeleportCommand(String tpl, int p, boolean intOnly) { return new TeleportCommandFormatter().format(tpl, position(), p, intOnly).command; }
    public static float wrapDegrees(float deg) {
        float v = deg % 360.0F;
        if (v >= 180.0F) v -= 360.0F;
        if (v < -180.0F) v += 360.0F;
        return v == -0.0F ? 0.0F : v;
    }
}
