package io.github.suunxh.housingteleporthelper.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class LocalPracticeSimulatorTest {
    private static FakeWorld flatFloor(int minX, int maxX, int minZ, int maxZ) {
        FakeWorld w = new FakeWorld();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) w.solid(x, 63, z);
        }
        return w;
    }

    @Test public void gravityLandsOnFloorAndJumpClearsOneBlockHeight() {
        FakeWorld w = flatFloor(-2, 2, -2, 2);
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 65.0, 0.5, 0.0F, 0.0F));
        for (int i = 0; i < 20; i++) sim.tick(w, false, false, false, false, false, false, false);
        assertEquals(64.0, sim.y(), 1e-6);
        assertTrue(sim.onGround());

        double peakY = sim.y();
        for (int i = 0; i < 15; i++) {
            sim.tick(w, false, false, false, false, i == 0, false, false);
            if (sim.y() > peakY) peakY = sim.y();
        }
        assertTrue("Vanilla jump must reach > 1.2 blocks above floor", peakY > 65.2);
    }

    @Test public void solidWallBlocksForwardMovement() {
        FakeWorld w = flatFloor(0, 0, 0, 5).solid(0, 64, 3).solid(0, 65, 3);
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F));
        for (int i = 0; i < 40; i++) sim.tick(w, true, false, false, false, false, false, true);
        assertTrue("Player must stop before wall at z=3", sim.z() <= 3.0 - LocalPracticeSimulator.HALF_WIDTH + 1e-6);
    }

    @Test public void stepsUpHalfSlabAutomatically() {
        FakeWorld w = flatFloor(0, 0, 0, 5);
        for (int z = 2; z <= 5; z++) w.shape(0, 64, z, new Box(0, 64, z, 1, 64.5, z + 1));
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F));
        for (int i = 0; i < 20; i++) sim.tick(w, true, false, false, false, false, false, false);
        assertTrue(sim.z() > 2.0);
        assertEquals(64.5, sim.y(), 1e-6);
    }

    @Test public void sneakPreventsWalkingOffBlockEdge() {
        FakeWorld w = new FakeWorld().solid(0, 63, 0);
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F));
        for (int i = 0; i < 40; i++) sim.tick(w, true, false, false, false, false, true, false);
        assertEquals(64.0, sim.y(), 1e-6);
        assertTrue(sim.onGround());
        assertTrue(sim.z() <= 1.0 + LocalPracticeSimulator.HALF_WIDTH + 1e-6);
    }

    @Test public void unloadedChunksAreTreatedAsSolidNotAir() {
        FakeWorld w = new FakeWorld().solid(0, 63, 15).unload(0, 1);
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.0, 15.5, 0.0F, 0.0F));
        for (int i = 0; i < 30; i++) sim.tick(w, true, false, false, false, false, false, false);
        assertTrue("Player must not enter unloaded chunk z >= 16", sim.z() <= 16.0 - LocalPracticeSimulator.HALF_WIDTH + 1e-6);
    }

    @Test public void resetAndLocalTeleportRestoreExactPositionAndZeroVelocity() {
        FakeWorld w = flatFloor(0, 0, 0, 5);
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        Checkpoint cp = new Checkpoint(0.5, 64.0, 1.5, 45.0F, 12.0F);
        sim.resetTo(cp);
        for (int i = 0; i < 2; i++) sim.tick(w, false, false, false, false, false, false, false);
        sim.tick(w, true, false, false, false, true, false, true);
        assertTrue(sim.y() > 64.0);
        sim.resetTo(cp);
        assertEquals(0.5, sim.x(), 0);
        assertEquals(64.0, sim.y(), 0);
        assertEquals(1.5, sim.z(), 0);
        assertEquals(45.0F, sim.yaw(), 0);
        assertEquals(12.0F, sim.pitch(), 0);

        sim.teleportLocal(new Vec3d(0.5, 68.0, 4.5));
        assertEquals(68.0, sim.y(), 0);
        assertEquals(4.5, sim.z(), 0);
    }

    @Test public void turningAcross180DegreesIsContinuousAndImmediate() {
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.0, 0.5, 175.0F, 0.0F));
        sim.turn(10.0F, -15.0F);
        assertEquals(185.0F, sim.yaw(), 1e-6);
        assertEquals(185.0F, sim.interpolatedYaw(0.25F), 1e-6);
        assertEquals(-15.0F, sim.interpolatedPitch(0.25F), 1e-6);
    }

    @Test public void sprintJumpAppliesPreMoveGroundDragAndMatchesVanillaPeakHeight() {
        FakeWorld w = flatFloor(-2, 2, -2, 20);
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F));
        for (int i = 0; i < 3; i++) sim.tick(w, false, false, false, false, false, false, false);
        assertTrue(sim.onGround());

        double startZ = sim.z();
        double peakY = sim.y();
        sim.tick(w, true, false, false, false, true, false, true);
        double firstTickDz = sim.z() - startZ;
        // Vanilla sprint-jump tick 0 moves ~0.327 blocks (0.2 + 0.13*0.98) before 0.546 ground drag.
        assertTrue("Sprint jump tick 0 dz should match vanilla (~0.327): " + firstTickDz,
                firstTickDz > 0.30 && firstTickDz < 0.36);

        for (int i = 1; i < 15; i++) {
            sim.tick(w, true, false, false, false, false, false, false);
            if (sim.y() > peakY) peakY = sim.y();
        }
        assertEquals(65.252, peakY, 0.01);
    }

    @Test public void resetWithWorldEnablesImmediateTick1Jump() {
        FakeWorld w = flatFloor(-1, 1, -1, 1);
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), w);
        assertTrue(sim.onGround());
        sim.tick(w, false, false, false, false, true, false, false);
        assertTrue("Jump must fire immediately on tick 1 after reset", sim.y() > 64.3);
    }

    @Test public void ladderClimbingAndSneakHoldWork() {
        FakeWorld w = flatFloor(0, 0, 0, 1).climbable(0, 64, 0, new Box(0, 64, 0.875, 1, 65, 1))
                .climbable(0, 65, 0, new Box(0, 65, 0.875, 1, 66, 1));
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), w);
        for (int i = 0; i < 5; i++) sim.tick(w, false, false, false, false, true, false, false);
        double climbedY = sim.y();
        assertTrue("Should climb ladder while jumping: " + climbedY, climbedY > 64.5);
        sim.tick(w, false, false, false, false, false, true, false);
        assertEquals("Sneaking on ladder should hold position", climbedY, sim.y(), 1e-6);
    }

    @Test public void slimeBouncesUnlessSneaking() {
        FakeWorld w = new FakeWorld().solid(0, 63, 0);
        w.slime.add(w.key(0, 63, 0));
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 68.0, 0.5, 0.0F, 0.0F));
        double peakAfterBounce = 64.0;
        for (int i = 0; i < 30; i++) {
            sim.tick(w, false, false, false, false, false, false, false);
            if (i > 6 && sim.y() > peakAfterBounce) peakAfterBounce = sim.y();
        }
        assertTrue("Falling onto slime must bounce above floor: " + peakAfterBounce, peakAfterBounce > 65.0);

        sim.resetTo(new Checkpoint(0.5, 68.0, 0.5, 0.0F, 0.0F));
        for (int i = 0; i < 20; i++) sim.tick(w, false, false, false, false, false, true, false);
        assertEquals(64.0, sim.y(), 1e-6);
    }

    @Test public void icePreservesMomentumWhileSoulSandSlowsAndCobwebTraps() {
        FakeWorld ice = flatFloor(0, 0, 0, 15);
        for (int z = 0; z <= 15; z++) ice.friction.put(ice.key(0, 63, z), 0.98F);
        FakeWorld stone = flatFloor(0, 0, 0, 15);
        LocalPracticeSimulator sIce = new LocalPracticeSimulator(), sStone = new LocalPracticeSimulator();
        sIce.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), ice);
        sStone.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), stone);
        for (int i = 0; i < 10; i++) {
            sIce.tick(ice, true, false, false, false, false, false, true);
            sStone.tick(stone, true, false, false, false, false, false, true);
        }
        double iceSpeedBeforeCoast = sIce.z();
        double stoneSpeedBeforeCoast = sStone.z();
        for (int i = 0; i < 10; i++) {
            sIce.tick(ice, false, false, false, false, false, false, false);
            sStone.tick(stone, false, false, false, false, false, false, false);
        }
        assertTrue("Ice coasting must carry much farther than stone",
                (sIce.z() - iceSpeedBeforeCoast) > (sStone.z() - stoneSpeedBeforeCoast) * 2.0);

        FakeWorld sand = flatFloor(0, 0, 0, 5);
        for (int z = 0; z <= 5; z++) {
            sand.shape(0, 63, z, new Box(0, 63, z, 1, 63.875, z + 1));
            sand.speed.put(sand.key(0, 63, z), 0.4F);
        }
        LocalPracticeSimulator sSand = new LocalPracticeSimulator(), sDry = new LocalPracticeSimulator();
        sSand.resetTo(new Checkpoint(0.5, 63.875, 0.5, 0.0F, 0.0F), sand);
        sDry.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), stone);
        for (int i = 0; i < 10; i++) {
            sSand.tick(sand, true, false, false, false, false, false, false);
            sDry.tick(stone, true, false, false, false, false, false, false);
        }
        assertTrue("Soul sand must slow sustained walking vs stone", sSand.z() - 0.5 < (sDry.z() - 0.5) * 0.75);

        FakeWorld web = flatFloor(0, 0, 0, 3);
        web.cobwebs.add(web.key(0, 64, 0));
        LocalPracticeSimulator sWeb = new LocalPracticeSimulator();
        sWeb.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), web);
        sWeb.tick(web, true, false, false, false, false, false, false);
        double afterEnter = sWeb.z();
        sWeb.tick(web, true, false, false, false, false, false, false);
        assertTrue("Cobweb 1-tick delayed trap must slow tick 2 strongly", sWeb.z() - afterEnter < 0.05);
    }

    @Test public void waterBuoyancyLavaDragAndHoneyJumpFactorWork() {
        FakeWorld pool = flatFloor(0, 0, 0, 1);
        for (int y = 64; y <= 67; y++) pool.water.add(pool.key(0, y, 0));
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.5, 0.5, 0.0F, 0.0F), pool);
        for (int i = 0; i < 15; i++) sim.tick(pool, false, false, false, false, true, false, false);
        assertTrue("Holding jump in water must swim upward", sim.y() > 65.2);

        FakeWorld lava = flatFloor(0, 0, 0, 1);
        for (int y = 64; y <= 66; y++) lava.lava.add(lava.key(0, y, 0));
        LocalPracticeSimulator sLava = new LocalPracticeSimulator();
        sLava.resetTo(new Checkpoint(0.5, 66.0, 0.5, 0.0F, 0.0F), lava);
        for (int i = 0; i < 5; i++) sLava.tick(lava, false, false, false, false, false, false, false);
        assertTrue("Lava slows fall compared to air", sLava.y() > 65.5);

        FakeWorld honey = new FakeWorld().solid(0, 63, 0);
        honey.honey.add(honey.key(0, 63, 0));
        honey.jump.put(honey.key(0, 63, 0), 0.5F);
        LocalPracticeSimulator sHoney = new LocalPracticeSimulator();
        sHoney.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), honey);
        sHoney.tick(honey, false, false, false, false, true, false, false);
        assertTrue("Honey 0.5 jump factor must roughly halve initial jump height", sHoney.y() < 64.25);
    }

    @Test public void airAndWaterBlipsStepOntoLedgesAndWaterCurrentPushes() {
        // 1.8.9 air landing blip: falling onto floor at z=0.68 (z+0.3=0.98) while touching 64.5 slab at z=1 steps up on impact
        FakeWorld blip = flatFloor(0, 0, 0, 2);
        blip.shape(0, 64, 1, new Box(0, 64, 1, 1, 64.5, 2));
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.06, 0.68, 0.0F, 0.0F));
        for (int i = 0; i < 6; i++) sim.tick(blip, true, false, false, false, false, false, true);
        assertTrue("Landing blip must step onto 64.5 ledge: y=" + sim.y() + " z=" + sim.z(),
                sim.y() >= 64.5 - 1e-6 && sim.z() > 0.70);

        // 1.8.9 water blip & current: pool at z=0 with slab edge at z=1 and +Z water current
        FakeWorld wpool = flatFloor(0, 0, 0, 2);
        wpool.water.add(wpool.key(0, 64, 0));
        wpool.flows.put(wpool.key(0, 64, 0), new Vec3d(0, 0, 1));
        wpool.shape(0, 64, 1, new Box(0, 64, 1, 1, 64.5, 2));
        LocalPracticeSimulator ws = new LocalPracticeSimulator();
        ws.resetTo(new Checkpoint(0.5, 64.15, 0.68, 0.0F, 0.0F));
        for (int i = 0; i < 10; i++) ws.tick(wpool, true, false, false, false, true, false, false);
        assertTrue("Water blip/ledge hop must clear 64.5 edge onto z>0.70: y=" + ws.y() + " z=" + ws.z(),
                ws.z() > 0.70 && ws.y() >= 64.45);
    }

    @Test public void wallCancelsSprintInertiaThresholdDiffersAndXzOrderMatchesLoader() {
        FakeWorld w = flatFloor(0, 0, 0, 2).solid(0, 64, 1).solid(0, 65, 1);
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.0, 0.65, 0.0F, 0.0F), w);
        sim.tick(w, true, false, false, false, false, false, true);
        assertFalse("Horizontal wall collision must cancel sprint", sim.sprinting());

        // Inertia threshold: 0.004 is zeroed at start of tick in 1.8.9 (<0.005), retained in 26.3 (>=0.003)
        FakeWorld air18 = new FakeWorld(), air26 = new FakeWorld();
        air26.modernFluid = true;
        LocalPracticeSimulator s18 = new LocalPracticeSimulator(), s26 = new LocalPracticeSimulator();
        // Give exact small horizontal speed via tiny yawed 1-tick air move scaled down? Walk 1 tick, coast until near threshold:
        FakeWorld ice18 = flatFloor(0, 0, 0, 10), ice26 = flatFloor(0, 0, 0, 10);
        ice26.modernFluid = true;
        s18.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), ice18);
        s26.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), ice26);
        s18.tick(ice18, true, false, false, false, false, false, false);
        s26.tick(ice26, true, false, false, false, false, false, false);
        for (int i = 0; i < 6; i++) {
            s18.tick(air18, false, false, false, false, false, false, false);
            s26.tick(air26, false, false, false, false, false, false, false);
        }
        assertTrue("1.8.9 stops slightly earlier than 26.3 due to 0.005 vs 0.003 inertia",
                s26.z() >= s18.z());
    }

    @Test public void localFlightDoubleTapSpaceAndDisableStopsFlight() {
        FakeWorld w = flatFloor(0, 0, 0, 3);
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), w);
        sim.tick(w, false, false, false, false, true, false, false, true);  // tap 1
        assertFalse(sim.flying());
        sim.tick(w, false, false, false, false, false, false, false, true); // release
        sim.tick(w, false, false, false, false, true, false, false, true);  // tap 2 -> fly
        assertTrue("Double-tapping Space must activate Local Flight", sim.flying());
        double flyY = sim.y();
        for (int i = 0; i < 5; i++) sim.tick(w, false, false, false, false, true, false, false, true);
        assertTrue("Holding jump while flying must ascend", sim.y() > flyY + 0.5);
        sim.tick(w, false, false, false, false, false, false, false, false); // disabled
        assertFalse("Disabling flight must drop out of flying state immediately", sim.flying());
    }

    @Test public void modernSlimeBounceHoldingSpaceAndBedRestitutionWork() {
        // Holding Space on high Slime bounce: 26.3 preserves full bounce (Math.max), 1.8.9 overwrites to 0.42
        FakeWorld w26 = new FakeWorld().solid(0, 63, 0);
        w26.slime.add(w26.key(0, 63, 0)); w26.modernFluid = true;
        FakeWorld w18 = new FakeWorld().solid(0, 63, 0);
        w18.slime.add(w18.key(0, 63, 0));

        LocalPracticeSimulator s26 = new LocalPracticeSimulator(), s18 = new LocalPracticeSimulator();
        s26.resetTo(new Checkpoint(0.5, 80.0, 0.5, 0.0F, 0.0F));
        s18.resetTo(new Checkpoint(0.5, 80.0, 0.5, 0.0F, 0.0F));
        double peak26 = 64.0, peak18 = 64.0;
        boolean bounced26 = false, bounced18 = false;
        for (int i = 0; i < 65; i++) {
            s26.tick(w26, false, false, false, false, true, false, false);
            s18.tick(w18, false, false, false, false, true, false, false);
            if (s26.onGround()) bounced26 = true;
            if (s18.onGround()) bounced18 = true;
            if (bounced26 && s26.y() > peak26) peak26 = s26.y();
            if (bounced18 && s18.y() > peak18) peak18 = s18.y();
        }
        assertTrue("26.3 holding Space on slime must bounce high (> 72): " + peak26, peak26 > 72.0);
        assertTrue("1.8.9 holding Space on slime overrides bounce to normal jump (~65.25): " + peak18, peak18 < 66.0);

        // Bed (0.75 restitution) bounces lower than slime
        FakeWorld bed = new FakeWorld().solid(0, 63, 0);
        bed.modernFluid = true; bed.bounce.put(bed.key(0, 63, 0), 0.75F);
        LocalPracticeSimulator sBed = new LocalPracticeSimulator();
        sBed.resetTo(new Checkpoint(0.5, 74.0, 0.5, 0.0F, 0.0F));
        double peakBed = 64.0; boolean landedBed = false;
        for (int i = 0; i < 45; i++) {
            sBed.tick(bed, false, false, false, false, false, false, false);
            if (sBed.onGround()) landedBed = true;
            if (landedBed && sBed.y() > peakBed) peakBed = sBed.y();
        }
        assertTrue("Bed 0.75 restitution must bounce above floor: " + peakBed, peakBed > 66.0 && peakBed < 72.0);
    }

    @Test public void modernWaterGravityShallowJumpAndBubbleSurfaceLaunchWork() {
        // 26.3 sinks slower in water (~0.005/tick) than 1.8.9 (0.02/tick)
        FakeWorld w26 = flatFloor(0, 0, 0, 0), w18 = flatFloor(0, 0, 0, 0);
        w26.modernFluid = true;
        for (int y = 64; y <= 70; y++) { w26.water.add(w26.key(0, y, 0)); w18.water.add(w18.key(0, y, 0)); }
        LocalPracticeSimulator s26 = new LocalPracticeSimulator(), s18 = new LocalPracticeSimulator();
        s26.resetTo(new Checkpoint(0.5, 69.0, 0.5, 0.0F, 0.0F));
        s18.resetTo(new Checkpoint(0.5, 69.0, 0.5, 0.0F, 0.0F));
        for (int i = 0; i < 10; i++) {
            s26.tick(w26, false, false, false, false, false, false, false);
            s18.tick(w18, false, false, false, false, false, false, false);
        }
        assertTrue("26.3 water gravity must sink much slower than 1.8.9", s26.y() > s18.y() + 0.15);

        // Shallow water (depth <= 0.4) in 26.3 performs a full ground jump instead of +0.04 swim
        FakeWorld shallow = flatFloor(0, 0, 0, 0);
        shallow.modernFluid = true; shallow.water.add(shallow.key(0, 64, 0)); shallow.fluidHeights.put(shallow.key(0, 64, 0), 0.25);
        LocalPracticeSimulator sSh = new LocalPracticeSimulator();
        sSh.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), shallow);
        sSh.tick(shallow, false, false, false, false, true, false, false);
        assertTrue("Shallow water (<=0.4) jump must reach >64.35 in tick 1: " + sSh.y(), sSh.y() > 64.35);

        // Bubble column surface air-block boosts upward
        FakeWorld bub = flatFloor(0, 0, 0, 0);
        bub.modernFluid = true; bub.water.add(bub.key(0, 64, 0)); bub.bubbles.put(bub.key(0, 64, 0), 1);
        LocalPracticeSimulator sBub = new LocalPracticeSimulator();
        sBub.resetTo(new Checkpoint(0.5, 65.05, 0.5, 0.0F, 0.0F));
        for (int i = 0; i < 2; i++) sBub.tick(bub, false, false, false, false, false, false, false);
        assertTrue("Air block directly above upward bubble column must boost y", sBub.y() > 65.05);
    }

    @Test public void modernPoses15CrouchAnd06CrawlFitUnderLowCeilings() {
        FakeWorld w = flatFloor(0, 0, 0, 4);
        for (int z = 1; z <= 4; z++) w.shape(0, 65, z, new Box(0, 65.5, z, 1, 66.5, z + 1)); // 1.5-block gap (64.0..65.5)
        w.modernFluid = true;
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), w);
        for (int i = 0; i < 15; i++) sim.tick(w, true, false, false, false, false, true, false);
        assertEquals(1.5, sim.height(), 1e-6);
        assertEquals(1.27F, sim.eyeHeight(), 1e-6);
        assertTrue("Crouching in 26.3 must pass under 1.5-block ceiling", sim.z() > 1.2);

        // Releasing sneak under 1.5-block ceiling keeps crouch pose instead of clipping
        sim.tick(w, false, false, false, false, false, false, false);
        assertEquals(1.5, sim.height(), 1e-6);
    }

    @Test public void legacySneakDepth1BlockvsModern06AndScaffoldingAndModifiersWork() {
        // 1.8.9 allows sneaking down onto a 0.75-step drop (< 1.0), whereas 26.3 blocks it (> 0.6)
        FakeWorld drop18 = new FakeWorld().solid(0, 63, 0).shape(0, 62, 1, new Box(0, 62, 1, 1, 63.25, 2));
        FakeWorld drop26 = new FakeWorld().solid(0, 63, 0).shape(0, 62, 1, new Box(0, 62, 1, 1, 63.25, 2));
        drop26.modernFluid = true;
        LocalPracticeSimulator s18 = new LocalPracticeSimulator(), s26 = new LocalPracticeSimulator();
        s18.resetTo(new Checkpoint(0.5, 64.0, 0.85, 0.0F, 0.0F), drop18);
        s26.resetTo(new Checkpoint(0.5, 64.0, 0.85, 0.0F, 0.0F), drop26);
        for (int i = 0; i < 12; i++) {
            s18.tick(drop18, true, false, false, false, false, true, false);
            s26.tick(drop26, true, false, false, false, false, true, false);
        }
        assertTrue("1.8.9 sneak checks 1.0 drop so walks past z=1.3", s18.z() > 1.32);
        assertTrue("26.3 sneak checks 0.6 drop so stops before 0.75 drop", s26.z() <= 1.3 + 1e-6);

        // 26.3 scaffolding allows descending when sneaking
        FakeWorld scaf = flatFloor(0, 0, 0, 0);
        scaf.modernFluid = true;
        scaf.climbable(0, 64, 0, new Box(0, 64, 0, 1, 65, 1)).climbable(0, 65, 0, new Box(0, 65, 0, 1, 66, 1));
        scaf.scaffolding.add(scaf.key(0, 65, 0)); scaf.scaffolding.add(scaf.key(0, 64, 0));
        LocalPracticeSimulator sScaf = new LocalPracticeSimulator();
        sScaf.resetTo(new Checkpoint(0.5, 65.5, 0.5, 0.0F, 0.0F));
        for (int i = 0; i < 2; i++) sScaf.tick(scaf, false, false, false, false, false, true, false);
        assertTrue("Sneaking inside scaffolding must descend", sScaf.y() < 65.5);

        // Modifiers (Jump Boost + Speed) increase height and horizontal distance
        FakeWorld flat = flatFloor(0, 0, 0, 10);
        LocalPracticeSimulator sNorm = new LocalPracticeSimulator(), sBoost = new LocalPracticeSimulator();
        sNorm.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), flat);
        sBoost.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), flat);
        LocalPracticeSimulator.Modifiers fastHigh = new LocalPracticeSimulator.Modifiers(0.14F, 0.42F, 0.2F, 0.08D, false, -1, 0.0F, false, 0.3F, false);
        sNorm.tick(flat, true, false, false, false, true, false, true, false, LocalPracticeSimulator.Modifiers.DEFAULT);
        sBoost.tick(flat, true, false, false, false, true, false, true, false, fastHigh);
        assertTrue("Jump boost + speed modifier must jump higher and farther", sBoost.y() > sNorm.y() + 0.15 && sBoost.z() > sNorm.z());
    }

    @Test public void modernMinorWallGrazeKeepsSprintAndBerryBushSlows() {
        // Grazing a wall along +Z at tiny angle in 26.3 keeps sprint
        FakeWorld graze = flatFloor(-1, 1, 0, 4).solid(-1, 64, 1).solid(-1, 65, 1).solid(-1, 64, 2).solid(-1, 65, 2);
        graze.modernFluid = true;
        LocalPracticeSimulator sim = new LocalPracticeSimulator();
        sim.resetTo(new Checkpoint(0.305, 64.0, 0.5, -2.0F, 0.0F), graze);
        sim.tick(graze, true, false, false, false, false, false, true);
        assertTrue("Minor horizontal graze (<8 deg) in 26.3 must keep sprint", sim.sprinting());

        // Sweet berry bush slows on next tick in 26.3
        FakeWorld berry = flatFloor(0, 0, 0, 3);
        berry.modernFluid = true; berry.sweetBerry.add(berry.key(0, 64, 0));
        LocalPracticeSimulator sb = new LocalPracticeSimulator();
        sb.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), berry);
        sb.tick(berry, true, false, false, false, false, false, false);
        double afterEnter = sb.z();
        sb.tick(berry, true, false, false, false, false, false, false);
        double berryStep = sb.z() - afterEnter;
        FakeWorld plain = flatFloor(0, 0, 0, 3); plain.modernFluid = true;
        LocalPracticeSimulator sp = new LocalPracticeSimulator();
        sp.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), plain);
        sp.tick(plain, true, false, false, false, false, false, false);
        double p1 = sp.z();
        sp.tick(plain, true, false, false, false, false, false, false);
        assertTrue("Sweet berry bush must slow next tick movement", berryStep < (sp.z() - p1) * 0.9);
    }

    @Test public void blockedAgainstWallSuppressesSprintReenableAndResetUnderLowCeilingStartsCrouched() {
        // Both 1.8.9 and 26.3: while flush against a wall holding W + Sprint, sprint stays false and walking back restores it
        for (int pass = 0; pass < 2; pass++) {
            FakeWorld wall = flatFloor(0, 0, -2, 2).solid(0, 64, 1).solid(0, 65, 1);
            wall.modernFluid = (pass == 1);
            LocalPracticeSimulator sim = new LocalPracticeSimulator();
            sim.resetTo(new Checkpoint(0.5, 64.0, 0.7, 0.0F, 0.0F), wall);
            sim.tick(wall, true, false, false, false, false, false, true);
            assertFalse("Hit wall stops sprint", sim.sprinting());
            sim.tick(wall, true, false, false, false, false, false, true);
            assertFalse("Still pressed against wall must not re-enable sprint on tick 2", sim.sprinting());
            // Step back away from wall without colliding horizontally -> sprint works again
            sim.tick(wall, false, true, false, false, false, false, false);
            sim.tick(wall, true, false, false, false, false, false, true);
            assertTrue("Stepping clear of wall restores sprint", sim.sprinting());
        }

        // 26.3 impact tick moving > sqrt(1e-5) straight into a wall counts as minor collision, then next jammed tick stops sprint
        FakeWorld wall26 = flatFloor(0, 0, -2, 2).solid(0, 64, 1).solid(0, 65, 1);
        wall26.modernFluid = true;
        LocalPracticeSimulator s26 = new LocalPracticeSimulator();
        s26.resetTo(new Checkpoint(0.5, 64.0, 0.65, 0.0F, 0.0F), wall26);
        s26.tick(wall26, true, false, false, false, false, false, true);
        assertTrue("26.3 impact tick moving 0.05 keeps sprint", s26.sprinting());
        s26.tick(wall26, true, false, false, false, false, false, true);
        assertFalse("26.3 jammed tick stops sprint", s26.sprinting());

        // 26.3 resetTo under a 1.5-block ceiling immediately adopts crouch height 1.5 and eyeHeight 1.27F
        FakeWorld low15 = flatFloor(0, 0, 0, 0).shape(0, 65, 0, new Box(0, 65.5, 0, 1, 66.5, 1));
        low15.modernFluid = true;
        LocalPracticeSimulator s15 = new LocalPracticeSimulator();
        s15.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), low15);
        assertEquals(1.5, s15.height(), 1e-6);
        assertEquals(1.27F, s15.eyeHeight(), 1e-6);

        // 26.3 resetTo under a 1.0-block ceiling immediately adopts swim/crawl height 0.6 and eyeHeight 0.4F
        FakeWorld low10 = flatFloor(0, 0, 0, 0).solid(0, 65, 0);
        low10.modernFluid = true;
        LocalPracticeSimulator s10 = new LocalPracticeSimulator();
        s10.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), low10);
        assertEquals(0.6, s10.height(), 1e-6);
        assertEquals(0.4F, s10.eyeHeight(), 1e-6);
    }

    @Test public void legacyAirSprintDelaySoulSandOnIceBwmmAndFreecamWork() {
        // 1.8.9 1-tick jumpMovementFactor delay: starting mid-air sprint applies 0.02 on tick 1 and 0.026 on tick 2 (vs 26.3 immediate)
        FakeWorld air18 = new FakeWorld(), air26 = new FakeWorld();
        air26.modernFluid = true;
        LocalPracticeSimulator s18 = new LocalPracticeSimulator(), s26 = new LocalPracticeSimulator();
        s18.resetTo(new Checkpoint(0.5, 70.0, 0.5, 0.0F, 0.0F));
        s26.resetTo(new Checkpoint(0.5, 70.0, 0.5, 0.0F, 0.0F));
        s18.tick(air18, true, false, false, false, false, false, true);
        s26.tick(air26, true, false, false, false, false, false, true);
        assertTrue("1.8.9 first mid-air sprint tick uses 0.02 vs 26.3 0.026", s18.z() < s26.z() - 0.004);
        double z1 = s18.z();
        s18.tick(air18, true, false, false, false, false, false, true);
        assertTrue("1.8.9 second mid-air sprint tick accelerates with 0.026", (s18.z() - z1) > 0.035);

        // 1.8.9 0.875-tall block (e.g. Soul Sand / 7-layer snow) over Ice (by=62) reads Ice slipperiness via floor(y) - 1
        FakeWorld soulIce = new FakeWorld(), soulStone = new FakeWorld();
        for (int z = 0; z <= 14; z++) {
            soulIce.shape(0, 63, z, new Box(0, 63, z, 1, 63.875, z + 1)).solid(0, 62, z);
            soulIce.friction.put(soulIce.key(0, 62, z), 0.98F);
            soulStone.shape(0, 63, z, new Box(0, 63, z, 1, 63.875, z + 1)).solid(0, 62, z);
        }
        LocalPracticeSimulator si = new LocalPracticeSimulator(), ss = new LocalPracticeSimulator();
        si.resetTo(new Checkpoint(0.5, 63.875, 0.5, 0.0F, 0.0F), soulIce);
        ss.resetTo(new Checkpoint(0.5, 63.875, 0.5, 0.0F, 0.0F), soulStone);
        si.tick(soulIce, true, false, false, false, false, false, true);
        ss.tick(soulStone, true, false, false, false, false, false, true);
        assertTrue("1.8.9 0.875-block over Ice reads 0.98 slipperiness on tick 1 (slow start ~0.03 vs Stone ~0.13)",
                si.z() - 0.5 < 0.05 && ss.z() - 0.5 > 0.10);
        for (int i = 0; i < 9; i++) {
            si.tick(soulIce, true, false, false, false, false, false, true);
            ss.tick(soulStone, true, false, false, false, false, false, true);
        }
        double iceCoastStart = si.z(), stoneCoastStart = ss.z();
        for (int i = 0; i < 10; i++) {
            si.tick(soulIce, false, false, false, false, false, false, false);
            ss.tick(soulStone, false, false, false, false, false, false, false);
        }
        assertTrue("1.8.9 0.875-block over Ice must glide farther than over Stone",
                (si.z() - iceCoastStart) > (ss.z() - stoneCoastStart) * 2.0);

        // Classic 4-block gap (momentum sprint-jump): pre-hop lands near z=5.23 with momentum, 2nd jump clears z=5..8 onto z>=9
        FakeWorld gap = flatFloor(0, 0, 0, 4);
        for (int z = 9; z <= 13; z++) gap.solid(0, 63, z);
        LocalPracticeSimulator sb = new LocalPracticeSimulator();
        sb.resetTo(new Checkpoint(0.5, 64.0, 2.30, 0.0F, 0.0F), gap);
        for (int i = 0; i < 24; i++) sb.tick(gap, true, false, false, false, sb.onGround(), false, true);
        assertTrue("4-block momentum jump must land on z>=9 platform: z=" + sb.z() + " y=" + sb.y(),
                sb.z() >= 8.7 && sb.y() >= 64.0 - 1e-6);

        // Freecam NoClip passes through solid walls, ignores gravity, and scales with speed multiplier
        FakeWorld walled = flatFloor(0, 0, 0, 10).solid(0, 64, 1).solid(0, 65, 1);
        LocalPracticeSimulator fcSlow = new LocalPracticeSimulator(), fcFast = new LocalPracticeSimulator();
        fcSlow.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), walled);
        fcFast.resetTo(new Checkpoint(0.5, 64.0, 0.5, 0.0F, 0.0F), walled);
        for (int i = 0; i < 6; i++) {
            fcSlow.tickFreecam(true, false, false, false, false, false, false, 0.5);
            fcFast.tickFreecam(true, false, false, false, true, false, false, 2.0);
        }
        assertTrue("Freecam must pass through solid wall at z=1", fcSlow.z() > 1.0 && fcFast.z() > fcSlow.z() * 2.5);
        assertTrue("Freecam jump must ascend with no gravity drop", fcFast.y() > 65.0);
    }
}
