package io.github.suunxh.housingteleporthelper.core;

/** Dedicated voxel ray traversal, independent of vanilla interaction reach. */
public final class BlockTargetService {
    public enum Failure { NO_TARGET, UNLOADED, UNSAFE }
    public static final class Result {
        public final Destination destination;
        public final Failure failure;
        private Result(Destination d, Failure f) { destination = d; failure = f; }
    }
    public Result target(WorldView world, Vec3d eye, Vec3d look, double range, DestinationValidator validator) {
        double length = Math.sqrt(look.x * look.x + look.y * look.y + look.z * look.z);
        if (!Double.isFinite(length) || length < 1e-12 || range <= 0) return new Result(null, Failure.NO_TARGET);
        double dx = look.x / length, dy = look.y / length, dz = look.z / length;
        Vec3d end = new Vec3d(eye.x + dx * range, eye.y + dy * range, eye.z + dz * range);
        int x = Vec3d.floor(eye.x), y = Vec3d.floor(eye.y), z = Vec3d.floor(eye.z);
        int sx = sign(dx), sy = sign(dy), sz = sign(dz);
        double tx = boundary(eye.x, x, dx), ty = boundary(eye.y, y, dy), tz = boundary(eye.z, z, dz);
        double stepX = dx == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dx);
        double stepY = dy == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dy);
        double stepZ = dz == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dz);
        double entered = 0;
        Destination decorationFallback = null;
        while (entered <= range + 1e-9) {
            if (y < world.minY() || y >= world.maxY()) break;
            if (!world.isGeometryLoaded(x, y, z))
                return new Result(decorationFallback, decorationFallback == null ? Failure.UNLOADED : null);
            Vec3d hit = world.rayHit(x, y, z, eye, end);
            if (hit != null && eye.distanceSquared(hit) <= range * range + 1e-7) {
                // Plants, rails, torches, and signs resolve to ground. Never pass
                // through a solid first hit to select a different block behind it.
                if (!world.isTargetDecoration(x, y, z)) {
                    Destination destination = validator.targetBlock(world, x, y, z);
                    return new Result(destination, destination == null ? Failure.UNSAFE : null);
                }
                if (decorationFallback == null) decorationFallback = validator.rawTarget(world, x, y, z);
                // A sign on a wall selects that wall even when there is also a
                // floor below the sign. Its standing/raw fallback uses the same H.
                Vec3d support = world.wallSignSupport(x, y, z);
                if (support != null) {
                    int ax = Vec3d.floor(support.x), ay = Vec3d.floor(support.y), az = Vec3d.floor(support.z);
                    if (!world.isGeometryLoaded(ax, ay, az))
                        return new Result(decorationFallback, decorationFallback == null ? Failure.UNLOADED : null);
                    if (world.isTargetPresent(ax, ay, az)) {
                        Destination destination = validator.targetBlock(world, ax, ay, az);
                        return new Result(destination, destination == null ? Failure.UNSAFE : null);
                    }
                }
                // Aiming at a decoration means its supporting ground,
                // rather than a distant ground tile reached by a shallow ray.
                for (int below = y - 1; below >= y - 2 && below >= world.minY(); below--) {
                    if (!world.isGeometryLoaded(x, below, z))
                        return new Result(decorationFallback, decorationFallback == null ? Failure.UNLOADED : null);
                    if (world.isTargetDecoration(x, below, z)) continue;
                    Destination ground = validator.standingOn(world, x, below, z, world.isPressurePlate(x, below, z));
                    if (ground != null) return new Result(ground, null);
                    break;
                }
            }
            entered = Math.min(tx, Math.min(ty, tz));
            if (tx <= entered) { x += sx; tx += stepX; }
            if (ty <= entered) { y += sy; ty += stepY; }
            if (tz <= entered) { z += sz; tz += stepZ; }
        }
        return new Result(decorationFallback, decorationFallback == null ? Failure.NO_TARGET : null);
    }
    private static int sign(double n) { return n > 0 ? 1 : n < 0 ? -1 : 0; }
    private static double boundary(double value, int voxel, double direction) {
        return direction == 0 ? Double.POSITIVE_INFINITY
                : ((direction > 0 ? voxel + 1 : voxel) - value) / direction;
    }
}
