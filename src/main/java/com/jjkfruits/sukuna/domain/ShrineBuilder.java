package com.jjkfruits.sukuna.domain;

import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Builds the Malevolent Shrine: a platform edged with teeth (the safe zone), four pillars and two curved roofs with a
 * glowing row of ribs between them. The eaves are a jaw full of fangs, a horned skull leans on the front of the roof,
 * bony spines run down the other three sides, and a gate stands in front. Used by the domain and by the mindscape arena.
 * Everything goes through {@code placer} so callers control saving/restoring.
 *
 * <p>Everything stays within 12 blocks of the centre, which is what an open domain protects. Up to three blocks above
 * the floor there is nothing but the pillars, the corner lanterns and the posts of the gate: people fight there.
 */
public final class ShrineBuilder {
    /** Half-size of the square platform. Standing on it (Chebyshev distance) is the safe zone. */
    public static final int PLATFORM = 4;

    /** Height of the flat roof top above {@code c}. */
    public static final int TOP = 9;

    private static final int GATE = 8;
    private static final int STEPS = 3;

    private static final BlockState BONE = Blocks.BONE_BLOCK.defaultBlockState();
    private static final BlockState BONE_TIP = Blocks.SANDSTONE_WALL.defaultBlockState();
    private static final BlockState DARK = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    private static final BlockState BRICKS = Blocks.NETHER_BRICKS.defaultBlockState();
    private static final BlockState RED_BRICKS = Blocks.RED_NETHER_BRICKS.defaultBlockState();
    private static final BlockState GLOW = Blocks.SHROOMLIGHT.defaultBlockState();
    private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    private static final BlockState SOUL_LANTERN = Blocks.SOUL_LANTERN.defaultBlockState();

    private ShrineBuilder() {
    }

    /** Places blocks as seen from one side: {@code s} along that side, {@code d} outward from the centre. */
    private record Side(BiConsumer<BlockPos, BlockState> placer, BlockPos c, Direction out) {
        void put(int s, int y, int d, BlockState state) {
            this.placer.accept(this.c.relative(this.out, d).relative(this.out.getClockWise(), s).above(y), state);
        }

        /** The same on the left and on the right. */
        void pair(int s, int y, int d, BlockState state) {
            put(-s, y, d, state);
            put(s, y, d, state);
        }

        void row(int half, int y, int d, BlockState state) {
            for (int s = -half; s <= half; s++) {
                put(s, y, d, state);
            }
        }

        /** Stairs that rise toward the centre. */
        BlockState rising(Block stairs) {
            return stairs.defaultBlockState().setValue(StairBlock.FACING, this.out.getOpposite());
        }

        /** Two stairs under a ceiling that lean against what stands beyond them on the left and right. */
        void arch(int s, int y, int d, Block stairs) {
            BlockState under = stairs.defaultBlockState().setValue(StairBlock.HALF, Half.TOP);
            put(-s, y, d, under.setValue(StairBlock.FACING, this.out.getCounterClockWise()));
            put(s, y, d, under.setValue(StairBlock.FACING, this.out.getClockWise()));
        }

        /** Hangs from the block above {@code y}. A long one reaches one block further down. */
        void fang(int s, int y, int d, boolean isLong) {
            put(s, y, d, fangPart(isLong ? DripstoneThickness.FRUSTUM : DripstoneThickness.TIP));
            if (isLong) {
                put(s, y - 1, d, fangPart(DripstoneThickness.TIP));
            }
        }

