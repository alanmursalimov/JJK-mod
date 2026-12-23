package com.jjkfruits.world.campus;

import com.jjkfruits.world.campus.Pen.Wall;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The library on the north-west terrace: one high room with a gallery, and the sealed vault in the rock behind it. */
final class Archive {
    private static final int FLOOR = 37;
    private static final int GALLERY = 43;

    private final Pen p;

    Archive(Pen p) {
        this.p = p;
    }

    void draw() {
        shell();
        gallery();
        shelves();
        reading();
        vault();
        this.p.basket(30, FLOOR, 42, 4);
        this.p.basket(42, FLOOR, 42, 4);
    }

    private void shell() {
        for (int x = 22; x <= 50; x++) {
            for (int z = 16; z <= 40; z++) {
                this.p.c.set(x, FLOOR, z, x == 22 || x == 50 || z == 40 ? Blocks.POLISHED_ANDESITE : Terrain.masonry(x, FLOOR, z));
            }
        }
        this.p.flight(33, FLOOR, 41, Pen.N, 1, 7, Blocks.POLISHED_ANDESITE_STAIRS, Blocks.STONE_BRICKS);
        this.p.box(24, FLOOR, 18, 48, FLOOR, 38, Blocks.DARK_OAK_PLANKS);
        this.p.box(25, FLOOR + 1, 19, 47, FLOOR + 10, 37, Blocks.AIR);
        for (int y : new int[] {FLOOR + 1, GALLERY + 1}) {
            int h = y == GALLERY + 1 ? 5 : 6;
            this.p.wall(24, 38, 48, 38, y, h, 4, Wall.SHOJI);
            this.p.wall(24, 18, 48, 18, y, h, 4, Wall.PLASTER);
            this.p.wall(24, 18, 24, 38, y, h, 5, Wall.SHOJI);
            this.p.wall(48, 18, 48, 38, y, h, 5, Wall.SHOJI);
        }
        this.p.box(35, FLOOR + 1, 38, 37, FLOOR + 4, 38, Blocks.AIR);
        this.p.c.set(36, FLOOR + 5, 38, Blocks.DARK_OAK_LOG);
        this.p.beamX(35, 37, FLOOR + 4, 38, Blocks.STRIPPED_DARK_OAK_LOG);
        this.p.doubleDoor(35, FLOOR + 1, 38, Blocks.DARK_OAK_DOOR, Pen.N);
        this.p.box(37, FLOOR + 1, 38, 37, FLOOR + 3, 38, Blocks.DARK_OAK_LOG);
        this.p.box(34, FLOOR + 1, 38, 34, FLOOR + 3, 38, Blocks.DARK_OAK_LOG);
        this.p.box(35, FLOOR + 3, 38, 36, FLOOR + 3, 38, Blocks.WHITE_STAINED_GLASS_PANE);
        new Roof(this.p, 21, 15, 51, 41, FLOOR + 5, 3).skirt(3);
        new Roof(this.p, 22, 16, 50, 40, FLOOR + 11, 2).full(true, 5);
        this.p.hang(33, FLOOR + 6, 39, 0);
        this.p.hang(39, FLOOR + 6, 39, 0);
    }

    private void gallery() {
        for (int x = 25; x <= 47; x++) {
            for (int z = 19; z <= 37; z++) {
                if (x <= 28 || x >= 44 || z <= 21 || z >= 35) {
                    this.p.c.set(x, GALLERY, z, Blocks.DARK_OAK_PLANKS);
                }
            }
        }
        for (int x = 28; x <= 44; x++) {
            this.p.c.set(x, GALLERY + 1, 21, Blocks.DARK_OAK_FENCE);
            this.p.c.set(x, GALLERY + 1, 35, Blocks.DARK_OAK_FENCE);
        }
        for (int z = 21; z <= 35; z++) {
            this.p.c.set(28, GALLERY + 1, z, Blocks.DARK_OAK_FENCE);
            this.p.c.set(44, GALLERY + 1, z, Blocks.DARK_OAK_FENCE);
        }
        for (int x : new int[] {28, 33, 39, 44}) {
            for (int z : new int[] {21, 35}) {
                this.p.box(x, FLOOR + 1, z, x, FLOOR + 10, z, Blocks.STRIPPED_DARK_OAK_LOG);
            }
        }
        this.p.box(28, FLOOR + 1, 28, 28, FLOOR + 10, 28, Blocks.STRIPPED_DARK_OAK_LOG);
        this.p.box(44, FLOOR + 1, 28, 44, FLOOR + 10, 28, Blocks.STRIPPED_DARK_OAK_LOG);
        // the stairs along the west wall
        this.p.box(25, GALLERY, 30, 26, GALLERY, 34, Blocks.AIR);
        this.p.flight(25, FLOOR + 1, 34, Pen.N, 6, 2, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS);
        for (int z = 30; z <= 35; z++) {
            this.p.c.set(27, GALLERY + 1, z, Blocks.DARK_OAK_FENCE);
        }
        this.p.box(25, GALLERY + 1, 35, 26, GALLERY + 1, 35, Blocks.DARK_OAK_FENCE);
    }

