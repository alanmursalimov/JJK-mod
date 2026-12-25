package com.jjkfruits.world.school;

import com.jjkfruits.world.campus.Noise;
import com.jjkfruits.world.shibuya.Kit;
import com.jjkfruits.world.shibuya.Pen;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * The prison nobody talks about: a hall of 28 x 28 deep under the field, two rows of cells around it, a corridor on
 * each side. The eastern one leads to stairs that come out in a concrete hut beside the field.
 */
final class Cellar {
    static final int FLOOR = 8;
    private static final int TOP = FLOOR + 10;
    private static final int X0 = SchoolBlueprint.CX - 14;
    private static final int X1 = X0 + 27;
    private static final int Z0 = SchoolBlueprint.CZ - 14;
    private static final int Z1 = Z0 + 27;
    /** Depth of the cells behind the walls of the hall. */
    private static final int DEEP = 7;

    private final Pen p;

    Cellar(Pen p) {
        this.p = p;
    }

    void draw() {
        // a shell of solid stone, then the rooms are cut out of it
        for (int x = X0 - DEEP - 2; x <= X1 + DEEP + 2; x++) {
            for (int z = Z0 - DEEP - 2; z <= Z1 + DEEP + 2; z++) {
                for (int y = FLOOR - 1; y <= TOP + 1; y++) {
                    this.p.set(x, y, z, stone(x, y, z));
                }
            }
        }
        this.p.air(X0, FLOOR + 1, Z0, X1, TOP - 1, Z1);
        for (int x = X0; x <= X1; x++) {
            for (int z = Z0; z <= Z1; z++) {
                this.p.set(x, FLOOR, z, floor(x, z));
                boolean beam = (x - X0) % 9 == 0 || (z - Z0) % 9 == 0;
                this.p.set(x, TOP, z, beam ? Blocks.POLISHED_BLACKSTONE : Blocks.DEEPSLATE_TILES);
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int i = 0; i < 28; i++) {
                cells(side, i);
            }
            corridor(side);
        }
        lights();
        stairs();
    }

    private static Block stone(int x, int y, int z) {
        double n = Noise.at(x + y * 3, z + y * 5, 3, 51);
        int h = Pen.hash(x, y, z) % 100;
        return y % 5 == FLOOR % 5 ? Blocks.POLISHED_DEEPSLATE : h < 12 ? Blocks.CRACKED_DEEPSLATE_BRICKS : n > 0.75 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS;
    }

    /** Slabs of dark stone around a drain, with a faded circle of binding marks. */
    private static Block floor(int x, int z) {
        double dx = x - X0 - 13.5;
        double dz = z - Z0 - 13.5;
        double r = Math.hypot(dx, dz);
        double angle = Math.toDegrees(Math.atan2(dz, dx)) + 180;
        int h = Pen.hash(x, 52, z) % 100;
        if (r < 1.6) {
            return Blocks.CHISELED_DEEPSLATE;
        }
        boolean ring = Math.abs(r - 11) < 0.55 || Math.abs(r - 8.2) < 0.45;
        boolean spoke = r > 8.5 && r < 11 && angle % 30 < 6;
        if ((ring || spoke) && h > 18) {
            return h < 30 ? Blocks.RED_NETHER_BRICKS : Blocks.RED_TERRACOTTA;
        }
        if (Math.abs(r - 4.5) < 0.5) {
            return Blocks.POLISHED_BLACKSTONE_BRICKS;
        }
        return h < 8 ? Blocks.CRACKED_DEEPSLATE_TILES : (x / 2 + z / 2) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES;
    }

    /** World x for a cell "deep" blocks behind the wall line and i along the wall. */
    private static int x(Direction side, int i, int deep) {
        return side == Direction.EAST ? X1 + deep : side == Direction.WEST ? X0 - deep : X0 + i;
    }

    private static int z(Direction side, int i, int deep) {
        return side == Direction.SOUTH ? Z1 + deep : side == Direction.NORTH ? Z0 - deep : Z0 + i;
    }

    private void column(Direction side, int i, int d0, int d1, int y0, int y1, Block b) {
        this.p.fill(x(side, i, d0), y0, z(side, i, d0), x(side, i, d1), y1, z(side, i, d1), b);
    }

