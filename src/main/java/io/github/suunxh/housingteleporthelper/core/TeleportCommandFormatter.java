package io.github.suunxh.housingteleporthelper.core;

import java.math.*;

public final class TeleportCommandFormatter {
    public static final String DEFAULT_TEMPLATE = "/tp {x} {y} {z}";
    public static final class Formatted {
        public final String command; public final Vec3d coordinates;
        private Formatted(String c, Vec3d v) { command = c; coordinates = v; }
    }

    public static boolean validTemplate(String t) {
        if (t == null || t.length() > 80 || !t.matches("/[A-Za-z][A-Za-z0-9:_-]*(?: +(?:[A-Za-z0-9_@.:-]+|\\{[xyz]\\}))+")) return false;
        for (String a : new String[] { "x", "y", "z" }) {
            String tok = "{" + a + "}"; int at = t.indexOf(tok);
            if (at < 0 || t.indexOf(tok, at + tok.length()) >= 0) return false;
        }
        return true;
    }

    public Formatted format(String tpl, Vec3d dest, int p, boolean intOnly) { return format(tpl, dest, p, p, intOnly); }

    public Formatted format(String tpl, Destination d, int p, boolean intOnly) {
        if (p < 0 || p > 8) throw new IllegalArgumentException("Invalid command configuration");
        int yp = (d.kind == Destination.Kind.STANDING && Double.isFinite(d.feet.y))
                ? Math.max(p, Math.min(8, BigDecimal.valueOf(d.feet.y).stripTrailingZeros().scale())) : p;
        return format(tpl, d.feet, d.kind == Destination.Kind.RAW ? Math.max(1, p) : p, yp, intOnly);
    }

    private Formatted format(String tpl, Vec3d dest, int p, int yp, boolean intOnly) {
        if (!validTemplate(tpl) || p < 0 || p > 8) throw new IllegalArgumentException("Invalid command configuration");
        String x = num(dest.x, p, intOnly), y = num(dest.y, yp, intOnly), z = num(dest.z, p, intOnly);
        String cmd = tpl.replace("{x}", x).replace("{y}", y).replace("{z}", z);
        if (cmd.length() > 100) throw new IllegalArgumentException("Command exceeds Minecraft 1.8.9 chat limit");
        return new Formatted(cmd, new Vec3d(Double.parseDouble(x), Double.parseDouble(y), Double.parseDouble(z)));
    }

    private String num(double v, int p, boolean intOnly) {
        if (!Double.isFinite(v)) throw new IllegalArgumentException("Invalid coordinate");
        return BigDecimal.valueOf(v).setScale(intOnly ? 0 : p, intOnly ? RoundingMode.FLOOR : RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
