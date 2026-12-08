package io.github.suunxh.housingteleporthelper.core;

import java.util.ArrayList;
import java.util.List;

/** Pure client-local player physics simulation over loaded WorldView geometry (0 packets). */
public final class LocalPracticeSimulator {
    public static final double WIDTH = 0.6;
    public static final double HALF_WIDTH = WIDTH / 2.0;
    public static final double HEIGHT = 1.8;
    public static final double STEP_HEIGHT = 0.6;

    private double prevX, prevY, prevZ;
    private double x, y, z;
    private double vx, vy, vz;
    private float prevYaw, prevPitch;
    private float yaw, pitch;
    private boolean onGround;
    private boolean sneaking;
    private boolean sprinting;
    private int jumpTicks;

    public void resetTo(Checkpoint cp) {
        resetTo(cp, null);
    }

    public void resetTo(Checkpoint cp, WorldView world) {
        if (cp == null) return;
        prevX = x = cp.x;
        prevY = y = cp.y;
        prevZ = z = cp.z;
        prevYaw = yaw = cp.yaw;
        prevPitch = pitch = clampPitch(cp.pitch);
        vx = vy = vz = 0.0;
        sneaking = false;
        sprinting = false;
        jumpTicks = 0;
        onGround = world != null && !isBoxEmpty(world, playerBoxAt(x, y, z).offset(0, -0.05, 0));
    }

    public void teleportLocal(Vec3d feet) {
        teleportLocal(feet, null);
    }

    public void teleportLocal(Vec3d feet, WorldView world) {
        if (feet == null) return;
        prevX = x = feet.x;
        prevY = y = feet.y;
        prevZ = z = feet.z;
        vx = vy = vz = 0.0;
        jumpTicks = 0;
        onGround = world != null && !isBoxEmpty(world, playerBoxAt(x, y, z).offset(0, -0.05, 0));
    }

    public void turn(float deltaYaw, float deltaPitch) {
        yaw += deltaYaw;
        pitch = clampPitch(pitch + deltaPitch);
        prevYaw = yaw;
        prevPitch = pitch;
    }

    public void tick(WorldView world, boolean forward, boolean back, boolean left, boolean right,
                     boolean jump, boolean sneak, boolean sprint) {
        prevX = x;
        prevY = y;
        prevZ = z;
        prevYaw = yaw;
        prevPitch = pitch;

        this.sneaking = sneak;
        double fwd = (forward ? 1.0 : 0.0) - (back ? 1.0 : 0.0);
        double strafe = (left ? 1.0 : 0.0) - (right ? 1.0 : 0.0);
        boolean wasOnGround = onGround;
        this.sprinting = (sprint || (this.sprinting && !wasOnGround)) && fwd > 0.0 && !sneak;

        if (sneaking) {
            fwd *= 0.3;
            strafe *= 0.3;
        }
        fwd *= 0.98;
        strafe *= 0.98;

        if (jumpTicks > 0) jumpTicks--;
        if (!jump) jumpTicks = 0;

        if (wasOnGround && jump && jumpTicks == 0) {
            vy = 0.42;
            if (this.sprinting) {
                double rad = Math.toRadians(yaw);
                vx -= Math.sin(rad) * 0.2;
                vz += Math.cos(rad) * 0.2;
            }
            jumpTicks = 10;
        }

        double preDrag = wasOnGround ? 0.6 * 0.91 : 0.91;
        double wishDistSq = strafe * strafe + fwd * fwd;
        if (wishDistSq >= 1e-4) {
            double wishNorm = Math.sqrt(wishDistSq);
            if (wishNorm < 1.0) wishNorm = 1.0;
            double s = strafe / wishNorm;
            double f = fwd / wishNorm;
            double rad = Math.toRadians(yaw);
            double sin = Math.sin(rad);
            double cos = Math.cos(rad);
            double accel;
            if (wasOnGround) {
                double slip = 0.6 * 0.91;
                accel = (this.sprinting ? 0.13 : 0.1) * (0.16277136 / (slip * slip * slip));
            } else {
                accel = this.sprinting ? 0.026 : 0.02;
            }
            vx += (s * cos - f * sin) * accel;
            vz += (f * cos + s * sin) * accel;
        }

        boolean ladder = isOnLadder(world);
        boolean cobweb = isInCobweb(world);
        if (ladder) {
            vx = clamp(vx, -0.15, 0.15);
            vz = clamp(vz, -0.15, 0.15);
            if (vy < -0.15) vy = -0.15;
            if (sneaking && !jump) vy = 0.0;
        }
        if (cobweb) {
            vx *= 0.25;
            vy *= 0.05;
            vz *= 0.25;
        }

        double dx = vx;
        double dy = vy;
        double dz = vz;

        if (wasOnGround && sneaking) {
            double step = 0.05;
            while (dx != 0.0 && isBoxEmpty(world, playerBoxAt(x + dx, y, z).offset(0, -STEP_HEIGHT, 0))) {
                if (Math.abs(dx) <= step) dx = 0.0;
                else dx += dx > 0 ? -step : step;
            }
            while (dz != 0.0 && isBoxEmpty(world, playerBoxAt(x, y, z + dz).offset(0, -STEP_HEIGHT, 0))) {
                if (Math.abs(dz) <= step) dz = 0.0;
                else dz += dz > 0 ? -step : step;
            }
            while (dx != 0.0 && dz != 0.0 && isBoxEmpty(world, playerBoxAt(x + dx, y, z + dz).offset(0, -STEP_HEIGHT, 0))) {
                if (Math.abs(dx) <= step) dx = 0.0;
                else dx += dx > 0 ? -step : step;
                if (Math.abs(dz) <= step) dz = 0.0;
                else dz += dz > 0 ? -step : step;
            }
        }

        boolean collidedHoriz = moveWithCollisions(world, dx, dy, dz);

        if (isOnLadder(world)) {
            if (jump || collidedHoriz) {
                vy = 0.2;
            } else if (sneaking) {
                vy = 0.0;
            }
        }

        vy = (vy - 0.08) * 0.98;
        if (isOnLadder(world) && sneaking && !jump && !collidedHoriz) {
            vy = 0.0;
        }
        vx *= preDrag;
        vz *= preDrag;
        if (Math.abs(vx) < 0.003) vx = 0.0;
        if (Math.abs(vy) < 0.003) vy = 0.0;
        if (Math.abs(vz) < 0.003) vz = 0.0;
    }

