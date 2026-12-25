package com.jjkfruits.world.campus;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Tiled roofs with lifted corners: flat at the eaves, steep at the ridge. Heights are counted in half blocks from the
 * bottom of the eave slab at y.
 */
public final class Roof {
    private static final Block TILES = Blocks.DEEPSLATE_TILES;

    private final Pen p;
    private final int x0;
    private final int z0;
    private final int x1;
    private final int z1;
    private final int y;
    private final int overhang;

    /** The corners are those of the eaves; "overhang" is how far they stand out from the walls. */
    public Roof(Pen p, int x0, int z0, int x1, int z1, int y, int overhang) {
        this.p = p;
        this.x0 = x0;
        this.z0 = z0;
        this.x1 = x1;
        this.z1 = z1;
        this.y = y;
        this.overhang = overhang;
    }

    private static int rise(int d) {
        return d <= 3 ? d + 1 : 2 * d - 2 + Math.max(0, d - 9);
    }

    /** A ring of roof around a taller building: "width" blocks deep. */
    public void skirt(int width) {
        for (int x = this.x0; x <= this.x1; x++) {
            for (int z = this.z0; z <= this.z1; z++) {
                int dx = Math.min(x - this.x0, this.x1 - x);
                int dz = Math.min(z - this.z0, this.z1 - z);
                if (Math.min(dx, dz) < width) {
                    hip(x, z, dx, dz);
                }
            }
        }
    }

    /** A hipped roof whose upper part, from "gable" blocks behind the short eaves, ends in upright gables. */
    public void full(boolean ridgeAlongX, int gable) {
        for (int x = this.x0; x <= this.x1; x++) {
            for (int z = this.z0; z <= this.z1; z++) {
                int dx = Math.min(x - this.x0, this.x1 - x);
                int dz = Math.min(z - this.z0, this.z1 - z);
                int across = ridgeAlongX ? dz : dx;
                int along = ridgeAlongX ? dx : dz;
                if (along < gable || across <= gable) {
                    hip(x, z, dx, dz);
                    int top = this.y + (rise(Math.min(dx, dz)) - 1) / 2;
                    if (Math.min(dx, dz) >= this.overhang) {
                        core(x, z, top - 1, Blocks.DARK_OAK_PLANKS);
                    }
                    continue;
                }
                Direction in = ridgeAlongX ? (z - this.z0 < this.z1 - z ? Pen.S : Pen.N) : (x - this.x0 < this.x1 - x ? Pen.E : Pen.W);
                boolean ridge = 2 * across == (ridgeAlongX ? this.z1 - this.z0 : this.x1 - this.x0);
                int top = this.y + (rise(across) - 1) / 2;
                tile(x, z, rise(across), rise(across - 1), ridge ? null : in);
                if (along == gable) {
                    // the gable stands one block back under this edge
                    int low = this.y + (rise(gable) - 1) / 2;
                    Direction end = ridgeAlongX ? (x - this.x0 < this.x1 - x ? Pen.E : Pen.W) : (z - this.z0 < this.z1 - z ? Pen.S : Pen.N);
                    tile(x, z, rise(gable), rise(gable - 1), end);
                    core(x, z, low - 1, Blocks.DARK_OAK_PLANKS);
                    for (int b = bottom(across); b > low + 1 && b > bottom(across) - 2; b--) {
                        this.p.ifAir(x, b - 1, z, Blocks.DARK_OAK_PLANKS);
                    }
                } else {
                    core(x, z, top - 1, along == gable + 1 ? across % 4 == 0 ? Blocks.DARK_OAK_PLANKS : Blocks.CALCITE : Blocks.DARK_OAK_PLANKS);
                }
                if (ridge) {
                    Direction out = ridgeAlongX ? (x - this.x0 < this.x1 - x ? Pen.W : Pen.E) : (z - this.z0 < this.z1 - z ? Pen.N : Pen.S);
                    if (along == gable) {
                        this.p.c.set(x, top + 1, z, Blocks.POLISHED_DEEPSLATE);
                        this.p.stair(x, top + 2, z, Blocks.POLISHED_DEEPSLATE_STAIRS, out);
                    } else if (along == gable + 1) {
                        this.p.stair(x, top + 1, z, Blocks.POLISHED_DEEPSLATE_STAIRS, out);
                    } else {
                        this.p.c.set(x, top + 1, z, Blocks.POLISHED_DEEPSLATE_SLAB);
                    }
                }
            }
        }
    }

    private void core(int x, int z, int top, Block b) {
        for (int i = this.y + 1; i <= top; i++) {
            this.p.ifAir(x, i, z, b);
        }
    }

    private int bottom(int d) {
        return this.y + Math.min((rise(d) - 1) / 2, d == 0 ? 0 : rise(d - 1) / 2);
    }

    private void hip(int x, int z, int dx, int dz) {
        int d = Math.min(dx, dz);
        int far = Math.max(dx, dz);
        int lift = d == 0 ? (far <= 1 ? 2 : far <= 3 ? 1 : 0) : d == 1 && far <= 2 ? 1 : 0;
        Direction in = dz <= dx ? (z - this.z0 < this.z1 - z ? Pen.S : Pen.N) : (x - this.x0 < this.x1 - x ? Pen.E : Pen.W);
        boolean peak = dx == dz && 2 * dx == this.x1 - this.x0;
        tile(x, z, rise(d) + lift, d == 0 ? rise(d) + lift - 1 : rise(d - 1), peak ? null : in);
        if (d > 0 && d < this.overhang) {
            int along = dz <= dx ? x : z;
            int under = bottom(d) - 1;
            if ((along & 1) == 0 && dx != dz && this.p.c.get(x, under, z).isAir()) {
                if (d == this.overhang - 1) {
                    this.p.bracket(x, under, z, Blocks.DARK_OAK_STAIRS, in);
                } else {
                    this.p.slabTop(x, under, z, Blocks.DARK_OAK_SLAB);
                }
            }
        }
    }

    /** Tiles from the height of the row outside of it up to "h". */
    private void tile(int x, int z, int h, int outside, Direction in) {
        int top = this.y + (h - 1) / 2;
        for (int i = this.y + outside / 2; i < top; i++) {
            this.p.c.set(x, i, z, TILES);
        }
        if (h % 2 == 1) {
            this.p.c.set(x, top, z, Blocks.DEEPSLATE_TILE_SLAB);
        } else if (h - outside >= 2 && in != null) {
            this.p.stair(x, top, z, Blocks.DEEPSLATE_TILE_STAIRS, in);
        } else {
            this.p.c.set(x, top, z, TILES);
        }
    }
}
