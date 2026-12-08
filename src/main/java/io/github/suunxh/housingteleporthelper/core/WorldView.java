package io.github.suunxh.housingteleporthelper.core;

import java.util.List;

/** All methods run on the client thread; implementations must never load chunks. */
public interface WorldView {
    default int minY() { return 0; }
    default int maxY() { return 256; }
    default void beginTick() { }
    boolean isLoaded(int x, int y, int z);
    default boolean isGeometryLoaded(int x, int y, int z) { return isLoaded(x, y, z); }
    boolean isSectionEmpty(int x, int y, int z);
    boolean isPressurePlate(int x, int y, int z);
    default boolean isClimbable(int x, int y, int z) { return false; }
    default boolean isLadder(int x, int y, int z) { return false; }
    default boolean isLowerDoor(int x, int y, int z) { return false; }
    default boolean isCobweb(int x, int y, int z) { return false; }
    default float blockSlipperiness(int x, int y, int z) { return 0.6F; }
    default float blockSpeedFactor(int x, int y, int z) { return 1.0F; }
    default float blockJumpFactor(int x, int y, int z) { return 1.0F; }
    default boolean isSlime(int x, int y, int z) { return false; }
    default boolean isHoney(int x, int y, int z) { return false; }
    default boolean isWater(int x, int y, int z) { return false; }
    default boolean isLava(int x, int y, int z) { return false; }
    default int bubbleColumnDrag(int x, int y, int z) { return 0; }
    default Vec3d fluidFlow(int x, int y, int z) { return null; }
    default boolean modernFluidPhysics() { return false; }
    default boolean isTargetDecoration(int x, int y, int z) { return false; }
    default boolean isTargetPresent(int x, int y, int z) {
        return isTargetDecoration(x, y, z) || isClimbable(x, y, z) || isCobweb(x, y, z)
                || isPressurePlate(x, y, z) || !collisionBoxes(x, y, z).isEmpty();
    }
    default Vec3d wallSignSupport(int x, int y, int z) { return null; }
    List<Box> collisionBoxes(int x, int y, int z);
    boolean hasClearance(Box playerBounds);
    Vec3d rayHit(int x, int y, int z, Vec3d start, Vec3d end);
}
