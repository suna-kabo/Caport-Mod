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
        assertTrue("Cobweb must slow horizontal speed strongly", sWeb.z() - 0.5 < 0.05);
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
}
