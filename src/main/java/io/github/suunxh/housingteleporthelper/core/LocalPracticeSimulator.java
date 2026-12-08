package io.github.suunxh.housingteleporthelper.core;

import java.util.*;

/** Pure client-local player physics simulation over loaded WorldView geometry (0 packets). */
public final class LocalPracticeSimulator {
    public static final double WIDTH = 0.6, HALF_WIDTH = WIDTH / 2.0, HEIGHT = 1.8, STEP_HEIGHT = 0.6;
    private double prevX, prevY, prevZ, x, y, z, vx, vy, vz;
    private float prevYaw, prevPitch, yaw, pitch;
    private boolean onGround, sneaking, sprinting;
    private int jumpTicks;

    public void resetTo(Checkpoint cp) { resetTo(cp, null); }
    public void resetTo(Checkpoint cp, WorldView w) {
        if (cp == null) return;
        prevX = x = cp.x; prevY = y = cp.y; prevZ = z = cp.z;
        prevYaw = yaw = cp.yaw; prevPitch = pitch = clampPitch(cp.pitch);
        vx = vy = vz = 0.0; sneaking = sprinting = false; jumpTicks = 0;
        updateGroundFlag(w);
    }

    public void teleportLocal(Vec3d feet) { teleportLocal(feet, null); }
    public void teleportLocal(Vec3d feet, WorldView w) {
        if (feet == null) return;
        prevX = x = feet.x; prevY = y = feet.y; prevZ = z = feet.z;
        vx = vy = vz = 0.0; jumpTicks = 0;
        updateGroundFlag(w);
    }

    private void updateGroundFlag(WorldView w) {
        onGround = w != null && !gatherColliders(w, playerBoxAt(x, y, z).offset(0, -0.05, 0)).isEmpty();
    }

    public void turn(float dy, float dp) { yaw += dy; pitch = clampPitch(pitch + dp); prevYaw = yaw; prevPitch = pitch; }

