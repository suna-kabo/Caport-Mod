package io.github.suunxh.housingteleporthelper;

import io.github.suunxh.housingteleporthelper.core.*;
import net.minecraft.block.*;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.init.Blocks;
import net.minecraft.util.*;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import java.util.*;

public final class MinecraftWorldView implements WorldView {
    private final WorldClient world;
    private final EntityPlayerSP player;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private Chunk cachedChunk;
    private int cachedChunkX = Integer.MIN_VALUE, cachedChunkZ = Integer.MIN_VALUE;

    public MinecraftWorldView(WorldClient world, EntityPlayerSP player) { this.world = world; this.player = player; }
    @Override public void beginTick() { cachedChunk = null; }
    @Override public boolean isLoaded(int x, int y, int z) { return y >= 0 && y < 256 && world.isBlockLoaded(cursor.set(x, y, z), false); }
    @Override public boolean isGeometryLoaded(int x, int y, int z) { return isLoaded(x, y, z) && neighborChunksLoaded(x, z); }

    private Chunk loadedChunk(int x, int y, int z) {
        if (!isLoaded(x, y, z)) return null;
        int cx = x >> 4, cz = z >> 4;
        if (cachedChunk == null || cx != cachedChunkX || cz != cachedChunkZ) {
            cachedChunk = world.getChunkFromChunkCoords(cx, cz); cachedChunkX = cx; cachedChunkZ = cz;
        }
        return cachedChunk;
    }

    @Override public boolean isSectionEmpty(int x, int y, int z) {
        Chunk c = loadedChunk(x, y, z);
        ExtendedBlockStorage s = c == null ? null : c.getBlockStorageArray()[y >> 4];
        return s == null || s.isEmpty();
    }

    @Override public boolean isPressurePlate(int x, int y, int z) {
        Chunk c = loadedChunk(x, y, z);
        ExtendedBlockStorage s = c == null ? null : c.getBlockStorageArray()[y >> 4];
        if (s == null || s.isEmpty()) return false;
        Block b = s.get(x & 15, y & 15, z & 15).getBlock();
        return b == Blocks.stone_pressure_plate || b == Blocks.wooden_pressure_plate
                || b == Blocks.light_weighted_pressure_plate || b == Blocks.heavy_weighted_pressure_plate;
    }

    @Override public boolean isClimbable(int x, int y, int z) {
        if (!isGeometryLoaded(x, y, z)) return false;
        Block b = world.getBlockState(new BlockPos(x, y, z)).getBlock();
        return b instanceof BlockLadder || b instanceof BlockVine;
    }
    @Override public boolean isLadder(int x, int y, int z) { return isGeometryLoaded(x, y, z) && world.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof BlockLadder; }
    @Override public boolean isLowerDoor(int x, int y, int z) {
        if (!isGeometryLoaded(x, y, z)) return false;
        IBlockState s = world.getBlockState(new BlockPos(x, y, z));
        return s.getBlock() instanceof BlockDoor && s.getValue(BlockDoor.HALF) == BlockDoor.EnumDoorHalf.LOWER;
    }
    @Override public boolean isCobweb(int x, int y, int z) { return isGeometryLoaded(x, y, z) && world.getBlockState(new BlockPos(x, y, z)).getBlock() == Blocks.web; }
    @Override public float blockSlipperiness(int x, int y, int z) { return isGeometryLoaded(x, y, z) ? world.getBlockState(new BlockPos(x, y, z)).getBlock().slipperiness : 0.6F; }
    @Override public float blockSpeedFactor(int x, int y, int z) { return isGeometryLoaded(x, y, z) && world.getBlockState(new BlockPos(x, y, z)).getBlock() == Blocks.soul_sand ? 0.4F : 1.0F; }
    @Override public boolean isSoulSand(int x, int y, int z) { return isGeometryLoaded(x, y, z) && world.getBlockState(new BlockPos(x, y, z)).getBlock() == Blocks.soul_sand; }
    @Override public boolean isSlime(int x, int y, int z) { return isGeometryLoaded(x, y, z) && world.getBlockState(new BlockPos(x, y, z)).getBlock() == Blocks.slime_block; }
    @Override public boolean isWater(int x, int y, int z) { return isLoaded(x, y, z) && world.getBlockState(new BlockPos(x, y, z)).getBlock().getMaterial() == Material.water; }
    @Override public boolean isLava(int x, int y, int z) { return isLoaded(x, y, z) && world.getBlockState(new BlockPos(x, y, z)).getBlock().getMaterial() == Material.lava; }
    @Override public double fluidSurfaceY(int x, int y, int z, boolean water) {
        if (!isLoaded(x, y, z)) return -1.0;
        IBlockState s = world.getBlockState(cursor.set(x, y, z));
        if (s.getBlock().getMaterial() != (water ? Material.water : Material.lava)) return -1.0;
        return s.getProperties().containsKey(BlockLiquid.LEVEL)
                ? (y + 1.0) - BlockLiquid.getLiquidHeightPercent(((Integer) s.getValue(BlockLiquid.LEVEL)).intValue()) : (y + 1.0);
    }
    @Override public Vec3d fluidFlow(int x, int y, int z) {
        if (!isWater(x, y, z)) return null;
        BlockPos pos = new BlockPos(x, y, z);
        Vec3 v = world.getBlockState(pos).getBlock().modifyAcceleration(world, pos, player, new Vec3(0, 0, 0));
        return (v.xCoord == 0 && v.yCoord == 0 && v.zCoord == 0) ? null : new Vec3d(v.xCoord, v.yCoord, v.zCoord);
    }
    @Override public boolean isTargetPresent(int x, int y, int z) { return isGeometryLoaded(x, y, z) && !world.isAirBlock(new BlockPos(x, y, z)); }

