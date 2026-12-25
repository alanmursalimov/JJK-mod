package com.jjkfruits.world.shinjuku;

import com.jjkfruits.world.campus.Noise;
import com.jjkfruits.world.shibuya.Pen;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What the fight did to the district: craters, bites out of towers, clean cuts, one tower pushed over, one lying in the road. */
final class Ruin {
    private static final int G = Pen.STREET;
    private static final int C = ShinjukuBlueprint.C;

    private final Pen p;

    Ruin(Pen p) {
        this.p = p;
    }

    void draw() {
        BlockState[][][] fallen = lift(68, 88, 48, 86, 136, 66);
        behead();
        lay(fallen);
        slide();
        shear(40, 6, 88, 40, 62, 1.1);
        shear(180, 178, 217, 217, 82, -0.8);
        blackout();
        lean(186, 140, 208, 164);
        // corner of the twin towers, department store, neon tower, the dark office, the theatre's neighbour
        bite(91, 44, 86, 13);
        bite(58, 68, 48, 12);
        bite(132, 42, 91, 9);
        bite(136, 74, 24, 13);
        bite(190, 40, 90, 9);
        bite(218, 58, 90, 13);
        bite(92, 50, 24, 13);
        bite(32, 58, 91, 14);
        bite(136, 58, 198, 12);
        bite(170, 72, 198, 9);
        bite(194, 58, 8, 12);
        crater(112, 54, 12, 9);
        crater(178, 110, 13, 10);
        crater(44, 114, 11, 7);
        crater(102, 192, 9, 6);
        crater(80, 98, 5, 3);
        heaps();
    }

    // ---- whole towers ------------------------------------------------------------------------------------------------

