package com.jjkfruits.world.shibuya;

import com.jjkfruits.world.Canvas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Joins fences, panes, walls, stairs and leaves the way the game would on the next neighbour update. World generation
 * places the drawn states untouched, so without this they would look broken until something beside them changes.
 */
final class Connect {
    private static final VoxelShape POST = Block.column(2.0, 0.0, 16.0);
    private static final BlockGetter NONE = EmptyBlockGetter.INSTANCE;

    private final Canvas c;

    private Connect(Canvas c) {
        this.c = c;
    }

    static void all(Canvas c) {
        Connect connect = new Connect(c);
        // from the top, because a wall post depends on the wall above it
        for (int y = c.sy - 1; y >= 0; y--) {
            for (int z = 0; z < c.sz; z++) {
                for (int x = 0; x < c.sx; x++) {
                    BlockState s = c.get(x, y, z);
                    if (s.getBlock() instanceof CrossCollisionBlock) {
                        c.set(x, y, z, connect.cross(x, y, z, s));
                    } else if (s.getBlock() instanceof WallBlock) {
                        c.set(x, y, z, connect.wall(x, y, z, s));
                    } else if (s.getBlock() instanceof StairBlock) {
                        c.set(x, y, z, s.setValue(StairBlock.SHAPE, connect.shape(x, y, z, s)));
                    }
                }
            }
        }
        for (int distance = 1; distance < 7; distance++) {
            connect.leaves(distance);
        }
    }

    private BlockState beside(int x, int y, int z, Direction d) {
        return this.c.get(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
    }

    private boolean joins(int x, int y, int z, Direction d, Block self) {
        BlockState s = beside(x, y, z, d);
        if (s.getBlock() instanceof LeavesBlock) {
            return false;
        }
        boolean kin = self instanceof FenceBlock ? s.getBlock() instanceof FenceBlock : s.getBlock() instanceof IronBarsBlock || s.getBlock() instanceof WallBlock;
        return kin || s.isFaceSturdy(NONE, BlockPos.ZERO, d.getOpposite());
    }

    private BlockState cross(int x, int y, int z, BlockState s) {
        Block b = s.getBlock();
        return s.setValue(CrossCollisionBlock.NORTH, joins(x, y, z, Direction.NORTH, b))
            .setValue(CrossCollisionBlock.EAST, joins(x, y, z, Direction.EAST, b))
            .setValue(CrossCollisionBlock.SOUTH, joins(x, y, z, Direction.SOUTH, b))
            .setValue(CrossCollisionBlock.WEST, joins(x, y, z, Direction.WEST, b));
    }

    private BlockState wall(int x, int y, int z, BlockState s) {
        BlockState top = this.c.get(x, y + 1, z);
        VoxelShape above = top.getCollisionShape(NONE, BlockPos.ZERO).getFaceShape(Direction.DOWN);
        WallSide n = side(x, y, z, Direction.NORTH, above, s.getBlock());
        WallSide e = side(x, y, z, Direction.EAST, above, s.getBlock());
        WallSide so = side(x, y, z, Direction.SOUTH, above, s.getBlock());
        WallSide w = side(x, y, z, Direction.WEST, above, s.getBlock());
        boolean corner = (n == WallSide.NONE) != (so == WallSide.NONE) || (e == WallSide.NONE) != (w == WallSide.NONE) || n == so && so == e && e == w && w == WallSide.NONE;
        boolean high = n == WallSide.TALL && so == WallSide.TALL || e == WallSide.TALL && w == WallSide.TALL;
        boolean post = top.getBlock() instanceof WallBlock && top.getValue(WallBlock.UP) || corner || !high && covered(above, POST);
        return s.setValue(WallBlock.NORTH, n).setValue(WallBlock.EAST, e).setValue(WallBlock.SOUTH, so).setValue(WallBlock.WEST, w).setValue(WallBlock.UP, post);
    }

    private WallSide side(int x, int y, int z, Direction d, VoxelShape above, Block self) {
        if (!joins(x, y, z, d, self)) {
            return WallSide.NONE;
        }
        VoxelShape test = switch (d) {
            case NORTH -> Block.box(7.0, 0.0, 0.0, 9.0, 16.0, 9.0);
            case SOUTH -> Block.box(7.0, 0.0, 7.0, 9.0, 16.0, 16.0);
            case WEST -> Block.box(0.0, 0.0, 7.0, 9.0, 16.0, 9.0);
            default -> Block.box(7.0, 0.0, 7.0, 16.0, 16.0, 9.0);
        };
        return covered(above, test) ? WallSide.TALL : WallSide.LOW;
    }

    private static boolean covered(VoxelShape above, VoxelShape test) {
        return !Shapes.joinIsNotEmpty(test, above, BooleanOp.ONLY_FIRST);
    }

    private StairsShape shape(int x, int y, int z, BlockState s) {
        Direction facing = s.getValue(StairBlock.FACING);
        BlockState behind = beside(x, y, z, facing);
        if (turned(s, behind) && free(x, y, z, s, behind.getValue(StairBlock.FACING).getOpposite())) {
            return behind.getValue(StairBlock.FACING) == facing.getCounterClockWise() ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT;
        }
        BlockState front = beside(x, y, z, facing.getOpposite());
        if (turned(s, front) && free(x, y, z, s, front.getValue(StairBlock.FACING))) {
            return front.getValue(StairBlock.FACING) == facing.getCounterClockWise() ? StairsShape.INNER_LEFT : StairsShape.INNER_RIGHT;
        }
        return StairsShape.STRAIGHT;
    }

    private static boolean turned(BlockState s, BlockState other) {
        return other.getBlock() instanceof StairBlock && other.getValue(StairBlock.HALF) == s.getValue(StairBlock.HALF)
            && other.getValue(StairBlock.FACING).getAxis() != s.getValue(StairBlock.FACING).getAxis();
    }

    private boolean free(int x, int y, int z, BlockState s, Direction d) {
        BlockState other = beside(x, y, z, d);
        return !(other.getBlock() instanceof StairBlock) || other.getValue(StairBlock.FACING) != s.getValue(StairBlock.FACING)
            || other.getValue(StairBlock.HALF) != s.getValue(StairBlock.HALF);
    }

    /** One step of counting how far each leaf is from its trunk. */
    private void leaves(int distance) {
        for (int y = Pen.STREET; y < this.c.sy; y++) {
            for (int z = 0; z < this.c.sz; z++) {
                for (int x = 0; x < this.c.sx; x++) {
                    BlockState s = this.c.get(x, y, z);
                    if (!(s.getBlock() instanceof LeavesBlock) || s.getValue(LeavesBlock.DISTANCE) < distance) {
                        continue;
                    }
                    for (Direction d : Direction.values()) {
                        BlockState o = beside(x, y, z, d);
                        boolean source = distance == 1 ? o.is(Blocks.OAK_LOG) || o.is(Blocks.CHERRY_LOG)
                            : o.getBlock() instanceof LeavesBlock && o.getValue(LeavesBlock.DISTANCE) == distance - 1;
                        if (source) {
                            this.c.set(x, y, z, s.setValue(LeavesBlock.DISTANCE, distance));
                            break;
                        }
                    }
                }
            }
        }
    }
}
