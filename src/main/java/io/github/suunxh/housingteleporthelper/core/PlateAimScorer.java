package io.github.suunxh.housingteleporthelper.core;

/** Two-tier selector for pressure plates: crosshair-aimed plates win over nearest fallback. */
final class PlateAimScorer {
    private static final double AIM_COS = Math.cos(Math.toRadians(10.0)), AIM_RAY_R2 = 1.25 * 1.25;
    final Vec3d eye;
    final double lookX, lookY, lookZ;
    final boolean hasAim;
    Destination best;
    boolean bestAimed;
    double bestAimDot = -1.0, bestDistance = Double.POSITIVE_INFINITY, bestHorizontalDot = -1.0;

    PlateAimScorer(Vec3d eye, Vec3d look) {
        this.eye = eye;
        double len = (eye != null && look != null) ? Math.sqrt(look.x * look.x + look.y * look.y + look.z * look.z) : 0;
        if (Double.isFinite(len) && len >= 1e-12) {
            lookX = look.x / len; lookY = look.y / len; lookZ = look.z / len; hasAim = true;
        } else {
            lookX = lookY = lookZ = 0; hasAim = false;
        }
    }

    private double[] metrics(int bx, int by, int bz) {
        if (!hasAim) return null;
        double vx = (bx + 0.5) - eye.x, vy = (by + 0.05) - eye.y, vz = (bz + 0.5) - eye.z;
        double lenSq = vx * vx + vy * vy + vz * vz;
        if (lenSq < 1e-12) return null;
        double proj = vx * lookX + vy * lookY + vz * lookZ;
        return new double[] { proj, lenSq, proj / Math.sqrt(lenSq) };
    }

    double aimDot(int bx, int by, int bz) { double[] m = metrics(bx, by, bz); return m == null ? -1.0 : m[2]; }

    boolean isAimed(int bx, int by, int bz) {
        double[] m = metrics(bx, by, bz);
        if (m == null || m[0] <= 0) return false;
        return m[2] >= AIM_COS || (m[1] - m[0] * m[0]) <= AIM_RAY_R2;
    }

    boolean canPruneByDistance(int bx, int by, int bz, double minDistSq) {
        if (best == null) return false;
        boolean aimed = isAimed(bx, by, bz);
        return bestAimed ? !aimed : (!aimed && minDistSq > bestDistance + 1e-9);
    }

    void consider(Destination d, double dist, double hDot) {
        boolean aimed = isAimed(d.blockX, d.blockY, d.blockZ);
        double dot = aimed ? aimDot(d.blockX, d.blockY, d.blockZ) : -1.0;
        if (isBetter(d, aimed, dot, dist, hDot)) {
            best = d; bestAimed = aimed; bestAimDot = dot; bestDistance = dist; bestHorizontalDot = hDot;
        }
    }

    private boolean isBetter(Destination d, boolean aimed, double dot, double dist, double hDot) {
        if (best == null) return true;
        if (aimed != bestAimed) return aimed;
        if (aimed && Math.abs(dot - bestAimDot) > 1e-9) return dot > bestAimDot;
        if (Math.abs(dist - bestDistance) > 1e-9) return dist < bestDistance;
        if (Math.abs(hDot - bestHorizontalDot) > 1e-9) return hDot > bestHorizontalDot;
        if (d.blockX != best.blockX) return d.blockX < best.blockX;
        return d.blockY != best.blockY ? d.blockY < best.blockY : d.blockZ < best.blockZ;
    }
}
