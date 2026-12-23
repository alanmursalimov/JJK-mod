package com.jjkfruits.world.campus;

import com.jjkfruits.world.campus.Pen.Wall;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** East of the court: bath, kitchen and common room below, eight small bedrooms above. */
final class Dormitory {
    private static final Block[] QUILTS = {Blocks.GRAY_CARPET, Blocks.ORANGE_CARPET, Blocks.CYAN_CARPET, Blocks.BROWN_CARPET,
            Blocks.LIGHT_GRAY_CARPET, Blocks.GREEN_CARPET, Blocks.RED_CARPET, Blocks.BLUE_CARPET};
    private static final Block[] PLANTS = {Blocks.POTTED_FERN, Blocks.POTTED_BAMBOO, Blocks.POTTED_CACTUS, Blocks.POTTED_AZALEA};
    private static final int GROUND = 32;
    private static final int UPSTAIRS = 38;

    private final Pen p;

    Dormitory(Pen p) {
        this.p = p;
    }

    void draw() {
        SchoolWing.shell(this.p, 111, 129);
        int y = GROUND;
        this.p.wall(117, 56, 117, 78, y, 5, 11, Wall.PLASTER);
        this.p.wall(117, 67, 129, 67, y, 5, 6, Wall.PLASTER);
        this.p.wall(117, 78, 129, 78, y, 5, 6, Wall.PLASTER);
        // plain ceilings: the straw mats upstairs would show through the floor
        for (int z : new int[] {57, 68, 79}) {
            this.p.box(118, y + 4, z, 128, y + 4, z + 9, Blocks.SPRUCE_PLANKS);
        }
        SchoolWing.stairwell(this.p, 126, Pen.W, 112, 128);
        entrance();
        corridor();
        bath();
        kitchen();
        commonRoom();
        upstairs();
    }

    private void entrance() {
        this.p.doubleDoor(111, GROUND, 94, Blocks.SPRUCE_DOOR, Pen.W);
        for (int z = 92; z <= 95; z++) {
            this.p.stair(109, 31, z, Blocks.POLISHED_ANDESITE_STAIRS, Pen.E);
        }
        this.p.brazier(109, 31, 90);
        this.p.brazier(109, 31, 97);
        this.p.box(113, GROUND, 96, 118, GROUND, 96, Blocks.SPRUCE_PLANKS);
        this.p.c.set(114, GROUND + 1, 96, Blocks.POTTED_FERN);
        this.p.c.set(117, GROUND + 1, 96, Blocks.LANTERN);
    }

    private void corridor() {
        for (int z = 59; z <= 77; z += 6) {
            this.p.hang(114, GROUND + 5, z, 0);
        }
        this.p.box(113, GROUND, 58, 114, GROUND, 92, Blocks.GRAY_CARPET);
        this.p.box(116, GROUND, 57, 116, GROUND, 58, Blocks.STRIPPED_SPRUCE_WOOD);
        this.p.c.set(116, GROUND + 1, 57, Blocks.POTTED_BAMBOO);
    }

    /** Two sunken tubs in a stone floor. */
    private void bath() {
        int y = GROUND;
        this.p.box(118, 31, 57, 128, 31, 66, Blocks.SMOOTH_STONE);
        this.p.door(117, y, 64, Blocks.SPRUCE_DOOR, Pen.E, false);
        for (int[] tub : new int[][] {{119, 122}, {125, 128}}) {
            this.p.box(tub[0] - 1, 31, 57, Math.min(tub[1] + 1, 128), 31, 62, Blocks.DEEPSLATE_TILES);
            this.p.box(tub[0], 30, 58, tub[1] - 1, 30, 61, Blocks.POLISHED_DEEPSLATE);
            this.p.box(tub[0], 29, 58, tub[1] - 1, 29, 61, Blocks.STONE);
            this.p.box(tub[0], 31, 58, tub[1] - 1, 31, 61, Blocks.WATER);
        }
        this.p.box(118, y, 57, 128, y + 1, 57, Blocks.POLISHED_ANDESITE);
        this.p.c.set(119, y + 2, 57, Blocks.POTTED_FERN);
        this.p.c.set(123, y + 2, 57, Blocks.LANTERN);
        this.p.c.set(127, y + 2, 57, Blocks.POTTED_BAMBOO);
        for (int x = 122; x <= 128; x += 2) {
            this.p.stair(x, y, 66, Blocks.SPRUCE_STAIRS, Pen.S);
        }
        this.p.hang(121, y + 4, 60, 0);
        this.p.hang(126, y + 4, 60, 0);
        this.p.hang(120, y + 4, 64, 0);
        this.p.hang(126, y + 4, 64, 0);
    }

