package com.jjkfruits.world.shinjuku;

import com.jjkfruits.world.campus.Noise;
import com.jjkfruits.world.shibuya.Kit;
import com.jjkfruits.world.shibuya.Pen;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The old garden in the south-west: a round lawn, a pond with a red bridge behind it, big trees all around. */
final class Park {
    static final int CX = 50;
    static final int CZ = 168;
    private static final int G = Pen.STREET;
    private static final int X0 = 6;
    private static final int X1 = 90;
    private static final int Z0 = 134;
    private static final int Z1 = 217;

    private final Pen p;

    Park(Pen p) {
        this.p = p;
    }

    private static double pond(int x, int z) {
        return Math.pow((x - 48) / 27.0, 2) + Math.pow((z - 200) / 9.5, 2) + (Noise.at(x, z, 6, 71) - 0.5) * 0.45;
    }

    private static boolean path(int x, int z) {
        double r = Math.hypot(x - CX, z - CZ);
        boolean ring = r > 18.6 && r < 21.4;
        boolean toCrossing = r >= 20 && x > CX && z < CZ && Math.abs((x - CX) + (z - CZ) * 1.15) < 2.6;
        boolean toAvenue = r >= 20 && x > CX && Math.abs(z - CZ) < 2;
        boolean toBridge = r >= 20 && z > CZ && Math.abs(x - 48) < 2;
        return ring || toCrossing || toAvenue || toBridge;
    }

    void draw() {
        for (int x = X0; x <= X1; x++) {
            for (int z = Z0; z <= Z1; z++) {
                double n = Noise.at(x, z, 6, 72);
                double d = pond(x, z);
                double r = Math.hypot(x - CX, z - CZ);
                if (d < 1) {
                    int bed = d < 0.55 ? G - 3 : G - 2;
                    this.p.set(x, bed, z, n > 0.6 ? Blocks.CLAY : Blocks.MUD);
                    this.p.fill(x, bed + 1, z, x, G, z, Blocks.WATER); // as high as the bank, so that swimmers get out
                    int h = Pen.hash(x, 73, z) % 60;
                    if (h == 0 || h < 7 && d > 0.75) {
                        this.p.set(x, G + 1, z, Blocks.LILY_PAD);
                    } else if (h == 9) {
                        this.p.set(x, bed, z, Blocks.PEARLESCENT_FROGLIGHT);
                    }
                    continue;
                }
                if (d < 1.22) {
                    this.p.set(x, G, z, Pen.hash(x, 74, z) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE);
                    continue;
                }
                boolean rim = x == X1 || z == Z0;
                Block b = rim ? Blocks.STONE_BRICKS : path(x, z) ? Pen.hash(x, 75, z) % 4 == 0 ? Blocks.TUFF : Blocks.PACKED_MUD
                    : r < 18 ? n > 0.8 ? Blocks.COARSE_DIRT : (x + 2 * z) % 9 < 4 ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK : n > 0.6 ? Blocks.PODZOL : Blocks.GRASS_BLOCK;
                this.p.set(x, G, z, b);
            }
        }
        fence();
        bridge();
        arbour();
        plants();
    }

    private void fence() {
        for (int x = X0; x <= X1; x++) {
            post(x, Z0, x > 66 && x < 82);
        }
        for (int z = Z0; z <= Z1; z++) {
            post(X1, z, Math.abs(z - CZ) < 4);
        }
        for (int[] g : new int[][] {{66, Z0}, {82, Z0}, {X1, CZ - 4}, {X1, CZ + 4}}) {
            this.p.fill(g[0], G + 1, g[1], g[0], G + 4, g[1], Blocks.STONE_BRICKS);
            this.p.set(g[0], G + 5, g[1], Blocks.OCHRE_FROGLIGHT);
        }
    }

    private void post(int x, int z, boolean gate) {
        if (!gate) {
            this.p.set(x, G + 1, z, Blocks.STONE_BRICKS);
            this.p.set(x, G + 2, z, (x + z) % 5 == 0 ? Blocks.STONE_BRICK_WALL : Blocks.IRON_BARS);
        }
    }

