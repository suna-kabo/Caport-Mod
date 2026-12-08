package io.github.suunxh.housingteleporthelper.core;

import java.util.*;

/** Pure client-local player physics simulation over loaded WorldView geometry (0 packets). */
public final class LocalPracticeSimulator {
    public static final double WIDTH = 0.6, HALF_WIDTH = WIDTH / 2.0, HEIGHT = 1.8, STEP_HEIGHT = 0.6;
    private static final float[] SIN_18 = new float[65536];
    static { for (int i = 0; i < 65536; i++) SIN_18[i] = (float) Math.sin(i * Math.PI * 2.0 / 65536.0); }

    private double prevX, prevY, prevZ, x, y, z, vx, vy, vz;
    private float prevYaw, prevPitch, yaw, pitch;
    private boolean onGround, sneaking, sprinting, flying, prevJump;
    private int jumpTicks, flyToggleTimer;

    private static float sin18(float rad) { return SIN_18[(int) (rad * 10430.378F) & 65535]; }
    private static float cos18(float rad) { return SIN_18[(int) (rad * 10430.378F + 16384.0F) & 65535]; }

    public void resetTo(Checkpoint cp) { resetTo(cp, null); }
    public void resetTo(Checkpoint cp, WorldView w) {
        if (cp == null) return;
        prevX = x = cp.x; prevY = y = cp.y; prevZ = z = cp.z;
        prevYaw = yaw = cp.yaw; prevPitch = pitch = clampPitch(cp.pitch);
        vx = vy = vz = 0.0; sneaking = sprinting = flying = prevJump = false; jumpTicks = flyToggleTimer = 0;
        onGround = w != null && !gatherColliders(w, playerBoxAt(x, y, z).offset(0, -0.05, 0)).isEmpty();
    }

    public void teleportLocal(Vec3d feet) { teleportLocal(feet, null); }
    public void teleportLocal(Vec3d feet, WorldView w) {
        if (feet == null) return;
        prevX = x = feet.x; prevY = y = feet.y; prevZ = z = feet.z;
        vx = vy = vz = 0.0; jumpTicks = 0;
        onGround = w != null && !gatherColliders(w, playerBoxAt(x, y, z).offset(0, -0.05, 0)).isEmpty();
    }

    public void stopFlying() { flying = false; flyToggleTimer = 0; }
    public void turn(float dy, float dp) { yaw += dy; pitch = clampPitch(pitch + dp); prevYaw = yaw; prevPitch = pitch; }

    public void tick(WorldView world, boolean forward, boolean back, boolean left, boolean right,
                     boolean jump, boolean sneak, boolean sprint) {
        tick(world, forward, back, left, right, jump, sneak, sprint, false);
    }

