package io.github.suunxh.housingteleporthelper.core;

/** Dedicated voxel ray traversal, independent of vanilla interaction reach. */
public final class BlockTargetService {
    public enum TargetMode { ONTO, INTO }
    public enum Failure { NO_TARGET, UNLOADED, UNSAFE }
    public static final class Result {
        public final Destination destination;
        public final Failure failure;
        private Result(Destination d, Failure f) { destination = d; failure = f; }
    }

    public Result target(WorldView world, Vec3d eye, Vec3d look, double range, DestinationValidator validator) {
        return target(world, eye, look, range, validator, TargetMode.ONTO);
    }

    public Result target(WorldView world, Vec3d eye, Vec3d look, double range, DestinationValidator validator, TargetMode mode) {
        double length = Math.sqrt(look.x * look.x + look.y * look.y + look.z * look.z);
        if (!Double.isFinite(length) || length < 1e-12 || range <= 0) return new Result(null, Failure.NO_TARGET);
        double dx = look.x / length, dy = look.y / length, dz = look.z / length;
        Vec3d end = new Vec3d(eye.x + dx * range, eye.y + dy * range, eye.z + dz * range);
        int x = Vec3d.floor(eye.x), y = Vec3d.floor(eye.y), z = Vec3d.floor(eye.z);
        int sx = Integer.signum((int) Math.signum(dx)), sy = (int) Math.signum(dy), sz = (int) Math.signum(dz);
        double tx = bound(eye.x, x, dx), ty = bound(eye.y, y, dy), tz = bound(eye.z, z, dz);
        double stepX = dx == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dx);
        double stepY = dy == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dy);
        double stepZ = dz == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dz);
        for (double entered = 0; entered <= range + 1e-9; ) {
            if (y < world.minY() || y >= world.maxY()) break;
            if (!world.isGeometryLoaded(x, y, z)) return new Result(null, Failure.UNLOADED);
            Vec3d hit = world.rayHit(x, y, z, eye, end);
            if (hit != null && eye.distanceSquared(hit) <= range * range + 1e-7) {
                if (mode == TargetMode.INTO) {
                    Destination raw = validator.rawTarget(world, x, y, z);
                    return new Result(raw, raw == null ? Failure.UNSAFE : null);
                }
                if (!world.isTargetDecoration(x, y, z)) {
                    Destination d = validator.ontoBlock(world, x, y, z);
                    return new Result(d, d == null ? Failure.UNSAFE : null);
                }
                Vec3d sup = world.wallSignSupport(x, y, z);
                if (sup != null) {
                    int ax = Vec3d.floor(sup.x), ay = Vec3d.floor(sup.y), az = Vec3d.floor(sup.z);
                    if (!world.isGeometryLoaded(ax, ay, az)) return new Result(null, Failure.UNLOADED);
                    if (world.isTargetPresent(ax, ay, az)) {
                        Destination d = validator.ontoBlock(world, ax, ay, az);
                        return new Result(d, d == null ? Failure.UNSAFE : null);
                    }
                }
                for (int below = y - 1; below >= y - 2 && below >= world.minY(); below--) {
                    if (!world.isGeometryLoaded(x, below, z)) return new Result(null, Failure.UNLOADED);
                    if (world.isTargetDecoration(x, below, z)) continue;
                    Destination g = validator.standingOn(world, x, below, z, world.isPressurePlate(x, below, z));
                    if (g != null) return new Result(g, null);
                    break;
                }
            }
            entered = Math.min(tx, Math.min(ty, tz));
            if (tx <= entered) { x += sx; tx += stepX; }
            if (ty <= entered) { y += sy; ty += stepY; }
            if (tz <= entered) { z += sz; tz += stepZ; }
        }
        return new Result(null, Failure.NO_TARGET);
    }

    private static double bound(double val, int vox, double dir) {
        return dir == 0 ? Double.POSITIVE_INFINITY : ((dir > 0 ? vox + 1 : vox) - val) / dir;
    }
}
