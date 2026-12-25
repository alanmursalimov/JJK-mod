package com.jjkfruits.world.shibuya;

import com.jjkfruits.world.Canvas;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Where the five streets run, the ground under them and the paint on them. The slopes are 1:2 and 1:3, so the
 * facades along them step evenly.
 */
public final class Streets {
    static final int NORTH = 78;
    static final int SOUTH = 126;

    private Streets() {
    }

    /** Avenue to the north-east: first street cell from the west. */
    static int avenueWest(int z) {
        return 104 + Math.floorDiv(NORTH - z, 3);
    }

    /** First building cell east of the avenue. */
    static int avenueEast(int z) {
        return 128 + Math.max(0, Math.floorDiv(NORTH - z, 3));
    }

    /** Pedestrian lane to the north-west. */
    static int laneWest(int z) {
        return 72 - Math.floorDiv(NORTH - z, 2);
    }

    static int laneEast(int z) {
        return laneWest(z) + 10;
    }

    /** Road to the west: first street cell from the north. */
    static int westNorth(int x) {
        return 84 - Math.floorDiv(78 - x, 3);
    }

    static int westSouth(int x) {
        return westNorth(x) + 18;
    }

    /** Slope road to the south-west. */
    static int slopeWest(int z) {
        return 74 - Math.floorDiv(z - SOUTH, 2);
    }

    static int slopeEast(int z) {
        return slopeWest(z) + 24;
    }

    static boolean lane(int x, int z) {
        return z < NORTH && x >= laneWest(z) && x < laneEast(z);
    }

    static boolean road(int x, int z) {
        boolean avenue = z < 88 && x >= avenueWest(z) + 5 && x < 123 + Math.floorDiv(NORTH - z, 3);
        boolean west = x < 90 && z >= westNorth(x) + 4 && z < westSouth(x) - 4;
        boolean slope = z > 112 && x >= slopeWest(z) + 5 && x < slopeEast(z) - 5;
        boolean east = x > 116 && z >= 92 && z <= 106;
        // the crossing itself, corners cut
        boolean middle = x >= 84 && x <= 122 && z >= 84 && z <= 116 && x + z >= 173 && x - z <= 33 && x + z <= 226 && z - x <= 28;
        return avenue || west || slope || east || middle;
    }

    /** Pavement beside a road (not the plaza, lane or alleys). */
    static boolean walk(int x, int z) {
        boolean avenue = z < NORTH + 1 && x >= avenueWest(z) && x < avenueEast(z);
        boolean west = x < 80 && z >= westNorth(x) && z < westSouth(x);
        boolean slope = z >= SOUTH - 2 && x >= slopeWest(z) && x < slopeEast(z);
        boolean east = x >= 128 && z >= 87 && z <= 111;
        boolean middle = x >= 72 && x <= 128 && z >= NORTH && z < SOUTH;
        return (avenue || west || slope || east || middle) && !road(x, z);
    }

    static boolean plaza(int x, int z) {
        return x >= 104 && x <= 159 && z >= 112 && z <= 149;
    }

    static void draw(Pen p) {
        Canvas c = p.c;
        for (int z = 0; z < c.sz; z++) {
            for (int x = 0; x < c.sx; x++) {
                for (int y = 0; y < Pen.STREET; y++) {
                    p.set(x, y, z, soil(x, y, z));
                }
                p.set(x, Pen.STREET, z, surface(x, z));
                if (kerb(x, z)) {
                    p.set(x, Pen.STREET + 1, z, Blocks.SMOOTH_STONE_SLAB);
                }
            }
        }
        pipes(p);
    }

    public static Block soil(int x, int y, int z) {
        int h = Pen.hash(x, y, z) % 100;
        int patch = Pen.hash(x >> 2, y >> 1, z >> 2) % 10;
        if (y == 0) {
            return Blocks.BEDROCK;
        }
        if (y < 7 + patch % 3) {
            return h < 12 ? Blocks.COBBLED_DEEPSLATE : h < 20 ? Blocks.TUFF : Blocks.DEEPSLATE;
        }
        if (y < 13 + patch % 3) {
            return patch < 3 ? Blocks.CLAY : h < 15 ? Blocks.ANDESITE : Blocks.STONE;
        }
        if (y == Pen.STREET - 1) {
            return h < 25 ? Blocks.ANDESITE : Blocks.SMOOTH_STONE;
        }
        if (y == Pen.STREET - 2) {
            return h < 30 ? Blocks.COBBLESTONE : Blocks.TUFF;
        }
        return patch < 2 ? Blocks.COARSE_DIRT : h < 8 ? Blocks.COBBLESTONE : h < 14 ? Blocks.ROOTED_DIRT : Blocks.DIRT;
    }

