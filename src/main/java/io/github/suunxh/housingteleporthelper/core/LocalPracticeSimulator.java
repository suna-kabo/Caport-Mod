package io.github.suunxh.housingteleporthelper.core;

import java.util.*;

/** Pure client-local player physics simulation over loaded WorldView geometry (0 packets). */
public final class LocalPracticeSimulator {
    public static final double WIDTH = 0.6, HALF_WIDTH = WIDTH / 2.0, HEIGHT = 1.8, CROUCH_HEIGHT = 1.5, SWIM_HEIGHT = 0.6, STEP_HEIGHT = 0.6;
    private static final float[] SIN = new float[65536];
    static { for (int i = 0; i < 65536; i++) SIN[i] = (float) Math.sin(i * Math.PI * 2.0 / 65536.0); }

    /** Read-only snapshot of server/player attributes & potion modifiers affecting movement. */
    public static final class Modifiers {
        public static final Modifiers DEFAULT = new Modifiers(0.1F, 0.42F, 0.0F, 0.08D, false, -1, 0.0F, false, 0.3F, false);
        public final float baseWalkSpeed, jumpStrength, jumpBoost, waterEfficiency, sneakSpeedFactor;
        public final double gravity;
        public final boolean slowFalling, dolphinsGrace, canWalkOnPowderSnow;
        public final int levitationAmp;

        public Modifiers(float baseWalkSpeed, float jumpStrength, float jumpBoost, double gravity, boolean slowFalling,
                         int levitationAmp, float waterEfficiency, boolean dolphinsGrace, float sneakSpeedFactor, boolean canWalkOnPowderSnow) {
            this.baseWalkSpeed = baseWalkSpeed > 0.0F ? baseWalkSpeed : 0.1F;
            this.jumpStrength = jumpStrength;
            this.jumpBoost = jumpBoost;
            this.gravity = gravity;
            this.slowFalling = slowFalling;
            this.levitationAmp = levitationAmp;
            this.waterEfficiency = Math.max(0.0F, Math.min(1.0F, waterEfficiency));
            this.dolphinsGrace = dolphinsGrace;
            this.sneakSpeedFactor = sneakSpeedFactor > 0.0F ? sneakSpeedFactor : 0.3F;
            this.canWalkOnPowderSnow = canWalkOnPowderSnow;
        }
    }

    private double prevX, prevY, prevZ, x, y, z, vx, vy, vz;
    private double stuckX, stuckY, stuckZ, currentHeight = HEIGHT;
    private float prevYaw, prevPitch, yaw, pitch, currentEyeHeight = 1.62F, legacyAirSpeed = 0.02F;
    private boolean onGround, sneaking, sprinting, flying, swimming, prevJump, minorHitH, blockedHorizontally;
    private int jumpTicks, flyToggleTimer;

    private static float sin18(float rad) { return SIN[(int) (rad * 10430.378F) & 65535]; }
    private static float cos18(float rad) { return SIN[(int) (rad * 10430.378F + 16384.0F) & 65535]; }
    private static float sin26(double rad) { return SIN[(int) ((long) (rad * 10430.378350470453D) & 65535L)]; }
    private static float cos26(double rad) { return SIN[(int) ((long) (rad * 10430.378350470453D + 16384.0D) & 65535L)]; }
    private static double sin(float rad, boolean modern) { return modern ? sin26(rad) : sin18(rad); }
    private static double cos(float rad, boolean modern) { return modern ? cos26(rad) : cos18(rad); }

    public void resetTo(Checkpoint cp) { resetTo(cp, null); }
    public void resetTo(Checkpoint cp, WorldView w) {
        if (cp == null) return;
        prevX = x = cp.x; prevY = y = cp.y; prevZ = z = cp.z;
        prevYaw = yaw = cp.yaw; prevPitch = pitch = clampPitch(cp.pitch);
        vx = vy = vz = stuckX = stuckY = stuckZ = 0.0;
        sneaking = sprinting = flying = swimming = prevJump = minorHitH = blockedHorizontally = false;
        jumpTicks = flyToggleTimer = 0; currentHeight = HEIGHT; currentEyeHeight = 1.62F; legacyAirSpeed = 0.02F;
        if (w != null && w.modernFluidPhysics()) updatePose(w, false);
        onGround = w != null && !gatherColliders(w, playerBoxAt(x, y, z).offset(0, -0.05, 0)).isEmpty();
    }

    public void teleportLocal(Vec3d feet) { teleportLocal(feet, null); }
    public void teleportLocal(Vec3d feet, WorldView w) {
        if (feet == null) return;
        prevX = x = feet.x; prevY = y = feet.y; prevZ = z = feet.z;
        vx = vy = vz = stuckX = stuckY = stuckZ = 0.0;
        swimming = minorHitH = blockedHorizontally = false; jumpTicks = 0; currentHeight = HEIGHT; currentEyeHeight = 1.62F; legacyAirSpeed = 0.02F;
        onGround = w != null && !gatherColliders(w, playerBoxAt(x, y, z).offset(0, -0.05, 0)).isEmpty();
    }

