package com.jjkfruits.world.campus;

import com.jjkfruits.world.campus.Pen.Wall;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** West of the court: five classrooms, the staff room and the headmistress' office on two floors. */
final class SchoolWing {
    private static final int[] ROOMS = {57, 68, 79};
    private static final int GROUND = 32;
    private static final int UPSTAIRS = 38;

    private final Pen p;

    SchoolWing(Pen p) {
        this.p = p;
    }

    void draw() {
        shell(this.p, 31, 49);
        for (int y : new int[] {GROUND, UPSTAIRS}) {
            this.p.wall(43, 56, 43, 89, y, 5, 11, Wall.SHOJI);
            for (int z : new int[] {67, 78, 89}) {
                this.p.wall(31, z, 43, z, y, 5, 6, Wall.PLASTER);
            }
            corridor(y);
        }
        stairwell(this.p, 34, Pen.E, 32, 48);
        entrance();
        for (int i = 0; i < 3; i++) {
            classroom(ROOMS[i], GROUND, i);
        }
        classroom(68, UPSTAIRS, 3);
        staffRoom(79);
        office();
    }

    /** The timber house both wings share: two floors, a skirt roof between them and the big roof. */
    static void shell(Pen p, int x0, int x1) {
        for (int x = x0 - 2; x <= x1 + 2; x++) {
            for (int z = 54; z <= 99; z++) {
                p.c.set(x, 30, z, Blocks.STONE_BRICKS);
            }
        }
        p.box(x0 - 1, 31, 55, x1 + 1, 31, 98, Blocks.POLISHED_ANDESITE);
        p.box(x0, 31, 56, x1, 31, 97, Blocks.SPRUCE_PLANKS);
        for (int y : new int[] {GROUND, UPSTAIRS}) {
            p.box(x0, y + 5, 56, x1, y + 5, 97, Blocks.SPRUCE_PLANKS);
            p.wall(x0, 56, x0, 97, y, 5, 4, Wall.SHOJI);
            p.wall(x1, 56, x1, 97, y, 5, 4, Wall.SHOJI);
            p.wall(x0, 56, x1, 56, y, 5, 6, Wall.PLASTER);
            p.wall(x0, 97, x1, 97, y, 5, 6, Wall.PLASTER);
        }
        new Roof(p, x0 - 3, 53, x1 + 3, 100, 36, 3).skirt(3);
        new Roof(p, x0 - 2, 54, x1 + 2, 99, 42, 2).full(false, 5);
    }

    /** Two flights side by side would be too wide: one flight from the ground floor, starting at x0. */
    static void stairwell(Pen p, int x0, Direction up, int hallX0, int hallX1) {
        p.box(hallX0, GROUND, 90, hallX1, GROUND + 4, 96, Blocks.AIR);
        int z = up == Pen.E ? 94 : 95;
        int end = x0 + up.getStepX() * 4;
        p.box(Math.min(x0, end), 37, 94, Math.max(x0, end), 37, 95, Blocks.AIR);
        p.flight(x0, GROUND, z, up, 6, 2, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS);
        // the railing around the hole upstairs
        for (int i = 0; i <= 4; i++) {
            p.c.set(x0 + up.getStepX() * i, UPSTAIRS, 93, Blocks.DARK_OAK_FENCE);
        }
        for (int dz = 93; dz <= 95; dz++) {
            p.c.set(x0 - up.getStepX(), UPSTAIRS, dz, Blocks.DARK_OAK_FENCE);
        }
    }

    private void corridor(int y) {
        for (int z = 59; z <= 89; z += 6) {
            this.p.hang(46, y + 5, z, 0);
        }
        for (int z : new int[] {92, 95}) {
            this.p.hang(46, y + 5, z, 0);
            this.p.hang(40, y + 5, z == 95 && y == GROUND ? 92 : z, 0);
        }
        this.p.hang(34, y + 5, 91, 0);
        // lockers: steel doors on a row of cupboards
        for (int z : new int[] {62, 73, 84}) {
            for (int i = 0; i < 4; i++) {
                this.p.box(44, y, z + i, 44, y + 1, z + i, Blocks.LIGHT_GRAY_CONCRETE);
                for (int h = 0; h < 2; h++) {
                    this.p.trapdoor(45, y + h, z + i, Blocks.IRON_TRAPDOOR, Pen.E, true, false);
                }
            }
            this.p.c.set(44, y + 2, z, Blocks.POTTED_FERN);
        }
        this.p.box(46, y, 58, 47, y, y == GROUND ? 92 : 88, Blocks.BROWN_CARPET);
        this.p.c.set(48, y, 57, Blocks.SPRUCE_PLANKS);
        this.p.c.set(48, y + 1, 57, Blocks.POTTED_BAMBOO);
    }

