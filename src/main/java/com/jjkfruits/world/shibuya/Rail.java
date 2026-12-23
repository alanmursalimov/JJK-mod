package com.jjkfruits.world.shibuya;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

/** The raised railway on the east side with its platform and train, and the small bars in its arches. */
final class Rail {
    /** Edges of the viaduct. */
    private static final int WEST = 160;
    private static final int EAST = 177;
    private static final int BED = 31;
    /** Platform and train floor. */
    static final int FLOOR = 33;
    private static final int PLATFORM_FROM = 114;
    private static final int PLATFORM_TO = 200;

    private Rail() {
    }

    static void draw(Pen p) {
        for (int z = 1; z < 207; z++) {
            boolean street = z >= 88 && z <= 110;
            for (int x = WEST; x <= EAST; x++) {
                boolean side = x == WEST || x == EAST;
                p.set(x, BED - 1, z, side ? Blocks.WAXED_OXIDIZED_CUT_COPPER : (x == 165 || x == 172) && z % 6 == 0 && street ? Blocks.SEA_LANTERN : Blocks.SMOOTH_STONE);
                p.set(x, BED, z, side ? Blocks.WAXED_OXIDIZED_CUT_COPPER : Pen.hash(x, 2, z) % 4 == 0 ? Blocks.TUFF : Blocks.ANDESITE);
                if (side) {
                    p.set(x, BED - 2, z, z % 4 == 0 ? Blocks.WAXED_OXIDIZED_COPPER : Blocks.WAXED_OXIDIZED_CUT_COPPER);
                    p.fill(x, BED + 1, z, x, BED + 2, z, z % 4 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.LIGHT_GRAY_CONCRETE);
                    if (z % 8 == 2) {
                        p.set(x, BED + 1, z, Blocks.PEARLESCENT_FROGLIGHT);
                    }
                }
            }
            BlockState rail = Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH);
            p.set(168, BED + 1, z, rail);
            p.set(173, BED + 1, z, rail);
            p.set(168, BED + 9, z, Kit.chain(Direction.Axis.Z));
            p.set(173, BED + 9, z, Kit.chain(Direction.Axis.Z));
        }
        for (int z = 8; z < 112; z += 14) {
            p.fill(WEST, FLOOR + 1, z, WEST, BED + 10, z, Blocks.POLISHED_DEEPSLATE_WALL);
            p.fill(EAST, FLOOR + 1, z, EAST, BED + 10, z, Blocks.POLISHED_DEEPSLATE_WALL);
            p.fill(WEST, BED + 11, z, EAST, BED + 11, z, Blocks.POLISHED_DEEPSLATE);
            p.fill(168, BED + 10, z, 168, BED + 10, z, Blocks.IRON_BARS);
            p.fill(173, BED + 10, z, 173, BED + 10, z, Blocks.IRON_BARS);
            p.set(WEST + 1, BED + 10, z, Blocks.SEA_LANTERN);
            p.set(EAST - 1, BED + 10, z, Blocks.SEA_LANTERN);
        }
        // the piers that carry it over the east road
        for (int x : new int[] {163, 173}) {
            p.fill(x, Pen.STREET + 1, 98, x + 1, BED - 2, 100, Blocks.LIGHT_GRAY_CONCRETE);
            p.fill(x, Pen.STREET + 1, 98, x + 1, Pen.STREET + 1, 100, Blocks.YELLOW_CONCRETE);
        }
        for (int z = 6; z < 80; z += 11) {
            bay(p, z, z + 11, true, true);
        }
        bay(p, 112, 123, true, true);
        bay(p, 123, 133, true, true);
        bay(p, 133, 151, false, true);
        for (int z = 151; z < 200; z += 13) {
            bay(p, z, Math.min(z + 13, 203), false, true);
        }
        p.fill(WEST, Pen.STREET + 1, 1, EAST, BED - 2, 5, Blocks.BRICKS);
        p.fill(WEST, Pen.STREET + 1, 83, EAST, BED - 2, 87, Blocks.LIGHT_GRAY_CONCRETE);
        p.fill(WEST, Pen.STREET + 1, 111, EAST, BED - 2, 112, Blocks.LIGHT_GRAY_CONCRETE);
        platform(p);
        for (int i = 0; i < 5; i++) {
            train(p, false, 166, 63 + i * 21, BED, 20, Blocks.CYAN_CONCRETE, i == 0, i == 4);
        }
    }

    /** One arch: a tiny bar with doors to the alleys on both sides. */
    private static void bay(Pen p, int z0, int z1, boolean west, boolean east) {
        int seed = Pen.hash(z0, 5, 5);
        int y = Pen.STREET + 1;
        int top = BED - 2;
        Block wall = Pen.pick(seed, Blocks.BRICKS, Blocks.DARK_OAK_PLANKS, Blocks.MUD_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.SPRUCE_PLANKS);
        p.fill(WEST, y, z0, EAST, top, z0, Blocks.LIGHT_GRAY_CONCRETE);
        p.fill(WEST, y, z1, EAST, top, z1, Blocks.LIGHT_GRAY_CONCRETE);
        p.fill(WEST + 1, y - 1, z0 + 1, EAST - 1, y - 1, z1 - 1, Blocks.SPRUCE_PLANKS);
        for (int z = z0 + 1; z < z1; z++) {
            boolean window = (z - z0) % 3 != 0;
            for (int x : new int[] {WEST, EAST}) {
                p.fill(x, y, z, x, y + 3, z, wall);
                if (window) {
                    p.fill(x, y + 1, z, x, y + 2, z, Blocks.YELLOW_STAINED_GLASS);
                }
            }
        }
        // counter in the middle, stools, bottles behind
        for (int z = z0 + 2; z < z1 - 1; z++) {
            boolean walk = z == z0 + 5 || z == z0 + 6;
            if (walk) {
                continue;
            }
            p.set(168, y, z, Blocks.DARK_OAK_PLANKS);
            p.set(170, y, z, Blocks.BOOKSHELF);
            p.set(170, y + 1, z, Pen.pick(seed + z, Blocks.BOOKSHELF, Blocks.HONEYCOMB_BLOCK, Blocks.BROWN_GLAZED_TERRACOTTA));
            if (z % 2 == 0) {
                p.set(166, y, z, Blocks.SPRUCE_FENCE);
                p.set(166, y + 1, z, Blocks.RED_CARPET);
                p.set(168, y + 1, z, Blocks.CANDLE);
            }
            if (z % 4 == 0) {
                p.set(163, y, z, Pen.slabTop(Blocks.SPRUCE_SLAB));
                p.set(174, y, z, Pen.slabTop(Blocks.SPRUCE_SLAB));
            }
        }
        for (int z = z0 + 2; z < z1; z += 4) {
            p.set(164, top, z, Pen.hanging(Blocks.LANTERN));
            p.set(173, top, z, Pen.hanging(Blocks.LANTERN));
            p.set(169, top, z, Pen.hanging(Blocks.LANTERN));
        }
        int d = z0 + 5;
        if (west) {
            p.air(WEST, y, d, WEST, y + 1, d + 1);
            for (int z = z0 + 1; z < z1; z++) {
                p.add(WEST - 1, y + 3, z, (z - z0) % 2 == 0 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL);
            }
            Signs.board(p, WEST - 1, y + 4, z0 + 1, Direction.SOUTH, z1 - z0 - 1, 3, seed);
        }
        if (east) {
            p.air(EAST, y, d, EAST, y + 1, d + 1);
            Signs.board(p, EAST + 1, y + 3, z0 + 1, Direction.SOUTH, z1 - z0 - 1, 3, seed + 1);
        }
    }

    private static void platform(Pen p) {
        for (int z = PLATFORM_FROM; z <= PLATFORM_TO; z++) {
            p.fill(WEST + 1, BED + 1, z, 165, FLOOR, z, Blocks.SMOOTH_STONE);
            p.set(165, FLOOR, z, Blocks.POLISHED_DIORITE);
            p.set(164, FLOOR, z, Blocks.YELLOW_TERRACOTTA);
            boolean open = z >= 143 && z <= 145 || z >= 168 && z <= 173;
            if (!open) {
                p.set(WEST, FLOOR + 1, z, Blocks.POLISHED_DEEPSLATE);
                p.set(WEST, FLOOR + 2, z, Blocks.LIGHT_GRAY_STAINED_GLASS);
                p.set(WEST, FLOOR + 3, z, Blocks.LIGHT_GRAY_STAINED_GLASS);
            }
            // roof
            p.fill(WEST - 1, FLOOR + 6, z, 166, FLOOR + 6, z, z % 8 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.SMOOTH_STONE);
            p.set(166, FLOOR + 6, z, Blocks.CYAN_CONCRETE);
            if (z % 8 == 0) {
                p.fill(162, FLOOR + 1, z, 162, FLOOR + 5, z, Blocks.POLISHED_DEEPSLATE);
            }
            if (z % 3 != 2) {
                p.set(164, FLOOR + 5, z, Pen.rod(Direction.SOUTH));
            }
            if (z % 16 == 4 && !open) {
                p.fill(161, FLOOR + 1, z, 161, FLOOR + 1, z + 2, Pen.stair(Blocks.SPRUCE_STAIRS, Direction.WEST));
            }
        }
        p.fill(WEST, FLOOR + 1, PLATFORM_FROM, 165, FLOOR + 1, PLATFORM_FROM, Blocks.POLISHED_DEEPSLATE);
        p.fill(WEST, FLOOR + 1, PLATFORM_TO, 165, FLOOR + 1, PLATFORM_TO, Blocks.POLISHED_DEEPSLATE);
        // a way back up from the tracks
        p.fill(161, BED + 1, PLATFORM_FROM - 2, 162, BED + 1, PLATFORM_FROM - 2, Pen.stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH));
        p.fill(161, BED + 1, PLATFORM_FROM - 1, 162, BED + 1, PLATFORM_FROM - 1, Blocks.STONE_BRICKS);
        p.fill(161, FLOOR, PLATFORM_FROM - 1, 162, FLOOR, PLATFORM_FROM - 1, Pen.stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH));
        p.air(161, FLOOR + 1, PLATFORM_FROM, 162, FLOOR + 1, PLATFORM_FROM);
        Signs.board(p, WEST - 1, FLOOR + 7, 118, Direction.SOUTH, 26, 5, 71);
        Kit.vending(p, 161, FLOOR + 1, 129, Direction.EAST, 2);
        Kit.vending(p, 161, FLOOR + 1, 130, Direction.EAST, 4);
        // stairs from the plaza straight up to the trains
        for (int i = 0; i < 9; i++) {
            int y = Pen.STREET + 1 + i;
            int z = 134 + i;
            p.fill(157, Pen.STREET + 1, z, 159, y, z, Blocks.LIGHT_GRAY_CONCRETE);
            p.fill(158, y, z, 159, y, z, Pen.stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH));
            p.air(158, y + 1, z, 159, y + 5, z);
            p.set(157, y + 1, z, Blocks.LIGHT_GRAY_CONCRETE);
        }
        p.fill(157, Pen.STREET + 1, 143, 159, FLOOR, 146, Blocks.LIGHT_GRAY_CONCRETE);
        p.air(158, FLOOR + 1, 143, 160, FLOOR + 4, 145);
        p.fill(157, FLOOR + 1, 143, 157, FLOOR + 1, 146, Blocks.LIGHT_GRAY_CONCRETE);
        p.fill(158, FLOOR + 1, 146, 159, FLOOR + 1, 146, Blocks.LIGHT_GRAY_CONCRETE);
        p.set(157, FLOOR + 2, 146, Blocks.SEA_LANTERN);
        p.set(157, Pen.STREET + 3, 134, Blocks.SEA_LANTERN);
    }

    /**
     * A carriage 5 wide: "side" is its first cell across, "from" its first cell along the track. The doors on the low side
     * stand open. Seats, lights, windows.
     */
    static void train(Pen p, boolean alongX, int side, int from, int bed, int length, Block stripe, boolean first, boolean last) {
        int floor = bed + 2;
        Direction in = alongX ? Direction.NORTH : Direction.WEST;
        for (int l = 0; l < length; l++) {
            for (int s = 0; s < 5; s++) {
                int x = alongX ? from + l : side + s;
                int z = alongX ? side + s : from + l;
                boolean wall = s == 0 || s == 4;
                boolean end = l == 0 || l == length - 1;
                boolean door = wall && l % 6 >= 3 && l % 6 <= 4 && l > 1 && l < length - 2;
                if ((l == 3 || l == 4 || l == length - 4 || l == length - 5) && (s == 1 || s == 3)) {
                    p.set(x, bed + 1, z, Blocks.POLISHED_BLACKSTONE);
                }
                p.set(x, floor, z, wall || end ? Blocks.IRON_BLOCK : Blocks.POLISHED_ANDESITE);
                p.air(x, floor + 1, z, x, floor + 3, z);
                boolean nose = l == 0 && first || l == length - 1 && last;
                if (end) {
                    boolean gangway = s == 2 && !nose;
                    p.set(x, floor + 1, z, gangway ? Blocks.AIR : nose && wall ? Blocks.OCHRE_FROGLIGHT : stripe);
                    p.set(x, floor + 2, z, gangway ? Blocks.AIR : wall ? Blocks.IRON_BLOCK : Blocks.BLACK_STAINED_GLASS);
                    p.set(x, floor + 3, z, nose && s == 2 ? Blocks.SHROOMLIGHT : Blocks.IRON_BLOCK);
                } else if (wall && door) {
                    if (s == 4) {
                        p.set(x, floor + 1, z, Blocks.LIGHT_GRAY_CONCRETE);
                        p.set(x, floor + 2, z, Blocks.GRAY_STAINED_GLASS);
                    }
                    p.set(x, floor + 3, z, stripe);
                } else if (wall) {
                    p.set(x, floor + 1, z, stripe);
                    p.set(x, floor + 2, z, Blocks.LIGHT_GRAY_STAINED_GLASS);
                    p.set(x, floor + 3, z, Blocks.IRON_BLOCK);
                } else if (s != 2 && !(l % 6 >= 3 && l % 6 <= 4)) {
                    p.set(x, floor + 1, z, Pen.stair(Blocks.WARPED_STAIRS, s == 1 ? in : in.getOpposite()));
                } else if (s == 2 && l % 6 < 3) {
                    p.set(x, floor + 3, z, Pen.rod(alongX ? Direction.EAST : Direction.SOUTH));
                }
                p.set(x, floor + 4, z, wall ? Blocks.SMOOTH_STONE_SLAB : Blocks.LIGHT_GRAY_CONCRETE);
                if (!wall && s == 2 && l % 8 > 2 && l % 8 < 7) {
                    p.set(x, floor + 5, z, Blocks.SMOOTH_STONE_SLAB);
                }
            }
        }
        if (!last) {
            // bellows to the next carriage
            for (int s = 1; s < 4; s++) {
                int x = alongX ? from + length : side + s;
                int z = alongX ? side + s : from + length;
                p.fill(x, floor, z, x, floor + 3, z, Blocks.BLACK_CONCRETE);
                if (s == 2) {
                    p.air(x, floor + 1, z, x, floor + 2, z);
                }
            }
        }
    }
}
