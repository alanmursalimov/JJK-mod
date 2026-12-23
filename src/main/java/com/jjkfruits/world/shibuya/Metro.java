package com.jjkfruits.world.shibuya;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

/** The underground: ticket hall below the plaza, corridors to the street, two platforms below the hall. */
final class Metro {
    /** Floor blocks of the hall and of the platforms. */
    private static final int HALL = 14;
    private static final int PLATFORM = 6;
    private static final int BED = 4;

    /** Hollow spaces: x0, y0, z0, x1, y1, z1. */
    private static final int[][] ROOMS = {
        {100, HALL + 1, 112, 148, 19, 146},
        {98, HALL + 1, 79, 101, 18, 112},
        {123, HALL + 1, 88, 130, 18, 91},
        {123, HALL + 1, 88, 126, 18, 112},
        {79, HALL + 1, 116, 100, 18, 119},
        {139, HALL + 1, 146, 144, 18, 150},
        {50, PLATFORM + 1, 116, 150, 12, 137},
        {4, BED + 1, 122, 203, 10, 131},
    };

    private Metro() {
    }

    static void draw(Pen p) {
        for (int[] r : ROOMS) {
            for (int y = r[1] - 1; y <= r[4] + 1; y++) {
                boolean plate = y == r[1] - 1 || y == r[4] + 1;
                int h = y - r[1];
                Block b = plate ? Blocks.SMOOTH_STONE : h == 2 ? Blocks.CYAN_CONCRETE : h == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.WHITE_CONCRETE;
                p.fill(r[0] - 1, y, r[2] - 1, r[3] + 1, y, r[5] + 1, b);
            }
        }
        tunnelWalls(p);
        for (int[] r : ROOMS) {
            p.air(r[0], r[1], r[2], r[3], r[4], r[5]);
        }
        for (int i = 0; i < 6; i++) {
            floor(p, ROOMS[i]);
        }
        platforms(p);
        hall(p);
        stairs(p, 131, 121, Direction.EAST, 4, true);
        stairs(p, 88, 79, Direction.EAST, 2, true);
        stairs(p, 79, 106, Direction.SOUTH, 2, true);
        stairs(p, 140, 88, Direction.WEST, 2, true);
        stairs(p, 140, 160, Direction.NORTH, 4, false);
    }

    private static void tunnelWalls(Pen p) {
        for (int x = 3; x <= 204; x++) {
            boolean ring = x % 8 == 0;
            Block b = ring ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS;
            if (x < 50 || x > 150) {
                p.fill(x, BED, 121, x, 11, 132, b);
            }
        }
    }

    /** Tiled floor with a yellow guide line, lights in the ceiling. */
    private static void floor(Pen p, int[] r) {
        boolean alongX = r[3] - r[0] >= r[5] - r[2];
        for (int z = r[2]; z <= r[5]; z++) {
            for (int x = r[0]; x <= r[3]; x++) {
                int across = alongX ? z - (r[2] + r[5]) / 2 : x - (r[0] + r[3]) / 2;
                int along = alongX ? x : z;
                p.set(x, r[1] - 1, z, across == 0 ? Blocks.YELLOW_TERRACOTTA : (x + z) % 2 == 0 ? Blocks.POLISHED_DIORITE : Blocks.POLISHED_ANDESITE);
                if (Math.floorMod(across, 6) == 1 && along % 4 != 0) {
                    p.set(x, r[4] + 1, z, Blocks.SEA_LANTERN);
                }
            }
        }
    }

