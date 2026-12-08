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
        this.world = world; this.validator = validator; this.origin = origin;
        this.scorer = new PlateAimScorer(eye, look);
        double radians = Math.toRadians(yaw); fx = -Math.sin(radians); fz = Math.cos(radians);
        cosine = Math.cos(Math.toRadians(cone)); radiusSquared = radius * radius; sections = snapshot.iterator();
    }

    @Override public void advance(int budget, long nanos) {
        long start = System.nanoTime(); int work = 0;
        while (!done && work < budget) {
            if ((work & 31) == 0 && System.nanoTime() - start >= nanos) return;
            if (!positions.hasNext()) {
                if (!sections.hasNext()) { done = true; break; }
                positions = sections.next().iterator(); continue;
            }
            PressurePlateIndex.Position p = positions.next(); work++;
            double dx = p.x + 0.5 - origin.x, dz = p.z + 0.5 - origin.z, horizontal = dx * dx + dz * dz;
            double dot = dx * fx + dz * fz;
            if (horizontal < 1e-12 || horizontal > radiusSquared || dot <= 0 || dot + 1e-9 < cosine * Math.sqrt(horizontal)) continue;
            double dy = origin.y < p.y ? p.y - origin.y : Math.max(0, origin.y - p.y - 0.25);
            double minDistSq = horizontal + dy * dy;
            if (minDistSq > radiusSquared + 1e-9 || scorer.canPruneByDistance(p.x, p.y, p.z, minDistSq)) continue;
            Destination d = validator.standingOn(world, p.x, p.y, p.z, true);
            if (d == null) continue;
            double distance = origin.distanceSquared(d.feet), angle = dot / Math.sqrt(horizontal);
            if (distance > radiusSquared + 1e-9) continue;
            scorer.consider(d, distance, angle);
        }
    }

    @Override public boolean isDone() { return done; }
    @Override public Destination result() { return done ? scorer.best : null; }
}
