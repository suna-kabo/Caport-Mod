package io.github.suunxh.housingteleporthelper.core;

/** Pure helpers for practice hotbar slots, draggable HUD coordinates, bright mode colors, and help text. */
public final class PracticeHudConfig {
    public static final int DEFAULT_EMERALD_SLOT = 1;
    public static final int DEFAULT_RED_DYE_SLOT = 2;
    public static final double DEFAULT_HUD_X = 0.02;
    public static final double DEFAULT_HUD_Y = 0.02;
    public static final int DEFAULT_LOCAL_COLOR = 0x55FFFF;
    public static final int DEFAULT_REAL_COLOR = 0xFFAA00;

    public static final int[] PALETTE_RGB = {
        0x55FFFF, // Aqua
        0xFFAA00, // Gold
        0x55FF55, // Lime
        0xFFFF55, // Yellow
        0xFF55FF, // Pink
        0xFF5555  // Coral
    };

    public static final String[] PALETTE_NAMES = {
        "Aqua", "Gold", "Lime", "Yellow", "Pink", "Coral"
    };

    private static final double[] RANGE_PRESETS = {32, 64, 96, 128, 160, 192, 256};
    private static final int[] COOLDOWN_PRESETS = {0, 1, 2, 4, 8, 10, 20};

    private PracticeHudConfig() { }

    public static int clampSlot(int slot, int fallback) {
        return (slot >= 1 && slot <= 9) ? slot : fallback;
    }

    public static int resolveDistinctSlot(int desired, int other) {
        int slot = clampSlot(desired, other == 1 ? 2 : 1);
        if (slot != other) return slot;
        return (slot % 9) + 1;
    }

    public static int nextDistinctSlot(int current, int other) {
        int next = (clampSlot(current, 1) % 9) + 1;
        if (next == other) next = (next % 9) + 1;
        return next;
    }

    public static double clampNormalized(double value, double fallback) {
        if (!Double.isFinite(value)) return fallback;
        if (value < 0.0) return 0.0;
        if (value > 1.0) return 1.0;
        return value;
    }

    public static int pixelCoord(double norm, int screenSize, int boxSize) {
        int max = Math.max(0, screenSize - boxSize);
        return (int) Math.round(clampNormalized(norm, 0.0) * max);
    }

    public static double toNormalized(int pixel, int screenSize, int boxSize) {
        int max = Math.max(1, screenSize - boxSize);
        return clampNormalized((double) pixel / max, 0.0);
    }

    public static int sanitizeColor(int rgb, int fallback) {
        int masked = rgb & 0xFFFFFF;
        for (int color : PALETTE_RGB) {
            if (color == masked) return masked;
        }
        return fallback & 0xFFFFFF;
    }

    public static int cycleColor(int currentRgb) {
        int masked = currentRgb & 0xFFFFFF;
        for (int i = 0; i < PALETTE_RGB.length; i++) {
            if (PALETTE_RGB[i] == masked) return PALETTE_RGB[(i + 1) % PALETTE_RGB.length];
        }
        return PALETTE_RGB[0];
    }

    public static String colorName(int rgb) {
        int masked = rgb & 0xFFFFFF;
        for (int i = 0; i < PALETTE_RGB.length; i++) {
            if (PALETTE_RGB[i] == masked) return PALETTE_NAMES[i];
        }
        return "Custom";
    }

    public static double cycleTargetRange(double current) {
        for (double preset : RANGE_PRESETS) {
            if (preset > current + 1e-6) return preset;
        }
        return RANGE_PRESETS[0];
    }

    public static int cycleCooldown(int current) {
        for (int preset : COOLDOWN_PRESETS) {
            if (preset > current) return preset;
        }
        return COOLDOWN_PRESETS[0];
    }

    public static String[] helpLines() {
        return new String[] {
            "Commands:",
            "  /caport - Open the Caport config menu",
            "  /caport help - Show all Caport commands and basic functions",
            "Keys (Options -> Controls -> caport): H (TP onto block), J (TP into block), Z (Pressure plate TP), I (Local Practice), O (Real Practice)"
        };
    }
}