    private static void platforms(Pen p) {
        BlockState rail = Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST);
        for (int x = 4; x <= 203; x++) {
            for (int z = 122; z <= 131; z++) {
                p.set(x, BED, z, Pen.hash(x, 1, z) % 4 == 0 ? Blocks.TUFF : Blocks.ANDESITE);
            }
            p.set(x, BED + 1, 124, rail);
            p.set(x, BED + 1, 129, rail);
            if (x >= 50 && x <= 150 && x % 6 < 3) {
                p.set(x, 13, 129, Blocks.SEA_LANTERN);
            }
            if ((x < 50 || x > 150) && x % 6 == 4) {
                p.set(x, 9, 121, Blocks.OCHRE_FROGLIGHT);
                p.set(x, 9, 132, Blocks.OCHRE_FROGLIGHT);
            }
        }
        p.fill(4, BED + 1, 122, 4, 10, 131, Blocks.BLACK_CONCRETE);
        p.fill(203, BED + 1, 122, 203, 10, 131, Blocks.BLACK_CONCRETE);
        for (int x = 50; x <= 150; x++) {
            for (int side = 0; side < 2; side++) {
                int wall = side == 0 ? 116 : 137;
                int in = side == 0 ? 1 : -1;
                for (int d = 0; d < 6; d++) {
                    int z = wall + d * in;
                    p.fill(x, BED, z, x, PLATFORM - 1, z, Blocks.SMOOTH_STONE);
                    p.set(x, PLATFORM, z, d == 5 ? Blocks.POLISHED_DIORITE : d == 4 ? Blocks.YELLOW_TERRACOTTA : (x + z) % 2 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS);
                }
                p.set(x, 13, wall + 4 * in, x % 5 == 0 ? Blocks.SMOOTH_STONE : Blocks.SEA_LANTERN);
                p.set(x, 13, wall + in, x % 5 == 0 ? Blocks.SMOOTH_STONE : Blocks.SEA_LANTERN);
                if (x % 10 == 2) {
                    p.fill(x, PLATFORM + 1, wall + 3 * in, x, 12, wall + 3 * in, Blocks.CYAN_TERRACOTTA);
                    p.set(x, PLATFORM + 3, wall + 3 * in, Blocks.WHITE_CONCRETE);
                }
                if (x % 14 == 0 && x < 148) {
                    Signs.board(p, x, PLATFORM + 2, wall - in, Direction.EAST, 9, 4, x + side);
                }
            }
        }
        // steps out of the pit at both ends of the platforms
        for (int x : new int[] {50, 150}) {
            Direction up = x == 50 ? Direction.EAST : Direction.WEST;
            int back = up.getStepX();
            for (int z : new int[] {121, 132}) {
                p.air(x, PLATFORM - 1, z, x + back * 2, PLATFORM, z);
                p.set(x, BED + 1, z, Pen.stair(Blocks.STONE_BRICK_STAIRS, up));
                p.set(x + back, BED + 1, z, Blocks.STONE_BRICKS);
                p.set(x + back, PLATFORM, z, Pen.stair(Blocks.STONE_BRICK_STAIRS, up));
                p.set(x + back * 2, PLATFORM - 1, z, Blocks.STONE_BRICKS);
                p.set(x + back * 2, PLATFORM, z, Blocks.STONE_BRICKS);
            }
        }
        for (int i = 0; i < 3; i++) {
            Rail.train(p, true, 122, 56 + i * 21, BED, 20, Blocks.MAGENTA_CONCRETE, i == 0, i == 2);
        }
        for (int x : new int[] {70, 90, 140}) {
            p.fill(x, PLATFORM + 1, 116, x + 2, PLATFORM + 1, 116, Pen.stair(Blocks.WARPED_STAIRS, Direction.NORTH));
            p.fill(x, PLATFORM + 1, 137, x + 2, PLATFORM + 1, 137, Pen.stair(Blocks.WARPED_STAIRS, Direction.SOUTH));
            Kit.vending(p, x + 5, PLATFORM + 1, 116, Direction.SOUTH, x);
            Kit.vending(p, x + 6, PLATFORM + 1, 116, Direction.SOUTH, x + 1);
            Kit.vending(p, x + 5, PLATFORM + 1, 137, Direction.NORTH, x + 2);
        }
    }

    private static void hall(Pen p) {
        for (int x = 104; x <= 144; x += 8) {
            for (int z : new int[] {114, 128, 140}) {
                p.fill(x, HALL + 1, z, x + 1, 19, z + 1, Blocks.POLISHED_ANDESITE);
                p.fill(x, HALL + 3, z, x + 1, HALL + 3, z + 1, Blocks.CYAN_CONCRETE);
                p.fill(x, HALL + 1, z, x + 1, HALL + 1, z + 1, Blocks.POLISHED_DEEPSLATE);
            }
        }
        for (int z : new int[] {117, 133}) {
            down(p, 108, z, 1);
            down(p, 130, z, -1);
        }
        // small shops along the south wall, ticket machines along the north wall
        for (int i = 0; i < 4; i++) {
            int x = 103 + i * 9;
            Block wall = Pen.pick(i, Blocks.SPRUCE_PLANKS, Blocks.WHITE_CONCRETE, Blocks.PINK_CONCRETE, Blocks.BLUE_CONCRETE);
            p.fill(x, HALL + 1, 143, x, 19, 146, wall);
            p.fill(x + 7, HALL + 1, 143, x + 7, 19, 146, wall);
            Signs.board(p, x, HALL + 4, 143, Direction.EAST, 8, 2, 300 + i);
            p.fill(x + 1, HALL + 1, 143, x + 4, HALL + 1, 143, Pen.slabTop(Blocks.SMOOTH_QUARTZ_SLAB));
            for (int k = 1; k < 7; k++) {
                p.set(x + k, HALL + 1, 146, Blocks.BOOKSHELF);
                p.set(x + k, HALL + 2, 146, k % 3 == 0 ? Blocks.SEA_LANTERN : Pen.pick(i * 7 + k, Rooms.WOOL));
            }
        }
        for (int x = 106; x < 122; x++) {
            boolean gap = x % 5 == 4;
            p.set(x, HALL + 1, 112, gap ? Blocks.POLISHED_ANDESITE : Blocks.LIGHT_GRAY_CONCRETE);
            p.set(x, HALL + 2, 112, gap ? Blocks.POLISHED_ANDESITE : x % 5 == 1 ? Blocks.SEA_LANTERN : Blocks.BLACK_CONCRETE);
            p.set(x, HALL + 3, 112, Blocks.YELLOW_CONCRETE);
        }
        Signs.board(p, 149, HALL + 2, 126, Direction.SOUTH, 13, 4, 77);
        for (int z = 131; z < 139; z += 4) {
            p.fill(146, HALL + 1, z, 146, HALL + 1, z + 2, Pen.stair(Blocks.WARPED_STAIRS, Direction.EAST));
        }
    }

    /** Stairs from the hall to a platform, three wide from z on, with gates in front. */
    private static void down(Pen p, int x, int z, int step) {
        for (int i = 0; i < 8; i++) {
            int cx = x + i * step;
            int y = HALL - i;
            p.fill(cx, PLATFORM + 1, z, cx, y - 1, z + 2, Blocks.LIGHT_GRAY_CONCRETE);
            p.air(cx, y + 1, z, cx, Math.min(y + 4, HALL + 2), z + 2);
            p.fill(cx, y, z, cx, y, z + 2, Pen.stair(Blocks.STONE_BRICK_STAIRS, step > 0 ? Direction.WEST : Direction.EAST));
            if (i > 0) {
                p.set(cx, HALL + 1, z - 1, Blocks.IRON_BARS);
                p.set(cx, HALL + 1, z + 3, Blocks.IRON_BARS);
            }
        }
        p.fill(x + 8 * step, HALL, z, x + 8 * step, HALL, z + 2, Blocks.POLISHED_DEEPSLATE);
        p.fill(x + 8 * step, HALL + 1, z - 1, x + 8 * step, HALL + 1, z + 3, Blocks.IRON_BARS);
        for (int k = -2; k <= 4; k += 2) {
            p.fill(x - 3 * step, HALL + 1, z + k, x - 4 * step, HALL + 1, z + k, Blocks.IRON_BLOCK);
            p.set(x - 4 * step, HALL + 2, z + k, Blocks.VERDANT_FROGLIGHT);
        }
    }

    /** Ten steps from the street to the hall level. (x, z) is the lowest corner of the top step. */
    private static void stairs(Pen p, int x, int z, Direction down, int width, boolean street) {
        boolean alongX = down.getAxis() == Direction.Axis.X;
        for (int i = 0; i < 10; i++) {
            int y = Pen.STREET - i;
            for (int w = -1; w <= width; w++) {
                int cx = x + down.getStepX() * i + (alongX ? 0 : w);
                int cz = z + down.getStepZ() * i + (alongX ? w : 0);
                boolean wall = w < 0 || w == width;
                if (wall) {
                    p.fill(cx, y - 1, cz, cx, Pen.STREET, cz, y > 19 || !hallAt(cx, cz) ? Blocks.WHITE_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE);
                    if (i % 3 == 1) {
                        p.set(cx, Math.min(y + 3, Pen.STREET - 1), cz, Blocks.SEA_LANTERN);
                    }
                    if (hallAt(cx, cz)) {
                        p.fill(cx, HALL + 1, cz, cx, y, cz, Blocks.LIGHT_GRAY_CONCRETE);
                    }
                } else {
                    p.fill(cx, HALL + 1, cz, cx, y - 1, cz, Blocks.LIGHT_GRAY_CONCRETE);
                    p.air(cx, y + 1, cz, cx, i < 6 ? Pen.STREET : Math.min(y + 4, Pen.STREET - 2), cz);
                    p.set(cx, y, cz, Pen.stair(Blocks.STONE_BRICK_STAIRS, down.getOpposite()));
                }
                p.keepClear(cx, cz);
                if (street && (wall && i < 7 || i == 6)) {
                    p.set(cx, Pen.STREET + 1, cz, Blocks.POLISHED_DEEPSLATE);
                    p.set(cx, Pen.STREET + 2, cz, Blocks.GLASS_PANE);
                    if ((i == 0 || i == 6) && wall) {
                        p.fill(cx, Pen.STREET + 2, cz, cx, Pen.STREET + 4, cz, Blocks.POLISHED_DEEPSLATE);
                    }
                } else if (!street && (wall && i < 7 || i == 6)) {
                    p.set(cx, Pen.STREET + 1, cz, Blocks.IRON_BARS);
                }
                if (street && i < 7) {
                    p.set(cx, Pen.STREET + 5, cz, i == 0 ? Blocks.CYAN_CONCRETE : !wall && i % 3 == 0 ? Blocks.SEA_LANTERN : Blocks.POLISHED_DEEPSLATE);
                    if (i == 0) {
                        p.set(cx, Pen.STREET + 6, cz, w % 2 == 0 ? Blocks.SEA_LANTERN : Blocks.CYAN_CONCRETE);
                    }
                }
            }
        }
        for (int i = 1; i < 4; i++) {
            for (int w = -1; w <= width; w++) {
                p.keepClear(x - down.getStepX() * i + (alongX ? 0 : w), z - down.getStepZ() * i + (alongX ? w : 0));
            }
        }
    }

    private static boolean hallAt(int x, int z) {
        int[] r = ROOMS[0];
        return x >= r[0] && x <= r[3] && z >= r[2] && z <= r[5];
    }
}
