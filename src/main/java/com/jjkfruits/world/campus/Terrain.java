package com.jjkfruits.world.campus;

import java.util.Arrays;
import java.util.Random;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The mountain: terraces cut into it for the school, crags around them and a pine wood on top. */
public final class Terrain {
    static final int PLAZA = 12;
    static final int LANDING = 18;
    static final int GARDEN = 24;
    static final int COURT = 30;
    static final int UPPER = 36;
    static final int SUMMIT = 50;

    private static final int WILD = -1;

    private final Pen p;
    /** Height of the terraces, or WILD. */
    private final int[][] terrace;
    /** Height of the highest ground block everywhere. */
    private final int[][] ground;

    Terrain(Pen p) {
        this.p = p;
        this.terrace = new int[p.c.sx][p.c.sz];
        this.ground = new int[p.c.sx][p.c.sz];
        for (int[] row : this.terrace) {
            Arrays.fill(row, WILD);
        }
    }

    private void level(int x0, int z0, int x1, int z1, int y) {
        for (int x = x0; x <= x1; x++) {
            Arrays.fill(this.terrace[x], z0, z1 + 1, y);
        }
    }

    /** Ground rising one block per row towards the north, from "low" (at z1) on. */
    private void ramp(int x0, int z0, int x1, int z1, int low) {
        for (int z = z1; z >= z0; z--) {
            level(x0, z, x1, z, low + z1 - z);
        }
    }

    void draw() {
        level(64, 148, 96, 160, PLAZA);
        ramp(71, 142, 89, 147, PLAZA + 1);
        level(68, 134, 92, 141, LANDING);
        level(18, 112, 66, 136, GARDEN);
        level(94, 112, 142, 136, GARDEN);
        level(66, 118, 94, 127, GARDEN);
        ramp(71, 128, 89, 133, LANDING + 1);
        level(18, 45, 142, 111, COURT);
        ramp(70, 112, 90, 117, GARDEN + 1);
        level(18, 17, 54, 44, UPPER);
        level(55, 37, 105, 44, UPPER);
        level(106, 15, 142, 44, UPPER);
        ramp(75, 30, 85, 36, UPPER + 1);
        level(73, 27, 87, 29, UPPER + 7);
        ramp(75, 20, 85, 26, UPPER + 8);
        level(71, 6, 89, 19, SUMMIT);
        shape();
        fill();
    }

    /** The mountain grows out of the terraces: first a crag too steep to climb, then a wooded slope. */
    private void shape() {
        int sx = this.p.c.sx;
        int sz = this.p.c.sz;
        for (int x = 0; x < sx; x++) {
            for (int z = 0; z < sz; z++) {
                if (this.terrace[x][z] != WILD) {
                    this.ground[x][z] = this.terrace[x][z];
                    continue;
                }
                double low = 1000;
                double nearest = 1000;
                int highest = 0;
                double rough = Noise.at(x, z, 7, 1) * 2.4;
                for (int tx = Math.max(0, x - 24); tx < Math.min(sx, x + 25); tx++) {
                    for (int tz = Math.max(0, z - 24); tz < Math.min(sz, z + 25); tz++) {
                        int t = this.terrace[tx][tz];
                        if (t != WILD) {
                            double distance = Math.sqrt((tx - x) * (tx - x) + (tz - z) * (tz - z));
                            nearest = Math.min(nearest, distance);
                            highest = distance <= 8 ? Math.max(highest, t) : highest;
                            double r = Math.max(0, distance - 1.5 - rough);
                            low = Math.min(low, t + (r < 4 ? 3 * Math.ceil(r) : 12 + (r - 4) * 0.9));
                        }
                    }
                }
                int rim = Math.min(Math.min(x, sx - 1 - x), Math.min(z, sz - 1 - z));
                double crest = 62 - 26 * Math.min(1, z / 165.0) + Noise.at(x, z, 17, 2) * 9 - 4 + Noise.at(x, z, 5, 3) * 3
                        - Math.max(0, 5 - rim) * 0.8;
                // beyond three blocks always higher than any terrace around: nobody walks up to the edge of the world
                this.ground[x][z] = (int) Math.max(Math.min(low, crest), nearest > 3 ? highest + 4 : 0);
            }
        }
    }