    /** One slice of the two rows of cells: below behind bars at the hall, above behind a walkway. */
    private void cells(Direction side, int i) {
        boolean middle = i >= 11 && i <= 16;
        int bay = i < 11 ? i % 5 : (i - 17) % 5;
        boolean wall = i < 11 ? bay == 0 : bay == 0 && i > 16;
        int upper = FLOOR + 5;
        int number = Pen.hash(i / 5, side.ordinal(), 4);
        // upper walkway with a rail
        column(side, i, 1, 2, upper + 1, TOP - 1, Blocks.AIR);
        column(side, i, 1, 2, upper, upper, Blocks.POLISHED_BLACKSTONE);
        column(side, i, 1, 1, upper + 1, upper + 1, i % 4 == 0 ? Blocks.POLISHED_BLACKSTONE_WALL : Blocks.IRON_BARS);
        if (!wall) {
            column(side, i, 4, DEEP, upper + 1, TOP - 1, Blocks.AIR);
            column(side, i, 3, 3, upper + 1, TOP - 1, Blocks.IRON_BARS);
        }
        if (middle) {
            return;
        }
        if (!wall) {
            column(side, i, 2, DEEP, FLOOR + 1, upper - 1, Blocks.AIR);
            boolean forced = number % 4 == 0 && bay == 2;
            column(side, i, 1, 1, FLOOR + 1, upper - 1, forced ? Blocks.AIR : Blocks.IRON_BARS);
            if (bay == 1) {
                column(side, i, DEEP, DEEP, FLOOR + 1, FLOOR + 1, Blocks.POLISHED_BLACKSTONE_SLAB); // a bench
                column(side, i, DEEP - 1, DEEP - 1, FLOOR + 1, FLOOR + 1, Blocks.POLISHED_BLACKSTONE_SLAB);
            }
            if (bay == 3) {
                column(side, i, DEEP, DEEP, FLOOR + 2, upper - 1, Blocks.IRON_CHAIN);
                column(side, i, 4, 4, FLOOR + 1, FLOOR + 1, number % 3 == 0 ? Blocks.BONE_BLOCK : Blocks.AIR);
            }
            if (bay == 2 && number % 3 == 1) {
                column(side, i, DEEP + 1, DEEP + 1, FLOOR + 3, FLOOR + 3, Blocks.SHROOMLIGHT);
            }
            if (bay == 4) {
                column(side, i, DEEP - 1, DEEP, FLOOR + 1, FLOOR + 1, number % 2 == 0 ? Blocks.MOSS_CARPET : Blocks.AIR);
            }
        } else {
            column(side, i, 1, 1, FLOOR + 1, upper - 1, Blocks.POLISHED_BLACKSTONE);
            column(side, i, 1, 1, FLOOR + 3, FLOOR + 3, Blocks.CHISELED_POLISHED_BLACKSTONE);
        }
    }

    /** The way out of the hall through a barred gate; three of the four end at fallen rock. */
    private void corridor(Direction side) {
        int length = side == Direction.EAST ? 23 : 15;
        for (int i = 11; i <= 16; i++) {
            boolean frame = i == 11 || i == 16;
            for (int d = 1; d <= length; d++) {
                int x = x(side, i, d);
                int z = z(side, i, d);
                for (int y = FLOOR; y <= FLOOR + 5; y++) {
                    this.p.set(x, y, z, frame || y == FLOOR || y == FLOOR + 5 ? stone(x, y, z) : Blocks.AIR);
                }
                if (d > 2 && (i == 12 || i == 15) && d % 5 == 0) {
                    this.p.set(x, FLOOR + 4, z, Blocks.IRON_CHAIN);
                }
                if (frame && d % 6 == 4) {
                    this.p.set(x, FLOOR + 3, z, d == 4 ? Blocks.SHROOMLIGHT : Blocks.OCHRE_FROGLIGHT);
                }
                if (side != Direction.EAST && !frame && d > 9) {
                    int fallen = (d - 9) + Pen.hash(x, 8, z) % 2 - (i == 13 ? 1 : 0);
                    for (int y = 1; y <= Math.min(4, fallen); y++) {
                        this.p.set(x, FLOOR + y, z, Pen.pick(Pen.hash(x, y, z), Blocks.COBBLED_DEEPSLATE, Blocks.TUFF, Blocks.DEEPSLATE, Blocks.CRACKED_DEEPSLATE_BRICKS));
                    }
                }
            }
            if (frame) {
                column(side, i, 1, 1, FLOOR + 1, FLOOR + 4, Blocks.POLISHED_BLACKSTONE);
                column(side, i, 1, 1, FLOOR + 3, FLOOR + 3, Blocks.SHROOMLIGHT);
            }
        }
        column(side, 11, 1, 1, FLOOR + 5, FLOOR + 5, Blocks.CHISELED_POLISHED_BLACKSTONE);
        column(side, 16, 1, 1, FLOOR + 5, FLOOR + 5, Blocks.CHISELED_POLISHED_BLACKSTONE);
    }