    public void tick(WorldView world, boolean forward, boolean back, boolean left, boolean right,
                     boolean jump, boolean sneak, boolean sprint) {
        prevX = x; prevY = y; prevZ = z; prevYaw = yaw; prevPitch = pitch;
        sneaking = sneak;
        double fwd = (forward ? 1.0 : 0.0) - (back ? 1.0 : 0.0), strafe = (left ? 1.0 : 0.0) - (right ? 1.0 : 0.0);
        boolean wasOnGround = onGround;
        sprinting = (sprint || (sprinting && !wasOnGround)) && fwd > 0.0 && !sneak;
        if (sneak) { fwd *= 0.3; strafe *= 0.3; }
        fwd *= 0.98; strafe *= 0.98;
        if (jumpTicks > 0) jumpTicks--;
        if (!jump) jumpTicks = 0;

        int bx = Vec3d.floor(x), bz = Vec3d.floor(z), byFeet = Vec3d.floor(y), byUnder = Vec3d.floor(y - 0.500001);
        float speedFactor = Math.min(world.blockSpeedFactor(bx, byFeet, bz), world.blockSpeedFactor(bx, byUnder, bz));
        float jumpFactor = Math.min(world.blockJumpFactor(bx, byFeet, bz), world.blockJumpFactor(bx, byUnder, bz));
        boolean inWater = inFluid(world, true), inLava = !inWater && inFluid(world, false);

        if (inWater || inLava) {
            if (jump) vy += 0.04;
            accelerate(strafe, fwd, 0.02);
            if (inWater) {
                int bubble = Math.abs(world.bubbleColumnDrag(bx, byFeet, bz)) > 0
                        ? world.bubbleColumnDrag(bx, byFeet, bz) : world.bubbleColumnDrag(bx, byFeet + 1, bz);
                if (bubble > 0) vy = Math.min(0.7, vy + 0.06);
                else if (bubble < 0) vy = Math.max(-0.3, vy - 0.03);
            }
            boolean cobweb = hasBlock(world, true);
            double odx = cobweb ? vx * 0.25 : vx, ody = cobweb ? vy * 0.05 : vy, odz = cobweb ? vz * 0.25 : vz;
            if (cobweb) { vx = vy = vz = 0.0; }
            double preY = y;
            boolean hitH = moveWithCollisions(world, odx, ody, odz, false, cobweb);
            if (inWater) {
                double drag = sprinting && world.modernFluidPhysics() ? 0.9 : 0.8;
                vx *= drag; vy *= 0.8; vz *= drag;
            } else {
                vx *= 0.5; vy *= 0.5; vz *= 0.5;
            }
            vy -= 0.02;
            if (hitH && isFree(world, playerBoxAt(x, y, z).offset(odx, ody + 0.6 - y + preY, odz))) vy = 0.3;
        } else {
            if (wasOnGround && jump && jumpTicks == 0) {
                vy = 0.42 * jumpFactor;
                if (sprinting) {
                    double r = Math.toRadians(yaw);
                    vx -= Math.sin(r) * 0.2; vz += Math.cos(r) * 0.2;
                }
                jumpTicks = 10;
            }
            double slip = wasOnGround ? world.blockSlipperiness(bx, byUnder, bz) * 0.91 : 0.91;
            double accel = wasOnGround ? (sprinting ? 0.13 : 0.1) * (0.16277136 / (slip * slip * slip)) : (sprinting ? 0.026 : 0.02);
            accelerate(strafe, fwd, accel);

            boolean cobweb = hasBlock(world, true);
            if (isOnLadder(world)) {
                vx = clamp(vx, -0.15, 0.15); vz = clamp(vz, -0.15, 0.15);
                if (vy < -0.15) vy = -0.15;
                if (sneaking && !jump) vy = 0.0;
            }
            double dx = cobweb ? vx * 0.25 : vx, dy = cobweb ? vy * 0.05 : vy, dz = cobweb ? vz * 0.25 : vz;
            if (cobweb) { vx = vy = vz = 0.0; }
            if (wasOnGround && sneaking) {
                double step = 0.05;
                while (dx != 0.0 && gatherColliders(world, playerBoxAt(x + dx, y, z).offset(0, -STEP_HEIGHT, 0)).isEmpty())
                    dx = Math.abs(dx) <= step ? 0.0 : dx + (dx > 0 ? -step : step);
                while (dz != 0.0 && gatherColliders(world, playerBoxAt(x, y, z + dz).offset(0, -STEP_HEIGHT, 0)).isEmpty())
                    dz = Math.abs(dz) <= step ? 0.0 : dz + (dz > 0 ? -step : step);
                while (dx != 0.0 && dz != 0.0 && gatherColliders(world, playerBoxAt(x + dx, y, z + dz).offset(0, -STEP_HEIGHT, 0)).isEmpty()) {
                    dx = Math.abs(dx) <= step ? 0.0 : dx + (dx > 0 ? -step : step);
                    dz = Math.abs(dz) <= step ? 0.0 : dz + (dz > 0 ? -step : step);
                }
            }
            boolean hitH = moveWithCollisions(world, dx, dy, dz, true, cobweb);
            if (onGround && world.isSlime(Vec3d.floor(x), Vec3d.floor(y - 0.2), Vec3d.floor(z)) && Math.abs(vy) < 0.1 && !sneaking) {
                double slow = 0.4 + Math.abs(vy) * 0.2; vx *= slow; vz *= slow;
            }
            if (!onGround && hitH && vy < -0.13 && hasHoneySide(world)) vy = -0.05;
            if (isOnLadder(world)) { if (jump || hitH) vy = 0.2; else if (sneaking) vy = 0.0; }
            vy = (vy - 0.08) * 0.98;
            if (isOnLadder(world) && sneaking && !jump && !hitH) vy = 0.0;
            vx *= slip * speedFactor; vz *= slip * speedFactor;
        }
        if (Math.abs(vx) < 0.003) vx = 0.0;
        if (Math.abs(vy) < 0.003) vy = 0.0;
        if (Math.abs(vz) < 0.003) vz = 0.0;
    }