    /** A copy of a box of blocks. */
    private BlockState[][][] lift(int x0, int y0, int z0, int x1, int y1, int z1) {
        BlockState[][][] out = new BlockState[x1 - x0 + 1][y1 - y0 + 1][z1 - z0 + 1];
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    out[x - x0][y - y0][z - z0] = this.p.c.get(x, y, z);
                }
            }
        }
        return out;
    }

    /** The eastern twin tower ends in a slanted cut. */
    private void behead() {
        for (int x = 66; x <= 88; x++) {
            for (int z = 46; z <= 68; z++) {
                int cut = 92 + (x - 68) / 2 - (z - 48) / 3;
                this.p.air(x, cut + 1, z, x, this.p.c.sy - 1, z);
                if (!this.p.isAir(x, cut, z) && Pen.hash(x, 91, z) % 7 == 0) {
                    this.p.set(x, cut + 1, z, Blocks.IRON_BARS); // bent steel
                }
            }
        }
    }

    /** The top of a building is gone: what is left ends in a rough slope along x. */
    private void shear(int x0, int z0, int x1, int z1, int y, double slope) {
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                int cut = (int) (y + (x - (x0 + x1) / 2) * slope + Noise.at(x, z, 5, 90) * 9);
                this.p.air(x, cut + 1, z, x, this.p.c.sy - 1, z);
                if (this.p.c.get(x, cut, z).canOcclude() && Pen.hash(x, 91, z) % 6 == 0) {
                    this.p.set(x, cut + 1, z, Blocks.IRON_BARS);
                }
            }
        }
    }

    /** The power is out in most rooms. */
    private void blackout() {
        for (int y = G + 6; y < this.p.c.sy; y++) {
            for (int z = 0; z < this.p.c.sz; z++) {
                for (int x = 0; x < this.p.c.sx; x++) {
                    Block b = this.p.c.get(x, y, z).getBlock();
                    if ((b == Blocks.OCHRE_FROGLIGHT || b == Blocks.PEARLESCENT_FROGLIGHT) && this.p.built(x, z) && Pen.hash(x / 6, y / 5, z / 6) % 5 > 1
                        && !(y > Towers.ROOF && x >= 136 && x <= 188 && z >= 38 && z <= 88)) {
                        this.p.set(x, y, z, Blocks.TINTED_GLASS);
                    }
                }
            }
        }
    }

    /** Its upper part lies across the northern avenue: what was up now points east. */
    private void lay(BlockState[][][] part) {
        for (int x = 0; x < part.length; x++) {
            for (int y = 0; y < part[0].length; y++) {
                for (int z = 0; z < part[0][0].length; z++) {
                    BlockState s = part[x][y][z];
                    boolean torn = y < 5 && Noise.at(x * 2, z * 2 + y, 5, 92) * 6 > y;
                    if (s.isAir() || torn || !s.canOcclude() && !s.is(Blocks.GRAY_STAINED_GLASS)) {
                        continue; // only the shell and the floors, no furniture
                    }
                    if (s.is(Blocks.GRAY_STAINED_GLASS) && Pen.hash(x, y, z) % 3 == 0) {
                        continue;
                    }
                    int wx = 91 + y;
                    int wy = G - 2 + part.length - 1 - x + y / 9;
                    int wz = 16 + z;
                    this.p.set(wx, wy, wz, s);
                }
            }
        }
    }

    /** One clean cut through the glass tower in the north-east; its top has slipped down along it. */
    private void slide() {
        int x0 = 194;
        int x1 = 217;
        int z0 = 6;
        int z1 = 44;
        int top = this.p.c.sy - 1;
        BlockState[][][] all = lift(x0, 0, z0, x1, top, z1);
        for (int pass = 0; pass < 2; pass++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    int cut = 72 + (z1 - z) * 2 / 3;
                    for (int y = cut; y <= top; y++) {
                        BlockState s = all[x - x0][y][z - z0];
                        if (pass == 0) {
                            this.p.set(x, y, z, Blocks.AIR);
                        } else if (!s.isAir()) {
                            this.p.set(x, y - 4, z + 6, s); // six blocks south, four down
                        }
                    }
                }
            }
        }
    }

    /** Pushes a tower over to the north, sheared so that its walls stay closed. */
    private void lean(int x0, int z0, int x1, int z1) {
        int top = G + 80;
        BlockState[][][] all = lift(x0 - 1, G + 1, z0 - 1, x1 + 1, top, z1 + 1);
        this.p.air(x0 - 1, G + 1, z0 - 1, x1 + 1, top, z1 + 1);
        for (int y = 0; y < all[0].length; y++) {
            int shift = (int) (y * 0.27 + y * y * 0.0006);
            for (int x = 0; x < all.length; x++) {
                for (int z = 0; z < all[0][0].length; z++) {
                    BlockState s = all[x][y][z];
                    if (!s.isAir()) {
                        this.p.set(x0 - 1 + x, G + 1 + y - shift / 9, z0 - 1 + z - shift, s);
                    }
                }
            }
        }
    }

    // ---- holes -------------------------------------------------------------------------------------------------------

    /** A ragged ball torn out of whatever stands there, never below the street. */
    private void bite(int cx, int cy, int cz, int radius) {
        for (int x = cx - radius - 2; x <= cx + radius + 2; x++) {
            for (int y = Math.max(G + 1, cy - radius - 2); y <= cy + radius + 2; y++) {
                for (int z = cz - radius - 2; z <= cz + radius + 2; z++) {
                    double d = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz)) + Noise.at(x + y * 2, z - y, 3, 93) * 3 - 1.5;
                    BlockState s = this.p.c.get(x, y, z);
                    if (s.isAir() || s.getBlock() instanceof LightBlock) {
                        continue;
                    }
                    if (d < radius) {
                        boolean steel = d > radius - 1.5 && s.canOcclude() && Pen.hash(x, y, z) % 14 == 0;
                        this.p.set(x, y, z, steel ? Blocks.IRON_BARS : Blocks.AIR);
                    } else if (d < radius + 1.3 && s.canOcclude() && Pen.hash(x, y, z) % 5 < 2) {
                        this.p.set(x, y, z, rubble(Pen.hash(x, y, z)));
                    }
                }
            }
        }
    }

    private static Block rubble(int h) {
        return Pen.pick(h, Blocks.ANDESITE, Blocks.CRACKED_STONE_BRICKS, Blocks.LIGHT_GRAY_CONCRETE, Blocks.TUFF, Blocks.COBBLESTONE, Blocks.GRAY_CONCRETE, Blocks.STONE);
    }

    /** A bowl in the ground with a raised, broken rim; pipes stick out of its walls. */
    private void crater(int cx, int cz, int radius, int depth) {
        for (int x = cx - radius - 4; x <= cx + radius + 4; x++) {
            for (int z = cz - radius - 4; z <= cz + radius + 4; z++) {
                double d = Math.hypot(x - cx, z - cz) + Noise.at(x, z, 4, 94) * 3 - 1.5;
                if (this.p.built(x, z)) {
                    continue;
                }
                if (d < radius) {
                    int low = G - (int) Math.round(depth * (1 - d * d / (radius * radius)));
                    for (int y = low + 1; y <= G + 12; y++) {
                        Block b = this.p.c.get(x, y, z).getBlock();
                        boolean pipe = (b == Blocks.WAXED_WEATHERED_CUT_COPPER || b == Blocks.WAXED_EXPOSED_CUT_COPPER) && d > radius * 0.55;
                        if (!pipe) {
                            this.p.set(x, y, z, Blocks.AIR);
                        }
                    }
                    int h = Pen.hash(x, 95, z);
                    this.p.set(x, low, z, d < radius * 0.4 && h % 11 == 0 ? Blocks.SHROOMLIGHT : h % 3 == 0 ? Blocks.BLACKSTONE : h % 3 == 1 ? Blocks.COARSE_DIRT : Blocks.TUFF);
                    if (low <= 12 && Math.abs(x - C) < 3) {
                        this.p.set(x, 8, z, Blocks.STONE_BRICKS);
                    }
                } else if (d < radius + 3) {
                    int h = Pen.hash(x, 96, z) % 10;
                    if (h < 6 - (d - radius) * 1.5) {
                        this.p.fill(x, G + 1, z, x, G + 1 + (h == 0 ? 1 : 0), z, h < 3 ? Blocks.GRAY_CONCRETE : rubble(h));
                    }
                }
            }
        }
        this.p.add(cx, G - depth + 4, cz, Pen.glow(11));
    }

    // ---- rubble ------------------------------------------------------------------------------------------------------

    private void heaps() {
        // below the bites, and in the four corners of the crossing: r is at least 30 from its middle there
        int[][] at = {{90, 81, 6, 5}, {136, 86, 5, 4}, {88, 90, 5, 4}, {137, 137, 4, 3}, {135, 24, 6, 5}, {91, 34, 6, 4}, {186, 92, 6, 5}, {212, 93, 6, 5}, {30, 93, 5, 4}, {134, 200, 5, 4},
            {192, 132, 7, 5}, {200, 128, 6, 5}, {92, 40, 5, 4}, {130, 42, 5, 4}, {128, 14, 5, 4}, {88, 136, 4, 3}, {191, 40, 4, 5}};
        for (int[] h : at) {
            heap(h[0], h[1], h[2], h[3]);
        }
        // single stones everywhere on the avenues, but not where the fight is
        for (int x = 6; x < ShinjukuBlueprint.SIZE - 6; x++) {
            for (int z = 6; z < ShinjukuBlueprint.SIZE - 6; z++) {
                double r = Math.hypot(x - C, z - C);
                int h = Pen.hash(x, 97, z);
                boolean arrival = Math.abs(x - C) < 6 && z > 130 && z < 170;
                if (r > 28 && ShinjukuBlueprint.avenue(x, z) && !arrival && h % 53 == 0 && this.p.isAir(x, G + 1, z) && !this.p.isAir(x, G, z)) {
                    this.p.set(x, G + 1, z, h % 4 == 0 ? Blocks.STONE_BRICK_SLAB : rubble(h / 53));
                }
            }
        }
    }

    private void heap(int cx, int cz, int radius, int height) {
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                double d = Math.hypot(x - cx, z - cz) / radius;
                int top = (int) Math.round(height * (1 - d) + Noise.at(x, z, 2, 98) * 1.6 - 0.8);
                if (Math.hypot(x - C, z - C) < 29) {
                    continue;
                }
                for (int y = G + 1; y <= G + top; y++) {
                    if (this.p.isAir(x, y, z)) {
                        this.p.set(x, y, z, rubble(Pen.hash(x, y, z)));
                    }
                }
                if (top > 1 && Pen.hash(x, 99, z) % 6 == 0) {
                    this.p.add(x, G + top + 1, z, Blocks.IRON_BARS);
                }
            }
        }
    }
}
