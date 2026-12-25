package com.jjkfruits.world.school;

import com.jjkfruits.world.campus.Noise;
import com.jjkfruits.world.shibuya.Pen;
import com.jjkfruits.world.shibuya.Streets;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The ground of the whole site, the river bed on its west side and the expressway that crosses both on tall piers. */
final class Riverside {
    static final int CX = 36;
    static final int CZ = 147;
    /** Top block of the dry river bed. */
    static final int BED = 17;
    private static final int G = SchoolBlueprint.G;
    private static final int DECK = G + 14;
    private static final int Z0 = CZ - 9;
    private static final int Z1 = CZ + 9;
    private static final int[] PIERS = {16, 57, 88, 119, 150, 178};

    private final Pen p;

    Riverside(Pen p) {
        this.p = p;
    }

    /** Height of the ground at the river; the town lies level. */
    private static int height(int x, int z) {
        return x < 9 ? Math.min(G + 5, BED + (9 - x) * 2) : x < 53 ? BED : Math.min(G, BED + x - 52);
    }

    private static boolean stream(int x, int z) {
        return Math.abs(x - 14 - 2 * Math.sin(z / 13.0)) < 3.2;
    }

    void ground() {
        for (int x = 0; x < this.p.c.sx; x++) {
            for (int z = 0; z < this.p.c.sz; z++) {
                int top = height(x, z);
                for (int y = 0; y < top; y++) {
                    this.p.set(x, y, z, Streets.soil(x, y, z));
                }
                this.p.set(x, top, z, surface(x, z));
                if (stream(x, z)) {
                    this.p.set(x, BED - 1, z, Blocks.GRAVEL);
                    this.p.set(x, BED - 2, z, Blocks.STONE); // gravel must not fall
                    this.p.set(x, BED, z, Blocks.WATER);
                }
            }
        }
    }

    private static Block surface(int x, int z) {
        int h = Pen.hash(x, 7, z) % 100;
        if (x < 53) {
            double n = Noise.at(x, z, 7, 41) + Noise.at(x, z, 2, 42) * 0.35;
            return x < 9 ? (x + z) % 5 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE_BRICKS
                : n > 0.95 ? Blocks.MOSS_BLOCK : n > 0.72 ? Blocks.COARSE_DIRT : n > 0.45 ? Blocks.PACKED_MUD : h < 40 ? Blocks.ANDESITE : Blocks.TUFF;
        }
        if (x < 60) {
            return z % 9 == 0 ? Blocks.SMOOTH_STONE : z > 126 && z < 168 ? Blocks.POLISHED_ANDESITE : Noise.at(x, z, 4, 43) > 0.6 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
        }
        boolean northSouth = x >= 66 && x <= 72;
        boolean eastWest = z >= 123 && z <= 133 && x > 63;
        if (northSouth || eastWest) {
            boolean paint = eastWest && !northSouth && z == 128 && x % 7 < 4 || northSouth && !eastWest && x == 69 && z % 7 < 4
                || eastWest && x >= 74 && x <= 76 && z % 2 == 0;
            return paint ? Blocks.WHITE_CONCRETE : h < 5 ? Blocks.CYAN_TERRACOTTA : Blocks.GRAY_CONCRETE;
        }
        if (z > 157) {
            return h < 30 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
        }
        if (z > 136) {
            return h < 15 ? Blocks.ANDESITE : h < 40 ? Blocks.TUFF : Blocks.SMOOTH_STONE;
        }
        return (x + z) % 4 == 0 ? Blocks.ANDESITE : Blocks.POLISHED_ANDESITE;
    }

    void draw() {
        for (int x : PIERS) {
            pier(x);
        }
        deck();
        levee();
        bed();
        houses();
        below();
    }