    private void entrance() {
        this.p.doubleDoor(49, GROUND, 93, Blocks.SPRUCE_DOOR, Pen.E);
        this.p.box(50, 31, 93, 50, 31, 94, Blocks.POLISHED_ANDESITE);
        for (int z = 92; z <= 95; z++) {
            this.p.stair(51, 31, z, Blocks.POLISHED_ANDESITE_STAIRS, Pen.W);
        }
        this.p.brazier(51, 31, 90);
        this.p.brazier(51, 31, 97);
        this.p.c.set(33, GROUND, 96, Blocks.STRIPPED_SPRUCE_WOOD);
        this.p.c.set(33, GROUND + 1, 96, Blocks.LANTERN);
        this.p.c.set(39, GROUND, 96, Blocks.STRIPPED_SPRUCE_WOOD);
        this.p.c.set(39, GROUND + 1, 96, Blocks.LANTERN);
        // shoe cupboard in the hall
        this.p.box(42, GROUND, 96, 47, GROUND, 96, Blocks.SPRUCE_PLANKS);
        this.p.c.set(43, GROUND + 1, 96, Blocks.POTTED_AZALEA);
        this.p.box(42, UPSTAIRS, 96, 47, UPSTAIRS, 96, Blocks.BOOKSHELF);
        this.p.c.set(44, UPSTAIRS + 1, 96, Blocks.POTTED_FERN);
    }

    /** Ten blocks deep, blackboard in the north; "kind" only changes the back of the room. */
    private void classroom(int z, int y, int kind) {
        this.p.door(43, y, z + 1, Blocks.SPRUCE_DOOR, Pen.W, false);
        board(z, y);
        this.p.box(35, y, z + 2, 36, y, z + 2, Blocks.STRIPPED_SPRUCE_WOOD);
        this.p.candles(35, y + 1, z + 2, 2);
        for (int x = 33; x <= 41; x += 2) {
            for (int row = z + 4; row <= z + 7; row += 3) {
                this.p.table(x, y, row);
                this.p.stair(x, y, row + 1, Blocks.SPRUCE_STAIRS, Pen.S);
            }
        }
        for (int x : new int[] {34, 40}) {
            this.p.hang(x, y + 5, z + 2, 0);
            this.p.hang(x, y + 5, z + 6, 0);
        }
        for (int x = 33; x <= 41; x++) {
            Block shelf = switch (kind) {
                case 0 -> Blocks.BOOKSHELF;
                case 1 -> x % 2 == 0 ? Blocks.SPRUCE_PLANKS : Blocks.STRIPPED_SPRUCE_WOOD;
                case 2 -> x % 3 == 0 ? Blocks.TARGET : Blocks.HAY_BLOCK;
                default -> x % 3 == 0 ? Blocks.AMETHYST_BLOCK : Blocks.BOOKSHELF;
            };
            this.p.c.set(x, y, z + 9, shelf);
        }
        this.p.c.set(34, y + 1, z + 9, Blocks.POTTED_BAMBOO);
        this.p.c.set(38, y + 1, z + 9, Blocks.POTTED_FERN);
        this.p.candles(40, y + 1, z + 9, 3);
    }

    private void board(int z, int y) {
        this.p.box(34, y + 1, z, 40, y + 3, z, Blocks.BLACK_CONCRETE);
        this.p.box(33, y, z, 33, y + 4, z, Blocks.STRIPPED_SPRUCE_LOG);
        this.p.box(41, y, z, 41, y + 4, z, Blocks.STRIPPED_SPRUCE_LOG);
        this.p.beamX(34, 40, y, z, Blocks.STRIPPED_SPRUCE_LOG);
        this.p.beamX(34, 40, y + 4, z, Blocks.STRIPPED_SPRUCE_LOG);
    }

