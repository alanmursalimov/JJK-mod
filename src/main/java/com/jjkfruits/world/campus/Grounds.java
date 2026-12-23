package com.jjkfruits.world.campus;

import java.util.Random;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerBedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BambooLeaves;

/** Everything under the open sky: court, paths, pond garden, stone garden. */
final class Grounds {
    private final Pen p;
    private final Random r = new Random(11);

    Grounds(Pen p) {
        this.p = p;
    }

    void draw() {
        court();
        paths();
        railings();
        pond();
        stoneGarden();
    }

    // ---------------------------------------------------------------- court

    private void court() {
        int g = Terrain.COURT;
        for (int x = 56; x <= 104; x++) {
            for (int z = 71; z <= 99; z++) {
                boolean rim = x == 56 || x == 104 || z == 71 || z == 99;
                boolean line = (x - 80) % 8 == 0 || (z - 86) % 8 == 0;
                this.p.c.set(x, g, z, rim ? Blocks.DEEPSLATE_TILES : Math.abs(x - 80) > 2 && line ? Blocks.POLISHED_ANDESITE : Approach.paving(x, z));
            }
        }
        greatFire(80, g + 1, 86);
        for (int side : new int[] {-1, 1}) {
            for (int z : new int[] {74, 90}) {
                lawn(80 + side * 16 - 4, z, 80 + side * 16 + 4, z + 7);
            }
            int x = 80 + side * 16;
            cherry(x, g + 1, 94);
            Terrain.gardenPine(this.p, x - side, g + 1, 77, side, this.r);
            this.p.c.set(x + 2 * side, g + 1, 79, Blocks.ANDESITE);
            this.p.c.set(x + 3 * side, g + 1, 79, Blocks.MOSSY_COBBLESTONE);
            this.p.c.set(x + 2 * side, g + 2, 79, Blocks.MOSS_CARPET);
            for (int z : new int[] {73, 86, 98}) {
                this.p.brazier(80 + side * 8, g + 1, z);
                this.p.brazier(80 + side * 23, g + 1, z);
            }
        }
    }

