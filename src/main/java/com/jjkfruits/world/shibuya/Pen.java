package com.jjkfruits.world.shibuya;

import com.jjkfruits.world.Canvas;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/** The canvas with drawing helpers. */
public final class Pen {
    /** The street surface; feet are one above. */
    public static final int STREET = 24;

    public final Canvas c;
    private final boolean[] built;
    private final boolean[] clear;

    public Pen(Canvas c) {
        this.c = c;
        this.built = new boolean[c.sx * c.sz];
        this.clear = new boolean[c.sx * c.sz];
    }

    /** Remember the ground a building stands on, so nothing from the street grows into it. */
    public void claim(Building b) {
        for (int z = b.z0; z <= b.z1; z++) {
            for (int x = b.x0; x <= b.x1; x++) {
                this.built[z * this.c.sx + x] |= b.contains(x, z);
            }
        }
    }

    public boolean built(int x, int z) {
        return this.c.inside(x, 0, z) && this.built[z * this.c.sx + x];
    }

    /** Doorways and their surroundings: no furniture there. */
    public void keepClear(int x, int z) {
        if (this.c.inside(x, 0, z)) {
            this.clear[z * this.c.sx + x] = true;
        }
    }

    public boolean isClear(int x, int z) {
        return this.c.inside(x, 0, z) && this.clear[z * this.c.sx + x];
    }

    public void set(int x, int y, int z, BlockState s) {
        this.c.set(x, y, z, s);
    }

    public void set(int x, int y, int z, Block b) {
        this.c.set(x, y, z, b);
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        this.c.fill(x0, y0, z0, x1, y1, z1, s);
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
        this.c.fill(x0, y0, z0, x1, y1, z1, b);
    }

    public void air(int x0, int y0, int z0, int x1, int y1, int z1) {
        this.c.fill(x0, y0, z0, x1, y1, z1, Blocks.AIR);
    }

    public boolean isAir(int x, int y, int z) {
        return this.c.get(x, y, z).isAir();
    }

    /** Only where nothing stands yet. */
    public void add(int x, int y, int z, BlockState s) {
        if (isAir(x, y, z)) {
            set(x, y, z, s);
        }
    }

    public void add(int x, int y, int z, Block b) {
        add(x, y, z, b.defaultBlockState());
    }

    /** Fixed pseudo random number, 0 or more. */
    public static int hash(int a, int b, int c) {
        int h = a * 0x9E3779B1 ^ b * 0x85EBCA6B ^ c * 0xC2B2AE35;
        h = (h ^ h >>> 15) * 0x2C1B3C6D;
        h = (h ^ h >>> 12) * 0x297A2D39;
        return (h ^ h >>> 15) & 0x7FFFFFFF;
    }

    @SafeVarargs
    public static <T> T pick(int hash, T... options) {
        return options[hash % options.length];
    }

    /** Rises towards the given side. */
    public static BlockState stair(Block b, Direction up) {
        return b.defaultBlockState().setValue(StairBlock.FACING, up);
    }

    public static BlockState slabTop(Block b) {
        return b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    public static BlockState axis(Block b, Direction.Axis axis) {
        return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    public static BlockState rod(Direction d) {
        return Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, d);
    }

    public static BlockState ladder(Direction out) {
        return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, out);
    }

    public static BlockState hanging(Block lantern) {
        return lantern.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    /** Light without a lamp: the glow of the signs, which blocks alone would not throw far enough. */
    public static BlockState glow(int level) {
        return Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, level);
    }

    /** A trapdoor standing upright against the block behind it. */
    public static BlockState flap(Block b, Direction out) {
        return b.defaultBlockState().setValue(TrapDoorBlock.FACING, out).setValue(TrapDoorBlock.OPEN, true);
    }

    public static BlockState hatch(Block b, boolean top) {
        return b.defaultBlockState().setValue(TrapDoorBlock.HALF, top ? Half.TOP : Half.BOTTOM);
    }

    public void door(int x, int y, int z, Block b, Direction facing, DoorHingeSide hinge) {
        BlockState s = b.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HINGE, hinge);
        set(x, y, z, s);
        set(x, y + 1, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }
}