    public void stopFlying() { flying = false; flyToggleTimer = 0; }
    public void turn(float dy, float dp) { yaw += dy; pitch = clampPitch(pitch + dp); prevYaw = yaw; prevPitch = pitch; }

    public void tick(WorldView world, boolean forward, boolean back, boolean left, boolean right, boolean jump, boolean sneak, boolean sprint) {
        tick(world, forward, back, left, right, jump, sneak, sprint, false, Modifiers.DEFAULT);
    }

    public void tick(WorldView world, boolean forward, boolean back, boolean left, boolean right, boolean jump, boolean sneak, boolean sprint, boolean flightAllowed) {
        tick(world, forward, back, left, right, jump, sneak, sprint, flightAllowed, Modifiers.DEFAULT);
    }

    public void tick(WorldView world, boolean forward, boolean back, boolean left, boolean right,
                     boolean jump, boolean sneak, boolean sprint, boolean flightAllowed, Modifiers mod) {
        if (mod == null) mod = Modifiers.DEFAULT;
        prevX = x; prevY = y; prevZ = z; prevYaw = yaw; prevPitch = pitch;
        boolean modern = world.modernFluidPhysics();
        if (modern) {
            if (vx * vx + vz * vz < 9.0E-6D) { vx = 0.0; vz = 0.0; }
            if (Math.abs(vy) < 0.003D) vy = 0.0;
        } else {
            if (Math.abs(vx) < 0.005D) vx = 0.0;
            if (Math.abs(vy) < 0.005D) vy = 0.0;
            if (Math.abs(vz) < 0.005D) vz = 0.0;
        }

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

        double waterHeight = modern ? fluidDepth(world, true) : 0.0;
        double lavaHeight = modern ? fluidDepth(world, false) : 0.0;
        boolean inWater = modern ? waterHeight > 0.0 : inLegacyFluid(world, true);
        boolean inLava = !inWater && (modern ? lavaHeight > 0.0 : inLegacyFluid(world, false));

        double fwd = (forward ? 1.0 : 0.0) - (back ? 1.0 : 0.0), strafe = (left ? 1.0 : 0.0) - (right ? 1.0 : 0.0);
        boolean wasOnGround = onGround;

        if (modern) {
            boolean eyeInWater = inWater && isEyeInWater(world);
            if (flying) swimming = false;
            else if (swimming) swimming = sprinting && inWater;
            else swimming = sprinting && eyeInWater && inWater;
            updatePose(world, sneak);
        } else {
            swimming = false; currentHeight = HEIGHT; currentEyeHeight = sneak ? 1.54F : 1.62F;
        }

        boolean movingSlowly = modern && currentHeight <= 1.55 && !swimming;
        sprinting = !blockedHorizontally && (sprint || (sprinting && !wasOnGround)) && fwd > 0.0 && (flying || (!movingSlowly && !sneak) || (modern && swimming));

        double effGravity = (mod.slowFalling && vy <= 0.0) ? Math.min(mod.gravity, 0.01D) : mod.gravity;

        if (flying) {
            if (jump) vy += 0.15;
            if (sneak) vy -= 0.15;
            accelerate(strafe, fwd, sprinting ? 0.10 : 0.05, modern);
            boolean hitH = moveWithCollisions(world, vx, vy, vz, false, mod, modern, strafe, fwd, effGravity);
            blockedHorizontally = hitH && (!modern || !minorHitH);
            if (blockedHorizontally) sprinting = false;
            vx *= 0.91; vz *= 0.91; vy *= 0.6;
            if (onGround && !jump) flying = false;
            if (!modern) legacyAirSpeed = sprinting ? 0.026F : 0.02F;
            return;
        }

        if (modern) {
            fwd *= 0.98; strafe *= 0.98;
            if (movingSlowly) { fwd *= mod.sneakSpeedFactor; strafe *= mod.sneakSpeedFactor; }
            double len = Math.hypot(strafe, fwd);
            if (len > 0.0) {
                double ux = strafe / len, uz = fwd / len;
                double d = 1.0 / Math.max(Math.abs(ux), Math.abs(uz));
                double s = Math.min(len * d, 1.0);
                strafe = ux * s; fwd = uz * s;
            }
        } else {
            if (sneak) { fwd *= 0.3; strafe *= 0.3; }
            fwd *= 0.98; strafe *= 0.98;
        }

        if (jumpTicks > 0) jumpTicks--;
        if (!jump) jumpTicks = 0;

        int bx = Vec3d.floor(x), bz = Vec3d.floor(z), byFeet = Vec3d.floor(y), byUnder = Vec3d.floor(y - 0.500001);
        float speedFactor = blockSpeedFactor(world, bx, byFeet, bz, byUnder, modern);
        float jumpFactor = Math.min(world.blockJumpFactor(bx, byFeet, bz), world.blockJumpFactor(bx, byUnder, bz));

        if (inWater || inLava) {
            if (inWater) applyWaterCurrent(world, modern);
            if (jump) {
                if (modern && inWater && wasOnGround && waterHeight <= 0.4) {
                    if (jumpTicks == 0) { triggerJump(mod, jumpFactor, true); jumpTicks = 10; }
                } else if (modern && inLava && wasOnGround && lavaHeight <= 0.4) {
                    if (jumpTicks == 0) { triggerJump(mod, jumpFactor, true); jumpTicks = 10; }
                } else {
                    vy += 0.03999999910593033D;
                }
            }
            if (modern && swimming) {
                double lookY = -Math.sin(Math.toRadians(pitch));
                double k = lookY < -0.2 ? 0.085 : 0.06;
                if (lookY <= 0.0 || jump || world.fluidSurfaceY(Vec3d.floor(x), Vec3d.floor(y + 0.9), Vec3d.floor(z), true) > 0.0) {
                    vy += (lookY - vy) * k;
                }
            }
            double drag = inWater ? (modern && mod.dolphinsGrace ? 0.96 : (modern && sprinting ? 0.9 : 0.8)) : 0.5;
            double accel = 0.02;
            if (inWater && mod.waterEfficiency > 0.0F) {
                float eff = wasOnGround ? mod.waterEfficiency : mod.waterEfficiency * 0.5F;
                double groundMove = sprinting ? mod.baseWalkSpeed * 1.3 : mod.baseWalkSpeed;
                drag += (0.54600006F - drag) * eff;
                accel += (groundMove - accel) * eff;
            }
            accelerate(strafe, fwd, accel, modern);
            if (inWater && modern) applyBubbleColumn(world, Vec3d.floor(x), Vec3d.floor(y), Vec3d.floor(z), true);
            boolean wasFalling = vy <= 0.0;
            double preY = y;
            boolean hitH = moveWithCollisions(world, vx, vy, vz, false, mod, modern, strafe, fwd, effGravity);
            blockedHorizontally = hitH && (!modern || !minorHitH);
            if (blockedHorizontally) sprinting = false;
            if (hitH && world.isClimbable(Vec3d.floor(x), Vec3d.floor(y), Vec3d.floor(z))) vy = 0.2;
            if (inWater) {
                vx *= drag; vy *= 0.800000011920929D; vz *= drag;
                if (modern) vy = fluidFallingAdjustedY(effGravity, wasFalling, vy);
                else vy -= 0.02;
            } else {
                boolean shallow = modern && lavaHeight <= 0.4;
                vx *= 0.5; vy *= shallow ? 0.800000011920929D : 0.5; vz *= 0.5;
                if (shallow) vy = fluidFallingAdjustedY(effGravity, wasFalling, vy);
                vy -= modern ? effGravity / 4.0 : 0.02;
            }
            if (hitH && isFree(world, playerBoxAt(x, y, z).offset(vx, vy + 0.6000000238418579D - y + preY, vz))) vy = 0.30000001192092896D;
        } else {
            if (wasOnGround && jump && jumpTicks == 0) {
                triggerJump(mod, jumpFactor, modern);
                jumpTicks = 10;
            }
            int bySlip = modern ? byUnder : (byFeet - 1);
            float rawSlip = wasOnGround ? world.blockSlipperiness(bx, bySlip, bz) : 1.0F;
            double slip = wasOnGround ? rawSlip * 0.91F : 0.91F;
            double groundMove = sprinting ? mod.baseWalkSpeed * 1.3 : mod.baseWalkSpeed;
            double accel;
            if (wasOnGround) {
                if (modern) accel = rawSlip > 0.6F ? groundMove * (0.21600002F / (rawSlip * rawSlip * rawSlip)) : groundMove;
                else accel = groundMove * (0.16277136F / (slip * slip * slip));
            } else {
                accel = modern ? (sprinting ? 0.025999999F : 0.02F) : legacyAirSpeed;
            }
            accelerate(strafe, fwd, accel, modern);

            int lbx = Vec3d.floor(x), lby = Vec3d.floor(y), lbz = Vec3d.floor(z);
            boolean onLadder = world.isClimbable(lbx, lby, lbz);
            boolean powderSnowClimb = modern && mod.canWalkOnPowderSnow && checkRegion(world, playerBoxAt(x, y, z), 4);
            if (onLadder) {
                vx = clamp(vx, -0.15, 0.15); vz = clamp(vz, -0.15, 0.15);
                if (vy < -0.15) vy = -0.15;
                if (sneaking && vy < 0.0 && !(modern && world.isScaffolding(lbx, lby, lbz))) vy = 0.0;
            }
            double dropCheck = modern ? STEP_HEIGHT : 1.0;
            if (wasOnGround && sneaking) {
                double[] clipped = clipSneakEdge(world, vx, vz, dropCheck);
                vx = clipped[0]; vz = clipped[1];
            }
            boolean hitH = moveWithCollisions(world, vx, vy, vz, true, mod, modern, strafe, fwd, effGravity);
            blockedHorizontally = hitH && (!modern || !minorHitH);
            if (blockedHorizontally) sprinting = false;
            if (modern) speedFactor = blockSpeedFactor(world, Vec3d.floor(x), Vec3d.floor(y), Vec3d.floor(z), Vec3d.floor(y - 0.500001), true);

            if (!modern && checkRegion(world, playerBoxAt(x, y, z).contract(0.001), 5)) {
                vx *= 0.4; vz *= 0.4;
            }
            if (onGround && world.isSlime(Vec3d.floor(x), Vec3d.floor(y - 0.2), Vec3d.floor(z)) && Math.abs(vy) < 0.1 && !sneaking) {
                double slow = 0.4 + Math.abs(vy) * 0.2; vx *= slow; vz *= slow;
            }
            if (world.isClimbable(Vec3d.floor(x), Vec3d.floor(y), Vec3d.floor(z)) && (hitH || (modern && jump))) vy = 0.2;
            else if (powderSnowClimb && (hitH || jump)) vy = 0.2;

            if (mod.levitationAmp >= 0) {
                vy += (0.05D * (mod.levitationAmp + 1) - vy) * 0.2D;
            } else {
                vy -= effGravity;
            }
            vy *= 0.9800000190734863D;
            if (modern) applyBubbleColumn(world, Vec3d.floor(x), Vec3d.floor(y), Vec3d.floor(z), false);

            if (modern && !onGround && isSlidingOnHoney(world)) {
                double oldDy = vy / 0.9800000190734863D + 0.08D;
                if (oldDy < -0.08D) {
                    if (oldDy < -0.13D) { double scale = -0.05D / oldDy; vx *= scale; vz *= scale; }
                    vy = (-0.05D - 0.08D) * 0.9800000190734863D;
                }
            }
            vx *= slip * speedFactor; vz *= slip * speedFactor;
        }
        if (!modern) legacyAirSpeed = sprinting ? 0.026F : 0.02F;
    }