    private boolean moveWithCollisions(WorldView world, double dx, double dy, double dz) {
        double origDx = dx, origDy = dy, origDz = dz;
        boolean wasOnGround = onGround;
        Box startBox = playerBoxAt(x, y, z);
        List<Box> colliders = gatherColliders(world, startBox.expand(dx, dy, dz));

        Box box = startBox;
        for (Box c : colliders) dy = c.clipY(box, dy);
        box = box.offset(0, dy, 0);
        for (Box c : colliders) dx = c.clipX(box, dx);
        box = box.offset(dx, 0, 0);
        for (Box c : colliders) dz = c.clipZ(box, dz);
        box = box.offset(0, 0, dz);

        if (wasOnGround && (Math.abs(origDx - dx) > 1e-9 || Math.abs(origDz - dz) > 1e-9)) {
            Box stepStart = startBox;
            List<Box> stepColliders = gatherColliders(world, stepStart.expand(origDx, STEP_HEIGHT, origDz));
            double upY = STEP_HEIGHT;
            for (Box c : stepColliders) upY = c.clipY(stepStart, upY);
            Box raised = stepStart.offset(0, upY, 0);
            double stepDx = origDx;
            for (Box c : stepColliders) stepDx = c.clipX(raised, stepDx);
            raised = raised.offset(stepDx, 0, 0);
            double stepDz = origDz;
            for (Box c : stepColliders) stepDz = c.clipZ(raised, stepDz);
            raised = raised.offset(0, 0, stepDz);
            double downY = -upY;
            for (Box c : stepColliders) downY = c.clipY(raised, downY);
            raised = raised.offset(0, downY, 0);

            if (stepDx * stepDx + stepDz * stepDz > dx * dx + dz * dz) {
                box = raised;
                dx = stepDx;
                dy = upY + downY;
                dz = stepDz;
            }
        }

        x = (box.minX + box.maxX) * 0.5;
        y = box.minY;
        z = (box.minZ + box.maxZ) * 0.5;
        onGround = origDy < 0.0 && Math.abs(dy - origDy) > 1e-9;
        boolean collidedX = Math.abs(dx - origDx) > 1e-9;
        boolean collidedZ = Math.abs(dz - origDz) > 1e-9;
        if (collidedX) vx = 0.0;
        if (collidedZ) vz = 0.0;
        if (Math.abs(dy - origDy) > 1e-9) vy = 0.0;
        return collidedX || collidedZ;
    }

