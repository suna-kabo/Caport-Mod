package io.github.suunxh.housingteleporthelper.core;

import java.util.*;

public final class DestinationValidator {
    private static final double EPSILON = 1e-7;
    private final double width, height;
    public DestinationValidator(double width, double height) { this.width = width; this.height = height; }

    /** Standing/climbing destination only (no raw block fallback). */
    public Destination ontoBlock(WorldView world, int x, int y, int z) {
        if (!validRawTarget(world, x, y, z)) return null;
        return preferredTarget(world, x, y, z);
    }

    /** Prefer a standing/climbing destination; otherwise request the aimed cell. */
    public Destination targetBlock(WorldView world, int x, int y, int z) {
        Destination preferred = ontoBlock(world, x, y, z);
        return preferred != null ? preferred : rawTarget(world, x, y, z);
    }

    private Destination preferredTarget(WorldView world, int x, int y, int z) {
        // Ladders have a real upper edge; vines do not. The existing narrow
        // surface offsets keep the player's body clear of an attached wall.
        if (world.isLadder(x, y, z)) return standingOn(world, x, y, z, false);
        // Both door halves select the upper half's actual collision surface.
        if (world.isLowerDoor(x, y, z)) return standingOn(world, x, y + 1, z, false);
        if (world.isCobweb(x, y, z)) {
            Vec3d feet = new Vec3d(x + 0.5, y, z + 0.5);
            return hasBodyClearance(world, feet)
                    ? new Destination(x, y, z, false, feet, Destination.Kind.COBWEB) : null;
        }
        if (world.isClimbable(x, y, z)) {
            Vec3d feet = new Vec3d(x + 0.5, y, z + 0.5);
            return hasBodyClearance(world, feet)
                    ? new Destination(x, y, z, false, feet, Destination.Kind.CLIMBABLE) : null;
        }
        boolean plate = world.isPressurePlate(x, y, z);
        return standingOn(world, x, y, z, plate);
    }

    public Destination rawTarget(WorldView world, int x, int y, int z) {
        return validRawTarget(world, x, y, z)
                ? new Destination(x, y, z, false, new Vec3d(x + 0.5, y, z + 0.5), Destination.Kind.RAW) : null;
    }

    private boolean validRawTarget(WorldView world, int x, int y, int z) {
        return y >= world.minY() && y < world.maxY() && world.isGeometryLoaded(x, y, z)
                && world.isTargetPresent(x, y, z);
    }

    public boolean unchanged(WorldView world, Destination destination) {
        Destination current = destination.pressurePlate
                ? standingOn(world, destination.blockX, destination.blockY, destination.blockZ, true)
                : destination.kind == Destination.Kind.RAW
                ? rawTarget(world, destination.blockX, destination.blockY, destination.blockZ)
                : ontoBlock(world, destination.blockX, destination.blockY, destination.blockZ);
        return current != null && current.kind == destination.kind
                && current.feet.distanceSquared(destination.feet) <= 1e-10;
    }

    public boolean acceptsCoordinates(WorldView world, Destination destination, Vec3d feet) {
        if (!Double.isFinite(feet.x) || !Double.isFinite(feet.y) || !Double.isFinite(feet.z)
                || Vec3d.floor(feet.x) != destination.blockX || Vec3d.floor(feet.z) != destination.blockZ) return false;
        switch (destination.kind) {
            case COBWEB:
                return Vec3d.floor(feet.y) == destination.blockY
                        && world.isCobweb(destination.blockX, destination.blockY, destination.blockZ)
                        && hasBodyClearance(world, feet);
            case CLIMBABLE:
                return Vec3d.floor(feet.y) == destination.blockY
                        && world.isClimbable(destination.blockX, destination.blockY, destination.blockZ)
                        && hasBodyClearance(world, feet);
            case RAW:
                return feet.y == destination.blockY
                        && validRawTarget(world, destination.blockX, destination.blockY, destination.blockZ);
            default:
                return isSafeAt(world, feet);
        }
    }