    /** Detaches camera physics into NoClip free flight (0 world collisions, 0 packets). */
    public void tickFreecam(boolean forward, boolean back, boolean left, boolean right,
                            boolean jump, boolean sneak, boolean sprint, double speedMultiplier) {
        prevX = x; prevY = y; prevZ = z; prevYaw = yaw; prevPitch = pitch;
        double mult = clamp(speedMultiplier, 0.25, 5.0);
        double fwd = (forward ? 1.0 : 0.0) - (back ? 1.0 : 0.0), strafe = (left ? 1.0 : 0.0) - (right ? 1.0 : 0.0);
        double hLen = Math.hypot(strafe, fwd);
        if (hLen > 1.0) { strafe /= hLen; fwd /= hLen; }
        double hAccel = 0.22 * mult * (sprint ? 2.0 : 1.0), vAccel = 0.20 * mult * (sprint ? 1.5 : 1.0);
        float rad = (float) (yaw * Math.PI / 180.0);
        double sn = Math.sin(rad), cs = Math.cos(rad);
        vx += (strafe * cs - fwd * sn) * hAccel;
        vz += (fwd * cs + strafe * sn) * hAccel;
        vy += ((jump ? 1.0 : 0.0) - (sneak ? 1.0 : 0.0)) * vAccel;
        vx *= 0.6; vy *= 0.6; vz *= 0.6;
        if (Math.abs(vx) < 1.0E-4) vx = 0.0;
        if (Math.abs(vy) < 1.0E-4) vy = 0.0;
        if (Math.abs(vz) < 1.0E-4) vz = 0.0;
        x += vx; y += vy; z += vz;
        onGround = false; sneaking = false; sprinting = sprint; flying = true; swimming = false;
        currentHeight = HEIGHT; currentEyeHeight = 1.62F;
    }

