package io.github.suunxh.housingteleporthelper.core;

/** Immutable saved player position and view direction for practice checkpoints. */
public final class Checkpoint {
    public final double x, y, z;
    public final float yaw, pitch;

    public Checkpoint(double x, double y, double z, float yaw, float pitch) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public Vec3d position() {
        return new Vec3d(x, y, z);
    }

    public String formatTeleportCommand(String template, int precision, boolean integerOnly) {
        return new TeleportCommandFormatter().format(template, position(), precision, integerOnly).command;
    }

    public static float wrapDegrees(float deg) {
        float value = deg % 360.0F;
        if (value >= 180.0F) value -= 360.0F;
        if (value < -180.0F) value += 360.0F;
        return value == -0.0F ? 0.0F : value;
    }
}