    private static Block surface(int x, int z) {
        int h = Pen.hash(x, 7, z) % 100;
        if (road(x, z)) {
            if (paint(x, z)) {
                return h < 8 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.WHITE_CONCRETE;
            }
            int patch = Pen.hash(x / 7, 3, z / 5) % 9;
            return h < 3 ? Blocks.CYAN_TERRACOTTA : patch == 0 ? Blocks.CYAN_TERRACOTTA : Blocks.GRAY_CONCRETE;
        }
        if (walk(x, z)) {
            if (roadNear(x, z, 1)) {
                return Blocks.POLISHED_DIORITE;
            }
            if (roadNear(x, z, 2) && crossingNear(x, z)) {
                return Blocks.YELLOW_TERRACOTTA;
            }
            return (x + z) % 4 == 0 ? Blocks.ANDESITE : h < 20 ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE;
        }
        if (plaza(x, z)) {
            int dx = x - 121;
            int dz = z - 128;
            int ring = (int) Math.sqrt(dx * dx + dz * dz);
            if (ring < 26 && ring % 6 == 5) {
                return Blocks.POLISHED_DEEPSLATE;
            }
            return x % 8 == 0 || z % 8 == 0 ? Blocks.POLISHED_GRANITE : ring < 26 ? Blocks.SMOOTH_STONE : h < 30 ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE;
        }
        if (lane(x, z)) {
            int across = x - laneWest(z);
            if (across == 0 || across == 9) {
                return Blocks.POLISHED_BLACKSTONE;
            }
            return Math.floorMod(across + z, 6) == 0 || Math.floorMod(across - z, 6) == 0 ? Blocks.BRICKS : h < 30 ? Blocks.GRANITE : Blocks.POLISHED_GRANITE;
        }
        return h < 12 ? Blocks.CRACKED_STONE_BRICKS : h < 22 ? Blocks.COBBLESTONE : h < 45 ? Blocks.TUFF : Blocks.STONE_BRICKS;
    }

    static boolean roadNear(int x, int z, int d) {
        for (int i = -d; i <= d; i++) {
            for (int j = -d; j <= d; j++) {
                if (road(x + i, z + j)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean kerb(int x, int z) {
        return (walk(x, z) || plaza(x, z) && !road(x, z)) && roadNear(x, z, 1) && !crossingNear(x, z);
    }

    /** Close to the end of a zebra crossing: the kerb is lowered there. */
    static boolean crossingNear(int x, int z) {
        for (int i = -3; i <= 3; i++) {
            if (road(x + i, z) && zebra(x + i, z) || road(x, z + i) && zebra(x, z + i)) {
                return true;
            }
        }
        return false;
    }

    /** On one of the crossing bands: five across the streets, two diagonal, one short cut to the plaza. */
    static boolean zebra(int x, int z) {
        boolean avenue = z >= 80 && z <= 85 && x > 100 && x < 124;
        boolean west = x >= 79 && x <= 84 && z > 84 && z < 104;
        boolean slope = z >= 116 && z <= 121 && x > 76 && x < 100;
        boolean east = x >= 122 && x <= 127 && z > 90 && z < 108;
        return avenue || west || slope || east || diagonal(x, z) != 0;
    }

    /** 1: north-west to south-east, 2: north-east to south-west. */
    private static int diagonal(int x, int z) {
        if (x < 85 || x > 121 || z < 86 || z > 115) {
            return 0;
        }
        double t = z - 101 - (x - 103) * 0.72;
        double s = z - 101 + (x - 103) * 0.72;
        return Math.abs(t) < 4.2 ? 1 : Math.abs(s) < 4.2 ? 2 : 0;
    }

    private static boolean paint(int x, int z) {
        if (z >= 80 && z <= 85 && x > 100 && x < 124) {
            return Math.floorMod(x, 4) < 2;
        }
        if (x >= 79 && x <= 84 && z > 84 && z < 104 || x >= 122 && x <= 127 && z > 90 && z < 108) {
            return Math.floorMod(z, 4) < 2;
        }
        if (z >= 116 && z <= 121 && x > 76 && x < 100) {
            return Math.floorMod(x, 4) < 2;
        }
        if (diagonal(x, z) != 0) {
            return Math.floorMod(x, 4) < 2;
        }
        // stop lines, then lane lines
        if (z == 77 && x > 114 || x == 76 && z < 94 || x == 130 && z > 99 || z == 124 && x > 85) {
            return true;
        }
        if (z < 75) {
            int mid = 114 + Math.floorDiv(NORTH - z, 3);
            return x == mid || (x == mid - 4 || x == mid + 4) && Math.floorMod(z, 7) < 3;
        }
        if (x < 74 && z < 112) {
            return z == westNorth(x) + 9 && Math.floorMod(x, 7) < 4;
        }
        if (z > 126) {
            int mid = slopeWest(z) + 12;
            return x == mid || x == mid - 4 && Math.floorMod(z, 7) < 3 || x == mid + 4 && Math.floorMod(z, 7) < 3;
        }
        if (x > 132) {
            return z == 99 || (z == 95 || z == 103) && Math.floorMod(x, 7) < 3;
        }
        return false;
    }

    /** Pipes and a brick drain under the roads, seen when the ground is torn open. */
    private static void pipes(Pen p) {
        for (int z = 4; z < 204; z++) {
            for (int x = 4; x < 204; x++) {
                boolean avenue = z < 90 && x - avenueWest(z) == 9;
                boolean west = x < 90 && z - westNorth(x) == 7;
                boolean slope = z > 112 && x - slopeWest(z) == 14;
                boolean east = x > 116 && z == 97;
                if (avenue || west || slope || east) {
                    p.fill(x, 20, z, x + 1, 21, z + 1, Blocks.WAXED_WEATHERED_CUT_COPPER);
                }
                boolean cable = z < 90 && x - avenueWest(z) == 15 || x < 90 && z - westNorth(x) == 12 || z > 112 && x - slopeWest(z) == 9 || x > 116 && z == 102;
                if (cable) {
                    p.set(x, 22, z, Blocks.YELLOW_TERRACOTTA);
                    p.set(x, 19, z, Blocks.IRON_BLOCK);
                }
            }
        }
    }
}