    private void accelerate(double strafe, double fwd, double accel) {
        double dSq = strafe * strafe + fwd * fwd;
        if (dSq < 1e-4) return;
        double norm = Math.max(1.0, Math.sqrt(dSq)), s = strafe / norm, f = fwd / norm;
        double rad = Math.toRadians(yaw), sin = Math.sin(rad), cos = Math.cos(rad);
        vx += (s * cos - f * sin) * accel;
        vz += (f * cos + s * sin) * accel;
    }

    private boolean moveWithCollisions(WorldView world, double dx, double dy, double dz, boolean allowBounce, boolean cobweb) {
        double odx = dx, ody = dy, odz = dz;
        boolean wasGround = onGround;
        Box start = playerBoxAt(x, y, z);
        List<Box> cols = gatherColliders(world, start.expand(dx, dy, dz));
        for (Box c : cols) dy = c.clipY(start, dy);
        Box b = start.offset(0, dy, 0);
        for (Box c : cols) dx = c.clipX(b, dx);
        b = b.offset(dx, 0, 0);
        for (Box c : cols) dz = c.clipZ(b, dz);
        b = b.offset(0, 0, dz);

        if (wasGround && (Math.abs(odx - dx) > 1e-9 || Math.abs(odz - dz) > 1e-9)) {
            List<Box> sc = gatherColliders(world, start.expand(odx, STEP_HEIGHT, odz));
            double upY = STEP_HEIGHT, sdx = odx, sdz = odz;
            for (Box c : sc) upY = c.clipY(start, upY);
            Box r = start.offset(0, upY, 0);
            for (Box c : sc) sdx = c.clipX(r, sdx);
            r = r.offset(sdx, 0, 0);
            for (Box c : sc) sdz = c.clipZ(r, sdz);
            r = r.offset(0, 0, sdz);
            double downY = -upY;
            for (Box c : sc) downY = c.clipY(r, downY);
            r = r.offset(0, downY, 0);
            if (sdx * sdx + sdz * sdz > dx * dx + dz * dz) { b = r; dx = sdx; dy = upY + downY; dz = sdz; }
        }
        x = (b.minX + b.maxX) * 0.5; y = b.minY; z = (b.minZ + b.maxZ) * 0.5;
        onGround = ody < 0.0 && Math.abs(dy - ody) > 1e-9;
        boolean cx = Math.abs(dx - odx) > 1e-9, cz = Math.abs(dz - odz) > 1e-9;
        if (cx) vx = 0.0;
        if (cz) vz = 0.0;
        if (Math.abs(dy - ody) > 1e-9) {
            if (allowBounce && !cobweb && !sneaking && ody < 0.0 && world.isSlime(Vec3d.floor(x), Vec3d.floor(y - 0.2), Vec3d.floor(z)))
                vy = -vy;
            else vy = 0.0;
        }
        return cx || cz;
    }

    private boolean isOnLadder(WorldView w) { int bx = Vec3d.floor(x), by = Vec3d.floor(y), bz = Vec3d.floor(z); return w.isClimbable(bx, by, bz) || w.isClimbable(bx, by + 1, bz); }
    private boolean hasHoneySide(WorldView w) {
        int bx = Vec3d.floor(x), by = Vec3d.floor(y), bz = Vec3d.floor(z);
        return w.isHoney(bx - 1, by, bz) || w.isHoney(bx + 1, by, bz) || w.isHoney(bx, by, bz - 1) || w.isHoney(bx, by, bz + 1);
    }

    private boolean inFluid(WorldView w, boolean water) {
        return checkRegion(w, new Box(x - HALF_WIDTH + 0.001, y + 0.001, z - HALF_WIDTH + 0.001,
                x + HALF_WIDTH - 0.001, y + HEIGHT - 0.001, z + HALF_WIDTH - 0.001), water ? 1 : 2);
    }

