package com.jjkfruits.world.campus;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** North-east terrace: a sanded yard with a sparring ring, straw targets and a covered stand. */
final class TrainingYard {
    private static final int G = Terrain.UPPER;

    private final Pen p;

    TrainingYard(Pen p) {
        this.p = p;
    }

    void draw() {
        for (int x = 108; x <= 132; x++) {
            for (int z = 17; z <= 38; z++) {
                boolean rim = x == 108 || x == 132 || z == 17 || z == 38;
                double n = Noise.at(x, z, 3, 21);
                this.p.c.set(x, G, z, rim ? Blocks.STONE_BRICKS : n > 0.75 ? Blocks.SANDSTONE : n < 0.2 ? Blocks.CUT_SANDSTONE : Blocks.SMOOTH_SANDSTONE);
            }
        }
        ring(119, 28);
        targets();
        stand();
        fence();
    }

    private void ring(int cx, int cz) {
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                double d = Math.hypot(x, z);
                Block b = d < 1.2 ? Blocks.ORANGE_TERRACOTTA : d < 6.5 ? Blocks.PACKED_MUD : d < 7.5 ? Blocks.STRIPPED_DARK_OAK_WOOD : null;
                if (b != null) {
                    this.p.c.set(cx + x, G, cz + z, b);
                }
            }
        }
        for (int sx : new int[] {-1, 1}) {
            for (int sz : new int[] {-1, 1}) {
                this.p.basket(cx + sx * 8, G + 1, cz + sz * 7, 2);
            }
            // the marks where the fighters stand
            this.p.box(cx + sx * 3, G, cz - 1, cx + sx * 3, G, cz + 1, Blocks.WHITE_TERRACOTTA);
        }
    }

    private void targets() {
        for (int x = 110; x <= 130; x += 4) {
            this.p.c.set(x, G + 1, 18, Blocks.SPRUCE_FENCE);
            boolean dummy = x % 8 == 6;
            this.p.c.set(x, G + 2, 18, dummy ? Blocks.HAY_BLOCK : Blocks.TARGET);
            if (dummy) {
                this.p.c.set(x - 1, G + 2, 18, Blocks.SPRUCE_FENCE);
                this.p.c.set(x + 1, G + 2, 18, Blocks.SPRUCE_FENCE);
                this.p.c.set(x, G + 3, 18, Blocks.HAY_BLOCK);
            } else {
                this.p.c.set(x, G + 3, 18, Blocks.SPRUCE_SLAB);
            }
        }
        // striking posts wrapped in rope
        for (int z = 22; z <= 34; z += 4) {
            this.p.c.set(109, G + 1, z, Blocks.STRIPPED_SPRUCE_LOG);
            this.p.c.set(109, G + 2, z, Blocks.HAY_BLOCK);
            this.p.c.set(109, G + 3, z, Blocks.STRIPPED_SPRUCE_LOG);
        }
    }

    /** Three rows of benches under a roof, east of the ring. */
    private void stand() {
        this.p.box(133, G + 1, 19, 139, G + 1, 37, Blocks.SPRUCE_PLANKS);
        for (int z = 19; z <= 37; z++) {
            this.p.stair(133, G + 1, z, Blocks.SPRUCE_STAIRS, Pen.E);
            for (int row = 0; row < 3; row++) {
                int x = 135 + row;
                if (row > 0) {
                    this.p.box(x, G + 2, z, x, G + 1 + row, z, Blocks.DARK_OAK_PLANKS);
                }
                this.p.stair(x, G + 2 + row, z, Blocks.SPRUCE_STAIRS, Pen.E);
            }
            this.p.box(138, G + 2, z, 138, G + 4, z, Blocks.DARK_OAK_PLANKS);
            this.p.box(139, G + 2, z, 139, G + 6, z, Blocks.CALCITE);
        }
        for (int z = 19; z <= 37; z += 6) {
            this.p.box(134, G + 2, z, 134, G + 7, z, Blocks.DARK_OAK_LOG);
            this.p.box(139, G + 2, z, 139, G + 7, z, Blocks.DARK_OAK_LOG);
            this.p.beamX(135, 138, G + 7, z, Blocks.STRIPPED_DARK_OAK_LOG);
        }
        this.p.beamZ(19, 37, G + 7, 134, Blocks.STRIPPED_DARK_OAK_LOG);
        this.p.beamZ(19, 37, G + 7, 139, Blocks.STRIPPED_DARK_OAK_LOG);
        new Roof(this.p, 131, 17, 141, 39, G + 7, 2).full(false, 2);
        for (int z = 22; z <= 34; z += 6) {
            this.p.hang(136, G + 8, z, 0);
        }
        // a rack of practice staves at the end
        for (int x = 135; x <= 138; x++) {
            this.p.box(x, G + 1, 39, x, G + 3, 39, x % 3 == 0 ? Blocks.DARK_OAK_LOG : Blocks.SPRUCE_FENCE);
        }
    }

    private void fence() {
        for (int x = 107; x <= 134; x++) {
            if (x < 117 || x > 121) {
                this.p.c.set(x, G + 1, 39, x % 5 == 2 ? Blocks.DARK_OAK_LOG : Blocks.DARK_OAK_FENCE);
                if (x % 5 == 2) {
                    this.p.c.set(x, G + 2, 39, Blocks.LANTERN);
                }
            }
        }
        for (int z = 16; z <= 39; z++) {
            this.p.c.set(107, G + 1, z, z % 5 == 4 ? Blocks.DARK_OAK_LOG : Blocks.DARK_OAK_FENCE);
            if (z % 5 == 4) {
                this.p.c.set(107, G + 2, z, Blocks.LANTERN);
            }
        }
    }
}