    public Destination standingOn(WorldView world, int x, int y, int z, boolean plate) {
        if (y < world.minY() || y >= world.maxY() || !world.isGeometryLoaded(x, y, z)) return null;
        if (plate && !world.isPressurePlate(x, y, z)) return null;
        double centerX = x + 0.5, centerZ = z + 0.5;
        // Vanilla 1.8.9 plates have NO collision box. Use the supporting block's
        // real surface, not the plate's visual bounding box or y + 1.
        int supportY = plate ? y - 1 : y;
        if (!world.isGeometryLoaded(x, supportY, z)) return null;
        List<Box> shapes = world.collisionBoxes(x, supportY, z);
        List<Vec3d> candidates = new ArrayList<Vec3d>();
        for (Box shape : shapes) {
            if (shape.containsHorizontal(centerX, centerZ)) candidates.add(new Vec3d(centerX, shape.maxY, centerZ));
            // Open trapdoors and other narrow/off-center surfaces have no support
            // below the voxel center. Try the actual surface center instead.
            if (!plate) candidates.add(new Vec3d((shape.minX + shape.maxX) / 2, shape.maxY, (shape.minZ + shape.maxZ) / 2));
        }
        final double cx = centerX, cz = centerZ;
        Collections.sort(candidates, new Comparator<Vec3d>() {
            @Override public int compare(Vec3d a, Vec3d b) {
                int top = Double.compare(b.y, a.y); if (top != 0) return top;
                double da = (a.x - cx) * (a.x - cx) + (a.z - cz) * (a.z - cz);
                double db = (b.x - cx) * (b.x - cx) + (b.z - cz) * (b.z - cz);
                int distance = Double.compare(da, db); if (distance != 0) return distance;
                int horizontal = Double.compare(a.x, b.x); return horizontal != 0 ? horizontal : Double.compare(a.z, b.z);
            }
        });
        if (!plate) {
            // An attached open trapdoor's center can overlap its supporting wall.
            // Keep the body within this voxel while retaining sole/surface overlap.
            double inset = width / 2 + 0.0001;
            if (inset < 0.5) for (Box shape : shapes) {
                double px = Math.max(x + inset, Math.min(x + 1 - inset, (shape.minX + shape.maxX) / 2));
                double pz = Math.max(z + inset, Math.min(z + 1 - inset, (shape.minZ + shape.maxZ) / 2));
                candidates.add(new Vec3d(px, shape.maxY, pz));
            }
        }
        for (Vec3d feet : candidates) {
            if (!Double.isFinite(feet.y) || feet.y < world.minY() || feet.y + height > world.maxY()) continue;
            // A raised fence surface above a plate's activation volume is unsuitable.
            if (plate && (feet.y < y - EPSILON || feet.y > y + 0.25 - EPSILON)) continue;
            if (isSafeAt(world, feet)) return new Destination(x, y, z, plate, feet);
        }
        // Plate searches deliberately retain their activation/clearance rules.
        return plate ? null : offsetStanding(world, x, y, z, shapes);
    }

    private Destination offsetStanding(WorldView world, int x, int y, int z, List<Box> surfaces) {
        final double pad = 0.0001, half = width / 2;
        SortedSet<Double> heights = new TreeSet<Double>(Collections.reverseOrder());
        for (Box surface : surfaces) heights.add(surface.maxY);
        int remaining = 256;
        for (double feetY : heights) {
            if (!Double.isFinite(feetY) || feetY < world.minY() || feetY + height > world.maxY()) continue;
            SortedSet<Double> xs = new TreeSet<Double>(), zs = new TreeSet<Double>();
            Collections.addAll(xs, x + pad, x + 0.5, x + 1 - pad);
            Collections.addAll(zs, z + pad, z + 0.5, z + 1 - pad);
            // Player-center positions immediately outside nearby obstacle faces
            // include gaps under stairs and supported overhangs at slab edges.
            for (int bx = x - 1; bx <= x + 1; bx++) for (int bz = z - 1; bz <= z + 1; bz++)
                for (int by = Math.max(world.minY(), Vec3d.floor(feetY) - 1);
                        by <= Math.min(world.maxY() - 1, Vec3d.floor(feetY + height)); by++) {
                    if (!world.isGeometryLoaded(bx, by, bz)) return null;
                    for (Box obstacle : world.collisionBoxes(bx, by, bz)) {
                        if (obstacle.maxY <= feetY + EPSILON || obstacle.minY >= feetY + height) continue;
                        addOffset(xs, obstacle.minX - half - pad, x);
                        addOffset(xs, obstacle.maxX + half + pad, x);
                        addOffset(zs, obstacle.minZ - half - pad, z);
                        addOffset(zs, obstacle.maxZ + half + pad, z);
                    }
                }
            List<Double> nearX = nearest(xs, x + 0.5), nearZ = nearest(zs, z + 0.5);
            List<Vec3d> candidates = new ArrayList<Vec3d>();
            for (double px : nearX) for (double pz : nearZ) candidates.add(new Vec3d(px, feetY, pz));
            final double cx = x + 0.5, cz = z + 0.5;
            Collections.sort(candidates, new Comparator<Vec3d>() {
                @Override public int compare(Vec3d a, Vec3d b) {
                    double da = (a.x-cx)*(a.x-cx)+(a.z-cz)*(a.z-cz);
                    double db = (b.x-cx)*(b.x-cx)+(b.z-cz)*(b.z-cz);
                    int distance = Double.compare(da, db);
                    if (distance != 0) return distance;
                    int horizontal = Double.compare(a.x, b.x);
                    return horizontal != 0 ? horizontal : Double.compare(a.z, b.z);
                }
            });
            for (Vec3d feet : candidates) {
                if (remaining-- <= 0) return null;
                if (isSafeAt(world, feet)) return new Destination(x, y, z, false, feet);
            }
        }
        return null;
    }

