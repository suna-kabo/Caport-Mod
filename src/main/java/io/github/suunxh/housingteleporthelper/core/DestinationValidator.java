package io.github.suunxh.housingteleporthelper.core;

import java.util.*;

public final class DestinationValidator {
    private static final double EPS = 1e-7;
    private final double width, height;
    public DestinationValidator(double width, double height) { this.width = width; this.height = height; }

    public Destination ontoBlock(WorldView w, int x, int y, int z) {
        if (!validRaw(w, x, y, z)) return null;
        if (w.isLadder(x, y, z)) return standingOn(w, x, y, z, false);
        if (w.isLowerDoor(x, y, z)) return standingOn(w, x, y + 1, z, false);
        if (w.isCobweb(x, y, z) || w.isClimbable(x, y, z)) {
            Vec3d feet = new Vec3d(x + 0.5, y, z + 0.5);
            return hasClearance(w, feet) ? new Destination(x, y, z, false, feet,
                    w.isCobweb(x, y, z) ? Destination.Kind.COBWEB : Destination.Kind.CLIMBABLE) : null;
        }
        return standingOn(w, x, y, z, w.isPressurePlate(x, y, z));
    }

    public Destination targetBlock(WorldView w, int x, int y, int z) {
        Destination d = ontoBlock(w, x, y, z);
        return d != null ? d : rawTarget(w, x, y, z);
    }

    public Destination rawTarget(WorldView w, int x, int y, int z) {
        return validRaw(w, x, y, z) ? new Destination(x, y, z, false, new Vec3d(x + 0.5, y, z + 0.5), Destination.Kind.RAW) : null;
    }

    private boolean validRaw(WorldView w, int x, int y, int z) {
        return y >= w.minY() && y < w.maxY() && w.isGeometryLoaded(x, y, z) && w.isTargetPresent(x, y, z);
    }

    public boolean unchanged(WorldView w, Destination d) {
        Destination c = d.pressurePlate ? standingOn(w, d.blockX, d.blockY, d.blockZ, true)
                : d.kind == Destination.Kind.RAW ? rawTarget(w, d.blockX, d.blockY, d.blockZ)
                : ontoBlock(w, d.blockX, d.blockY, d.blockZ);
        return c != null && c.kind == d.kind && c.feet.distanceSquared(d.feet) <= 1e-10;
    }

    public boolean acceptsCoordinates(WorldView w, Destination d, Vec3d feet) {
        if (!Double.isFinite(feet.x) || !Double.isFinite(feet.y) || !Double.isFinite(feet.z)
                || Vec3d.floor(feet.x) != d.blockX || Vec3d.floor(feet.z) != d.blockZ) return false;
        switch (d.kind) {
            case COBWEB: return Vec3d.floor(feet.y) == d.blockY && w.isCobweb(d.blockX, d.blockY, d.blockZ) && hasClearance(w, feet);
            case CLIMBABLE: return Vec3d.floor(feet.y) == d.blockY && w.isClimbable(d.blockX, d.blockY, d.blockZ) && hasClearance(w, feet);
            case RAW: return feet.y == d.blockY && validRaw(w, d.blockX, d.blockY, d.blockZ);
            default: return isSafeAt(w, feet);
        }
    }

    public Destination standingOn(WorldView w, int x, int y, int z, boolean plate) {
        if (y < w.minY() || y >= w.maxY() || !w.isGeometryLoaded(x, y, z)) return null;
        if (plate && !w.isPressurePlate(x, y, z)) return null;
        int supportY = plate ? y - 1 : y;
        if (!w.isGeometryLoaded(x, supportY, z)) return null;
        double cx = x + 0.5, cz = z + 0.5;
        List<Box> shapes = w.collisionBoxes(x, supportY, z);
        List<Vec3d> cands = new ArrayList<Vec3d>();
        for (Box s : shapes) {
            if (s.containsHorizontal(cx, cz)) cands.add(new Vec3d(cx, s.maxY, cz));
            if (!plate) cands.add(new Vec3d((s.minX + s.maxX) / 2, s.maxY, (s.minZ + s.maxZ) / 2));
        }
        Collections.sort(cands, (a, b) -> {
            int top = Double.compare(b.y, a.y);
            return top != 0 ? top : compareCenter(a, b, cx, cz);
        });
        double inset = width / 2 + 0.0001;
        if (!plate && inset < 0.5) for (Box s : shapes) {
            cands.add(new Vec3d(Math.max(x + inset, Math.min(x + 1 - inset, (s.minX + s.maxX) / 2)),
                    s.maxY, Math.max(z + inset, Math.min(z + 1 - inset, (s.minZ + s.maxZ) / 2))));
        }
        for (Vec3d feet : cands) {
            if (!Double.isFinite(feet.y) || feet.y < w.minY() || feet.y + height > w.maxY()) continue;
            if (plate && (feet.y < y - EPS || feet.y > y + 0.25 - EPS)) continue;
            if (isSafeAt(w, feet)) return new Destination(x, y, z, plate, feet);
        }
        return plate ? null : offsetStanding(w, x, y, z, shapes);
    }

