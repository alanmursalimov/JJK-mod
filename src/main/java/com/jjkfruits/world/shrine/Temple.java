package com.jjkfruits.world.shrine;

import java.util.Random;

import com.jjkfruits.world.campus.Noise;
import com.jjkfruits.world.campus.Pen;
import com.jjkfruits.world.campus.Roof;
import com.jjkfruits.world.campus.Terrain;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The temple on the summit: court, covered ways around it, gate tower, main hall, pagoda and bell. Red lacquer, long unpainted. */
final class Temple {
    private static final int G = ShrineBlueprint.COURT;
    private static final int CX = ShrineBlueprint.CX;
    private static final int CZ = ShrineBlueprint.CZ;
    private static final Block POST = Blocks.STRIPPED_MANGROVE_WOOD;

    private final Pen p;

    Temple(Pen p) {
        this.p = p;
    }

    void draw() {
        court();
        gallery(CX - 26, 1);
        gallery(CX + 26, -1);
        front();
        gate();
        hall();
        pagoda(143, 53);
        bell(64, 54);
        trees();
    }

    private void court() {
        for (int x = 77; x <= 131; x++) {
            for (int z = 66; z <= 122; z++) {
                int dx = Math.abs(x - CX);
                double r = Math.hypot(x - CX, z - CZ);
                double n = Noise.at(x, z, 1, 21);
                double moss = Noise.at(x, z, 6, 22);
                Block b;
                if (Math.abs(r - 12) < 0.6 || Math.abs(r - 18) < 0.5) {
                    b = Blocks.DEEPSLATE_TILES;
                } else if (r < 1.5) {
                    b = Blocks.CHISELED_STONE_BRICKS;
                } else if (r > 12 && dx <= 2) {
                    b = dx == 2 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_ANDESITE;
                } else if (r < 12) {
                    // stones laid like the spokes of a wheel
                    double a = Math.toDegrees(Math.atan2(z - CZ, x - CX)) + 180;
                    b = a % 45 < 5 ? Blocks.POLISHED_DEEPSLATE : n > 0.8 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS;
                } else {
                    b = n > 0.7 ? Blocks.ANDESITE : n < 0.2 ? Blocks.TUFF : Blocks.SMOOTH_STONE;
                }
                if (moss > 0.72 && n > 0.35) {
                    b = Blocks.MOSS_BLOCK;
                }
                this.p.c.set(x, G, z, b);
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int z = 74; z <= 110; z += 9) {
                this.p.stoneLantern(CX + side * 21, G + 1, z);
            }
            this.p.basket(CX + side * 15, G + 1, 71, 3);
            this.p.basket(CX + side * 15, G + 1, 113, 3);
        }
        // the cauldron for incense stands aside, before the hall
        this.p.c.set(CX - 8, G + 1, 70, Blocks.CAULDRON);
        this.p.c.set(CX + 8, G + 1, 70, Blocks.CAULDRON);
    }

    /** A timber wall: red posts, dark beams, old plaster with lattice windows. */
    private void wall(int x0, int z0, int x1, int z1, int y, int h, int bay, boolean windows) {
        boolean alongX = z0 == z1;
        int len = alongX ? x1 - x0 : z1 - z0;
        for (int i = 0; i <= len; i++) {
            int x = alongX ? x0 + i : x0;
            int z = alongX ? z0 : z0 + i;
            if (i % bay == 0 || i == len) {
                this.p.box(x, y, z, x, y + h - 1, z, POST);
                continue;
            }
            this.p.c.set(x, y, z, Blocks.DARK_OAK_PLANKS);
            for (int k = 1; k < h - 1; k++) {
                boolean lattice = windows && k < h - 2 && i % bay != 1 && i % bay != bay - 1;
                this.p.c.set(x, y + k, z, lattice ? Blocks.DARK_OAK_FENCE : ShrineBlueprint.hash(x, y + k, z) % 9 == 0 ? Blocks.WHITE_TERRACOTTA : Blocks.CALCITE);
            }
            this.p.c.set(x, y + h - 1, z, Pen.log(Blocks.STRIPPED_MANGROVE_LOG, alongX ? Direction.Axis.X : Direction.Axis.Z));
        }
    }