    private void triggerJump(Modifiers mod, float jumpFactor, boolean modern) {
        float jp = mod.jumpStrength * jumpFactor + mod.jumpBoost;
        if (modern) { if (jp > 1.0E-5F) vy = Math.max(jp, vy); }
        else vy = jp;
        if (sprinting) {
            float rad = yaw * 0.017453292F;
            vx -= sin(rad, modern) * 0.2D;
            vz += cos(rad, modern) * 0.2D;
        }
    }

    private double fluidFallingAdjustedY(double effGravity, boolean falling, double curY) {
        if (effGravity == 0.0 || sprinting) return curY;
        double d = (falling && Math.abs(curY - 0.005D) >= 0.003D && Math.abs(curY - effGravity / 16.0D) < 0.003D)
                ? -0.003D : curY - effGravity / 16.0D;
        return d;
    }

    private void applyBubbleColumn(WorldView w, int bx, int by, int bz, boolean inWater) {
        if (inWater) {
            int drag = w.bubbleColumnDrag(bx, by, bz);
            if (drag == 0) drag = w.bubbleColumnDrag(bx, by + 1, bz);
            if (drag > 0) vy = Math.min(0.7, vy + 0.06);
            else if (drag < 0) vy = Math.max(-0.3, vy - 0.03);
        } else if (w.isLoaded(bx, by, bz) && !w.isWater(bx, by, bz) && !w.isLava(bx, by, bz) && w.collisionBoxes(bx, by, bz).isEmpty()) {
            int below = w.bubbleColumnDrag(bx, by - 1, bz);
            if (below > 0) vy = Math.min(1.8, vy + 0.1);
            else if (below < 0) vy = Math.max(-0.9, vy - 0.03);
        }
    }