    private void deck() {
        for (int x = 0; x < this.p.c.sx; x++) {
            for (int z = Z0; z <= Z1; z++) {
                boolean rim = z == Z0 || z == Z1;
                this.p.set(x, DECK, z, Blocks.LIGHT_GRAY_CONCRETE);
                this.p.set(x, DECK + 1, z, rim ? Blocks.SMOOTH_STONE : z == CZ ? Blocks.YELLOW_TERRACOTTA : (z == CZ - 4 || z == CZ + 4) && x % 8 < 4 ? Blocks.WHITE_CONCRETE : Blocks.GRAY_CONCRETE);
                if (rim) {
                    // sound walls of glass between posts
                    boolean post = x % 6 == 0;
                    this.p.set(x, DECK + 2, z, Blocks.SMOOTH_STONE);
                    this.p.fill(x, DECK + 3, z, x, DECK + 5, z, post ? Blocks.POLISHED_ANDESITE : Blocks.CYAN_STAINED_GLASS_PANE);
                }
            }
            // girders with rust running down
            for (int z = Z0 + 1; z <= Z1; z += 4) {
                int h = Pen.hash(x / 2, 3, z) % 12;
                this.p.fill(x, DECK - 2, z, x, DECK - 1, z, h == 0 ? Blocks.WAXED_EXPOSED_CUT_COPPER : h == 1 ? Blocks.LIGHT_GRAY_TERRACOTTA : Blocks.CYAN_TERRACOTTA);
            }
            if (x % 8 == 4) {
                this.p.fill(x, DECK - 1, Z0 + 1, x, DECK - 1, Z1 - 1, Blocks.CYAN_TERRACOTTA);
            }
        }
        for (int x = 9; x < 184; x += 18) {
            for (int side = -1; side <= 1; side += 2) {
                int z = CZ + side * 8;
                this.p.fill(x, DECK + 2, z, x, DECK + 9, z, Blocks.POLISHED_DEEPSLATE_WALL);
                this.p.fill(x, DECK + 10, z - side * 2, x, DECK + 10, z, Blocks.POLISHED_DEEPSLATE_SLAB);
                this.p.set(x, DECK + 9, z - side * 2, Blocks.OCHRE_FROGLIGHT);
            }
        }
    }

    /** A hammerhead pier: two legs of concrete carrying a beam under the whole deck. */
    private void pier(int x) {
        int foot = x < 30 ? BED - 1 : G - 1;
        for (int z : new int[] {CZ - 5, CZ + 4}) {
            for (int y = foot; y < DECK - 2; y++) {
                for (int i = 0; i < 6; i++) {
                    int h = Pen.hash(x + i, y / 2, z) % 14;
                    this.p.set(x - 1 + i % 3, y, z + i / 3, h == 0 ? Blocks.CRACKED_STONE_BRICKS : h == 1 ? Blocks.ANDESITE : y < foot + 4 && h < 6 ? Blocks.MOSSY_STONE_BRICKS : Blocks.LIGHT_GRAY_CONCRETE);
                }
            }
            this.p.fill(x - 1, foot + 10, z, x + 1, foot + 10, z + 1, Blocks.YELLOW_TERRACOTTA);
            for (int side = -1; side <= 1; side += 2) {
                this.p.set(x + side * 2, foot + 9, z, Blocks.OCHRE_FROGLIGHT);
                this.p.set(x + side * 2, foot + 10, z, Pen.hatch(Blocks.IRON_TRAPDOOR, false));
            }
        }
        for (int z = Z0; z <= Z1; z++) {
            int depth = Math.abs(z - CZ) > 7 ? 1 : 3;
            this.p.fill(x - 1, DECK - 2 - depth, z, x + 1, DECK - 3, z, Blocks.LIGHT_GRAY_CONCRETE);
            this.p.fill(x - 1, DECK - 2, z, x + 1, DECK - 1, z, Blocks.SMOOTH_STONE);
        }
    }