    private static void addOffset(Set<Double> values, double value, int block) {
        if (Double.isFinite(value) && value > block && value < block + 1) values.add(value);
    }

    private static List<Double> nearest(Set<Double> values, final double center) {
        List<Double> sorted = new ArrayList<Double>(values);
        Collections.sort(sorted, new Comparator<Double>() {
            @Override public int compare(Double a, Double b) {
                int distance = Double.compare(Math.abs(a-center), Math.abs(b-center));
                return distance != 0 ? distance : Double.compare(a, b);
            }
        });
        return sorted.subList(0, Math.min(16, sorted.size()));
    }

    public boolean isSafeAt(WorldView world, Vec3d feet) {
        if (!hasBodyClearance(world, feet)) return false;
        Box body = bodyAt(feet);
        // Require actual support just below the feet, including adjacent shapes
        // such as stairs and fences whose boxes extend beyond their voxel.
        Box sole = new Box(body.minX, feet.y - EPSILON, body.minZ,
                body.maxX, feet.y + EPSILON, body.maxZ);
        int bottom = Math.max(world.minY(), Vec3d.floor(feet.y) - 2);
        int top = Math.min(world.maxY() - 1, Vec3d.floor(feet.y));
        for (int x = Vec3d.floor(body.minX); x <= Vec3d.floor(body.maxX); x++) {
            for (int z = Vec3d.floor(body.minZ); z <= Vec3d.floor(body.maxZ); z++) {
                for (int y = bottom; y <= top; y++) {
                    if (!world.isLoaded(x, y, z)) return false;
                    for (Box shape : world.collisionBoxes(x, y, z)) {
                        if (Math.abs(shape.maxY - feet.y) <= EPSILON && shape.intersects(sole)) return true;
                    }
                }
            }
        }
        return false;
    }

    private Box bodyAt(Vec3d feet) {
        double half = width / 2;
        return new Box(feet.x - half, feet.y + EPSILON, feet.z - half,
                feet.x + half, feet.y + height, feet.z + half);
    }

    private boolean loadedBody(WorldView world, Vec3d feet) {
        if (feet.y < world.minY() || feet.y + height > world.maxY()) return false;
        Box body = bodyAt(feet);
        return loaded(world, new Box(body.minX, feet.y - EPSILON, body.minZ, body.maxX, body.maxY, body.maxZ));
    }

    private boolean hasBodyClearance(WorldView world, Vec3d feet) {
        return loadedBody(world, feet) && world.hasClearance(bodyAt(feet));
    }

    private boolean loaded(WorldView world, Box b) {
        for (int x = Vec3d.floor(b.minX); x <= Vec3d.floor(b.maxX); x++)
            for (int z = Vec3d.floor(b.minZ); z <= Vec3d.floor(b.maxZ); z++)
                for (int y = Math.max(world.minY(), Vec3d.floor(b.minY)); y <= Math.min(world.maxY() - 1, Vec3d.floor(b.maxY)); y++)
                    if (!world.isLoaded(x, y, z)) return false;
        return true;
    }
}