        private static BlockState fangPart(DripstoneThickness thickness) {
            return Blocks.POINTED_DRIPSTONE.defaultBlockState()
                .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN)
                .setValue(PointedDripstoneBlock.THICKNESS, thickness);
        }
    }

    /**
     * @param c       the platform centre at foot level (the platform itself is one block below)
     * @param front   the direction the gate faces
     * @param crowned lantern spire on the roof; without it the top is flat, for the one who stands there ({@link #TOP})
     */
    public static void build(BiConsumer<BlockPos, BlockState> placer, BlockPos c, Direction front, boolean crowned) {
        platform(placer, c);
        for (Direction out : Direction.Plane.HORIZONTAL) {
            Side side = new Side(placer, c, out);
            columns(side);
            lowerRoof(side);
            upperRoof(side);
            if (out != front) {
                spine(side);
            }
        }
        // the ceiling glows like a throat, the top stays flat
        square(placer, c, 5, 2, BRICKS);
        square(placer, c, 5, 1, RED_BRICKS);
        placer.accept(c.above(5), GLOW);
        square(placer, c, TOP - 1, 1, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        placer.accept(c.above(TOP - 1), Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
        Side face = new Side(placer, c, front);
        skull(face);
        gate(face);
        if (crowned) {
            for (int d = -1; d <= 1; d += 2) {
                face.pair(1, TOP, d, BONE);
                face.pair(1, TOP + 1, d, BONE_TIP);
            }
            placer.accept(c.above(TOP), Blocks.RED_NETHER_BRICK_WALL.defaultBlockState());
            placer.accept(c.above(TOP + 1), SOUL_LANTERN);
        }
    }

    /** Steps down from the platform on all sides, for ground that falls away. */
    public static void steps(BiConsumer<BlockPos, BlockState> placer, BlockPos c) {
        for (Direction out : Direction.Plane.HORIZONTAL) {
            Side side = new Side(placer, c, out);
            for (int i = 1; i <= STEPS; i++) {
                int d = PLATFORM + i;
                side.row(d - 1, -i, d, side.rising(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS));
                side.put(d, -i, d, DARK);
            }
        }
    }

    private static void square(BiConsumer<BlockPos, BlockState> placer, BlockPos c, int y, int half, BlockState state) {
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                placer.accept(c.offset(dx, y, dz), state);
            }
        }
    }

    private static void platform(BiConsumer<BlockPos, BlockState> placer, BlockPos c) {
        for (int dx = -PLATFORM; dx <= PLATFORM; dx++) {
            for (int dz = -PLATFORM; dz <= PLATFORM; dz++) {
                int ax = Math.abs(dx);
                int az = Math.abs(dz);
                int ring = Math.max(ax, az);
                Block b;
                if (ring == PLATFORM) { // teeth all around: the safe zone ends here
                    b = ax == az ? Blocks.CHISELED_POLISHED_BLACKSTONE : (dx + dz) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.BONE_BLOCK;
                } else if (ring == 0) {
                    b = Blocks.CHISELED_POLISHED_BLACKSTONE;
                } else if (ax + az == 3 || ring == 1) {
                    b = Blocks.RED_NETHER_BRICKS;
                } else {
                    b = (dx + dz) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS;
                }
                placer.accept(c.offset(dx, -1, dz), b.defaultBlockState());
            }
        }
    }

    /** One pillar and the beams between it and the next, right under the roof. */
    private static void columns(Side side) {
        side.put(4, 0, 4, SOUL_LANTERN);
        side.put(3, 0, 3, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
        for (int y = 1; y < 4; y++) {
            side.put(3, y, 3, Blocks.STRIPPED_CRIMSON_STEM.defaultBlockState());
        }
        side.put(3, 4, 3, BONE);
        side.arch(2, 4, 3, Blocks.NETHER_BRICK_STAIRS);
        side.row(1, 4, 3, Blocks.NETHER_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        side.put(2, 4, 2, LANTERN);
        // brackets carry the eaves
        side.pair(3, 4, 4, side.rising(Blocks.NETHER_BRICK_STAIRS).setValue(StairBlock.HALF, Half.TOP));
    }

    private static void lowerRoof(Side side) {
        side.row(3, 5, 3, BRICKS);
        side.row(4, 5, 4, BRICKS);
        side.row(4, 5, 5, side.rising(Blocks.NETHER_BRICK_STAIRS));
        side.row(5, 5, 6, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
        for (int s = -4; s <= 4; s += 2) {
            side.fang(s, 4, 6, s == 0 || Math.abs(s) == 4);
        }
        // the corner: a horn up, a tusk down
        side.put(5, 5, 5, DARK);
        side.put(5, 4, 5, SOUL_LANTERN.setValue(LanternBlock.HANGING, true));
        side.put(6, 5, 6, DARK);
        side.put(7, 5, 7, BONE);
        side.put(7, 6, 7, BONE_TIP);
        side.fang(7, 4, 7, true);
    }

    private static void upperRoof(Side side) {
        // light behind ribs
        for (int s = -3; s <= 3; s++) {
            boolean rib = s % 2 != 0;
            side.put(s, 6, 3, rib ? BRICKS : GLOW);
            if (rib) {
                side.put(s, 6, 4, BONE_TIP);
            }
        }
        side.row(3, 7, 4, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
        side.row(2, 7, 3, side.rising(Blocks.RED_NETHER_BRICK_STAIRS));
        side.row(2, 7, 2, RED_BRICKS);
        side.row(1, 8, 2, side.rising(Blocks.RED_NETHER_BRICK_STAIRS));
        // the ridge over the corner ends in a horn
        side.put(4, 6, 4, DARK);
        side.put(2, 8, 2, DARK);
        side.put(3, 7, 3, DARK);
        side.put(4, 7, 4, DARK);
        side.put(5, 7, 5, BONE);
        side.put(5, 8, 5, BONE_TIP);
    }

    /** Vertebrae from the top to the eaves: also the way back up for whoever slipped. */
    private static void spine(Side side) {
        for (int d = 2; d <= 5; d++) {
            side.put(0, 10 - d, d, side.rising(Blocks.SMOOTH_QUARTZ_STAIRS));
        }
        side.put(0, 5, 6, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
    }

    /** It lies on the front of the roof, upper teeth over the entrance: whoever walks in walks into its mouth. */
    private static void skull(Side face) {
        // jaw and teeth
        face.row(3, 5, 6, BONE);
        face.row(3, 5, 5, BONE);
        face.put(0, 5, 6, Blocks.BLACKSTONE.defaultBlockState());
        for (int s = -3; s <= 3; s++) {
            face.fang(s, 4, 6, Math.abs(s) == 2);
        }
        // eyes: light at the back of two holes, under a brow that drops toward the middle
        face.row(3, 6, 4, Blocks.BLACKSTONE.defaultBlockState());
        face.pair(1, 6, 4, GLOW);
        face.pair(2, 6, 4, GLOW);
        face.pair(3, 6, 5, BONE);
        face.pair(2, 6, 5, Blocks.AIR.defaultBlockState());
        face.pair(1, 6, 5, Blocks.AIR.defaultBlockState());
        face.put(0, 6, 5, BONE);
        face.row(1, 7, 5, face.rising(Blocks.SMOOTH_QUARTZ_STAIRS));
        face.row(3, 7, 4, BONE);
        // forehead
        face.row(2, 7, 3, BONE);
        face.row(2, 8, 3, face.rising(Blocks.SMOOTH_QUARTZ_STAIRS));
        face.row(1, 8, 2, BONE);
        // horns
        face.pair(4, 7, 4, BONE);
        face.pair(5, 7, 4, BONE);
        face.pair(5, 8, 4, BONE);
        face.pair(6, 8, 4, BONE);
        face.pair(6, 9, 4, BONE_TIP);
    }

    /** Low enough to leave the skull behind it in sight. */
    private static void gate(Side face) {
        for (int y = 0; y < 4; y++) {
            face.pair(3, y, GATE, y == 0 ? DARK : Blocks.CRIMSON_STEM.defaultBlockState());
        }
        face.row(2, 3, GATE, RED_BRICKS);
        face.pair(4, 3, GATE, RED_BRICKS);
        face.row(3, 4, GATE, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
        face.put(0, 4, GATE, BONE_TIP);
        // the beam ends in tusks
        face.pair(4, 4, GATE, DARK);
        face.pair(5, 4, GATE, BONE);
        face.pair(6, 4, GATE, BONE);
        face.pair(6, 5, GATE, BONE_TIP);
        face.pair(5, 3, GATE, LANTERN);
    }

    /** Whether a position is on the shrine platform (the safe zone), measured from the platform centre. */
    public static boolean onPlatform(double dx, double dz) {
        return Math.max(Math.abs(dx), Math.abs(dz)) <= PLATFORM + 0.5;
    }
}