    /** The covered way on one side of the court; "in" points to the court. */
    private void gallery(int x, int in) {
        int z0 = 68;
        int z1 = 118;
        this.p.box(x - 2, G + 1, z0, x + 2, G + 1, z1, Blocks.SPRUCE_PLANKS);
        this.p.box(x - 2 * in, G + 1, z0, x - 2 * in, G + 1, z1, Blocks.STONE_BRICKS);
        wall(x - 2 * in, z0, x - 2 * in, z1, G + 2, 5, 5, true);
        for (int z = z0; z <= z1; z++) {
            this.p.stair(x + 3 * in, G + 1, z, Blocks.STONE_BRICK_STAIRS, in > 0 ? Pen.W : Pen.E);
            if ((z - z0) % 5 == 0) {
                this.p.box(x + 2 * in, G + 2, z, x + 2 * in, G + 6, z, POST);
                this.p.beamX(x - 2, x + 2, G + 6, z, Blocks.STRIPPED_MANGROVE_LOG);
                this.p.bracket(x + 2 * in, G + 5, z + 1, Blocks.MANGROVE_STAIRS, Pen.N);
                this.p.bracket(x + 2 * in, G + 5, z - 1, Blocks.MANGROVE_STAIRS, Pen.S);
            } else {
                this.p.c.set(x + 2 * in, G + 6, z, Pen.log(Blocks.STRIPPED_MANGROVE_LOG, Direction.Axis.Z));
            }
            if ((z - z0) % 10 == 5) {
                this.p.hang(x, G + 7, z, 1);
            }
        }
        new Roof(this.p, x - 5, z0 - 3, x + 5, z1 + 3, G + 7, 3).full(false, 2);
    }

    /** White walls with a tiled cap left and right of the gate. */
    private void front() {
        for (int side = -1; side <= 1; side += 2) {
            for (int dx = 11; dx <= 22; dx++) {
                int x = CX + side * dx;
                this.p.box(x, G + 1, 117, x, G + 2, 117, Blocks.STONE_BRICKS);
                this.p.box(x, G + 3, 117, x, G + 5, 117, dx % 4 == 0 ? POST : Blocks.CALCITE);
                this.p.stair(x, G + 6, 116, Blocks.DEEPSLATE_TILE_STAIRS, Pen.S);
                this.p.stair(x, G + 6, 118, Blocks.DEEPSLATE_TILE_STAIRS, Pen.N);
                this.p.c.set(x, G + 6, 117, Blocks.DEEPSLATE_TILES);
                this.p.c.set(x, G + 7, 117, Blocks.POLISHED_DEEPSLATE_SLAB);
            }
        }
    }

