package io.github.suunxh.housingteleporthelper.core;

public final class Box {
    public final double minX, minY, minZ, maxX, maxY, maxZ;
    public Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this.minX = minX; this.minY = minY; this.minZ = minZ;
        this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
    }
    public boolean containsHorizontal(double x, double z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }
    public boolean intersects(Box b) {
        return maxX > b.minX && minX < b.maxX && maxY > b.minY && minY < b.maxY
                && maxZ > b.minZ && minZ < b.maxZ;
    }

    public Box offset(double dx, double dy, double dz) {
        return new Box(minX + dx, minY + dy, minZ + dz, maxX + dx, maxY + dy, maxZ + dz);
    }

    public Box expand(double dx, double dy, double dz) {
        return new Box(
                dx < 0 ? minX + dx : minX, dy < 0 ? minY + dy : minY, dz < 0 ? minZ + dz : minZ,
                dx > 0 ? maxX + dx : maxX, dy > 0 ? maxY + dy : maxY, dz > 0 ? maxZ + dz : maxZ);
    }

    public double clipX(Box other, double dx) {
        if (other.maxY <= minY || other.minY >= maxY || other.maxZ <= minZ || other.minZ >= maxZ) return dx;
        if (dx > 0.0 && other.maxX <= minX) {
            double gap = minX - other.maxX;
            if (gap < dx) dx = gap;
        } else if (dx < 0.0 && other.minX >= maxX) {
            double gap = maxX - other.minX;
            if (gap > dx) dx = gap;
        }
        return dx;
    }

    public double clipY(Box other, double dy) {
        if (other.maxX <= minX || other.minX >= maxX || other.maxZ <= minZ || other.minZ >= maxZ) return dy;
        if (dy > 0.0 && other.maxY <= minY) {
            double gap = minY - other.maxY;
            if (gap < dy) dy = gap;
        } else if (dy < 0.0 && other.minY >= maxY) {
            double gap = maxY - other.minY;
            if (gap > dy) dy = gap;
        }
        return dy;
    }

    public double clipZ(Box other, double dz) {
        if (other.maxX <= minX || other.minX >= maxX || other.maxY <= minY || other.minY >= maxY) return dz;
        if (dz > 0.0 && other.maxZ <= minZ) {
            double gap = minZ - other.maxZ;
            if (gap < dz) dz = gap;
        } else if (dz < 0.0 && other.minZ >= maxZ) {
            double gap = maxZ - other.minZ;
            if (gap > dz) dz = gap;
        }
        return dz;
    }
}
