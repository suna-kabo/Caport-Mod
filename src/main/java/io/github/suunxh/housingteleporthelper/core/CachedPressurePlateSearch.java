package io.github.suunxh.housingteleporthelper.core;

import java.util.*;

/** Same aim-prioritized/nearest rules as the cold scan, but visit cached plate positions only. */
public final class CachedPressurePlateSearch implements PlateSearch {
    private final WorldView world;
    private final DestinationValidator validator;
    private final Vec3d origin;
    private final double fx, fz, cosine, radiusSquared;
    private final PlateAimScorer scorer;
    private final Iterator<List<PressurePlateIndex.Position>> sections;
    private Iterator<PressurePlateIndex.Position> positions = Collections.<PressurePlateIndex.Position>emptyList().iterator();
    private boolean done;

    CachedPressurePlateSearch(WorldView world, DestinationValidator validator, Vec3d origin, double yaw,
                              double radius, double cone, List<List<PressurePlateIndex.Position>> snapshot,
                              Vec3d eye, Vec3d look) {
        this.world = world; this.validator = validator; this.origin = origin; this.scorer = new PlateAimScorer(eye, look);
        double rad = Math.toRadians(yaw); fx = -Math.sin(rad); fz = Math.cos(rad);
        cosine = Math.cos(Math.toRadians(cone)); radiusSquared = radius * radius; sections = snapshot.iterator();
    }

    @Override public void advance(int budget, long nanos) {
        long start = System.nanoTime();
        for (int work = 0; !done && work < budget; ) {
            if ((work & 31) == 0 && System.nanoTime() - start >= nanos) return;
            if (!positions.hasNext()) {
                if (!sections.hasNext()) { done = true; break; }
                positions = sections.next().iterator(); continue;
            }
            PressurePlateIndex.Position p = positions.next(); work++;
            double dx = p.x + 0.5 - origin.x, dz = p.z + 0.5 - origin.z, h2 = dx * dx + dz * dz, dot = dx * fx + dz * fz;
            if (h2 < 1e-12 || h2 > radiusSquared || dot <= 0 || dot + 1e-9 < cosine * Math.sqrt(h2)) continue;
            double dy = origin.y < p.y ? p.y - origin.y : Math.max(0, origin.y - p.y - 0.25);
            double minDistSq = h2 + dy * dy;
            if (minDistSq > radiusSquared + 1e-9 || scorer.canPruneByDistance(p.x, p.y, p.z, minDistSq)) continue;
            Destination d = validator.standingOn(world, p.x, p.y, p.z, true);
            double dist = d == null ? Double.POSITIVE_INFINITY : origin.distanceSquared(d.feet);
            if (d != null && dist <= radiusSquared + 1e-9) scorer.consider(d, dist, dot / Math.sqrt(h2));
        }
    }

    @Override public boolean isDone() { return done; }
    @Override public Destination result() { return done ? scorer.best : null; }
}
