package com.jjkfruits.sukuna.domain;

import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Builds the Malevolent Shrine: a dark platform (the safe zone), crimson pillars, a tiered roof whose eaves end in
 * fangs (the "gaping mouth"), hanging lanterns and a torii-like gate in front. Used by the domain and by the
 * mindscape arena. Everything goes through {@code placer} so callers control saving/restoring.
 */
public final class ShrineBuilder {
    /** Half-size of the square platform. Standing on it (Chebyshev distance) is the safe zone. */
    public static final int PLATFORM = 4;

    /** Height of the flat roof top above {@code c}. */
    public static final int TOP = 9;

    private ShrineBuilder() {
    }

    /**
     * @param c       the platform centre at foot level (the platform itself is one block below)
     * @param front   the direction the gate faces
     * @param crowned lantern spire on the roof; without it the top is flat, for the one who stands there ({@link #TOP})
     */
    public static void build(BiConsumer<BlockPos, BlockState> placer, BlockPos c, Direction front, boolean crowned) {
        int y0 = c.getY();
        // platform
        for (int dx = -PLATFORM; dx <= PLATFORM; dx++) {
            for (int dz = -PLATFORM; dz <= PLATFORM; dz++) {
                boolean edgeX = Math.abs(dx) == PLATFORM;
                boolean edgeZ = Math.abs(dz) == PLATFORM;
                BlockState s = edgeX && edgeZ ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState()
                    : edgeX || edgeZ ? Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                    : (dx + dz) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
                placer.accept(c.offset(dx, -1, dz), s);
            }
        }
        // pillars
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                for (int y = 0; y < 5; y++) {
                    placer.accept(c.offset(sx * 3, y, sz * 3), Blocks.STRIPPED_CRIMSON_STEM.defaultBlockState());
                }
                placer.accept(c.offset(sx * 2, 4, sz * 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                placer.accept(c.offset(sx * PLATFORM, 0, sz * PLATFORM), Blocks.SOUL_LANTERN.defaultBlockState());
            }
        }
        // roof tiers: full layer of half-size h, eave stairs at h + 1
        int[] half = {4, 3, 2, 1};
        BlockState[] fill = {Blocks.NETHER_BRICKS.defaultBlockState(), Blocks.RED_NETHER_BRICKS.defaultBlockState(),
            Blocks.NETHER_BRICKS.defaultBlockState(), Blocks.RED_NETHER_BRICKS.defaultBlockState()};
        for (int tier = 0; tier < half.length; tier++) {
            int y = 5 + tier;
            int h = half[tier];
            for (int dx = -h; dx <= h; dx++) {
                for (int dz = -h; dz <= h; dz++) {
                    placer.accept(c.offset(dx, y, dz), fill[tier]);
                }
            }
            eaves(placer, c, y, h + 1, tier % 2 == 0 ? Blocks.NETHER_BRICK_STAIRS.defaultBlockState() : Blocks.RED_NETHER_BRICK_STAIRS.defaultBlockState());
        }
        if (crowned) {
            placer.accept(c.offset(0, TOP, 0), Blocks.RED_NETHER_BRICK_WALL.defaultBlockState());
            placer.accept(c.offset(0, TOP + 1, 0), Blocks.SOUL_LANTERN.defaultBlockState());
        }
        // fangs under the lowest eave: the roof becomes a jaw
        BlockState fang = Blocks.POINTED_DRIPSTONE.defaultBlockState()
            .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN)
            .setValue(PointedDripstoneBlock.THICKNESS, DripstoneThickness.TIP);
        for (int i = -4; i <= 4; i += 2) {
            placer.accept(c.offset(i, 4, -5), fang);
            placer.accept(c.offset(i, 4, 5), fang);
            placer.accept(c.offset(-5, 4, i), fang);
            placer.accept(c.offset(5, 4, i), fang);
        }
        // torii-like gate in front
        int fx = front.getStepX();
        int fz = front.getStepZ();
        int dist = 8;
        for (int side = -3; side <= 3; side += 6) {
            for (int y = 0; y < 5; y++) {
                placer.accept(gatePos(c, fx, fz, dist, side, y), Blocks.CRIMSON_STEM.defaultBlockState());
            }
        }
        for (int s = -2; s <= 2; s++) {
            placer.accept(gatePos(c, fx, fz, dist, s, 3), Blocks.CRIMSON_PLANKS.defaultBlockState());
        }
        for (int s = -4; s <= 4; s++) {
            placer.accept(gatePos(c, fx, fz, dist, s, 5), Blocks.RED_NETHER_BRICKS.defaultBlockState());
        }
        for (int s = -5; s <= 5; s++) {
            placer.accept(gatePos(c, fx, fz, dist, s, 6), Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        }
    }

    private static BlockPos gatePos(BlockPos c, int fx, int fz, int dist, int side, int y) {
        // side runs perpendicular to the front direction
        return c.offset(fx * dist + (fz != 0 ? side : 0), y, fz * dist + (fx != 0 ? side : 0));
    }

    private static void eaves(BiConsumer<BlockPos, BlockState> placer, BlockPos c, int y, int r, BlockState stairs) {
        for (int i = -r + 1; i <= r - 1; i++) {
            placer.accept(c.offset(i, y, -r), stairs.setValue(StairBlock.FACING, Direction.SOUTH));
            placer.accept(c.offset(i, y, r), stairs.setValue(StairBlock.FACING, Direction.NORTH));
            placer.accept(c.offset(-r, y, i), stairs.setValue(StairBlock.FACING, Direction.EAST));
            placer.accept(c.offset(r, y, i), stairs.setValue(StairBlock.FACING, Direction.WEST));
        }
        BlockState corner = Blocks.NETHER_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        placer.accept(c.offset(-r, y, -r), corner);
        placer.accept(c.offset(r, y, -r), corner);
        placer.accept(c.offset(-r, y, r), corner);
        placer.accept(c.offset(r, y, r), corner);
    }

    /** Whether a position is on the shrine platform (the safe zone), measured from the platform centre. */
    public static boolean onPlatform(double dx, double dz) {
        return Math.max(Math.abs(dx), Math.abs(dz)) <= PLATFORM + 0.5;
    }
}
