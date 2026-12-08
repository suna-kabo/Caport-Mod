package io.github.suunxh.housingteleporthelper.core;

/** Bounded incremental scan with immutable position/yaw/aim snapshot. No per-tick idle scan. */
public final class PressurePlateSearchService implements PlateSearch {
    private final WorldView world;
    private final DestinationValidator validator;
    private final Vec3d origin;
    private final double forwardX, forwardZ, cosine, radiusSquared;
    private final int minX, maxX, minZ, maxZ;
    private final PlateAimScorer scorer;
    private int x, z, y, maxY;
    private boolean columnReady, done;

    public PressurePlateSearchService(WorldView w, DestinationValidator v, Vec3d o, double yaw, double r, double half) {
        this(w, v, o, yaw, r, half, null, null);
    }

    public PressurePlateSearchService(WorldView world, DestinationValidator validator, Vec3d origin,
                                      double yawDegrees, double radius, double halfAngle, Vec3d eye, Vec3d look) {
        this.world = world; this.validator = validator; this.origin = origin; this.scorer = new PlateAimScorer(eye, look);
        double yaw = Math.toRadians(yawDegrees);
        forwardX = -Math.sin(yaw); forwardZ = Math.cos(yaw);
        cosine = Math.cos(Math.toRadians(halfAngle)); radiusSquared = radius * radius;
        minX = Vec3d.floor(origin.x - radius); maxX = Vec3d.floor(origin.x + radius);
        minZ = Vec3d.floor(origin.z - radius); maxZ = Vec3d.floor(origin.z + radius);
        x = minX; z = minZ;
    }

    public void advance(int positionBudget, long nanosecondBudget) {
        long start = System.nanoTime();
        for (int work = 0; !done && work < positionBudget; work++) {
            if ((work & 31) == 0 && System.nanoTime() - start >= nanosecondBudget) return;
            if (!columnReady) {
                double dx = x + 0.5 - origin.x, dz = z + 0.5 - origin.z, h2 = dx * dx + dz * dz, dot = dx * forwardX + dz * forwardZ;
                if (h2 < 1e-12 || h2 > radiusSquared || dot <= 0 || dot + 1e-9 < cosine * Math.sqrt(h2)
                        || !world.isLoaded(x, Math.max(world.minY(), Math.min(world.maxY() - 1, Vec3d.floor(origin.y))), z)) {
                    nextColumn(); continue;
                }
                double vReach = Math.sqrt(radiusSquared - h2);
                y = Math.max(world.minY() + 1, (int) Math.ceil(origin.y - vReach - 0.25));
                maxY = Math.min(world.maxY() - 1, Vec3d.floor(origin.y + vReach));
                columnReady = true;
            }
            if (y > maxY || !world.isLoaded(x, y, z)) { nextColumn(); continue; }
            if (world.isSectionEmpty(x, y, z)) { y = ((y >> 4) + 1) * 16; continue; }
            int cy = y++;
            if (!world.isPressurePlate(x, cy, z)) continue;
            Destination cand = validator.standingOn(world, x, cy, z, true);
            if (cand == null) continue;
            double dist = origin.distanceSquared(cand.feet);
            if (dist > radiusSquared + 1e-9) continue;
            double dx = cand.feet.x - origin.x, dz = cand.feet.z - origin.z;
            scorer.consider(cand, dist, (dx * forwardX + dz * forwardZ) / Math.sqrt(dx * dx + dz * dz));
        }
    }

    private void nextColumn() { columnReady = false; if (++z > maxZ) { z = minZ; if (++x > maxX) done = true; } }
    public boolean isDone() { return done; }
    public Destination result() { return done ? scorer.best : null; }
}