    /** The gate tower: twelve red pillars, a guardian behind bars on each side, a second storey with a balcony. */
    private void gate() {
        int x0 = CX - 10;
        int x1 = CX + 10;
        int y = G + 1;
        this.p.box(x0, G, 113, x1, G, 122, Blocks.POLISHED_ANDESITE);
        for (int x : new int[] {CX - 9, CX - 4, CX + 4, CX + 9}) {
            for (int z : new int[] {114, 117, 120}) {
                this.p.c.set(x, y, z, Blocks.POLISHED_BLACKSTONE);
                this.p.box(x, y + 1, z, x, y + 8, z, POST);
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            int a = CX + side * 4;
            int b = CX + side * 9;
            for (int z : new int[] {114, 120}) {
                for (int x = Math.min(a, b) + 1; x < Math.max(a, b); x++) {
                    this.p.c.set(x, y, z, Blocks.STONE_BRICKS);
                    this.p.box(x, y + 1, z, x, y + 5, z, Blocks.DARK_OAK_FENCE);
                    this.p.box(x, y + 6, z, x, y + 7, z, Blocks.CALCITE);
                }
            }
            for (int z = 114; z <= 120; z++) {
                if (z % 3 != 0) {
                    this.p.box(b, y, z, b, y + 7, z, Blocks.CALCITE);
                    this.p.box(a, y, z, a, y + 2, z, Blocks.DARK_OAK_PLANKS);
                }
            }
            // a guardian of dark stone with burning eyes
            int gx = CX + side * 7;
            this.p.box(gx - 1, y, 116, gx + 1, y, 118, Blocks.POLISHED_BLACKSTONE);
            this.p.box(gx - 1, y + 1, 117, gx + 1, y + 4, 117, Blocks.RED_NETHER_BRICKS);
            this.p.box(gx, y + 5, 117, gx, y + 5, 117, Blocks.RED_NETHER_BRICKS);
            this.p.c.set(gx, y + 5, 118, Blocks.SHROOMLIGHT);
            this.p.c.set(gx, y + 5, 116, Blocks.SHROOMLIGHT);
            this.p.c.set(gx + side, y + 5, 117, Blocks.POLISHED_BLACKSTONE_WALL);
            this.p.c.set(gx - side, y + 5, 117, Blocks.POLISHED_BLACKSTONE_WALL);
        }
        this.p.box(x0, y + 8, 113, x1, y + 8, 121, Blocks.DARK_OAK_PLANKS);
        for (int x = x0; x <= x1; x++) {
            for (int z : new int[] {113, 121}) {
                this.p.c.set(x, y + 8, z, Pen.log(Blocks.STRIPPED_MANGROVE_LOG, Direction.Axis.X));
            }
        }
        this.p.hang(CX, y + 8, 117, 1);
        new Roof(this.p, x0 - 3, 110, x1 + 3, 124, y + 9, 4).skirt(4);
        this.p.box(x0 + 1, y + 11, 114, x1 - 1, y + 11, 120, Blocks.DARK_OAK_PLANKS);
        wall(CX - 8, 115, CX + 8, 115, y + 12, 5, 4, true);
        wall(CX - 8, 119, CX + 8, 119, y + 12, 5, 4, true);
        wall(CX - 8, 115, CX - 8, 119, y + 12, 5, 4, true);
        wall(CX + 8, 115, CX + 8, 119, y + 12, 5, 4, true);
        this.p.box(CX - 7, y + 12, 117, CX + 7, y + 12, 117, Blocks.OCHRE_FROGLIGHT);
        for (int x = x0 + 1; x < x1; x++) {
            this.p.c.set(x, y + 12, 114, Blocks.DARK_OAK_FENCE);
            this.p.c.set(x, y + 12, 120, Blocks.DARK_OAK_FENCE);
        }
        new Roof(this.p, x0 - 3, 110, x1 + 3, 124, y + 17, 4).full(true, 4);
    }

    private void hall() {
        int y = G + 3;
        for (int x = 84; x <= 124; x++) {
            for (int z = 41; z <= 68; z++) {
                boolean rim = x == 84 || x == 124 || z == 41 || z == 68;
                this.p.c.set(x, G + 1, z, Terrain.masonry(x, G + 1, z));
                this.p.c.set(x, G + 2, z, rim ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS);
                if (x > 85 && x < 123 && z > 42 && z < 67) {
                    this.p.c.set(x, y, z, Blocks.SPRUCE_PLANKS);
                }
            }
        }
        this.p.flight(CX - 7, G + 1, 70, Pen.N, 2, 15, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS);
        this.p.flight(CX - 7, G + 3, 67, Pen.N, 1, 15, Blocks.MANGROVE_STAIRS, Blocks.STONE_BRICKS);
        for (int x = 86; x <= 122; x += 6) {
            for (int z : new int[] {43, 66}) {
                this.p.box(x, y + 1, z, x, y + 8, z, POST);
                this.p.bracket(x - 1, y + 8, z, Blocks.MANGROVE_STAIRS, Pen.E);
                this.p.bracket(x + 1, y + 8, z, Blocks.MANGROVE_STAIRS, Pen.W);
            }
        }
        for (int x = 86; x <= 122; x++) {
            for (int z : new int[] {43, 66}) {
                if (Math.abs(x - CX) > 7 || z == 43) {
                    this.p.ifAir(x, y + 1, z, Blocks.MANGROVE_FENCE);
                }
                this.p.c.set(x, y + 9, z, Pen.log(Blocks.STRIPPED_MANGROVE_LOG, Direction.Axis.X));
            }
        }
        for (int z = 44; z <= 65; z++) {
            for (int x : new int[] {86, 122}) {
                this.p.c.set(x, y + 1, z, z % 7 == 1 ? POST : Blocks.MANGROVE_FENCE);
                if (z % 7 == 1) {
                    this.p.box(x, y + 1, z, x, y + 8, z, POST);
                }
                this.p.c.set(x, y + 9, z, Pen.log(Blocks.STRIPPED_MANGROVE_LOG, Direction.Axis.Z));
            }
        }
        wall(90, 62, 118, 62, y + 1, 14, 4, true);
        wall(90, 47, 118, 47, y + 1, 14, 4, false);
        wall(90, 47, 90, 62, y + 1, 14, 5, false);
        wall(118, 47, 118, 62, y + 1, 14, 5, false);
        this.p.box(CX - 5, y + 1, 62, CX + 5, y + 6, 62, Blocks.AIR); // the doors are gone
        for (int x : new int[] {CX - 6, CX + 6}) {
            this.p.box(x, y + 1, 62, x, y + 13, 62, POST);
        }
        new Roof(this.p, 82, 39, 126, 70, y + 10, 5).skirt(5);
        new Roof(this.p, 84, 41, 124, 68, y + 15, 5).full(true, 6);
        for (int x = 88; x <= 120; x += 4) {
            this.p.hang(x, y + 11, 67, 0);
        }
        // a rope over the entrance
        ShrineBlueprint.rope(this.p, CX, y + 8, 65, 7);
        inside(y);
    }

    /** A dark room with a golden mirror on an altar and candles that somebody still lights. */
    private void inside(int y) {
        this.p.box(91, y + 14, 48, 117, y + 14, 61, Blocks.DARK_OAK_PLANKS);
        for (int x : new int[] {95, 100, 108, 113}) {
            for (int z : new int[] {51, 58}) {
                this.p.box(x, y + 1, z, x, y + 13, z, POST);
                this.p.c.set(x, y + 1, z, Blocks.POLISHED_BLACKSTONE);
            }
            this.p.hang(x, y + 14, 55, 5);
        }
        this.p.box(CX - 5, y + 1, 48, CX + 5, y + 1, 51, Blocks.DARK_OAK_PLANKS);
        this.p.box(CX - 3, y + 2, 48, CX + 3, y + 2, 49, Blocks.MANGROVE_PLANKS);
        for (int i = -3; i <= 3; i++) {
            for (int j = -3; j <= 3; j++) {
                double r = Math.hypot(i, j);
                if (r < 3.5) {
                    this.p.c.set(CX + i, y + 7 + j, 48, r > 2.5 ? Blocks.GOLD_BLOCK : r < 1.2 ? Blocks.OCHRE_FROGLIGHT : Blocks.WAXED_CUT_COPPER);
                }
            }
        }
        for (int i = -4; i <= 4; i += 2) {
            this.p.candles(CX + i, y + 2, 51, 3);
        }
        for (int x : new int[] {92, 116}) {
            for (int z = 49; z <= 60; z += 3) {
                this.p.c.set(x, y + 1, z, Blocks.POLISHED_ANDESITE);
                this.p.c.set(x, y + 2, z, z % 2 == 0 ? Blocks.ANDESITE_WALL : Blocks.LANTERN); // small stone saints
            }
        }
    }

    /** Five storeys, each a little smaller, and a copper spire. */
    private void pagoda(int cx, int cz) {
        int y = G + 1;
        for (int x = cx - 8; x <= cx + 8; x++) {
            for (int z = cz - 8; z <= cz + 8; z++) {
                this.p.c.set(x, y, z, Math.abs(x - cx) == 8 || Math.abs(z - cz) == 8 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS);
            }
        }
        this.p.box(cx - 1, y, cz + 8, cx + 1, y, cz + 8, Blocks.AIR);
        for (int x = cx - 1; x <= cx + 1; x++) {
            this.p.stair(x, y, cz + 8, Blocks.STONE_BRICK_STAIRS, Pen.N);
        }
        y++;
        for (int f = 0; f < 5; f++) {
            int half = 5 - (f + 1) / 2;
            int tall = f == 0 ? 6 : 4;
            for (int s = -1; s <= 1; s += 2) {
                wall(cx - half, cz + s * half, cx + half, cz + s * half, y, tall, half, true);
                wall(cx + s * half, cz - half, cx + s * half, cz + half, y, tall, half, true);
            }
            this.p.box(cx, y, cz, cx, y + tall, cz, Blocks.DARK_OAK_LOG);
            this.p.c.set(cx + 1, y + 1, cz, Blocks.OCHRE_FROGLIGHT);
            this.p.c.set(cx, y + 1, cz + 1, Blocks.OCHRE_FROGLIGHT);
            this.p.box(cx - half, y + tall, cz - half, cx + half, y + tall, cz + half, Blocks.DARK_OAK_PLANKS);
            Roof roof = new Roof(this.p, cx - half - 4, cz - half - 4, cx + half + 4, cz + half + 4, y + tall, 4);
            if (f < 4) {
                roof.skirt(5);
            } else {
                roof.full(true, 99);
            }
            for (int s = -1; s <= 1; s += 2) {
                for (int t = -1; t <= 1; t += 2) {
                    this.p.hang(cx + s * (half + 3), y + tall, cz + t * (half + 3), 0);
                }
            }
            y += tall + 2;
        }
        this.p.box(cx, y + 2, cz, cx, y + 13, cz, Blocks.POLISHED_BLACKSTONE_WALL);
        for (int k = 5; k <= 11; k += 2) {
            this.p.c.set(cx, y + k, cz, Blocks.WAXED_WEATHERED_CUT_COPPER);
        }
        this.p.c.set(cx, y + 14, cz, Blocks.SHROOMLIGHT);
        // a way in
        this.p.box(cx, G + 2, cz + 5, cx, G + 4, cz + 5, Blocks.AIR);
    }

    /** The great bell in its open frame. */
    private void bell(int cx, int cz) {
        int y = G + 1;
        this.p.box(cx - 6, y, cz - 6, cx + 6, y + 1, cz + 6, Blocks.MOSSY_STONE_BRICKS);
        this.p.flight(cx - 1, y, cz + 7, Pen.N, 1, 3, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS);
        for (int x = cx - 1; x <= cx + 1; x++) {
            this.p.stair(x, y + 1, cz + 6, Blocks.STONE_BRICK_STAIRS, Pen.N);
        }
        for (int s = -1; s <= 1; s += 2) {
            for (int t = -1; t <= 1; t += 2) {
                this.p.box(cx + s * 4, y + 2, cz + t * 4, cx + s * 4, y + 9, cz + t * 4, POST);
            }
            this.p.beamX(cx - 4, cx + 4, y + 9, cz + s * 4, Blocks.STRIPPED_MANGROVE_LOG);
            this.p.beamZ(cz - 4, cz + 4, y + 9, cx + s * 4, Blocks.STRIPPED_MANGROVE_LOG);
            this.p.hang(cx + s * 3, y + 9, cz, 0);
        }
        this.p.beamX(cx - 4, cx + 4, y + 9, cz, Blocks.DARK_OAK_LOG);
        this.p.box(cx, y + 8, cz, cx, y + 8, cz, Blocks.IRON_CHAIN);
        this.p.box(cx - 1, y + 4, cz - 1, cx + 1, y + 7, cz + 1, Blocks.WAXED_OXIDIZED_COPPER);
        for (Direction d : Pen.SIDES) {
            this.p.box(cx + d.getStepX() * 2, y + 4, cz + d.getStepZ() * 2, cx + d.getStepX() * 2, y + 4, cz + d.getStepZ() * 2, Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB);
        }
        this.p.box(cx, y + 4, cz, cx, y + 5, cz, Blocks.AIR);
        this.p.beamX(cx + 3, cx + 6, y + 5, cz, Blocks.STRIPPED_OAK_LOG); // the striker
        this.p.c.set(cx + 4, y + 6, cz, Blocks.IRON_CHAIN);
        new Roof(this.p, cx - 7, cz - 7, cx + 7, cz + 7, y + 10, 3).full(true, 4);
        this.p.box(cx - 4, y + 10, cz - 4, cx + 4, y + 10, cz + 4, Blocks.DARK_OAK_PLANKS);
    }

    private void trees() {
        Random r = new Random(5);
        Terrain.gardenPine(this.p, 80, G + 1, 60, 1, r);
        Terrain.gardenPine(this.p, 128, G + 1, 60, -1, r);
        Terrain.gardenPine(this.p, 74, G + 1, 47, 1, r);
        Terrain.gardenPine(this.p, 130, G + 1, 44, -1, r);
        for (int x = 57; x <= 151; x += 6) {
            if (x < 82 || x > 126) {
                this.p.stoneLantern(x, G + 1, 65);
            }
        }
    }
}