    public void tick(WorldView world, boolean forward, boolean back, boolean left, boolean right,
                     boolean jump, boolean sneak, boolean sprint, boolean flightAllowed) {
        prevX = x; prevY = y; prevZ = z; prevYaw = yaw; prevPitch = pitch;
        boolean modern = world.modernFluidPhysics();
        double inertiaEps = modern ? 0.003 : 0.005;
        if (Math.abs(vx) < inertiaEps) vx = 0.0;
        if (Math.abs(vy) < inertiaEps) vy = 0.0;
        if (Math.abs(vz) < inertiaEps) vz = 0.0;

        if (!flightAllowed) { flying = false; flyToggleTimer = 0; }
        else {
            if (flyToggleTimer > 0) flyToggleTimer--;
            if (jump && !prevJump) {
                if (flyToggleTimer == 0) flyToggleTimer = 7;
                else { flying = !flying; flyToggleTimer = 0; }
            }
        }
        prevJump = jump;

        sneaking = sneak;
        double fwd = (forward ? 1.0 : 0.0) - (back ? 1.0 : 0.0), strafe = (left ? 1.0 : 0.0) - (right ? 1.0 : 0.0);
        boolean wasOnGround = onGround;
        sprinting = (sprint || (sprinting && !wasOnGround)) && fwd > 0.0 && (flying || !sneak);

        if (flying) {
            if (jump) vy += 0.15;
            if (sneak) vy -= 0.15;
            accelerate(strafe, fwd, sprinting ? 0.10 : 0.05, modern);
            boolean hitH = moveWithCollisions(world, vx, vy, vz, false, false, modern);
            if (hitH) sprinting = false;
            vx *= 0.91; vz *= 0.91; vy *= 0.6;
            if (onGround && !jump) flying = false;
            return;
        }

        if (sneak) { fwd *= 0.3; strafe *= 0.3; }
        fwd *= 0.98; strafe *= 0.98;
        if (jumpTicks > 0) jumpTicks--;
        if (!jump) jumpTicks = 0;

        int bx = Vec3d.floor(x), bz = Vec3d.floor(z), byFeet = Vec3d.floor(y), byUnder = Vec3d.floor(y - 0.500001);
        float speedFactor = Math.min(world.blockSpeedFactor(bx, byFeet, bz), world.blockSpeedFactor(bx, byUnder, bz));
        float jumpFactor = Math.min(world.blockJumpFactor(bx, byFeet, bz), world.blockJumpFactor(bx, byUnder, bz));
        boolean inWater = inFluid(world, true, modern), inLava = !inWater && inFluid(world, false, modern);

        if (inWater || inLava) {
            if (inWater) applyWaterCurrent(world, modern);
            if (jump) vy += 0.04;
            accelerate(strafe, fwd, 0.02, modern);
            if (inWater) {
                int bubble = Math.abs(world.bubbleColumnDrag(bx, byFeet, bz)) > 0
                        ? world.bubbleColumnDrag(bx, byFeet, bz) : world.bubbleColumnDrag(bx, byFeet + 1, bz);
                if (bubble > 0) vy = Math.min(0.7, vy + 0.06);
                else if (bubble < 0) vy = Math.max(-0.3, vy - 0.03);
            }
            boolean cobweb = hasBlock(world, 0);
            double odx = cobweb ? vx * 0.25 : vx, ody = cobweb ? vy * 0.05 : vy, odz = cobweb ? vz * 0.25 : vz;
            if (cobweb) vx = vy = vz = 0.0;
            double preY = y;
            boolean hitH = moveWithCollisions(world, odx, ody, odz, false, cobweb, modern);
            if (hitH) sprinting = false;
            if (inWater) {
                double drag = sprinting && modern ? 0.9 : 0.8;
                vx *= drag; vy *= 0.8; vz *= drag;
            } else {
                vx *= 0.5; vy *= 0.5; vz *= 0.5;
            }
            vy -= 0.02;
            if (hitH && isFree(world, playerBoxAt(x, y, z).offset(vx, vy + 0.6000000238418579 - y + preY, vz))) vy = 0.30000001192092896;
        } else {
            if (wasOnGround && jump && jumpTicks == 0) {
                vy = 0.42F * jumpFactor;
                if (sprinting) {
                    float rad = yaw * 0.017453292F;
                    vx -= (modern ? Math.sin(rad) : sin18(rad)) * 0.2F;
                    vz += (modern ? Math.cos(rad) : cos18(rad)) * 0.2F;
                }
                jumpTicks = 10;
            }
            double slip = wasOnGround ? world.blockSlipperiness(bx, byUnder, bz) * 0.91F : 0.91F;
            double accel = wasOnGround ? (sprinting ? 0.13F : 0.1F) * (0.16277136F / (slip * slip * slip)) : (sprinting ? 0.026F : 0.02F);
            accelerate(strafe, fwd, accel, modern);

            boolean cobweb = hasBlock(world, 0);
            if (isOnLadder(world)) {
                vx = clamp(vx, -0.15, 0.15); vz = clamp(vz, -0.15, 0.15);
                if (vy < -0.15) vy = -0.15;
                if (sneaking && !jump) vy = 0.0;
            }
            double dx = cobweb ? vx * 0.25 : vx, dy = cobweb ? vy * 0.05 : vy, dz = cobweb ? vz * 0.25 : vz;
            if (cobweb) vx = vy = vz = 0.0;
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
            boolean hitH = moveWithCollisions(world, dx, dy, dz, true, cobweb, modern);
            if (hitH) sprinting = false;
            if (onGround && world.isSlime(Vec3d.floor(x), Vec3d.floor(y - 0.2), Vec3d.floor(z)) && Math.abs(vy) < 0.1 && !sneaking) {
                double slow = 0.4 + Math.abs(vy) * 0.2; vx *= slow; vz *= slow;
            }
            if (!onGround && hitH && vy < -0.13 && hasHoneySide(world)) vy = -0.05;
            if (isOnLadder(world)) { if (jump || hitH) vy = 0.2; else if (sneaking) vy = 0.0; }
            vy = (vy - 0.08) * 0.9800000190734863;
            if (isOnLadder(world) && sneaking && !jump && !hitH) vy = 0.0;
            vx *= slip * speedFactor; vz *= slip * speedFactor;
        }
    }

    private void accelerate(double strafe, double fwd, double accel, boolean modern) {
        double dSq = strafe * strafe + fwd * fwd;
        if (dSq < 1e-4) return;
        double norm = Math.sqrt(dSq);
        if (norm < 1.0) norm = 1.0;
        double scale = accel / norm, s = strafe * scale, f = fwd * scale;
        float rad = (float) (yaw * Math.PI / 180.0);
        double sin = modern ? Math.sin(rad) : sin18(rad), cos = modern ? Math.cos(rad) : cos18(rad);
        vx += s * cos - f * sin;
        vz += f * cos + s * sin;
    }

    private void applyWaterCurrent(WorldView w, boolean modern) {
        Box r = fluidRegion(true, modern);
        double fx = 0, fy = 0, fz = 0;
        for (int bx = Vec3d.floor(r.minX); bx <= Vec3d.floor(r.maxX); bx++)
            for (int bz = Vec3d.floor(r.minZ); bz <= Vec3d.floor(r.maxZ); bz++)
                for (int by = Math.max(w.minY(), Vec3d.floor(r.minY)); by <= Math.min(w.maxY() - 1, Vec3d.floor(r.maxY)); by++) {
                    Vec3d f = w.fluidFlow(bx, by, bz);
                    if (f != null) { fx += f.x; fy += f.y; fz += f.z; }
                }
        double len = Math.sqrt(fx * fx + fy * fy + fz * fz);
        if (len > 0.0) { vx += fx / len * 0.014; vy += fy / len * 0.014; vz += fz / len * 0.014; }
    }