    /** Cold lamps in the ceiling, red ones on the corner pillars, chains between them. */
    private void lights() {
        for (int x = X0 + 4; x <= X1; x += 9) {
            for (int z = Z0 + 4; z <= Z1; z += 9) {
                boolean broken = Pen.hash(x, 5, z) % 4 == 0;
                this.p.fill(x, TOP, z, x + 1, TOP, z + 1, broken ? Blocks.BLACK_CONCRETE : Blocks.PEARLESCENT_FROGLIGHT);
                this.p.set(x, TOP - 3, z + 1, Pen.glow(broken ? 9 : 12));
            }
        }
        for (int x : new int[] {X0, X1}) {
            for (int z : new int[] {Z0, Z1}) {
                this.p.fill(x, FLOOR + 1, z, x, TOP - 1, z, Blocks.POLISHED_BLACKSTONE);
                this.p.set(x, FLOOR + 4, z, Blocks.SHROOMLIGHT);
            }
        }
        for (int i = 3; i < 28; i += 7) {
            for (int j = 1; j < 28; j += 5) {
                int long1 = 1 + Pen.hash(i, j, 77) % 2;
                this.p.fill(X0 + i, TOP - long1, Z0 + j, X0 + i, TOP - 1, Z0 + j, Kit.chain(Direction.Axis.Y));
            }
        }
    }

    /** From the end of the eastern corridor south and up into the hut. */
    private void stairs() {
        int x0 = X1 + 19;
        int z0 = Z1 - 8;
        for (int x = x0 - 1; x <= x0 + 4; x++) {
            for (int z = Z0 + 11; z <= z0 + 17; z++) {
                boolean side = x == x0 - 1 || x == x0 + 4;
                int step = Math.max(0, z - z0);
                int floor = FLOOR + step;
                for (int y = floor; y <= floor + 5 && y <= SchoolBlueprint.G; y++) {
                    boolean air = !side && y > floor && y < floor + 5 && z < z0 + 17 && z > Z0 + 11;
                    this.p.set(x, y, z, air ? Blocks.AIR : stone(x, y, z));
                }
                if (!side && step > 0 && step <= 16) {
                    this.p.set(x, floor, z, Pen.stair(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.SOUTH));
                }
                if (side && z % 5 == 0 && floor + 3 < SchoolBlueprint.G) {
                    this.p.set(x, floor + 3, z, Blocks.OCHRE_FROGLIGHT);
                }
            }
        }
        // the corridor runs into the stair well
        this.p.air(X1 + 2, FLOOR + 1, Z0 + 12, x0, FLOOR + 4, Z0 + 15);
        int g = SchoolBlueprint.G;
        int end = z0 + 16;
        for (int x = x0 - 1; x <= x0 + 4; x++) {
            for (int z = end - 5; z <= end + 5; z++) {
                boolean side = x == x0 - 1 || x == x0 + 4 || z == end - 5 || z == end + 5;
                if (side) {
                    this.p.fill(x, g + 1, z, x, g + 4, z, Pen.hash(x, 6, z) % 5 == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.LIGHT_GRAY_CONCRETE);
                } else {
                    this.p.air(x, g + 1, z, x, g + 4, z);
                    if (z > end) {
                        this.p.set(x, g, z, Blocks.SMOOTH_STONE);
                    }
                }
                this.p.set(x, g + 5, z, Blocks.SMOOTH_STONE);
            }
        }
        this.p.air(x0 + 1, g + 1, end + 5, x0 + 2, g + 3, end + 5);
        this.p.set(x0 + 1, g + 4, end + 5, Blocks.SHROOMLIGHT);
        this.p.set(x0, g + 4, end + 3, Blocks.OCHRE_FROGLIGHT);
        for (int z = end - 6; z <= end + 6; z++) {
            this.p.set(x0 - 2, g + 1, z, z % 2 == 0 ? Blocks.YELLOW_TERRACOTTA : Blocks.BLACK_TERRACOTTA);
        }
    }
}