    private void shelves() {
        int y = FLOOR + 1;
        // stacks in the hall, their ends capped with timber
        for (int x : new int[] {30, 32, 40, 42}) {
            for (int z0 : new int[] {22, 30}) {
                this.p.box(x, y, z0, x, y + 3, z0 + 4, Blocks.BOOKSHELF);
                this.p.box(x, y, z0, x, y + 3, z0, Blocks.STRIPPED_SPRUCE_LOG);
                this.p.box(x, y, z0 + 4, x, y + 3, z0 + 4, Blocks.STRIPPED_SPRUCE_LOG);
                this.p.beamZ(z0, z0 + 4, y + 4, x, Blocks.STRIPPED_SPRUCE_LOG);
                this.p.c.set(x, y + 5, z0 + 2, Blocks.LANTERN);
            }
        }
        // the walls below and on the gallery
        for (int level : new int[] {y, GALLERY + 1}) {
            for (int z = 19; z <= 37; z++) {
                if (z % 5 == 3) {
                    continue; // keep the posts visible and the lamps free
                }
                this.p.box(47, level, z, 47, level + 3, z, Blocks.BOOKSHELF);
                if (z < 28) {
                    this.p.box(25, level, z, 25, level + 3, z, Blocks.BOOKSHELF);
                }
            }
            for (int x = 27; x <= 45; x++) {
                if (level > y || x < 32 || x > 40) {
                    this.p.box(x, level, 19, x, level + 3, 19, x % 4 == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.BOOKSHELF);
                }
            }
        }
        for (int z = 23; z <= 33; z += 5) {
            this.p.hang(46, GALLERY, z, 0);
            this.p.hang(46, FLOOR + 11, z, 1);
            this.p.hang(27, FLOOR + 11, z, 1);
        }
        this.p.hang(27, GALLERY, 23, 0);
        this.p.hang(28, GALLERY, 36, 0);
        for (int x = 31; x <= 43; x += 6) {
            this.p.hang(x, GALLERY, 36, 0);
            this.p.hang(x, FLOOR + 11, 36, 1);
            this.p.hang(x, FLOOR + 11, 20, 1);
        }
    }

    private void reading() {
        int y = FLOOR + 1;
        this.p.box(34, y, 23, 38, y, 36, Blocks.BROWN_CARPET);
        this.p.box(35, y, 23, 37, y, 36, Blocks.ORANGE_CARPET);
        for (int z : new int[] {25, 26, 31, 32}) {
            for (int x = 35; x <= 37; x++) {
                this.p.table(x, y, z);
            }
            this.p.stair(34, y, z, Blocks.SPRUCE_STAIRS, Pen.W);
            this.p.stair(38, y, z, Blocks.SPRUCE_STAIRS, Pen.E);
        }
        this.p.candles(36, y + 1, 25, 3);
        this.p.candles(36, y + 1, 32, 3);
        this.p.c.set(35, y + 1, 31, Blocks.POTTED_FERN);
        for (int z : new int[] {24, 28, 32}) {
            this.p.beamX(29, 43, FLOOR + 10, z, Blocks.STRIPPED_DARK_OAK_LOG);
            this.p.hang(36, FLOOR + 10, z, 2);
        }
        this.p.hang(31, FLOOR + 10, 28, 5);
        this.p.hang(41, FLOOR + 10, 28, 5);
    }

    /** A round iron and stone door, bolted and chained; nothing but rock behind it. */
    private void vault() {
        this.p.box(31, FLOOR, 13, 41, FLOOR + 6, 17, Blocks.DEEPSLATE_BRICKS);
        int cy = FLOOR + 3;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                double d = Math.hypot(dx, dy);
                Block b = d < 0.5 ? Blocks.CHISELED_DEEPSLATE : d < 1.2 ? Blocks.WAXED_EXPOSED_CUT_COPPER : d < 2.3 ? Blocks.NETHERITE_BLOCK
                        : d < 2.95 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS;
                this.p.c.set(36 + dx, cy + dy, 18, b);
            }
        }
        for (int dy = -2; dy <= 2; dy++) {
            this.p.c.set(33, cy + dy, 19, Blocks.POLISHED_DEEPSLATE);
            this.p.c.set(39, cy + dy, 19, Blocks.POLISHED_DEEPSLATE);
        }
        for (int dy = -1; dy <= 1; dy += 2) {
            this.p.beamX(34, 38, cy + dy, 19, Blocks.IRON_CHAIN);
        }
        // paper seals hang on the chains
        this.p.trapdoor(36, cy, 19, Blocks.PALE_OAK_TRAPDOOR, Pen.S, true, false);
        this.p.brazier(32, FLOOR + 1, 21);
        this.p.brazier(40, FLOOR + 1, 21);
        this.p.box(33, FLOOR, 19, 39, FLOOR, 21, Blocks.POLISHED_DEEPSLATE);
    }
}
