package com.jjkfruits.world.campus;

import java.util.Map;

import com.jjkfruits.world.Canvas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Gives every block the shape it would get in a living world: the generator places states exactly as drawn. */
public final class Joiner {
    private static final Map<Direction, EnumProperty<WallSide>> WALL_SIDES = Map.of(Direction.NORTH, WallBlock.NORTH,
            Direction.EAST, WallBlock.EAST, Direction.SOUTH, WallBlock.SOUTH, Direction.WEST, WallBlock.WEST);
    private static final Map<Direction, VoxelShape> WALL_ARMS = Map.of(Direction.NORTH, Block.box(7, 0, 0, 9, 16, 9),
            Direction.SOUTH, Block.box(7, 0, 7, 9, 16, 16), Direction.WEST, Block.box(0, 0, 7, 9, 16, 9),
            Direction.EAST, Block.box(7, 0, 7, 16, 16, 9));
    private static final VoxelShape WALL_POST = Block.box(7, 0, 7, 9, 16, 9);

    private final Canvas c;

    private Joiner(Canvas c) {
        this.c = c;
    }

    public static void join(Canvas c) {
        Joiner j = new Joiner(c);
        // top down: a wall looks at the finished wall above it
        for (int y = c.sy - 1; y >= 0; y--) {
            for (int z = 0; z < c.sz; z++) {
                for (int x = 0; x < c.sx; x++) {
                    BlockState s = c.get(x, y, z);
                    BlockState joined = s;
                    if (s.getBlock() instanceof StairBlock) {
                        joined = s.setValue(StairBlock.SHAPE, j.stairs(s, x, y, z));
                    } else if (s.getBlock() instanceof WallBlock) {
                        joined = j.wall(s, x, y, z);
                    } else if (s.getBlock() instanceof FenceBlock || s.getBlock() instanceof IronBarsBlock) {
                        for (Direction d : Pen.SIDES) {
                            joined = joined.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), j.connects(s, x, y, z, d));
                        }
                    } else if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT)) {
                        // what random ticks would turn them into sooner or later
                        BlockState above = c.get(x, y + 1, z);
                        boolean open = above.getFluidState().isEmpty()
                                && LightEngine.getLightBlockInto(s, above, Direction.UP, above.getLightDampening()) < 15;
                        joined = (open ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState();
                    }
                    if (joined != s) {
                        c.set(x, y, z, joined);
                    }
                }
            }
        }
    }

    private BlockState at(int x, int y, int z, Direction d) {
        return this.c.get(x + d.getStepX(), y, z + d.getStepZ());
    }

    private boolean connects(BlockState s, int x, int y, int z, Direction d) {
        BlockState o = at(x, y, z, d);
        boolean kin = s.getBlock() instanceof FenceBlock ? o.getBlock() instanceof FenceBlock
                : o.getBlock() instanceof WallBlock || o.getBlock() instanceof IronBarsBlock;
        return kin || !Block.isExceptionForConnection(o)
                && o.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, d.getOpposite());
    }

    private BlockState wall(BlockState s, int x, int y, int z) {
        BlockState above = this.c.get(x, y + 1, z);
        VoxelShape floor = above.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).getFaceShape(Direction.DOWN);
        for (Direction d : Pen.SIDES) {
            s = s.setValue(WALL_SIDES.get(d), !connects(s, x, y, z, d) ? WallSide.NONE
                    : covers(floor, WALL_ARMS.get(d)) ? WallSide.TALL : WallSide.LOW);
        }
        WallSide n = s.getValue(WallBlock.NORTH);
        WallSide e = s.getValue(WallBlock.EAST);
        WallSide so = s.getValue(WallBlock.SOUTH);
        WallSide w = s.getValue(WallBlock.WEST);
        boolean straight = (n == WallSide.NONE) == (so == WallSide.NONE) && (e == WallSide.NONE) == (w == WallSide.NONE)
                && (n != WallSide.NONE || e != WallSide.NONE);
        boolean tall = n == WallSide.TALL && so == WallSide.TALL || e == WallSide.TALL && w == WallSide.TALL;
        boolean post = above.getBlock() instanceof WallBlock && above.getValue(WallBlock.UP)
                || !straight || !tall && covers(floor, WALL_POST);
        return s.setValue(WallBlock.UP, post);
    }

    private static boolean covers(VoxelShape floor, VoxelShape part) {
        return !Shapes.joinIsNotEmpty(part, floor, BooleanOp.ONLY_FIRST);
    }

    private StairsShape stairs(BlockState s, int x, int y, int z) {
        Direction facing = s.getValue(StairBlock.FACING);
        Direction turn = turn(s, at(x, y, z, facing));
        if (turn != null && free(s, at(x, y, z, turn.getOpposite()))) {
            return turn == facing.getCounterClockWise() ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT;
        }
        turn = turn(s, at(x, y, z, facing.getOpposite()));
        if (turn != null && free(s, at(x, y, z, turn))) {
            return turn == facing.getCounterClockWise() ? StairsShape.INNER_LEFT : StairsShape.INNER_RIGHT;
        }
        return StairsShape.STRAIGHT;
    }

    /** The facing of a neighbour that bends these stairs, or null. */
    private static Direction turn(BlockState s, BlockState o) {
        if (!(o.getBlock() instanceof StairBlock) || o.getValue(StairBlock.HALF) != s.getValue(StairBlock.HALF)) {
            return null;
        }
        Direction facing = o.getValue(StairBlock.FACING);
        return facing.getAxis() == s.getValue(StairBlock.FACING).getAxis() ? null : facing;
    }

    private static boolean free(BlockState s, BlockState o) {
        return !(o.getBlock() instanceof StairBlock) || o.getValue(StairBlock.FACING) != s.getValue(StairBlock.FACING)
                || o.getValue(StairBlock.HALF) != s.getValue(StairBlock.HALF);
    }
}