    private boolean isOnLadder(WorldView world) {
        int bx = Vec3d.floor(x), by = Vec3d.floor(y), bz = Vec3d.floor(z);
        return world.isClimbable(bx, by, bz) || world.isClimbable(bx, by + 1, bz);
    }

    private boolean isInCobweb(WorldView world) {
        Box box = playerBoxAt(x, y, z);
        int minX = Vec3d.floor(box.minX), maxX = Vec3d.floor(box.maxX);
        int minY = Math.max(world.minY(), Vec3d.floor(box.minY)), maxY = Math.min(world.maxY() - 1, Vec3d.floor(box.maxY));
        int minZ = Vec3d.floor(box.minZ), maxZ = Vec3d.floor(box.maxZ);
        for (int bx = minX; bx <= maxX; bx++) {
            for (int bz = minZ; bz <= maxZ; bz++) {
                for (int by = minY; by <= maxY; by++) {
                    if (world.isCobweb(bx, by, bz)) return true;
                }
            }
        }
        return false;
    }

    private boolean isBoxEmpty(WorldView world, Box box) {
        return gatherColliders(world, box).isEmpty();
    }

    private List<Box> gatherColliders(WorldView world, Box region) {
        List<Box> result = new ArrayList<Box>();
        int minX = Vec3d.floor(region.minX) - 1;
        int maxX = Vec3d.floor(region.maxX) + 1;
        int minY = Math.max(world.minY(), Vec3d.floor(region.minY) - 1);
        int maxY = Math.min(world.maxY() - 1, Vec3d.floor(region.maxY) + 1);
        int minZ = Vec3d.floor(region.minZ) - 1;
        int maxZ = Vec3d.floor(region.maxZ) + 1;
        for (int bx = minX; bx <= maxX; bx++) {
            for (int bz = minZ; bz <= maxZ; bz++) {
                for (int by = minY; by <= maxY; by++) {
                    if (!world.isLoaded(bx, by, bz)) {
                        // Never treat unloaded chunks as air; treat as solid barrier.
                        Box barrier = new Box(bx, by, bz, bx + 1.0, by + 1.0, bz + 1.0);
                        if (barrier.intersects(region)) result.add(barrier);
                        continue;
                    }
                    for (Box b : world.collisionBoxes(bx, by, bz)) {
                        if (b.intersects(region)) result.add(b);
                    }
                }
            }
        }
        return result;
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static Box playerBoxAt(double px, double py, double pz) {
        return new Box(px - HALF_WIDTH, py, pz - HALF_WIDTH, px + HALF_WIDTH, py + HEIGHT, pz + HALF_WIDTH);
    }

    private static float clampPitch(float p) {
        return Math.max(-90.0F, Math.min(90.0F, p));
    }

    public double prevX() { return prevX; }
    public double prevY() { return prevY; }
    public double prevZ() { return prevZ; }
    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
    public boolean onGround() { return onGround; }
    public boolean sneaking() { return sneaking; }
    public boolean sprinting() { return sprinting; }
    public float eyeHeight() { return sneaking ? 1.54F : 1.62F; }

    public double interpolatedX(float pt) { return prevX + (x - prevX) * pt; }
    public double interpolatedY(float pt) { return prevY + (y - prevY) * pt; }
    public double interpolatedZ(float pt) { return prevZ + (z - prevZ) * pt; }
    public float interpolatedYaw(float pt) { return yaw; }
    public float interpolatedPitch(float pt) { return pitch; }

    public Vec3d position() { return new Vec3d(x, y, z); }
    public Vec3d eyePosition(float pt) {
        return new Vec3d(interpolatedX(pt), interpolatedY(pt) + eyeHeight(), interpolatedZ(pt));
    }
    public Vec3d lookVector() {
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        double cosPitch = Math.cos(pitchRad);
        return new Vec3d(-Math.sin(yawRad) * cosPitch, -Math.sin(pitchRad), Math.cos(yawRad) * cosPitch);
    }
    public Checkpoint currentCheckpoint() {
        return new Checkpoint(x, y, z, yaw, pitch);
    }
}