    /** Steps down to the water, railings on the crown, mural on the concrete below the bridge. */
    private void levee() {
        for (int z0 : new int[] {40, 126, 166}) {
            for (int z = z0; z < z0 + 4; z++) {
                for (int x = 53; x <= 59; x++) {
                    this.p.set(x, height(x, z), z, Pen.stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST));
                }
            }
        }
        for (int z = 5; z < 171; z++) {
            if (z < 39 || z > 44 && z < 125 || z > 130 && z < 165) {
                this.p.set(61, G + 1, z, z % 6 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.IRON_BARS);
                if (z % 18 == 0) {
                    this.p.set(61, G + 2, z, Blocks.OCHRE_FROGLIGHT);
                }
            }
        }
    }

    /** What lies about in the dry bed. The middle below the bridge stays free. */
    private void bed() {
        for (int x = 9; x < 53; x++) {
            for (int z = 5; z < 171; z++) {
                if (stream(x, z) || !this.p.isAir(x, BED + 1, z)) {
                    continue;
                }
                double r = Math.hypot(x - CX, z - CZ);
                int h = Pen.hash(x, 33, z) % 200;
                boolean shore = stream(x + 1, z) || stream(x - 1, z) || stream(x + 2, z);
                if (h < (shore ? 90 : r < 17 ? 8 : 34)) {
                    this.p.set(x, BED + 1, z, h % 3 == 0 ? Blocks.SHORT_DRY_GRASS : h % 7 == 0 ? Blocks.FERN : Blocks.SHORT_GRASS);
                } else if (r > 18 && h > 197) {
                    boulder(x, z, h - 196);
                }
            }
        }
        // old tyres, an oil drum with a fire in it, crates to sit on
        for (int i = 0; i < 3; i++) {
            this.p.set(CX - 6 + i * 2, BED + 1, CZ + 18, Blocks.BLACK_WOOL);
        }
        for (int[] d : new int[][] {{CX + 14, CZ + 13}, {CX + 14, CZ - 13}}) {
            this.p.set(d[0], BED + 1, d[1], Blocks.CAULDRON);
            this.p.set(d[0], BED + 2, d[1], Blocks.SHROOMLIGHT);
            this.p.set(d[0] - 1, BED + 1, d[1] + 2, Blocks.COMPOSTER);
            this.p.set(d[0] + 1, BED + 1, d[1] + 2, Blocks.STRIPPED_OAK_WOOD);
        }
    }

    private void boulder(int x, int z, int size) {
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                for (int k = 0; k <= 1; k++) {
                    if (i * i + j * j + k * k < size && !stream(x + i, z + j)) {
                        this.p.add(x + i, BED + 1 + k, z + j, Pen.hash(x + i, k, z + j) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.ANDESITE);
                    }
                }
            }
        }
    }

    /** Small houses behind the expressway. */
    private void houses() {
        Block[][] looks = {{Blocks.WHITE_TERRACOTTA, Blocks.DARK_OAK_PLANKS}, {Blocks.LIGHT_GRAY_CONCRETE, Blocks.SPRUCE_PLANKS}, {Blocks.BROWN_TERRACOTTA, Blocks.OAK_PLANKS}, {Blocks.CYAN_TERRACOTTA, Blocks.BIRCH_PLANKS}};
        for (int i = 0; i < 7; i++) {
            int x = 76 + i * 15;
            Block[] look = looks[i % 4];
            int up = G + 4;
            this.p.fill(x, G + 1, 160, x + 10, G + 8, 168, look[0]);
            this.p.fill(x, up, 160, x + 10, up, 168, look[1]);
            this.p.air(x + 1, G + 1, 161, x + 9, up - 1, 167);
            this.p.air(x + 1, up + 1, 161, x + 9, G + 7, 167);
            for (int w = x + 2; w <= x + 8; w += 3) {
                int h = Pen.hash(w, 8, i);
                this.p.fill(w, G + 6, 160, w + 1, G + 7, 160, h % 3 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.TINTED_GLASS);
                this.p.fill(w, G + 2, 160, w + 1, G + 3, 160, h % 4 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.GRAY_STAINED_GLASS);
            }
            this.p.door(x + 5, G + 1, 160, Blocks.SPRUCE_DOOR, Direction.SOUTH, net.minecraft.world.level.block.state.properties.DoorHingeSide.LEFT);
            for (int k = 0; k <= 5; k++) {
                for (int w = x - 1; w <= x + 11; w++) {
                    this.p.set(w, G + 8 + k, 159 + k, Pen.stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH));
                    this.p.set(w, G + 8 + k, 169 - k, Pen.stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH));
                    if (k == 5) {
                        this.p.set(w, G + 13, 164, Blocks.DEEPSLATE_TILES);
                    }
                }
                this.p.fill(x, G + 8 + k, 160 + k, x, G + 8 + k, 168 - k, look[0]);
                this.p.fill(x + 10, G + 8 + k, 160 + k, x + 10, G + 8 + k, 168 - k, look[0]);
            }
            this.p.fill(x + 12, G + 1, 160, x + 12, G + 3, 168, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        }
    }

    /** Fenced yards and stacks of containers under the expressway. */
    private void below() {
        for (int x = 76; x < 184; x++) {
            for (int z : new int[] {137, 157}) {
                if (x % 31 > 5) {
                    this.p.fill(x, G + 1, z, x, G + 2, z, x % 8 == 0 ? Blocks.POLISHED_DEEPSLATE_WALL : Blocks.IRON_BARS);
                }
            }
        }
        int[][] boxes = {{94, 140, 0}, {94, 144, 1}, {104, 149, 2}, {126, 140, 3}, {126, 144, 0}, {136, 150, 1}, {158, 141, 2}, {158, 145, 3}};
        for (int[] b : boxes) {
            Block paint = Pen.pick(b[2], Blocks.RED_TERRACOTTA, Blocks.BLUE_TERRACOTTA, Blocks.GREEN_TERRACOTTA, Blocks.ORANGE_TERRACOTTA);
            Block rib = Pen.pick(b[2], Blocks.RED_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.GREEN_CONCRETE, Blocks.ORANGE_CONCRETE);
            for (int i = 0; i < 9; i++) {
                this.p.fill(b[0] + i, G + 1, b[1], b[0] + i, G + 3, b[1] + 2, i % 2 == 0 ? paint : rib);
            }
        }
    }
}