    private boolean moveWithCollisions(WorldView world, double dx, double dy, double dz, boolean allowBounce, boolean cobweb, boolean modern) {
        double odx = dx, ody = dy, odz = dz;
        boolean wasGround = onGround;
        Box start = playerBoxAt(x, y, z);
        List<Box> cols = gatherColliders(world, start.expand(dx, dy, dz));
        for (Box c : cols) dy = c.clipY(start, dy);
        Box b = start.offset(0, dy, 0);
        boolean zFirst = modern && Math.abs(dx) < Math.abs(dz);
        if (zFirst) {
            for (Box c : cols) dz = c.clipZ(b, dz);
            b = b.offset(0, 0, dz);
            for (Box c : cols) dx = c.clipX(b, dx);
            b = b.offset(dx, 0, 0);
        } else {
            for (Box c : cols) dx = c.clipX(b, dx);
            b = b.offset(dx, 0, 0);
            for (Box c : cols) dz = c.clipZ(b, dz);
            b = b.offset(0, 0, dz);
        }
        boolean allowStep = wasGround || (ody < 0.0 && Math.abs(dy - ody) > 1e-9);
        if (allowStep && (Math.abs(odx - dx) > 1e-9 || Math.abs(odz - dz) > 1e-9)) {
            List<Box> sc = gatherColliders(world, start.expand(odx, STEP_HEIGHT, odz));
            Box expA = start.expand(odx, 0, odz);
            double upA = STEP_HEIGHT, dxA = odx, dzA = odz;
            for (Box c : sc) upA = c.clipY(expA, upA);
            Box bA = start.offset(0, upA, 0);
            for (Box c : sc) dxA = c.clipX(bA, dxA);
            bA = bA.offset(dxA, 0, 0);
            for (Box c : sc) dzA = c.clipZ(bA, dzA);
            bA = bA.offset(0, 0, dzA);

            double upB = STEP_HEIGHT, dxB = odx, dzB = odz;
            for (Box c : sc) upB = c.clipY(start, upB);
            Box bB = start.offset(0, upB, 0);
            for (Box c : sc) dxB = c.clipX(bB, dxB);
            bB = bB.offset(dxB, 0, 0);
            for (Box c : sc) dzB = c.clipZ(bB, dzB);
            bB = bB.offset(0, 0, dzB);

            boolean pickA = (dxA * dxA + dzA * dzA) > (dxB * dxB + dzB * dzB);
            Box winBox = pickA ? bA : bB;
            double sdx = pickA ? dxA : dxB, sdz = pickA ? dzA : dzB, sdy = -(pickA ? upA : upB);
            for (Box c : sc) sdy = c.clipY(winBox, sdy);
            winBox = winBox.offset(0, sdy, 0);
            if (sdx * sdx + sdz * sdz > dx * dx + dz * dz) { b = winBox; dx = sdx; dy = (pickA ? upA : upB) + sdy; dz = sdz; }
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

    private Box fluidRegion(boolean water, boolean modern) {
        double padY = (!modern || !water) ? 0.4000000059604645 : 0.001;
        return new Box(x - HALF_WIDTH + 0.001, y + padY, z - HALF_WIDTH + 0.001,
                x + HALF_WIDTH - 0.001, y + HEIGHT - padY, z + HALF_WIDTH - 0.001);
    }

    private boolean inFluid(WorldView w, boolean water, boolean modern) { return checkRegion(w, fluidRegion(water, modern), water ? 1 : 2); }
    private boolean hasBlock(WorldView w, int kind) { return checkRegion(w, playerBoxAt(x, y, z), kind); }

    private boolean checkRegion(WorldView w, Box box, int kind) {
        for (int bx = Vec3d.floor(box.minX); bx <= Vec3d.floor(box.maxX); bx++)
            for (int bz = Vec3d.floor(box.minZ); bz <= Vec3d.floor(box.maxZ); bz++)
                for (int by = Math.max(w.minY(), Vec3d.floor(box.minY)); by <= Math.min(w.maxY() - 1, Vec3d.floor(box.maxY)); by++)
                    if (kind == 0 ? w.isCobweb(bx, by, bz) : kind == 1 ? w.isWater(bx, by, bz) : w.isLava(bx, by, bz)) return true;
        return false;
    }

    private boolean isFree(WorldView w, Box b) { return gatherColliders(w, b).isEmpty() && !checkRegion(w, b, 1) && !checkRegion(w, b, 2); }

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
    public boolean onGround() { return onGround; } public boolean sneaking() { return sneaking; }
    public boolean sprinting() { return sprinting; } public boolean flying() { return flying; }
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