    @Override public boolean isTargetDecoration(int x, int y, int z) {
        if (!isGeometryLoaded(x, y, z)) return false;
        Block b = world.getBlockState(new BlockPos(x, y, z)).getBlock();
        return (b instanceof BlockBush && b != Blocks.waterlily) || b instanceof BlockRailBase || b instanceof BlockTorch || b instanceof BlockSign;
    }

    @Override public Vec3d wallSignSupport(int x, int y, int z) {
        if (!isGeometryLoaded(x, y, z)) return null;
        IBlockState s = world.getBlockState(new BlockPos(x, y, z));
        if (!(s.getBlock() instanceof BlockWallSign)) return null;
        EnumFacing f = s.getValue(BlockWallSign.FACING);
        return new Vec3d(x - f.getFrontOffsetX(), y, z - f.getFrontOffsetZ());
    }

    @Override public List<Box> collisionBoxes(int x, int y, int z) {
        if (!isLoaded(x, y, z) || !neighborChunksLoaded(x, z)) return Collections.emptyList();
        BlockPos pos = new BlockPos(x, y, z);
        IBlockState state = world.getBlockState(pos);
        List<AxisAlignedBB> raw = new ArrayList<AxisAlignedBB>();
        state.getBlock().addCollisionBoxesToList(world, pos, state, new AxisAlignedBB(x - 1, y - 1, z - 1, x + 2, y + 3, z + 2), raw, player);
        List<Box> boxes = new ArrayList<Box>(raw.size());
        for (AxisAlignedBB b : raw) boxes.add(new Box(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ));
        return boxes;
    }

    @Override public boolean hasClearance(Box b) {
        for (int x = Vec3d.floor(b.minX) - 1; x <= Vec3d.floor(b.maxX) + 1; x++)
            for (int z = Vec3d.floor(b.minZ) - 1; z <= Vec3d.floor(b.maxZ) + 1; z++)
                if (!isLoaded(x, Math.max(0, Vec3d.floor(b.minY)), z)) return false;
        if (world.isAnyLiquid(new AxisAlignedBB(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ))) return false;
        for (int x = Vec3d.floor(b.minX) - 1; x <= Vec3d.floor(b.maxX) + 1; x++)
            for (int z = Vec3d.floor(b.minZ) - 1; z <= Vec3d.floor(b.maxZ) + 1; z++)
                for (int y = Math.max(0, Vec3d.floor(b.minY) - 1); y <= Math.min(255, Vec3d.floor(b.maxY)); y++)
                    for (Box shape : collisionBoxes(x, y, z)) if (shape.intersects(b)) return false;
        for (int x = Vec3d.floor(b.minX); x <= Vec3d.floor(b.maxX); x++)
            for (int z = Vec3d.floor(b.minZ); z <= Vec3d.floor(b.maxZ); z++)
                for (int y = Vec3d.floor(b.minY); y <= Math.min(255, Vec3d.floor(b.maxY)); y++)
                    if (world.getBlockState(cursor.set(x, y, z)).getBlock() == Blocks.fire) return false;
        return true;
    }

    @Override public Vec3d rayHit(int x, int y, int z, Vec3d start, Vec3d end) {
        if (!isLoaded(x, y, z) || !neighborChunksLoaded(x, z)) return null;
        BlockPos pos = new BlockPos(x, y, z);
        IBlockState state = world.getBlockState(pos);
        if (!state.getBlock().canCollideCheck(state, false)) return null;
        MovingObjectPosition hit = state.getBlock().collisionRayTrace(world, pos,
                new Vec3(start.x, start.y, start.z), new Vec3(end.x, end.y, end.z));
        return hit == null ? null : new Vec3d(hit.hitVec.xCoord, hit.hitVec.yCoord, hit.hitVec.zCoord);
    }

    private boolean neighborChunksLoaded(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (!isLoaded(x + dx, 0, z + dz)) return false;
        return true;
    }
}