    private void fill() {
        for (int x = 0; x < this.p.c.sx; x++) {
            for (int z = 0; z < this.p.c.sz; z++) {
                int top = this.ground[x][z];
                int lowest = top;
                for (Direction d : Pen.SIDES) {
                    lowest = Math.min(lowest, height(x + d.getStepX(), z + d.getStepZ(), top));
                }
                boolean site = this.terrace[x][z] != WILD;
                this.p.box(x, 0, z, x, Math.max(0, lowest - 2), z, Blocks.STONE);
                for (int y = Math.max(1, lowest - 1); y <= top; y++) {
                    this.p.c.set(x, y, z, site ? masonry(x, y, z) : rock(x, y, z));
                }
                if (site || top - lowest < 3) {
                    this.p.box(x, Math.max(1, Math.max(top - 2, lowest)), z, x, top - 1, z, site ? Blocks.STONE_BRICKS : Blocks.DIRT);
                    this.p.c.set(x, top, z, soil(x, z, site));
                } else if (Noise.at(x, z, 3, 9) > 0.45) {
                    this.p.c.set(x, top, z, Blocks.MOSS_BLOCK);
                }
            }
        }
    }

    private int height(int x, int z, int outside) {
        return this.p.c.inside(x, 0, z) ? this.ground[x][z] : outside;
    }

    private static Block soil(int x, int z, boolean site) {
        double n = Noise.at(x, z, 6, 4);
        return n > 0.6 && !site ? Blocks.PODZOL : n < 0.4 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
    }

    /** Retaining walls: big stones, courses of brick, moss near the foot. */
    public static Block masonry(int x, int y, int z) {
        double n = Noise.at(x + y * 3, z + y * 5, 1, 5);
        if (y % 6 == 0) {
            return Blocks.POLISHED_ANDESITE;
        }
        return n > 0.82 ? Blocks.MOSSY_STONE_BRICKS : n > 0.7 ? Blocks.CRACKED_STONE_BRICKS : n < 0.12 ? Blocks.ANDESITE : Blocks.STONE_BRICKS;
    }

    public static Block rock(int x, int y, int z) {
        double n = Noise.at(x + z / 2, y * 2 + z, 4, 6) + Noise.at(x + y, z, 1, 7) * 0.25;
        return n < 0.35 ? Blocks.TUFF : n < 0.62 ? Blocks.STONE : n < 0.85 ? Blocks.ANDESITE : n < 1.0 ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE;
    }

