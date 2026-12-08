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
}