    private void kitchen() {
        int y = GROUND;
        this.p.door(117, y, 75, Blocks.SPRUCE_DOOR, Pen.E, false);
        // counter along the wall
        for (int x = 119; x <= 127; x++) {
            this.p.c.set(x, y, 68, x == 121 ? Blocks.CAULDRON : x == 124 || x == 125 ? Blocks.POLISHED_BLACKSTONE : Blocks.STRIPPED_SPRUCE_WOOD);
        }
        this.p.c.set(124, y + 1, 68, Blocks.CAULDRON);
        this.p.c.set(119, y + 1, 68, Blocks.POTTED_FERN);
        this.p.c.set(127, y + 1, 68, Blocks.LANTERN);
        for (int x = 119; x <= 127; x++) {
            this.p.slabTop(x, y + 2, 68, Blocks.SPRUCE_SLAB);
        }
        this.p.box(128, y, 69, 128, y + 1, 70, Blocks.HAY_BLOCK);
        this.p.c.set(128, y, 71, Blocks.PUMPKIN);
        for (int x = 120; x <= 126; x++) {
            this.p.table(x, y, 73);
            if (x % 2 == 0) {
                this.p.stair(x, y, 72, Blocks.SPRUCE_STAIRS, Pen.N);
                this.p.stair(x, y, 74, Blocks.SPRUCE_STAIRS, Pen.S);
            }
        }
        this.p.candles(121, y + 1, 73, 2);
        this.p.c.set(123, y + 1, 73, Blocks.POTTED_AZALEA);
        this.p.candles(125, y + 1, 73, 2);
        this.p.hang(120, y + 4, 70, 0);
        this.p.hang(126, y + 4, 70, 0);
        this.p.hang(123, y + 4, 76, 0);
        this.p.hang(119, y + 4, 75, 0);
        this.p.box(120, y, 77, 127, y + 1, 77, Blocks.BOOKSHELF);
        this.p.box(122, y, 77, 124, y + 1, 77, Blocks.STRIPPED_SPRUCE_WOOD);
    }

    /** Open to the hall: mats around a sunken fire bowl, sofas and books. */
    private void commonRoom() {
        int y = GROUND;
        this.p.tatami(118, 80, 127, 89, 31);
        this.p.box(121, 31, 83, 124, 31, 86, Blocks.POLISHED_DEEPSLATE);
        this.p.box(122, 31, 84, 123, 31, 85, Blocks.SHROOMLIGHT);
        this.p.box(122, y, 84, 123, y, 85, Blocks.IRON_BARS);
        for (int i = 121; i <= 124; i++) {
            this.p.c.set(i, y, 82, i % 2 == 0 ? Blocks.ORANGE_CARPET : Blocks.BROWN_CARPET);
            this.p.c.set(i, y, 87, i % 2 == 0 ? Blocks.BROWN_CARPET : Blocks.ORANGE_CARPET);
        }
        for (int z = 82; z <= 87; z++) {
            this.p.stair(127, y, z, Blocks.DARK_OAK_STAIRS, Pen.E);
        }
        this.p.box(119, y, 79, 127, y + 2, 79, Blocks.BOOKSHELF);
        for (int x = 119; x <= 127; x += 4) {
            this.p.box(x, y, 79, x, y + 3, 79, Blocks.STRIPPED_SPRUCE_LOG);
        }
        this.p.table(119, y, 89);
        this.p.table(120, y, 89);
        this.p.candles(119, y + 1, 89, 3);
        this.p.stair(118, y, 89, Blocks.SPRUCE_STAIRS, Pen.W);
        this.p.stair(121, y, 89, Blocks.SPRUCE_STAIRS, Pen.E);
        for (int x : new int[] {119, 126}) {
            this.p.hang(x, y + 4, 82, 0);
            this.p.hang(x, y + 4, 87, 0);
        }
        this.p.hang(114, y + 5, 83, 0);
        this.p.hang(114, y + 5, 89, 0);
        this.p.hang(119, y + 5, 92, 0);
        this.p.c.set(127, y, 96, Blocks.STRIPPED_SPRUCE_WOOD);
        this.p.c.set(127, y + 1, 96, Blocks.LANTERN);
        this.p.c.set(121, y, 96, Blocks.STRIPPED_SPRUCE_WOOD);
        this.p.c.set(121, y + 1, 96, Blocks.LANTERN);
        this.p.hang(113, y + 5, 94, 0);
        // beams between living room and hall
        this.p.box(117, y, 79, 117, y + 4, 79, Blocks.DARK_OAK_LOG);
        this.p.box(117, y, 90, 117, y + 4, 90, Blocks.DARK_OAK_LOG);
        this.p.beamZ(80, 89, y + 4, 117, Blocks.STRIPPED_DARK_OAK_LOG);
        this.p.beamX(118, 128, y + 4, 90, Blocks.STRIPPED_DARK_OAK_LOG);
    }

