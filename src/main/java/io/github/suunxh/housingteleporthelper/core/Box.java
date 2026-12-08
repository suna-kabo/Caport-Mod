package io.github.suunxh.housingteleporthelper.core;

public final class Box {
    public final double minX, minY, minZ, maxX, maxY, maxZ;
    public Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this.minX = minX; this.minY = minY; this.minZ = minZ;
        this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
    }
    public boolean containsHorizontal(double x, double z) { return x >= minX && x <= maxX && z >= minZ && z <= maxZ; }
    public boolean intersects(Box b) { return maxX > b.minX && minX < b.maxX && maxY > b.minY && minY < b.maxY && maxZ > b.minZ && minZ < b.maxZ; }
    public Box offset(double dx, double dy, double dz) { return new Box(minX + dx, minY + dy, minZ + dz, maxX + dx, maxY + dy, maxZ + dz); }
    public Box contract(double d) { return new Box(minX + d, minY + d, minZ + d, maxX - d, maxY - d, maxZ - d); }
    public Box expand(double dx, double dy, double dz) {
        return new Box(dx < 0 ? minX + dx : minX, dy < 0 ? minY + dy : minY, dz < 0 ? minZ + dz : minZ,
                dx > 0 ? maxX + dx : maxX, dy > 0 ? maxY + dy : maxY, dz > 0 ? maxZ + dz : maxZ);
    }
    public double clipX(Box o, double dx) { return (o.maxY <= minY || o.minY >= maxY || o.maxZ <= minZ || o.minZ >= maxZ) ? dx : clip(o.minX, o.maxX, minX, maxX, dx); }
    public double clipY(Box o, double dy) { return (o.maxX <= minX || o.minX >= maxX || o.maxZ <= minZ || o.minZ >= maxZ) ? dy : clip(o.minY, o.maxY, minY, maxY, dy); }
    public double clipZ(Box o, double dz) { return (o.maxX <= minX || o.minX >= maxX || o.maxY <= minY || o.minY >= maxY) ? dz : clip(o.minZ, o.maxZ, minZ, maxZ, dz); }
    private static double clip(double oMin, double oMax, double min, double max, double d) {
        if (d > 0.0 && oMax <= min) return Math.min(d, min - oMax);
        if (d < 0.0 && oMin >= max) return Math.max(d, max - oMin);
        return d;
    }
}