    private float blockSpeedFactor(WorldView w, int bx, int byFeet, int bz, int byUnder, boolean modern) {
        if (!modern) return 1.0F; // 1.8.9 Soul Sand slows only on intersection after move.
        if (w.isWaterOrBubble(bx, byFeet, bz)) return 1.0F;
        float sf = w.blockSpeedFactor(bx, byFeet, bz);
        return sf == 1.0F ? w.blockSpeedFactor(bx, byUnder, bz) : sf;
    }

    private double[] clipSneakEdge(WorldView world, double dx, double dz, double dropCheck) {
        double step = 0.05;
        while (dx != 0.0 && gatherColliders(world, playerBoxAt(x + dx, y, z).offset(0, -dropCheck, 0)).isEmpty())
            dx = Math.abs(dx) <= step ? 0.0 : dx + (dx > 0 ? -step : step);
        while (dz != 0.0 && gatherColliders(world, playerBoxAt(x, y, z + dz).offset(0, -dropCheck, 0)).isEmpty())
            dz = Math.abs(dz) <= step ? 0.0 : dz + (dz > 0 ? -step : step);
        while (dx != 0.0 && dz != 0.0 && gatherColliders(world, playerBoxAt(x + dx, y, z + dz).offset(0, -dropCheck, 0)).isEmpty()) {
            dx = Math.abs(dx) <= step ? 0.0 : dx + (dx > 0 ? -step : step);
            dz = Math.abs(dz) <= step ? 0.0 : dz + (dz > 0 ? -step : step);
        }
        return new double[] { dx, dz };
    }

    private void accelerate(double strafe, double fwd, double accel, boolean modern) {
        if (!modern) {
            float fs = (float) strafe, ff = (float) fwd, fa = (float) accel;
            float dSq = fs * fs + ff * ff;
            if (dSq < 1.0E-4F) return;
            float norm = (float) Math.sqrt(dSq);
            if (norm < 1.0F) norm = 1.0F;
            float scale = fa / norm, s = fs * scale, f = ff * scale;
            float rad = yaw * (float) Math.PI / 180.0F;
            float sn = sin18(rad), cs = cos18(rad);
            vx += (double) (s * cs - f * sn);
            vz += (double) (f * cs + s * sn);
            return;
        }
        double dSq = strafe * strafe + fwd * fwd;
        if (dSq < 1e-4) return;
        double norm = Math.sqrt(dSq);
        if (norm < 1.0) norm = 1.0;
        double scale = accel / norm, s = strafe * scale, f = fwd * scale;
        float rad = (float) (yaw * Math.PI / 180.0);
        double sn = sin26(rad), cs = cos26(rad);
        vx += s * cs - f * sn;
        vz += f * cs + s * sn;
    }

    private void applyWaterCurrent(WorldView w, boolean modern) {
        double fx = 0, fy = 0, fz = 0;
        Box r = fluidQueryBox(true, modern);
        for (int bx = Vec3d.floor(r.minX); bx <= Vec3d.floor(r.maxX); bx++)
            for (int bz = Vec3d.floor(r.minZ); bz <= Vec3d.floor(r.maxZ); bz++)
                for (int by = Math.max(w.minY(), Vec3d.floor(r.minY)); by <= Math.min(w.maxY() - 1, Vec3d.floor(r.maxY)); by++) {
                    Vec3d f = w.fluidFlow(bx, by, bz);
                    if (f != null) { fx += f.x; fy += f.y; fz += f.z; }
                }
        double len = Math.sqrt(fx * fx + fy * fy + fz * fz);
        if (len > 0.0) { vx += fx / len * 0.014; vy += fy / len * 0.014; vz += fz / len * 0.014; }
    }