    private void upstairs() {
        int y = UPSTAIRS;
        this.p.wall(118, 56, 118, 88, y, 5, 8, Wall.PLASTER);
        this.p.wall(122, 56, 122, 88, y, 5, 8, Wall.PLASTER);
        for (int i = 0; i < 4; i++) {
            int z = 57 + i * 8;
            this.p.wall(111, z + 7, 118, z + 7, y, 5, 7, Wall.PLASTER);
            this.p.wall(122, z + 7, 129, z + 7, y, 5, 7, Wall.PLASTER);
            bedroom(112, z, Pen.W, i);
            bedroom(123, z, Pen.E, i + 4);
            this.p.hang(120, y + 5, z + 3, 0);
        }
        this.p.box(120, y, 57, 120, y, 90, Blocks.BROWN_CARPET);
        this.p.c.set(120, y, 57, Blocks.STRIPPED_SPRUCE_WOOD);
        this.p.c.set(120, y + 1, 57, Blocks.POTTED_AZALEA);
        // sitting corner at the head of the stairs
        this.p.hang(114, y + 5, 92, 0);
        this.p.hang(120, y + 5, 92, 0);
        this.p.hang(126, y + 5, 91, 0);
        for (int z = 91; z <= 95; z++) {
            this.p.stair(112, y, z, Blocks.DARK_OAK_STAIRS, Pen.W);
        }
        this.p.table(114, y, 93);
        this.p.c.set(114, y + 1, 93, Blocks.POTTED_FERN);
        this.p.box(123, y, 89, 128, y + 1, 89, Blocks.BOOKSHELF);
    }

    /** Six by seven blocks; "out" is the side of the window. */
    private void bedroom(int x0, int z, Direction out, int i) {
        int y = UPSTAIRS;
        this.p.tatami(x0, z, x0 + 5, z + 6, 37);
        boolean west = out == Pen.W;
        int window = west ? x0 : x0 + 5;
        int in = west ? 1 : -1;
        this.p.door(west ? 118 : 122, y, z + 1, Blocks.SPRUCE_DOOR, out, false);
        // a futon under the window, laid out or folded away
        if (i % 3 != 2) {
            this.p.c.set(window + in, y, z + 3, Blocks.WHITE_CARPET);
            this.p.c.set(window + in, y, z + 4, QUILTS[i]);
            this.p.c.set(window + in, y, z + 5, QUILTS[i]);
            this.p.c.set(window + 2 * in, y, z + 3, Blocks.WHITE_CARPET);
            this.p.c.set(window + 2 * in, y, z + 4, QUILTS[i]);
            this.p.c.set(window + 2 * in, y, z + 5, QUILTS[i]);
        } else {
            this.p.c.set(window + in, y, z + 6, Blocks.WHITE_WOOL);
            this.p.c.set(window + in, y + 1, z + 6, QUILTS[i]);
            this.p.c.set(window + in * 2, y, z + 6, Blocks.WHITE_WOOL);
            this.p.c.set(window + in * 2, y + 1, z + 6, QUILTS[i]);
        }
        // low desk with a cushion, cupboard, shelf
        this.p.table(window + in, y, z);
        this.p.table(window + 2 * in, y, z);
        this.p.candles(window + in, y + 1, z, 1 + i % 3);
        this.p.c.set(window + 2 * in, y, z + 1, i % 2 == 0 ? Blocks.BROWN_CARPET : Blocks.ORANGE_CARPET);
        int back = window + 5 * in;
        this.p.box(back, y, z + 5, back, y + 2, z + 6, Blocks.STRIPPED_SPRUCE_WOOD);
        for (int h = 0; h < 3; h++) {
            this.p.trapdoor(back - in, y + h, z + 5, Blocks.SPRUCE_TRAPDOOR, west ? Pen.W : Pen.E, true, false);
            this.p.trapdoor(back - in, y + h, z + 6, Blocks.SPRUCE_TRAPDOOR, west ? Pen.W : Pen.E, true, false);
        }
        this.p.c.set(back, y, z + 3, i % 2 == 0 ? Blocks.BOOKSHELF : Blocks.STRIPPED_SPRUCE_WOOD);
        this.p.c.set(back, y + 1, z + 3, PLANTS[i % PLANTS.length]);
        this.p.hang(x0 + 2, y + 5, z + 3, 0);
    }
}
