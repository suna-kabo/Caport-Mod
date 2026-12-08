package io.github.suunxh.housingteleporthelper.core;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class FallbackAndSurfaceSearchTest {
    private final DestinationValidator validator = new DestinationValidator((double)0.6F, (double)1.8F);
    private final TeleportCommandFormatter formatter = new TeleportCommandFormatter();

    private Destination aim(FakeWorld world, Vec3d eye, Vec3d look, double range) {
        return new BlockTargetService().target(world,eye,look,range,validator,BlockTargetService.TargetMode.ONTO).destination;
    }
    private Destination aimInto(FakeWorld world, Vec3d eye, Vec3d look, double range) {
        return new BlockTargetService().target(world,eye,look,range,validator,BlockTargetService.TargetMode.INTO).destination;
    }
    private void accepted(FakeWorld world, Destination d) {
        assertNotNull(d);assertTrue(validator.unchanged(world,d));
        assertTrue(validator.acceptsCoordinates(world,d,formatter.format("/tp {x} {y} {z}",d,5,false).coordinates));
    }
    private FakeWorld slabWithInvertedStair(Box lowerStep) {
        return new FakeWorld().shape(0,64,0,new Box(0,64,0,1,64.5,1))
                .shape(0,66,0,new Box(0,66.5,0,1,67,1),lowerStep);
    }
    @Test public void offsetLandingFitsUnderEveryInvertedStairOrientation() {
        Box[] steps={new Box(.5,66,0,1,66.5,1),new Box(0,66,0,.5,66.5,1),
                new Box(0,66,.5,1,66.5,1),new Box(0,66,0,1,66.5,.5)};
        for(Box step:steps) {
            FakeWorld world=slabWithInvertedStair(step);
            assertFalse(validator.isSafeAt(world,new Vec3d(.5,64.5,.5)));
            Destination d=aim(world,new Vec3d(.5,64.25,-2),new Vec3d(0,0,1),10);
            accepted(world,d);assertEquals(Destination.Kind.STANDING,d.kind);assertEquals(64.5,d.feet.y,0);
            assertTrue(validator.isSafeAt(world,d.feet));
        }
    }
    @Test public void cornerClearanceCombinesBothHorizontalOffsets() {
        FakeWorld world=slabWithInvertedStair(new Box(.5,66,0,1,66.5,1));
        world.shape(0,66,0,new Box(0,66.5,0,1,67,1),new Box(.5,66,0,1,66.5,1),new Box(0,66,.5,1,66.5,1));
        Destination d=validator.targetBlock(world,0,64,0);accepted(world,d);
        assertEquals(Destination.Kind.STANDING,d.kind);assertTrue(d.feet.x<.2);assertTrue(d.feet.z<.2);
    }
    @Test public void gapTooShortUsesRawWithoutShrinkingThePlayer() {
        FakeWorld world=new FakeWorld().shape(0,64,0,new Box(0,64,0,1,64.5,1)).solid(0,66,0);
        assertNull(validator.standingOn(world,0,64,0,false));
        Destination d=validator.targetBlock(world,0,64,0);accepted(world,d);
        assertEquals(Destination.Kind.RAW,d.kind);assertEquals(64,d.feet.y,0);
        assertFalse(validator.isSafeAt(world,d.feet));
    }
    @Test public void negativeCoordinateOffsetKeepsTheTargetCellAfterFormatting() {
        FakeWorld world=new FakeWorld(){@Override public int minY(){return -64;}};
        world.shape(-5,-40,-3,new Box(-5,-40,-3,-4,-39.5,-2))
                .shape(-5,-38,-3,new Box(-5,-37.5,-3,-4,-37,-2),new Box(-4.5,-38,-3,-4,-37.5,-2));
        Destination d=validator.targetBlock(world,-5,-40,-3);accepted(world,d);
        assertEquals(Destination.Kind.STANDING,d.kind);assertEquals(-39.5,d.feet.y,0);
        assertEquals(-5,Vec3d.floor(d.feet.x));assertEquals(-3,Vec3d.floor(d.feet.z));
    }
    @Test public void arbitrarySelectionOnlyBlockGetsIntoTargetWithoutATypeWhitelist() {
        FakeWorld world=new FakeWorld();
        world.selections.put(world.key(0,64,0),Arrays.asList(new Box(.2,64.2,.875,.8,64.8,1)));
        assertNull(aim(world,new Vec3d(.5,64.5,-2),new Vec3d(0,0,1),10));
        Destination d=aimInto(world,new Vec3d(.5,64.5,-2),new Vec3d(0,0,1),10);accepted(world,d);
        assertEquals(Destination.Kind.RAW,d.kind);assertEquals(.5,d.feet.x,0);assertEquals(64,d.feet.y,0);
    }
    @Test public void rawIntoDoesNotRayThroughFirstObstructedPartialBlock() {
        FakeWorld world=new FakeWorld().shape(0,64,2,new Box(0,64,2,1,64.5,3)).solid(0,65,2).solid(0,64,5);
        assertNull(aim(world,new Vec3d(.5,64.25,.5),new Vec3d(0,0,1),100));
        Destination d=aimInto(world,new Vec3d(.5,64.25,.5),new Vec3d(0,0,1),100);accepted(world,d);
        assertEquals(Destination.Kind.RAW,d.kind);assertEquals(2,d.blockZ);
    }
    @Test public void wallSignWithGroundSelectsItsAttachedWallBeforeTheFloor() {
        FakeWorld world=new FakeWorld().solid(0,63,0).decoration(0,64,0).solid(0,64,1);
        world.signSupports.put(world.key(0,64,0),new Vec3d(0,64,1));
        Destination d=aim(world,new Vec3d(.5,64.5,-2),new Vec3d(0,0,1),10);accepted(world,d);
        assertEquals(Destination.Kind.STANDING,d.kind);assertEquals(1,d.blockZ);assertEquals(65,d.feet.y,0);
    }
    @Test public void wallSignOnObstructedWallFailsOntoAndSucceedsIntoSignOrWall() {
        FakeWorld world=new FakeWorld().solid(0,63,0).decoration(0,64,0).solid(0,64,1).solid(0,65,1);
        world.signSupports.put(world.key(0,64,0),new Vec3d(0,64,1));
        assertNull(aim(world,new Vec3d(.5,64.5,-2),new Vec3d(0,0,1),10));
        Destination d=aimInto(world,new Vec3d(.5,64.5,-2),new Vec3d(0,0,1),10);accepted(world,d);
        assertEquals(Destination.Kind.RAW,d.kind);
    }
    @Test public void unloadedAttachmentReportsUnloadedForOntoAndRawForInto() {
        FakeWorld world=new FakeWorld().decoration(0,64,15).unload(0,1);
        world.signSupports.put(world.key(0,64,15),new Vec3d(0,64,16));
        BlockTargetService.Result r=new BlockTargetService().target(world,new Vec3d(.5,64.5,13),new Vec3d(0,0,1),10,validator,BlockTargetService.TargetMode.ONTO);
        assertNull(r.destination);assertEquals(BlockTargetService.Failure.UNLOADED,r.failure);
        BlockTargetService.Result into=new BlockTargetService().target(world,new Vec3d(.5,64.5,13),new Vec3d(0,0,1),10,validator,BlockTargetService.TargetMode.INTO);
        accepted(world,into.destination);assertEquals(Destination.Kind.RAW,into.destination.kind);
        assertEquals(15,into.destination.blockZ);
    }
    @Test public void rawIntoKeepsRayRangeLimit() {
        FakeWorld world=new FakeWorld().shape(0,64,5,new Box(0,64,5,1,64.5,6)).solid(0,65,5);
        assertNull(aimInto(world,new Vec3d(.5,64.25,.5),new Vec3d(0,0,1),4.49));
        assertEquals(Destination.Kind.RAW,aimInto(world,new Vec3d(.5,64.25,.5),new Vec3d(0,0,1),4.5).kind);
    }
    @Test public void rawCoordinatesStillRejectNonFiniteAndDifferentCells() {
        FakeWorld world=new FakeWorld().shape(0,64,0,new Box(0,64,0,1,64.5,1)).solid(0,65,0);
        Destination d=validator.targetBlock(world,0,64,0);
        assertFalse(validator.acceptsCoordinates(world,d,new Vec3d(Double.NaN,64,.5)));
        assertFalse(validator.acceptsCoordinates(world,d,new Vec3d(.5,64,1.5)));
        assertFalse(validator.acceptsCoordinates(world,d,new Vec3d(.5,65,.5)));
    }
    @Test public void rawFallbackRequiresAnExistingLoadedTarget() {
        FakeWorld world=new FakeWorld().shape(0,64,0,new Box(0,64,0,1,64.5,1)).solid(0,65,0);
        Destination d=validator.targetBlock(world,0,64,0);accepted(world,d);
        world.blocks.clear();assertFalse(validator.unchanged(world,d));assertFalse(validator.acceptsCoordinates(world,d,d.feet));
        assertNull(validator.rawTarget(world,0,64,0));
        world.solid(0,64,0).unload(0,0);assertNull(validator.rawTarget(world,0,64,0));
    }
    @Test public void rawRequestUsesCoordinateHeightBoundsRatherThanStandingHeadroom() {
        FakeWorld world=new FakeWorld().solid(0,255,0);
        Destination d=validator.targetBlock(world,0,255,0);accepted(world,d);
        assertEquals(Destination.Kind.RAW,d.kind);assertEquals(255,d.feet.y,0);
        assertNull(validator.rawTarget(world,0,256,0));assertNull(validator.rawTarget(world,0,-1,0));
    }
    @Test public void roundedSurfaceCanFallBackToRawWithoutAnotherKeypress() {
        FakeWorld world=new FakeWorld().shape(0,64,0,new Box(0,64,0,1,64.5,1));
        Destination d=validator.targetBlock(world,0,64,0);assertEquals(Destination.Kind.STANDING,d.kind);
        TeleportCommandFormatter.Formatted command=new TeleportPreparation().prepare(world,validator,d,"/tp {x} {y} {z}",5,true);
        assertEquals("/tp 0 64 0",command.command);
        assertFalse(validator.isSafeAt(world,command.coordinates));
    }
    @Test public void zeroDecimalRawCoordinatesStillStayInsidePositiveAndNegativeCells() {
        for(int x:new int[]{0,-2}) {
            FakeWorld world=new FakeWorld().shape(x,64,0,new Box(x,64,0,x+1,64.5,1)).solid(x,65,0);
            Destination d=validator.targetBlock(world,x,64,0);
            TeleportCommandFormatter.Formatted command=new TeleportPreparation().prepare(world,validator,d,"/tp {x} {y} {z}",0,false);
            assertEquals(x+.5,command.coordinates.x,0);assertEquals(.5,command.coordinates.z,0);
            assertTrue(validator.acceptsCoordinates(world,d,command.coordinates));
        }
    }
    @Test(expected=TeleportPreparation.UnsafeCoordinatesException.class)
    public void plateCommandRoundingDoesNotEnableRawPlateSearch() {
        FakeWorld world=new FakeWorld().plate(0,64,0);
        Destination d=validator.standingOn(world,0,64,0,true);
        new TeleportPreparation().prepare(world,validator,d,"/tp {x} {y} {z}",0,false);
    }
}