    private boolean hasBlock(WorldView w, boolean cobweb) { return checkRegion(w, playerBoxAt(x, y, z), cobweb ? 0 : 1); }

    private boolean checkRegion(WorldView w, Box box, int kind) {
        for (int bx = Vec3d.floor(box.minX); bx <= Vec3d.floor(box.maxX); bx++)
            for (int bz = Vec3d.floor(box.minZ); bz <= Vec3d.floor(box.maxZ); bz++)
                for (int by = Math.max(w.minY(), Vec3d.floor(box.minY)); by <= Math.min(w.maxY() - 1, Vec3d.floor(box.maxY)); by++)
                    if (kind == 0 ? w.isCobweb(bx, by, bz) : kind == 1 ? w.isWater(bx, by, bz) : w.isLava(bx, by, bz)) return true;
        return false;
    }

    private boolean isFree(WorldView w, Box b) {
        return gatherColliders(w, b).isEmpty() && !checkRegion(w, b, 1) && !checkRegion(w, b, 2);
    }

    private List<Box> gatherColliders(WorldView w, Box region) {
        List<Box> res = new ArrayList<Box>();
        int minY = Math.max(w.minY(), Vec3d.floor(region.minY) - 1), maxY = Math.min(w.maxY() - 1, Vec3d.floor(region.maxY) + 1);
        for (int bx = Vec3d.floor(region.minX) - 1; bx <= Vec3d.floor(region.maxX) + 1; bx++)
            for (int bz = Vec3d.floor(region.minZ) - 1; bz <= Vec3d.floor(region.maxZ) + 1; bz++)
                for (int by = minY; by <= maxY; by++) {
                    if (!w.isLoaded(bx, by, bz)) {
                        Box b = new Box(bx, by, bz, bx + 1.0, by + 1.0, bz + 1.0);
                        if (b.intersects(region)) res.add(b);
                        continue;
                    }
                    for (Box b : w.collisionBoxes(bx, by, bz)) if (b.intersects(region)) res.add(b);
                }
        return res;
    }

    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
    private static Box playerBoxAt(double px, double py, double pz) { return new Box(px - HALF_WIDTH, py, pz - HALF_WIDTH, px + HALF_WIDTH, py + HEIGHT, pz + HALF_WIDTH); }
    private static float clampPitch(float p) { return Math.max(-90.0F, Math.min(90.0F, p)); }

    public double prevX() { return prevX; } public double prevY() { return prevY; } public double prevZ() { return prevZ; }
    public double x() { return x; } public double y() { return y; } public double z() { return z; }
    public float yaw() { return yaw; } public float pitch() { return pitch; }
    public boolean onGround() { return onGround; } public boolean sneaking() { return sneaking; } public boolean sprinting() { return sprinting; }
    public float eyeHeight() { return sneaking ? 1.54F : 1.62F; }
    public double interpolatedX(float pt) { return prevX + (x - prevX) * pt; }
    public double interpolatedY(float pt) { return prevY + (y - prevY) * pt; }
    public double interpolatedZ(float pt) { return prevZ + (z - prevZ) * pt; }
    public float interpolatedYaw(float pt) { return yaw; }
    public float interpolatedPitch(float pt) { return pitch; }
    public Vec3d position() { return new Vec3d(x, y, z); }
    public Vec3d eyePosition(float pt) { return new Vec3d(interpolatedX(pt), interpolatedY(pt) + eyeHeight(), interpolatedZ(pt)); }
    public Vec3d lookVector() {
        double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch), cp = Math.cos(pr);
        return new Vec3d(-Math.sin(yr) * cp, -Math.sin(pr), Math.cos(yr) * cp);
    }
    public Checkpoint currentCheckpoint() { return new Checkpoint(x, y, z, yaw, pitch); }
}