    /** Pines on all wild ground, undergrowth and lanterns everywhere; drawn last, so that nothing gets into a building. */
    void plant() {
        Random r = new Random(77);
        lanterns(r);
        int[][] near = new int[this.p.c.sx][this.p.c.sz];
        for (int i = 0; i < 9000; i++) {
            int x = 2 + r.nextInt(this.p.c.sx - 4);
            int z = 2 + r.nextInt(this.p.c.sz - 4);
            int size = r.nextInt(8);
            int y = this.ground[x][z];
            if (this.terrace[x][z] != WILD || near[x][z] > 0 || !this.p.c.get(x, y + 1, z).isAir() || edge(x, z) < 2) {
                continue;
            }
            int gap = size < 3 ? 2 : 3;
            for (int dx = -gap; dx <= gap; dx++) {
                for (int dz = -gap; dz <= gap; dz++) {
                    if (this.p.c.inside(x + dx, 0, z + dz)) {
                        near[x + dx][z + dz]++;
                    }
                }
            }
            this.p.c.set(x, y, z, Blocks.PODZOL);
            pine(this.p, x, y + 1, z, 8 + size + r.nextInt(5), r);
        }
        for (int x = 0; x < this.p.c.sx; x++) {
            for (int z = 0; z < this.p.c.sz; z++) {
                int y = this.ground[x][z];
                BlockState s = this.p.c.get(x, y, z);
                boolean earth = s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.MOSS_BLOCK);
                if (!earth || !this.p.c.get(x, y + 1, z).isAir()) {
                    continue;
                }
                boolean wild = this.terrace[x][z] == WILD;
                double roll = r.nextDouble() + (wild ? 0 : 0.45 - Noise.at(x, z, 5, 8) * 0.45);
                if (roll < 0.12) {
                    this.p.c.set(x, y + 1, z, Blocks.FERN);
                } else if (roll < 0.3) {
                    this.p.c.set(x, y + 1, z, Blocks.SHORT_GRASS);
                } else if (roll < 0.33) {
                    this.p.c.set(x, y + 1, z, wild ? leaves(Blocks.SPRUCE_LEAVES) : Blocks.AZALEA.defaultBlockState());
                } else if (roll < 0.35) {
                    this.p.c.set(x, y + 1, z, Blocks.LEAF_LITTER);
                }
            }
        }
    }

    /** Stone lanterns on every dark bit of lawn. */
    private void lanterns(Random r) {
        for (int i = 0; i < 40000; i++) {
            int x = r.nextInt(this.p.c.sx);
            int z = r.nextInt(this.p.c.sz);
            int y = this.terrace[x][z];
            if (y != WILD && this.p.c.get(x, y, z).getBlock() == soil(x, z, true) && clear(x, y + 1, z) && !lit(x, y + 1, z)) {
                this.p.stoneLantern(x, y + 1, z);
            }
        }
    }

    private boolean clear(int x, int y, int z) {
        for (int h = y; h < y + 4; h++) {
            if (!this.p.c.get(x, h, z).isAir()) {
                return false;
            }
        }
        return true;
    }

    private boolean lit(int x, int y, int z) {
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                for (int dy = 0; dy <= 5; dy++) {
                    if (this.p.c.get(x + dx, y + dy, z + dz).getLightEmission() > 10) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Steps to the nearest terrace, at most 3. */
    private int edge(int x, int z) {
        int best = 3;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (this.p.c.inside(x + dx, 0, z + dz) && this.terrace[x + dx][z + dz] != WILD) {
                    best = Math.min(best, Math.max(Math.abs(dx), Math.abs(dz)));
                }
            }
        }
        return best;
    }

    public static BlockState leaves(Block b) {
        return b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    public static void pine(Pen p, int x, int y, int z, int h, Random r) {
        BlockState leaves = leaves(Blocks.SPRUCE_LEAVES);
        double spread = h < 11 ? 2.6 : 3.4;
        int bare = 2 + h / 5;
        for (int i = h + 1; i >= bare; i--) {
            int down = h + 1 - i;
            // branches in tiers of three, never so thin that the trunk shows
            double tier = down % 3 == 0 ? 1.1 : down % 3 == 1 ? 0.4 : 0;
            double radius = down < 2 ? 0 : Math.max(1, Math.min(spread, 0.4 + down * 0.36) - tier);
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if (dx * dx + dz * dz <= radius * radius + r.nextDouble() * 0.9 && p.c.get(x + dx, y + i, z + dz).isAir()) {
                        p.c.set(x + dx, y + i, z + dz, leaves);
                    }
                }
            }
        }
        p.box(x, y, z, x, y + h - 2, z, Blocks.SPRUCE_LOG);
    }

    /** A shaped garden pine: a leaning trunk carrying flat cushions of needles. */
    public static void gardenPine(Pen p, int x, int y, int z, int lean, Random r) {
        int cx = x;
        for (int i = 0; i < 7; i++) {
            p.c.set(cx, y + i, z, Blocks.SPRUCE_LOG);
            if (i == 2 || i == 4) {
                cx += lean;
                p.c.set(cx, y + i, z, Blocks.SPRUCE_LOG);
            }
            if (i == 3 || i == 5) {
                int side = i == 3 ? 2 : -2;
                p.beamZ(Math.min(z, z + side), Math.max(z, z + side), y + i, cx, Blocks.SPRUCE_LOG);
                p.c.set(cx, y + i, z, Blocks.SPRUCE_LOG);
                cushion(p, cx - lean, y + i + 1, z + side, 2.4, r);
            }
        }
        cushion(p, cx, y + 7, z, 2.9, r);
        cushion(p, cx + lean, y + 8, z, 1.5, r);
    }

    public static void cushion(Pen p, int x, int y, int z, double radius, Random r) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx * dx + dz * dz <= radius * radius + r.nextDouble() && p.c.get(x + dx, y, z + dz).isAir()) {
                    p.c.set(x + dx, y, z + dz, leaves(Blocks.SPRUCE_LEAVES));
                }
            }
        }
    }
}