    /** A steep little bridge over the pond. */
    private void bridge() {
        for (int z = 188; z <= 212; z++) {
            int d = Math.abs(z - 200);
            int y = G + (d > 11 ? 0 : d > 10 ? 1 : d > 8 ? 2 : d > 5 ? 3 : 4);
            int before = Math.abs(z - 200) + 1;
            int next = G + (before > 11 ? 0 : before > 10 ? 1 : before > 8 ? 2 : before > 5 ? 3 : 4);
            for (int x = 46; x <= 50; x++) {
                boolean rail = x == 46 || x == 50;
                this.p.set(x, y, z, next < y ? rail ? Blocks.MANGROVE_PLANKS.defaultBlockState() : Pen.stair(Blocks.MANGROVE_STAIRS, z < 200 ? Direction.SOUTH : Direction.NORTH) : Blocks.MANGROVE_PLANKS.defaultBlockState());
                if (rail && d < 12) {
                    this.p.set(x, y + 1, z, Blocks.MANGROVE_FENCE);
                    if (d % 5 == 0) {
                        this.p.set(x, y + 2, z, d % 10 == 0 ? Blocks.LANTERN : Blocks.MANGROVE_FENCE);
                    }
                }
            }
        }
    }

    /** A pavilion with benches at the water. */
    private void arbour() {
        int cx = 78;
        int cz = 188;
        for (int i = -4; i <= 4; i++) {
            for (int j = -4; j <= 4; j++) {
                this.p.set(cx + i, G, cz + j, Blocks.SPRUCE_PLANKS);
                int d = Math.max(Math.abs(i), Math.abs(j));
                if (Math.abs(i) == 3 && Math.abs(j) == 3) {
                    this.p.fill(cx + i, G + 1, cz + j, cx + i, G + 4, cz + j, Blocks.DARK_OAK_LOG);
                } else if (d == 3 && j == 3) {
                    this.p.set(cx + i, G + 1, cz + j, Pen.stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH));
                }
                this.p.set(cx + i, G + 9 - d, cz + j, d == 0 ? Blocks.DARK_OAK_PLANKS.defaultBlockState()
                    : Pen.stair(Blocks.DARK_OAK_STAIRS, Math.abs(i) > Math.abs(j) ? i < 0 ? Direction.EAST : Direction.WEST : j < 0 ? Direction.SOUTH : Direction.NORTH));
            }
        }
        this.p.set(cx, G + 8, cz, Pen.hanging(Blocks.LANTERN));
    }

    private void plants() {
        for (int i = 0; i < 900; i++) {
            int h = Pen.hash(i, 81, 0);
            int x = X0 + 5 + h % (X1 - X0 - 8);
            int z = Z0 + 4 + h / 97 % (Z1 - Z0 - 8);
            if (Math.hypot(x - CX, z - CZ) < 23.5 || pond(x, z) < 1.35 || Math.hypot(x - 78, z - 188) < 8 || !free(x, z)) {
                continue;
            }
            boolean cherry = h / 7 % 4 == 0;
            Kit.crown(this.p, x, G + 1, z, cherry ? Blocks.CHERRY_LOG : Blocks.OAK_LOG, cherry ? Blocks.CHERRY_LEAVES : Blocks.OAK_LEAVES, 6 + h / 11 % 5);
        }
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5 + 0.2;
            int x = CX + (int) Math.round(22.5 * Math.cos(a));
            int z = CZ + (int) Math.round(22.5 * Math.sin(a));
            if (!path(x, z) && pond(x, z) > 1.2) {
                Kit.lamp(this.p, x, z, Math.abs(x - CX) > Math.abs(z - CZ) ? x > CX ? Direction.WEST : Direction.EAST : z > CZ ? Direction.NORTH : Direction.SOUTH);
            }
        }
        for (int x = X0; x < X1; x++) {
            for (int z = Z0 + 1; z <= Z1; z++) {
                Block b = this.p.c.get(x, G, z).getBlock();
                if ((b == Blocks.GRASS_BLOCK || b == Blocks.PODZOL || b == Blocks.MOSS_BLOCK) && this.p.isAir(x, G + 1, z)) {
                    int h = Pen.hash(x, 82, z) % 100;
                    boolean lawn = Math.hypot(x - CX, z - CZ) < 18;
                    if (h < (lawn ? 7 : 26)) {
                        this.p.set(x, G + 1, z, h < 4 ? Blocks.PINK_PETALS : h < 18 ? Blocks.SHORT_GRASS : h < 22 ? Blocks.FERN : h < 24 ? Blocks.AZALEA : Blocks.LEAF_LITTER);
                    }
                }
            }
        }
    }

    /** No trunk, wall or path close by. */
    private boolean free(int x, int z) {
        for (int i = -4; i <= 4; i++) {
            for (int j = -4; j <= 4; j++) {
                if (!this.p.isAir(x + i, G + 1, z + j) || Math.abs(i) < 2 && Math.abs(j) < 2 && path(x + i, z + j)) {
                    return false;
                }
            }
        }
        return true;
    }
}
