package com.jjkfruits.world.campus;

import com.jjkfruits.world.Canvas;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/** The small parts everything on the campus is made of. "y" is always the lowest block of the part. */
public final class Pen {
    public static final Direction N = Direction.NORTH;
    public static final Direction S = Direction.SOUTH;
    public static final Direction W = Direction.WEST;
    public static final Direction E = Direction.EAST;
    public static final Direction[] SIDES = {N, E, S, W};

    public enum Wall { PLASTER, SHOJI }

    public final Canvas c;

    public Pen(Canvas c) {
        this.c = c;
    }

    public void box(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
        this.c.fill(x0, y0, z0, x1, y1, z1, b);
    }

    public void ifAir(int x, int y, int z, Block b) {
        if (this.c.get(x, y, z).isAir()) {
            this.c.set(x, y, z, b);
        }
    }

    /** The high side of the step points to "up". */
    public void stair(int x, int y, int z, Block b, Direction up) {
        this.c.set(x, y, z, b.defaultBlockState().setValue(StairBlock.FACING, up));
    }

    /** An upside down step, its full side to "back": a bracket. */
    public void bracket(int x, int y, int z, Block b, Direction back) {
        this.c.set(x, y, z, b.defaultBlockState().setValue(StairBlock.FACING, back).setValue(StairBlock.HALF, Half.TOP));
    }

    public void slabTop(int x, int y, int z, Block b) {
        this.c.set(x, y, z, b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
    }

    public static BlockState log(Block b, Direction.Axis axis) {
        return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    public void beamX(int x0, int x1, int y, int z, Block b) {
        this.c.fill(x0, y, z, x1, y, z, log(b, Direction.Axis.X));
    }

    public void beamZ(int z0, int z1, int y, int x, Block b) {
        this.c.fill(x, y, z0, x, y, z1, log(b, Direction.Axis.Z));
    }

    public void door(int x, int y, int z, Block b, Direction facing, boolean hingeRight) {
        BlockState s = b.defaultBlockState().setValue(DoorBlock.FACING, facing)
                .setValue(DoorBlock.HINGE, hingeRight ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT);
        this.c.set(x, y, z, s);
        this.c.set(x, y + 1, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** Two leaves side by side; x, z is the leaf on the left of someone looking to "facing". */
    public void doubleDoor(int x, int y, int z, Block b, Direction facing) {
        Direction right = facing.getClockWise();
        door(x, y, z, b, facing, false);
        door(x + right.getStepX(), y, z + right.getStepZ(), b, facing, true);
    }

    /** Open: a panel standing against the block behind it, which lies opposite to "facing". Closed: a thin plate. */
    public void trapdoor(int x, int y, int z, Block b, Direction facing, boolean open, boolean top) {
        this.c.set(x, y, z, b.defaultBlockState().setValue(TrapDoorBlock.FACING, facing).setValue(TrapDoorBlock.OPEN, open)
                .setValue(TrapDoorBlock.HALF, top ? Half.TOP : Half.BOTTOM));
    }

    public void candles(int x, int y, int z, int count) {
        this.c.set(x, y, z, Blocks.ORANGE_CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, count));
    }

    /** A lantern hanging below the block at y, with "chain" links in between. */
    public void hang(int x, int y, int z, int chain) {
        for (int i = 1; i <= chain; i++) {
            this.c.set(x, y - i, z, Blocks.IRON_CHAIN);
        }
        this.c.set(x, y - chain - 1, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** The school's sign: a tall iron fire basket. */
    public void basket(int x, int y, int z, int pole) {
        this.c.set(x, y, z, Blocks.POLISHED_DEEPSLATE);
        box(x, y + 1, z, x, y + pole, z, Blocks.POLISHED_BLACKSTONE_WALL);
        int top = y + pole + 1;
        for (Direction d : SIDES) {
            bracket(x + d.getStepX(), top, z + d.getStepZ(), Blocks.POLISHED_BLACKSTONE_STAIRS, d.getOpposite());
        }
        this.c.set(x, top, z, Blocks.POLISHED_BLACKSTONE);
        box(x - 1, top + 1, z - 1, x + 1, top + 2, z + 1, Blocks.IRON_BARS);
        box(x, top + 1, z, x, top + 2, z, Blocks.SHROOMLIGHT);
        candles(x, top + 3, z, 4);
    }

    /** The one-block version for paths. */
    public void brazier(int x, int y, int z) {
        this.c.set(x, y, z, Blocks.POLISHED_BLACKSTONE_WALL);
        this.c.set(x, y + 1, z, Blocks.WAXED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, true));
        candles(x, y + 2, z, 3);
    }

    public void stoneLantern(int x, int y, int z) {
        this.c.set(x, y, z, Blocks.STONE_BRICK_WALL);
        this.c.set(x, y + 1, z, Blocks.LANTERN);
        this.c.set(x, y + 2, z, Blocks.STONE_BRICK_SLAB);
    }

    /** A timber frame wall: posts every "bay" blocks, a beam on top, plaster or paper windows in between. */
    public void wall(int x0, int z0, int x1, int z1, int y, int h, int bay, Wall kind) {
        boolean alongX = z0 == z1;
        int len = alongX ? x1 - x0 : z1 - z0;
        for (int i = 0; i <= len; i++) {
            int x = alongX ? x0 + i : x0;
            int z = alongX ? z0 : z0 + i;
            this.c.set(x, y + h - 1, z, log(Blocks.STRIPPED_DARK_OAK_LOG, alongX ? Direction.Axis.X : Direction.Axis.Z));
            if (i % bay == 0 || i == len) {
                box(x, y, z, x, y + h - 1, z, Blocks.DARK_OAK_LOG);
            } else {
                this.c.set(x, y, z, Blocks.SPRUCE_PLANKS);
                box(x, y + 1, z, x, y + h - 2, z, Blocks.CALCITE);
                if (kind == Wall.SHOJI) {
                    box(x, y + 1, z, x, y + Math.min(3, h - 2), z, Blocks.WHITE_STAINED_GLASS_PANE);
                }
            }
        }
    }

    /** Straw mats, laid in turns of direction. */
    public void tatami(int x0, int z0, int x1, int z1, int y) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean turn = ((x - x0) / 2 + (z - z0) / 2) % 2 == 0;
                this.c.set(x, y, z, log(Blocks.STRIPPED_BAMBOO_BLOCK, turn ? Direction.Axis.X : Direction.Axis.Z));
            }
        }
    }

    public void table(int x, int y, int z) {
        trapdoor(x, y, z, Blocks.SPRUCE_TRAPDOOR, N, false, true);
    }

    /** A flight of steps going to "up"; each step is "width" wide to the right of someone climbing it. */
    public void flight(int x, int y, int z, Direction up, int steps, int width, Block b, Block below) {
        Direction right = up.getClockWise();
        for (int i = 0; i < steps; i++) {
            for (int w = 0; w < width; w++) {
                int sx = x + up.getStepX() * i + right.getStepX() * w;
                int sz = z + up.getStepZ() * i + right.getStepZ() * w;
                stair(sx, y + i, sz, b, up);
                if (i > 0) {
                    box(sx, y, sz, sx, y + i - 1, sz, below);
                }
                box(sx, y + i + 1, sz, sx, y + i + 3, sz, Blocks.AIR);
            }
        }
    }
}
