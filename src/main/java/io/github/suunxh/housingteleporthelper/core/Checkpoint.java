package io.github.suunxh.housingteleporthelper.core;

import java.math.BigDecimal;
import java.math.RoundingMode;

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

    public String formatTeleportCommand(String template, int precision, boolean integerOnly, boolean includeYawPitch) {
        TeleportCommandFormatter formatter = new TeleportCommandFormatter();
        String base = formatter.format(template, position(), precision, integerOnly).command;
        if (!includeYawPitch) return base;
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) throw new IllegalArgumentException("Invalid rotation");
        float normYaw = wrapDegrees(yaw);
        float clampedPitch = Math.max(-90.0F, Math.min(90.0F, pitch));
        String withRot = base + " " + formatAngle(normYaw) + " " + formatAngle(clampedPitch);
        if (withRot.length() > 100) return base;
        return withRot;
    }

    public static float wrapDegrees(float deg) {
        float value = deg % 360.0F;
        if (value >= 180.0F) value -= 360.0F;
        if (value < -180.0F) value += 360.0F;
        return value == -0.0F ? 0.0F : value;
    }

    private static String formatAngle(float value) {
        String text = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        return text.equals("-0") ? "0" : text;
    }
}