    private void staffRoom(int z) {
        int y = UPSTAIRS;
        this.p.door(43, y, z + 1, Blocks.SPRUCE_DOOR, Pen.W, false);
        this.p.box(32, y, z, 41, y + 2, z, Blocks.BOOKSHELF);
        for (int x = 34; x <= 39; x++) {
            this.p.table(x, y, z + 5);
            if (x % 2 == 0) {
                this.p.stair(x, y, z + 4, Blocks.SPRUCE_STAIRS, Pen.N);
                this.p.stair(x + 1, y, z + 6, Blocks.SPRUCE_STAIRS, Pen.S);
            }
        }
        this.p.candles(35, y + 1, z + 5, 1);
        this.p.c.set(37, y + 1, z + 5, Blocks.POTTED_AZALEA);
        this.p.box(33, y, z + 9, 41, y, z + 9, Blocks.STRIPPED_SPRUCE_WOOD);
        this.p.c.set(34, y + 1, z + 9, Blocks.LANTERN);
        this.p.c.set(36, y + 1, z + 9, Blocks.POTTED_FERN);
        this.p.c.set(39, y, z + 9, Blocks.CAULDRON);
        this.p.c.set(40, y + 1, z + 9, Blocks.LANTERN);
        this.p.hang(34, y + 5, z + 3, 0);
        this.p.hang(39, y + 5, z + 3, 0);
        this.p.hang(37, y + 5, z + 7, 0);
    }

    /** The whole north end upstairs, across the corridor's width as well. */
    private void office() {
        int y = UPSTAIRS;
        this.p.box(43, y, 57, 43, y + 4, 66, Blocks.AIR);
        this.p.box(44, y, 57, 48, y + 4, 66, Blocks.AIR);
        this.p.wall(43, 67, 49, 67, y, 5, 6, Wall.PLASTER);
        this.p.doubleDoor(46, y, 67, Blocks.DARK_OAK_DOOR, Pen.N);
        this.p.box(32, 37, 57, 48, 37, 66, Blocks.DARK_OAK_PLANKS);
        this.p.box(36, y, 59, 46, y, 64, Blocks.ORANGE_CARPET);
        this.p.box(37, y, 60, 45, y, 63, Blocks.BROWN_CARPET);
        // desk in front of a wall of books, a small watch fire on either side
        this.p.box(32, y, 57, 48, y + 3, 57, Blocks.BOOKSHELF);
        for (int x : new int[] {32, 36, 44, 48}) {
            this.p.box(x, y, 57, x, y + 4, 57, Blocks.STRIPPED_DARK_OAK_LOG);
        }
        this.p.box(39, y + 1, 57, 41, y + 3, 57, Blocks.CALCITE);
        this.p.c.set(40, y + 1, 57, Blocks.POLISHED_BLACKSTONE);
        this.p.c.set(40, y + 2, 57, Blocks.SHROOMLIGHT);
        this.p.c.set(40, y + 3, 57, Blocks.ORANGE_TERRACOTTA);
        this.p.stair(40, y, 59, Blocks.DARK_OAK_STAIRS, Pen.N);
        this.p.box(38, y, 60, 42, y, 60, Blocks.STRIPPED_DARK_OAK_WOOD);
        this.p.c.set(38, y, 59, Blocks.STRIPPED_DARK_OAK_WOOD);
        this.p.c.set(42, y, 59, Blocks.STRIPPED_DARK_OAK_WOOD);
        this.p.candles(38, y + 1, 60, 3);
        this.p.c.set(42, y + 1, 60, Blocks.POTTED_CORNFLOWER);
        for (int x : new int[] {38, 42}) {
            this.p.stair(x, y, 63, Blocks.DARK_OAK_STAIRS, Pen.S);
        }
        // tea corner
        this.p.box(32, y, 59, 32, y, 61, Blocks.STRIPPED_DARK_OAK_WOOD);
        this.p.c.set(32, y + 1, 60, Blocks.POTTED_BAMBOO);
        this.p.table(33, y, 64);
        this.p.table(34, y, 64);
        this.p.candles(33, y + 1, 64, 1);
        for (int x = 32; x <= 35; x++) {
            this.p.c.set(x, y, 63, x % 2 == 0 ? Blocks.WHITE_CARPET : Blocks.ORANGE_CARPET);
            this.p.c.set(x, y, 65, x % 2 == 0 ? Blocks.ORANGE_CARPET : Blocks.WHITE_CARPET);
        }
        this.p.hang(35, y + 5, 60, 0);
        this.p.hang(45, y + 5, 60, 0);
        this.p.hang(40, y + 5, 64, 0);
        this.p.hang(34, y + 5, 65, 0);
        this.p.hang(47, y + 5, 65, 0);
    }
}
