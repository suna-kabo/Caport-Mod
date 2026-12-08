package io.github.suunxh.housingteleporthelper.core;

/** Pure helpers for practice hotbar slots, draggable HUD coordinates, bright mode colors, and help text. */
public final class PracticeHudConfig {
    public static final int DEFAULT_EMERALD_SLOT = 1, DEFAULT_RED_DYE_SLOT = 2;
    public static final double DEFAULT_HUD_X = 0.02, DEFAULT_HUD_Y = 0.02;
    public static final int DEFAULT_LOCAL_COLOR = 0x55FFFF, DEFAULT_REAL_COLOR = 0xFFAA00;
    public static final int[] PALETTE_RGB = { 0x55FFFF, 0xFFAA00, 0x55FF55, 0xFFFF55, 0xFF55FF, 0xFF5555 };
    public static final String[] PALETTE_NAMES = { "Aqua", "Gold", "Lime", "Yellow", "Pink", "Coral" };
    private static final double[] RANGE_PRESETS = { 32, 64, 96, 128, 160, 192, 256 };
    private static final int[] COOLDOWN_PRESETS = { 0, 1, 2, 4, 8, 10, 20 };

    private PracticeHudConfig() { }

    public static int clampSlot(int slot, int fallback) { return (slot >= 1 && slot <= 9) ? slot : fallback; }
    public static int resolveDistinctSlot(int desired, int other) {
        int slot = clampSlot(desired, other == 1 ? 2 : 1);
        return slot != other ? slot : (slot % 9) + 1;
    }
    public static int nextDistinctSlot(int current, int other) {
        int next = (clampSlot(current, 1) % 9) + 1;
        return next == other ? (next % 9) + 1 : next;
    }
    public static double clampNormalized(double v, double fallback) { return !Double.isFinite(v) ? fallback : Math.max(0.0, Math.min(1.0, v)); }
    public static int pixelCoord(double norm, int screenSize, int boxSize) { return (int) Math.round(clampNormalized(norm, 0.0) * Math.max(0, screenSize - boxSize)); }
    public static double toNormalized(int pixel, int screenSize, int boxSize) { return clampNormalized((double) pixel / Math.max(1, screenSize - boxSize), 0.0); }

    public static int sanitizeColor(int rgb, int fallback) {
        for (int c : PALETTE_RGB) if (c == (rgb & 0xFFFFFF)) return c;
        return fallback & 0xFFFFFF;
    }
    public static int cycleColor(int rgb) {
        for (int i = 0; i < PALETTE_RGB.length; i++) if (PALETTE_RGB[i] == (rgb & 0xFFFFFF)) return PALETTE_RGB[(i + 1) % PALETTE_RGB.length];
        return PALETTE_RGB[0];
    }
    public static String colorName(int rgb) {
        for (int i = 0; i < PALETTE_RGB.length; i++) if (PALETTE_RGB[i] == (rgb & 0xFFFFFF)) return PALETTE_NAMES[i];
        return "Custom";
    }
    public static double cycleTargetRange(double current) {
        for (double p : RANGE_PRESETS) if (p > current + 1e-6) return p;
        return RANGE_PRESETS[0];
    }
    public static int cycleCooldown(int current) {
        for (int p : COOLDOWN_PRESETS) if (p > current) return p;
        return COOLDOWN_PRESETS[0];
    }
    public static String settingLabel(int id, int em, int red, boolean hud, double range, int lc, int rc, int cd, boolean flight) {
        switch (id) {
            case 0: return "Emerald Slot: " + em;
            case 1: return "Red Dye Slot: " + red;
            case 2: return "Practice HUD: " + (hud ? "ON" : "OFF");
            case 3: return "TP Max Range: " + (int) range;
            case 4: return "Local Color: " + colorName(lc);
            case 5: return "Real Color: " + colorName(rc);
            case 6: return "TP Cooldown: " + cd + "t";
            default: return "Local Flight: " + (flight ? "ON" : "OFF");
        }
    }
    public static String[] helpLines() {
        return new String[] {
            "Commands:", "  /caport - Open the Caport config menu",
            "  /caport flight [on|off] - Toggle Local Practice flight",
            "  /caport help - Show all Caport commands and basic functions",
            "Keys (Options -> Controls -> caport): H (TP onto block), J (TP into block), Z (Pressure plate TP), I (Local Practice), O (Real Practice)"
        };
    }
}