    private void lawn(int x0, int z0, int x1, int z1) {
        int g = Terrain.COURT;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                this.p.c.set(x, g, z, rim ? Blocks.STONE_BRICKS : Blocks.GRASS_BLOCK);
                if (rim) {
                    this.p.c.set(x, g + 1, z, Blocks.STONE_BRICK_SLAB);
                }
            }
        }
    }

    /** The watch fire the school is named after, on a stepped round base. */
    private void greatFire(int cx, int y, int cz) {
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d < 6.4) {
                    this.p.c.set(cx + x, y - 1, cz + z, Blocks.DEEPSLATE_TILES);
                }
                if (d < 5.4) {
                    this.p.c.set(cx + x, y, cz + z, d < 4.4 ? Blocks.STONE_BRICKS : Blocks.STONE_BRICK_SLAB);
                }
                if (d < 3.4) {
                    this.p.c.set(cx + x, y + 1, cz + z, d < 2.9 ? Blocks.POLISHED_ANDESITE : Blocks.POLISHED_ANDESITE_SLAB);
                }
            }
        }
        bigBasket(this.p, cx, y + 2, cz);
    }

    /** A basket five blocks wide on four iron legs. */
    static void bigBasket(Pen p, int cx, int y, int cz) {
        for (int sx : new int[] {-1, 1}) {
            for (int sz : new int[] {-1, 1}) {
                p.box(cx + sx, y, cz + sz, cx + sx, y + 1, cz + sz, Blocks.POLISHED_BLACKSTONE_WALL);
            }
        }
        p.box(cx - 1, y + 2, cz - 1, cx + 1, y + 2, cz + 1, Blocks.POLISHED_BLACKSTONE);
        for (int i = -1; i <= 1; i++) {
            p.bracket(cx + i, y + 2, cz - 2, Blocks.POLISHED_BLACKSTONE_STAIRS, Pen.S);
            p.bracket(cx + i, y + 2, cz + 2, Blocks.POLISHED_BLACKSTONE_STAIRS, Pen.N);
            p.bracket(cx - 2, y + 2, cz + i, Blocks.POLISHED_BLACKSTONE_STAIRS, Pen.E);
            p.bracket(cx + 2, y + 2, cz + i, Blocks.POLISHED_BLACKSTONE_STAIRS, Pen.W);
        }
        p.box(cx - 2, y + 3, cz - 2, cx + 2, y + 5, cz + 2, Blocks.IRON_BARS);
        p.box(cx - 1, y + 3, cz - 1, cx + 1, y + 5, cz + 1, Blocks.SHROOMLIGHT);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int h = dx == 0 && dz == 0 ? 2 : (dx + dz & 1) == 0 ? 0 : dx == 1 || dz == -1 ? 1 : 0;
                p.box(cx + dx, y + 6, cz + dz, cx + dx, y + 5 + h, cz + dz, Blocks.SHROOMLIGHT);
                p.candles(cx + dx, y + 6 + h, cz + dz, 4);
            }
        }
    }

    private void cherry(int x, int y, int z) {
        BlockState leaves = Terrain.leaves(Blocks.CHERRY_LEAVES);
        this.p.box(x, y, z, x, y + 5, z, Blocks.CHERRY_LOG);
        this.p.beamX(x - 2, x - 1, y + 4, z, Blocks.CHERRY_LOG);
        this.p.beamZ(z + 1, z + 2, y + 5, x, Blocks.CHERRY_LOG);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -1; dy <= 4; dy++) {
                for (int dz = -5; dz <= 5; dz++) {
                    double d = dx * dx / 19.0 + dz * dz / 19.0 + dy * dy / 9.0;
                    if (d < 0.75 + this.r.nextDouble() * 0.35 && this.p.c.get(x + dx, y + 5 + dy, z + dz).isAir()) {
                        this.p.c.set(x + dx, y + 5 + dy, z + dz, leaves);
                    }
                }
            }
        }
        for (int i = 0; i < 30; i++) {
            int px = x - 5 + this.r.nextInt(11);
            int pz = z - 4 + this.r.nextInt(9);
            if (this.p.c.get(px, y - 1, pz).is(Blocks.GRASS_BLOCK) && this.p.c.get(px, y, pz).isAir()) {
                this.p.c.set(px, y, pz, Blocks.PINK_PETALS.defaultBlockState().setValue(FlowerBedBlock.AMOUNT, 1 + this.r.nextInt(4)));
            }
        }
    }

    // ---------------------------------------------------------------- paths

    private void path(int x0, int z0, int x1, int z1, int g) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double n = Noise.at(x, z, 1, 12);
                this.p.c.set(x, g, z, n > 0.8 ? Blocks.MOSSY_COBBLESTONE : n > 0.55 ? Blocks.ANDESITE : n > 0.3 ? Blocks.STONE_BRICKS : Blocks.TUFF);
            }
        }
    }

    private void paths() {
        int g = Terrain.COURT;
        path(51, 92, 55, 95, g);
        path(105, 92, 109, 95, g);
        for (int side : new int[] {-1, 1}) {
            int x0 = side < 0 ? 53 : 103;
            path(x0, 51, x0 + 4, 71, g);
            path(side < 0 ? 26 : 57, 100, side < 0 ? 103 : 134, 102, g);
            // up beside the hall to the higher terrace
            this.p.flight(side < 0 ? 53 : 104, g + 1, 50, Pen.N, 6, 4, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS);
            for (int i = 0; i < 6; i++) {
                for (int x : new int[] {side < 0 ? 52 : 103, side < 0 ? 57 : 108}) {
                    for (int y = g + 1; y <= g + 1 + i; y++) {
                        this.p.c.set(x, y, 50 - i, Terrain.masonry(x, y, 50 - i));
                    }
                    this.p.c.set(x, g + 2 + i, 50 - i, Blocks.STONE_BRICK_WALL);
                }
            }
            for (int z = 54; z <= 70; z += 8) {
                this.p.stoneLantern(side < 0 ? 52 : 108, g + 1, z);
            }
            for (int x = 34; x <= 60; x += 7) {
                this.p.stoneLantern(side < 0 ? x : 160 - x, g + 1, 103);
            }
            // steps from the landing into the gardens
            path(side < 0 ? 58 : 87, 121, side < 0 ? 73 : 102, 123, Terrain.GARDEN);
            this.p.stoneLantern(side < 0 ? 69 : 91, Terrain.GARDEN + 1, 120);
            this.p.stoneLantern(side < 0 ? 62 : 98, Terrain.GARDEN + 1, 125);
        }
        path(33, 40, 127, 42, Terrain.UPPER);
        path(76, 37, 84, 39, Terrain.UPPER);
        this.p.flight(76, Terrain.UPPER + 1, 36, Pen.N, 7, 9, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS);
        path(75, 27, 85, 29, Terrain.UPPER + 7);
        this.p.flight(76, Terrain.UPPER + 8, 26, Pen.N, 7, 9, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS);
        for (int x : new int[] {75, 85}) {
            this.p.brazier(x, Terrain.UPPER + 1, 37);
            this.p.brazier(x, Terrain.UPPER + 8, 28);
            this.p.brazier(x, Terrain.SUMMIT + 1, 19);
        }
        for (int x = 42; x <= 118; x += 9) {
            if (x < 74 || x > 86) {
                this.p.stoneLantern(x, Terrain.UPPER + 1, 39);
            }
        }
    }

    /** Low stone walls where a terrace ends in a drop. */
    private void railings() {
        for (int x = 18; x <= 142; x++) {
            boolean stairs = x >= 53 && x <= 56 || x >= 104 && x <= 107;
            if (!stairs) {
                rail(x, Terrain.UPPER + 1, 44);
            }
            if ((x < 74 || x > 86) && (x < 25 || x > 29) && (x < 131 || x > 135)) {
                rail(x, Terrain.COURT + 1, 111);
            }
        }
    }

    private void rail(int x, int y, int z) {
        this.p.c.set(x, y - 1, z, Blocks.STONE_BRICKS);
        if (x % 8 == 0) {
            this.p.c.set(x, y, z, Blocks.CHISELED_STONE_BRICKS);
            this.p.c.set(x, y + 1, z, Blocks.LANTERN);
        } else {
            this.p.c.set(x, y, z, Blocks.STONE_BRICK_WALL);
        }
    }

    // ---------------------------------------------------------------- pond garden (east)

    private static double pondShape(int x, int z) {
        return Math.pow((x - 118) / 15.0, 2) + Math.pow((z - 125) / 7.6, 2) + (Noise.at(x, z, 5, 13) - 0.5) * 0.35;
    }

    private void pond() {
        int g = Terrain.GARDEN;
        for (int x = 98; x <= 138; x++) {
            for (int z = 114; z <= 135; z++) {
                double d = pondShape(x, z);
                double island = Math.pow((x - 125) / 3.6, 2) + Math.pow((z - 125) / 2.8, 2);
                if (d < 1 && island > 1) {
                    this.p.c.set(x, g - 3, z, Blocks.STONE);
                    this.p.c.set(x, g - 2, z, (x + z * 3) % 19 == 0 ? Blocks.SEA_LANTERN : Noise.at(x, z, 3, 14) > 0.5 ? Blocks.TUFF : Blocks.MOSSY_COBBLESTONE);
                    this.p.box(x, g - 1, z, x, g, z, Blocks.WATER);
                    if (Noise.at(x, z, 4, 15) > 0.74 && this.r.nextInt(3) > 0) {
                        this.p.c.set(x, g + 1, z, Blocks.LILY_PAD);
                    }
                } else if (d < 1.25 || island <= 1) {
                    this.p.box(x, g - 2, z, x, g - 1, z, Blocks.STONE);
                    this.p.c.set(x, g, z, island <= 1 ? Blocks.MOSS_BLOCK : Noise.at(x, z, 2, 16) > 0.45 ? Blocks.MOSSY_COBBLESTONE : Blocks.ANDESITE);
                    if (d < 1.25 && this.r.nextInt(5) == 0) {
                        this.p.c.set(x, g + 1, z, this.r.nextBoolean() ? Blocks.ANDESITE_SLAB : Blocks.MOSSY_COBBLESTONE_SLAB);
                    }
                } else if (d < 1.75) {
                    path(x, z, x, z, g);
                }
            }
        }
        path(99, 121, 103, 123, g);
        path(131, 116, 135, 119, g);
        Terrain.gardenPine(this.p, 125, g + 1, 125, 1, this.r);
        this.p.stoneLantern(123, g + 1, 126);
        bridge(115, g);
        for (int[] at : new int[][] {{100, 116}, {106, 134}, {127, 115}, {136, 132}, {138, 121}, {98, 130}}) {
            this.p.stoneLantern(at[0], g + 1, at[1]);
        }
        for (int[] at : new int[][] {{102, 132, 1}, {121, 115, -1}, {139, 127, -1}}) {
            this.p.box(at[0], g + 1, at[1], at[0], g + 1, at[1], Blocks.AIR);
            this.p.c.set(at[0], g, at[1], Blocks.PODZOL);
            Terrain.gardenPine(this.p, at[0], g + 1, at[1], at[2], this.r);
        }
    }

    /** An arched footbridge from south to north over the pond. */
    private void bridge(int x0, int g) {
        int z0 = 115;
        int z1 = 135;
        for (int z = z0; z <= z1; z++) {
            int d = Math.min(z - z0, z1 - z);
            int y = g + Math.min(d, 3);
            for (int x = x0; x <= x0 + 2; x++) {
                if (d == 0) {
                    this.p.c.set(x, g, z, Blocks.POLISHED_ANDESITE);
                } else if (d <= 3) {
                    this.p.box(x, g + 1, z, x, y, z, Blocks.AIR);
                    this.p.stair(x, y, z, Blocks.DARK_OAK_STAIRS, z < 125 ? Pen.S : Pen.N);
                    if (d > 1) {
                        this.p.bracket(x, y - 1, z, Blocks.DARK_OAK_STAIRS, z < 125 ? Pen.S : Pen.N);
                    }
                } else {
                    this.p.c.set(x, y, z, Blocks.DARK_OAK_PLANKS);
                }
                this.p.box(x, y + 1, z, x, y + 3, z, Blocks.AIR);
            }
            for (int x : new int[] {x0 - 1, x0 + 3}) {
                if (d >= 1) {
                    this.p.c.set(x, y, z, Pen.log(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Z));
                    this.p.c.set(x, y + 1, z, d == 1 || d == 6 ? Blocks.DARK_OAK_LOG : Blocks.DARK_OAK_FENCE);
                    if (d == 1 || d == 6) {
                        this.p.c.set(x, y + 2, z, Blocks.LANTERN);
                    }
                }
                if (d == 6) {
                    this.p.box(x, g - 2, z, x, y - 1, z, Blocks.DARK_OAK_LOG);
                }
            }
        }
    }

    // ---------------------------------------------------------------- stone garden (west)

    private void stoneGarden() {
        int g = Terrain.GARDEN;
        int[][] rocks = {{34, 122, 3}, {45, 127, 2}, {42, 118, 2}, {52, 121, 2}};
        for (int x = 26; x <= 57; x++) {
            for (int z = 114; z <= 131; z++) {
                if (x == 26 || x == 57 || z == 114 || z == 131) {
                    path(x, z, x, z, g);
                    continue;
                }
                double near = 99;
                for (int[] rock : rocks) {
                    near = Math.min(near, Math.hypot(x - rock[0], z - rock[1]) - rock[2]);
                }
                // raked lines run around the rocks and straight everywhere else
                boolean light = near < 3.5 ? (int) (near + 9) % 2 == 0 : z % 2 == 0;
                this.p.c.set(x, g, z, near <= 0 ? Blocks.MOSS_BLOCK : light ? Blocks.SMOOTH_QUARTZ : Blocks.SMOOTH_STONE);
            }
        }
        for (int[] rock : rocks) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    double lean = Math.hypot(dx * 1.1 - 0.4, dz * 0.9 + 0.3) / rock[2];
                    int h = (int) Math.round(rock[2] * 1.6 * (1 - lean * lean) + Noise.at(rock[0] + dx, rock[1] + dz, 2, 17));
                    for (int y = 1; y <= h; y++) {
                        this.p.c.set(rock[0] + dx, g + y, rock[1] + dz, Noise.at(dx + y, dz + rock[0], 2, 18) > 0.5 ? Blocks.ANDESITE : Blocks.TUFF);
                    }
                }
            }
        }
        path(24, 118, 30, 119, g);
        path(58, 121, 60, 123, g);
        shelter(47, g, 132);
        for (int[] at : new int[][] {{25, 120}, {25, 131}, {58, 114}, {58, 131}, {36, 132}, {31, 114}}) {
            this.p.stoneLantern(at[0], g + 1, at[1]);
        }
        for (int i = 0; i < 200; i++) {
            int x = 19 + this.r.nextInt(46);
            int z = 113 + this.r.nextInt(24);
            Block ground = this.p.c.get(x, g, z).getBlock();
            boolean earth = ground == Blocks.GRASS_BLOCK || ground == Blocks.PODZOL || ground == Blocks.MOSS_BLOCK;
            if (earth && (x < 25 || z > 132) && this.p.c.get(x, g + 1, z).isAir()) {
                bamboo(x, g + 1, z, 9 + this.r.nextInt(6));
            }
        }
    }

    private void bamboo(int x, int y, int z, int h) {
        for (int i = 0; i < h; i++) {
            if (!this.p.c.get(x, y + i, z).isAir()) {
                h = i;
            }
        }
        for (int i = 0; i < h; i++) {
            BambooLeaves leaves = i >= h - 2 ? BambooLeaves.LARGE : i >= h - 4 ? BambooLeaves.SMALL : BambooLeaves.NONE;
            // stage 1: fully grown
            this.p.c.set(x, y + i, z, Blocks.BAMBOO.defaultBlockState().setValue(BambooStalkBlock.AGE, 1)
                    .setValue(BambooStalkBlock.STAGE, 1).setValue(BambooStalkBlock.LEAVES, leaves));
        }
    }

    /** A small open pavilion to sit and look at the raked garden. */
    private void shelter(int cx, int g, int cz) {
        this.p.box(cx - 4, g + 1, cz - 1, cx + 4, g + 1, cz + 3, Blocks.SPRUCE_PLANKS);
        this.p.box(cx - 5, g, cz - 2, cx + 5, g, cz + 3, Blocks.STONE_BRICKS);
        for (int dx = -4; dx <= 4; dx++) {
            this.p.stair(cx + dx, g + 1, cz - 2, Blocks.SPRUCE_STAIRS, Pen.S);
        }
        for (int dx : new int[] {-4, 0, 4}) {
            for (int dz : new int[] {-1, 3}) {
                if (dx != 0 || dz > 0) {
                    this.p.box(cx + dx, g + 2, cz + dz, cx + dx, g + 5, cz + dz, Blocks.DARK_OAK_LOG);
                }
            }
        }
        for (int dx = -3; dx <= 3; dx++) {
            if (dx != 0) {
                this.p.stair(cx + dx, g + 2, cz + 2, Blocks.SPRUCE_STAIRS, Pen.S);
                this.p.c.set(cx + dx, g + 2, cz + 3, Blocks.SPRUCE_PLANKS);
                this.p.box(cx + dx, g + 3, cz + 3, cx + dx, g + 4, cz + 3, Blocks.WHITE_STAINED_GLASS_PANE);
            }
            this.p.beamX(cx + dx, cx + dx, g + 5, cz - 1, Blocks.STRIPPED_DARK_OAK_LOG);
            this.p.beamX(cx + dx, cx + dx, g + 5, cz + 3, Blocks.STRIPPED_DARK_OAK_LOG);
        }
        new Roof(this.p, cx - 6, cz - 3, cx + 6, cz + 5, g + 5, 2).full(true, 2);
        this.p.hang(cx - 2, g + 6, cz + 1, 0);
        this.p.hang(cx + 2, g + 6, cz + 1, 0);
    }
}
