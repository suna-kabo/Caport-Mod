package io.github.suunxh.housingteleporthelper.core;

/** Two-tier selector for pressure plates: crosshair-aimed plates win over nearest fallback. */
final class PlateAimScorer {
    private static final double AIM_COSINE = Math.cos(Math.toRadians(10.0));
    private static final double AIM_RAY_RADIUS_SQUARED = 1.25 * 1.25;

    final Vec3d eye;
    final double lookX, lookY, lookZ;
    final boolean hasAim;

    Destination best;
    boolean bestAimed;
    double bestAimDot = -1.0;
    double bestDistance = Double.POSITIVE_INFINITY;
    double bestHorizontalDot = -1.0;

    PlateAimScorer(Vec3d eye, Vec3d look) {
        this.eye = eye;
        if (eye != null && look != null) {
            double len = Math.sqrt(look.x * look.x + look.y * look.y + look.z * look.z);
            if (Double.isFinite(len) && len >= 1e-12) {
                this.lookX = look.x / len;
                this.lookY = look.y / len;
                this.lookZ = look.z / len;
                this.hasAim = true;
                return;
            }
        }
        this.lookX = 0;
        this.lookY = 0;
        this.lookZ = 0;
        this.hasAim = false;
    }

    double aimDot(int blockX, int blockY, int blockZ) {
        if (!hasAim) return -1.0;
        double vx = (blockX + 0.5) - eye.x;
        double vy = (blockY + 0.05) - eye.y;
        double vz = (blockZ + 0.5) - eye.z;
        double lenSq = vx * vx + vy * vy + vz * vz;
        if (lenSq < 1e-12) return -1.0;
        return (vx * lookX + vy * lookY + vz * lookZ) / Math.sqrt(lenSq);
    }

    boolean isAimed(int blockX, int blockY, int blockZ) {
        if (!hasAim) return false;
        double vx = (blockX + 0.5) - eye.x;
        double vy = (blockY + 0.05) - eye.y;
        double vz = (blockZ + 0.5) - eye.z;
        double lenSq = vx * vx + vy * vy + vz * vz;
        if (lenSq < 1e-12) return false;
        double proj = vx * lookX + vy * lookY + vz * lookZ;
        if (proj <= 0) return false;
        double dot = proj / Math.sqrt(lenSq);
        if (dot >= AIM_COSINE) return true;
        double perpSq = lenSq - proj * proj;
        return perpSq <= AIM_RAY_RADIUS_SQUARED;
    }

    boolean canPruneByDistance(int blockX, int blockY, int blockZ, double minDistSq) {
        if (best == null) return false;
        if (bestAimed) {
            // Aimed candidates can still beat best on better aimDot even if farther,
            // while non-aimed candidates can never beat an aimed best.
            return !isAimed(blockX, blockY, blockZ);
        }
        if (isAimed(blockX, blockY, blockZ)) return false;
        return minDistSq > bestDistance + 1e-9;
    }

    void consider(Destination candidate, double distance, double horizontalDot) {
        boolean aimed = isAimed(candidate.blockX, candidate.blockY, candidate.blockZ);
        double dot = aimed ? aimDot(candidate.blockX, candidate.blockY, candidate.blockZ) : -1.0;
        if (isBetter(candidate, aimed, dot, distance, horizontalDot)) {
            best = candidate;
            bestAimed = aimed;
            bestAimDot = dot;
            bestDistance = distance;
            bestHorizontalDot = horizontalDot;
        }
    }

    private boolean isBetter(Destination d, boolean aimed, double aimDot, double distance, double horizontalDot) {
        if (best == null) return true;
        if (aimed != bestAimed) return aimed;
        if (aimed) {
            if (aimDot > bestAimDot + 1e-9) return true;
            if (Math.abs(aimDot - bestAimDot) > 1e-9) return false;
        }
        if (distance < bestDistance - 1e-9) return true;
        if (Math.abs(distance - bestDistance) > 1e-9) return false;
        if (horizontalDot > bestHorizontalDot + 1e-9) return true;
        if (Math.abs(horizontalDot - bestHorizontalDot) > 1e-9) return false;
        if (d.blockX != best.blockX) return d.blockX < best.blockX;
        if (d.blockY != best.blockY) return d.blockY < best.blockY;
        return d.blockZ < best.blockZ;
    }
}