    private boolean moveWithCollisions(WorldView world, double dx, double dy, double dz, boolean allowBounce,
                                       Modifiers mod, boolean modern, double inStrafe, double inFwd, double effGravity) {
        boolean wasStuck = stuckX > 0.0;
        if (wasStuck) {
            dx *= stuckX; dy *= stuckY; dz *= stuckZ;
            vx = 0.0; vy = 0.0; vz = 0.0;
            stuckX = stuckY = stuckZ = 0.0;
        }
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

        boolean hitV = Math.abs(dy - ody) > 1e-9;
        boolean allowStep = wasGround || (ody < 0.0 && hitV);
        if (allowStep && (Math.abs(odx - dx) > 1e-9 || Math.abs(odz - dz) > 1e-9)) {
            if (modern) {
                Box expand = start.expand(odx, STEP_HEIGHT, odz);
                if (!wasGround) expand = expand.expand(0, -1.0E-5, 0);
                List<Box> sc = gatherColliders(world, expand);
                double[] stepResult = stepUpModern(start, b, sc, odx, odz, dy, dx, dz, zFirst);
                if (stepResult != null) {
                    dx = stepResult[0]; dy = stepResult[1]; dz = stepResult[2];
                    b = start.offset(dx, dy, dz);
                }
            } else {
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
        }

        x = (b.minX + b.maxX) * 0.5; y = b.minY; z = (b.minZ + b.maxZ) * 0.5;
        onGround = ody < 0.0 && Math.abs(dy - ody) > 1e-9;
        boolean cx = Math.abs(dx - odx) > 1e-9, cz = Math.abs(dz - odz) > 1e-9;
        minorHitH = modern && (cx || cz) && isHorizontalCollisionMinor(dx, dz, inStrafe, inFwd);
        if (cx) vx = 0.0;
        if (cz) vz = 0.0;
        if (Math.abs(dy - ody) > 1e-9) {
            int sbx = Vec3d.floor(x), sby = Vec3d.floor(y - 0.2), sbz = Vec3d.floor(z);
            if (!modern) {
                if (allowBounce && !wasStuck && !sneaking && ody < 0.0 && world.isSlime(sbx, sby, sbz)) vy = -vy;
                else vy = 0.0;
            } else {
                boolean suppress = !allowBounce || wasStuck || sneaking || -ody <= effGravity || world.suppressesBounce(sbx, sby, sbz);
                float bounce = (!suppress && onGround) ? world.blockBounceRestitution(sbx, sby, sbz) : 0.0F;
                if (bounce > 0.0F && ody < 0.0) {
                    double frac = Math.max(0.0, Math.min(1.0, dy / ody));
                    double gravAdj = frac * effGravity;
                    double dragAdj = 1.0 + frac * (0.98 - 1.0);
                    vy = (gravAdj - vy) * dragAdj * bounce;
                } else {
                    vy = 0.0;
                }
            }
        }
        updateStuckFromBlocks(world, b, modern);
        return cx || cz;
    }

    private double[] stepUpModern(Box start, Box collided, List<Box> sc, double odx, double odz, double dy, double dx, double dz, boolean zFirst) {
        TreeSet<Double> heights = new TreeSet<Double>();
        for (Box c : sc) {
            double h = c.maxY - start.minY;
            if (h >= 0.0 && Math.abs(h - dy) > 1e-7 && h <= STEP_HEIGHT + 1e-7) heights.add(h);
        }
        double curHorizSq = dx * dx + dz * dz;
        for (double stepH : heights) {
            double sdx = odx, sdz = odz;
            Box upBox = start.offset(0, stepH, 0);
            if (zFirst) {
                for (Box c : sc) sdz = c.clipZ(upBox, sdz);
                upBox = upBox.offset(0, 0, sdz);
                for (Box c : sc) sdx = c.clipX(upBox, sdx);
            } else {
                for (Box c : sc) sdx = c.clipX(upBox, sdx);
                upBox = upBox.offset(sdx, 0, 0);
                for (Box c : sc) sdz = c.clipZ(upBox, sdz);
            }
            double yUp = stepH;
            for (Box c : sc) yUp = c.clipY(start, yUp);
            if (yUp < stepH - 1e-7) {
                Box up2 = start.offset(0, yUp, 0);
                double sdx2 = odx, sdz2 = odz;
                if (zFirst) {
                    for (Box c : sc) sdz2 = c.clipZ(up2, sdz2);
                    up2 = up2.offset(0, 0, sdz2);
                    for (Box c : sc) sdx2 = c.clipX(up2, sdx2);
                } else {
                    for (Box c : sc) sdx2 = c.clipX(up2, sdx2);
                    up2 = up2.offset(sdx2, 0, 0);
                    for (Box c : sc) sdz2 = c.clipZ(up2, sdz2);
                }
                sdx = sdx2; sdz = sdz2;
                double sdy = -yUp;
                Box finalUp = start.offset(sdx, yUp, sdz);
                for (Box c : sc) sdy = c.clipY(finalUp, sdy);
                if (sdx * sdx + sdz * sdz > curHorizSq) return new double[] { sdx, yUp + sdy, sdz };
            } else {
                Box finalUp = start.offset(sdx, stepH, sdz);
                // Ensure horizontal position at stepH doesn't intersect colliders before dropping down
                double checkY = 0.0;
                boolean blocked = false;
                for (Box c : sc) if (c.intersects(finalUp)) { blocked = true; break; }
                if (!blocked) {
                    double sdy = -stepH;
                    for (Box c : sc) sdy = c.clipY(finalUp, sdy);
                    if (sdx * sdx + sdz * sdz > curHorizSq) return new double[] { sdx, stepH + sdy, sdz };
                }
            }
        }
        return null;
    }

    private boolean isHorizontalCollisionMinor(double actualDx, double actualDz, double strafe, double fwd) {
        float rad = yaw * 0.017453292F;
        double sn = sin26(rad), cs = cos26(rad);
        double worldX = strafe * cs - fwd * sn;
        double worldZ = fwd * cs + strafe * sn;
        double inSq = worldX * worldX + worldZ * worldZ;
        double mvSq = actualDx * actualDx + actualDz * actualDz;
        if (inSq < 1.0E-5 || mvSq < 1.0E-5) return false;
        double dot = worldX * actualDx + worldZ * actualDz;
        double angle = Math.acos(clamp(dot / Math.sqrt(inSq * mvSq), -1.0, 1.0));
        return angle < 0.13962634F; // 8 degrees in MC 26.3 LocalPlayer
    }

    private void updateStuckFromBlocks(WorldView w, Box box, boolean modern) {
        Box b = box.contract(1.0E-7);
        for (int bx = Vec3d.floor(b.minX); bx <= Vec3d.floor(b.maxX); bx++)
            for (int bz = Vec3d.floor(b.minZ); bz <= Vec3d.floor(b.maxZ); bz++)
                for (int by = Math.max(w.minY(), Vec3d.floor(b.minY)); by <= Math.min(w.maxY() - 1, Vec3d.floor(b.maxY)); by++) {
                    if (w.isCobweb(bx, by, bz)) { stuckX = 0.25; stuckY = 0.05000000074505806D; stuckZ = 0.25; return; }
                    if (modern && w.isSweetBerryBush(bx, by, bz)) { stuckX = 0.800000011920929D; stuckY = 0.75D; stuckZ = 0.800000011920929D; return; }
                    if (modern && w.isPowderSnow(bx, by, bz)) { stuckX = 0.9; stuckY = 1.5; stuckZ = 0.9; return; }
                }
    }

    private void updatePose(WorldView w, boolean sneak) {
        if (!canFitHeight(w, SWIM_HEIGHT)) return;
        double desired = swimming ? SWIM_HEIGHT : (sneak && !flying ? CROUCH_HEIGHT : HEIGHT);
        if (canFitHeight(w, desired)) currentHeight = desired;
        else if (canFitHeight(w, CROUCH_HEIGHT)) currentHeight = CROUCH_HEIGHT;
        else currentHeight = SWIM_HEIGHT;
        currentEyeHeight = currentHeight <= 0.65 ? 0.4F : currentHeight <= 1.55 ? 1.27F : 1.62F;
    }

    private boolean canFitHeight(WorldView w, double h) {
        return gatherColliders(w, new Box(x - HALF_WIDTH, y, z - HALF_WIDTH, x + HALF_WIDTH, y + h, z + HALF_WIDTH).contract(1.0E-7)).isEmpty();
    }

    private boolean isSlidingOnHoney(WorldView w) {
        int minX = Vec3d.floor(x - HALF_WIDTH - 0.1), maxX = Vec3d.floor(x + HALF_WIDTH + 0.1);
        int minZ = Vec3d.floor(z - HALF_WIDTH - 0.1), maxZ = Vec3d.floor(z + HALF_WIDTH + 0.1);
        int minY = Math.max(w.minY(), Vec3d.floor(y - 0.05)), maxY = Math.min(w.maxY() - 1, Vec3d.floor(y + currentHeight));
        for (int bx = minX; bx <= maxX; bx++)
            for (int bz = minZ; bz <= maxZ; bz++)
                for (int by = minY; by <= maxY; by++) {
                    if (!w.isHoney(bx, by, bz)) continue;
                    double dx = Math.abs(bx + 0.5 - x), dz = Math.abs(bz + 0.5 - z);
                    if (dx + 1.0E-7 > 0.4375 + HALF_WIDTH || dz + 1.0E-7 > 0.4375 + HALF_WIDTH) return true;
                }
        return false;
    }

    private boolean isEyeInWater(WorldView w) {
        double eyeCheckY = y + currentEyeHeight - 0.11111111F;
        int bx = Vec3d.floor(x), by = Vec3d.floor(eyeCheckY), bz = Vec3d.floor(z);
        double surf = w.fluidSurfaceY(bx, by, bz, true);
        return surf > 0.0 && eyeCheckY < surf;
    }

    private Box fluidQueryBox(boolean water, boolean modern) {
        double padY = (!modern || !water) ? (modern ? 0.001 : 0.4000000059604645D) : 0.001;
        double padXZ = modern ? 0.001 : 0.001;
        return new Box(x - HALF_WIDTH + padXZ, y + padY, z - HALF_WIDTH + padXZ,
                x + HALF_WIDTH - padXZ, y + currentHeight - padY, z + HALF_WIDTH - padXZ);
    }

    private boolean inLegacyFluid(WorldView w, boolean water) {
        Box r = fluidQueryBox(water, false);
        int maxBy = Math.min(w.maxY() - 1, Vec3d.floor(r.maxY));
        for (int bx = Vec3d.floor(r.minX); bx <= Vec3d.floor(r.maxX); bx++)
            for (int bz = Vec3d.floor(r.minZ); bz <= Vec3d.floor(r.maxZ); bz++)
                for (int by = Math.max(w.minY(), Vec3d.floor(r.minY)); by <= maxBy; by++) {
                    double surf = w.fluidSurfaceY(bx, by, bz, water);
                    if (surf > 0.0 && r.minY < surf) return true;
                }
        return false;
    }

    private double fluidDepth(WorldView w, boolean water) {
        Box b = playerBoxAt(x, y, z).contract(0.001);
        double maxH = 0.0;
        for (int bx = Vec3d.floor(b.minX); bx <= Vec3d.floor(b.maxX); bx++)
            for (int bz = Vec3d.floor(b.minZ); bz <= Vec3d.floor(b.maxZ); bz++)
                for (int by = Math.max(w.minY(), Vec3d.floor(b.minY)); by <= Math.min(w.maxY() - 1, Vec3d.floor(b.maxY)); by++) {
                    double surf = w.fluidSurfaceY(bx, by, bz, water);
                    if (surf >= b.minY) {
                        double h = Math.max(surf - b.minY, maxH);
                        if (h > maxH) maxH = h;
                    }
                }
        return maxH;
    }

    private boolean checkRegion(WorldView w, Box box, int kind) {
        for (int bx = Vec3d.floor(box.minX); bx <= Vec3d.floor(box.maxX); bx++)
            for (int bz = Vec3d.floor(box.minZ); bz <= Vec3d.floor(box.maxZ); bz++)
                for (int by = Math.max(w.minY(), Vec3d.floor(box.minY)); by <= Math.min(w.maxY() - 1, Vec3d.floor(box.maxY)); by++) {
                    if (kind == 1 && w.isWater(bx, by, bz)) return true;
                    if (kind == 2 && w.isLava(bx, by, bz)) return true;
                    if (kind == 4 && w.isPowderSnow(bx, by, bz)) return true;
                    if (kind == 5 && w.isSoulSand(bx, by, bz)) return true;
                }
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
    private Box playerBoxAt(double px, double py, double pz) { return new Box(px - HALF_WIDTH, py, pz - HALF_WIDTH, px + HALF_WIDTH, py + currentHeight, pz + HALF_WIDTH); }
    private static float clampPitch(float p) { return Math.max(-90.0F, Math.min(90.0F, p)); }

    public double prevX() { return prevX; } public double prevY() { return prevY; } public double prevZ() { return prevZ; }
    public double x() { return x; } public double y() { return y; } public double z() { return z; }
    public double height() { return currentHeight; }
    public float yaw() { return yaw; } public float pitch() { return pitch; }
    public boolean onGround() { return onGround; } public boolean sneaking() { return sneaking; }
    public boolean sprinting() { return sprinting; } public boolean flying() { return flying; } public boolean swimming() { return swimming; }
    public float eyeHeight() { return currentEyeHeight; }
    public double interpolatedX(float pt) { return prevX + (x - prevX) * pt; }
    public double interpolatedY(float pt) { return prevY + (y - prevY) * pt; }
    public double interpolatedZ(float pt) { return prevZ + (z - prevZ) * pt; }
    public float interpolatedYaw(float pt) { return yaw; }
    public float interpolatedPitch(float pt) { return pitch; }
    public Vec3d position() { return new Vec3d(x, y, z); }
    public Vec3d eyePosition(float pt) { return new Vec3d(interpolatedX(pt), interpolatedY(pt) + currentEyeHeight, interpolatedZ(pt)); }
    public Vec3d lookVector() {
        double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch), cp = Math.cos(pr);
        return new Vec3d(-Math.sin(yr) * cp, -Math.sin(pr), Math.cos(yr) * cp);
    }
    public Checkpoint currentCheckpoint() { return new Checkpoint(x, y, z, yaw, pitch); }
}