    private Destination offsetStanding(WorldView w, int x, int y, int z, List<Box> surfaces) {
        double pad = 0.0001, half = width / 2, cx = x + 0.5, cz = z + 0.5;
        SortedSet<Double> heights = new TreeSet<Double>(Collections.reverseOrder());
        for (Box s : surfaces) heights.add(s.maxY);
        int rem = 256;
        for (double fy : heights) {
            if (!Double.isFinite(fy) || fy < w.minY() || fy + height > w.maxY()) continue;
            SortedSet<Double> xs = new TreeSet<Double>(), zs = new TreeSet<Double>();
            Collections.addAll(xs, x + pad, cx, x + 1 - pad);
            Collections.addAll(zs, z + pad, cz, z + 1 - pad);
            for (int bx = x - 1; bx <= x + 1; bx++) for (int bz = z - 1; bz <= z + 1; bz++)
                for (int by = Math.max(w.minY(), Vec3d.floor(fy) - 1); by <= Math.min(w.maxY() - 1, Vec3d.floor(fy + height)); by++) {
                    if (!w.isGeometryLoaded(bx, by, bz)) return null;
                    for (Box o : w.collisionBoxes(bx, by, bz)) {
                        if (o.maxY <= fy + EPS || o.minY >= fy + height) continue;
                        addOffset(xs, o.minX - half - pad, x); addOffset(xs, o.maxX + half + pad, x);
                        addOffset(zs, o.minZ - half - pad, z); addOffset(zs, o.maxZ + half + pad, z);
                    }
                }
            List<Double> nx = nearest(xs, cx), nz = nearest(zs, cz);
            List<Vec3d> cands = new ArrayList<Vec3d>();
            for (double px : nx) for (double pz : nz) cands.add(new Vec3d(px, fy, pz));
            Collections.sort(cands, (a, b) -> compareCenter(a, b, cx, cz));
            for (Vec3d feet : cands) {
                if (rem-- <= 0) return null;
                if (isSafeAt(w, feet)) return new Destination(x, y, z, false, feet);
            }
        }
        return null;
    }

    private static int compareCenter(Vec3d a, Vec3d b, double cx, double cz) {
        double da = (a.x - cx) * (a.x - cx) + (a.z - cz) * (a.z - cz), db = (b.x - cx) * (b.x - cx) + (b.z - cz) * (b.z - cz);
        int d = Double.compare(da, db);
        if (d != 0) return d;
        int hx = Double.compare(a.x, b.x);
        return hx != 0 ? hx : Double.compare(a.z, b.z);
    }

    private static void addOffset(Set<Double> s, double v, int block) { if (Double.isFinite(v) && v > block && v < block + 1) s.add(v); }
    private static List<Double> nearest(Set<Double> s, double c) {
        List<Double> out = new ArrayList<Double>(s);
        Collections.sort(out, (a, b) -> { int d = Double.compare(Math.abs(a - c), Math.abs(b - c)); return d != 0 ? d : Double.compare(a, b); });
        return out.subList(0, Math.min(16, out.size()));
    }

    public boolean isSafeAt(WorldView w, Vec3d feet) {
        if (!hasClearance(w, feet)) return false;
        Box body = bodyAt(feet), sole = new Box(body.minX, feet.y - EPS, body.minZ, body.maxX, feet.y + EPS, body.maxZ);
        for (int x = Vec3d.floor(body.minX); x <= Vec3d.floor(body.maxX); x++)
            for (int z = Vec3d.floor(body.minZ); z <= Vec3d.floor(body.maxZ); z++)
                for (int y = Math.max(w.minY(), Vec3d.floor(feet.y) - 2); y <= Math.min(w.maxY() - 1, Vec3d.floor(feet.y)); y++) {
                    if (!w.isLoaded(x, y, z)) return false;
                    for (Box s : w.collisionBoxes(x, y, z)) if (Math.abs(s.maxY - feet.y) <= EPS && s.intersects(sole)) return true;
                }
        return false;
    }

    private Box bodyAt(Vec3d f) { double h = width / 2; return new Box(f.x - h, f.y + EPS, f.z - h, f.x + h, f.y + height, f.z + h); }

    private boolean hasClearance(WorldView w, Vec3d f) {
        if (f.y < w.minY() || f.y + height > w.maxY()) return false;
        Box b = bodyAt(f);
        for (int x = Vec3d.floor(b.minX); x <= Vec3d.floor(b.maxX); x++)
            for (int z = Vec3d.floor(b.minZ); z <= Vec3d.floor(b.maxZ); z++)
                for (int y = Math.max(w.minY(), Vec3d.floor(f.y - EPS)); y <= Math.min(w.maxY() - 1, Vec3d.floor(b.maxY)); y++)
                    if (!w.isLoaded(x, y, z)) return false;
        return w.hasClearance(b);
    }
}
