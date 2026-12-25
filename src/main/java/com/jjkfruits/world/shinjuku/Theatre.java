package com.jjkfruits.world.shinjuku;

import com.jjkfruits.world.shibuya.Kit;
import com.jjkfruits.world.shibuya.Pen;
import com.jjkfruits.world.shibuya.Signs;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;

/**
 * An old playhouse: a hall of 28 x 30 without its seats, a stage in the north, two galleries on the other sides, the
 * lobby below the southern ones.
 */
final class Theatre {
    static final int CX = 155;
    static final int CZ = 171;
    private static final int G = Pen.STREET;
    private static final int X0 = CX - 14;
    private static final int X1 = X0 + 27;
    private static final int Z0 = CZ - 15;
    private static final int Z1 = Z0 + 29;
    private static final int TOP = G + 12;
    private static final int STAGE = 9;
    private static final int LOBBY = 7;

    private final Pen p;

    Theatre(Pen p) {
        this.p = p;
    }

    void draw() {
        int wx0 = X0 - 4;
        int wx1 = X1 + 4;
        int wz0 = Z0 - STAGE - 1;
        int wz1 = Z1 + LOBBY + 1;
        for (int x = wx0; x <= wx1; x++) {
            for (int z = wz0; z <= wz1; z++) {
                boolean outer = x == wx0 || x == wx1 || z == wz0 || z == wz1;
                this.p.set(x, G, z, outer ? Blocks.POLISHED_BLACKSTONE : floor(x, z));
                for (int y = G + 1; y <= TOP + 2; y++) {
                    this.p.set(x, y, z, outer ? facade(x, y, z) : y >= TOP ? Blocks.DARK_OAK_PLANKS : Blocks.AIR);
                }
                this.p.set(x, TOP + 3, z, outer ? Blocks.RED_NETHER_BRICKS : Blocks.CYAN_TERRACOTTA);
                if (outer) {
                    this.p.set(x, TOP + 4, z, Blocks.POLISHED_BLACKSTONE_SLAB);
                }
            }
        }
        ceiling();
        stage();
        galleries();
        lobby(wx0, wz1);
        front(wx0);
        for (int z = Z0 + 3; z < Z1; z += 5) {
            for (int x : new int[] {X0 - 3, X1 + 3}) {
                this.p.set(x, G + 3, z, Pen.glow(12)); // it would be pitch dark below the galleries
            }
        }
        // seats, torn out and thrown below the galleries
        for (int i = 0; i < 9; i++) {
            int side = i % 2 == 0 ? X0 - 2 : X1 + 2;
            this.p.set(side, G + 1, Z0 + 4 + i * 3, Pen.stair(Blocks.MANGROVE_STAIRS, Pen.pick(i, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)));
        }
    }

    private static Block facade(int x, int y, int z) {
        int u = x + z;
        return y == G + 5 || y == TOP ? Blocks.SMOOTH_SANDSTONE : u % 6 == 0 ? Blocks.RED_NETHER_BRICKS : y > G + 6 && y < TOP - 1 && u % 6 > 1 && u % 6 < 5
            ? Pen.hash(u / 6, 7, 1) % 3 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.ORANGE_STAINED_GLASS : Blocks.BRICKS;
    }

    private static Block floor(int x, int z) {
        if (z > Z1) {
            return (x + z) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.POLISHED_DIORITE;
        }
        if (Math.abs(x - CX) <= 1) {
            return Blocks.RED_TERRACOTTA; // the aisle
        }
        // darker stripes where the rows of seats were screwed down
        return z % 3 == 0 && Math.abs(x - CX) > 2 && Math.abs(x - CX) < 12 ? Blocks.DARK_OAK_PLANKS : Pen.hash(x / 3, 2, z) % 9 == 0 ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.SPRUCE_PLANKS;
    }

    private void ceiling() {
        for (int x = X0; x <= X1; x++) {
            for (int z = Z0; z <= Z1; z++) {
                double r = Math.hypot(x - X0 - 13.5, z - CZ + 0.5);
                Block b = Math.abs(r - 11) < 0.6 || Math.abs(r - 6) < 0.6 ? Blocks.GOLD_BLOCK : r < 6 ? Blocks.BLUE_TERRACOTTA : (x - X0) % 7 == 0 || (z - Z0) % 7 == 0 ? Blocks.DARK_OAK_PLANKS : Blocks.RED_TERRACOTTA;
                this.p.set(x, TOP, z, b);
            }
        }
        // the chandelier hangs high enough for everybody
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                int d = Math.abs(i) + Math.abs(j);
                if (d <= 2) {
                    this.p.set(CX + i, TOP - 1, CZ + j, d == 2 ? Blocks.OCHRE_FROGLIGHT : Blocks.GOLD_BLOCK);
                }
            }
        }
        for (int x : new int[] {X0 + 4, X1 - 4}) {
            for (int z : new int[] {Z0 + 5, Z1 - 5}) {
                this.p.set(x, TOP, z, Blocks.PEARLESCENT_FROGLIGHT);
            }
        }
    }

    private void stage() {
        int z1 = Z0 - 1;
        int z0 = Z0 - STAGE;
        for (int x = X0 - 3; x <= X1 + 3; x++) {
            int dx = Math.abs(2 * x - X0 - X1) / 2;
            boolean open = dx <= 10;
            this.p.fill(x, G + 1, z0, x, G + 1, z1, Blocks.SPRUCE_PLANKS);
            if (!open) {
                this.p.fill(x, G + 1, z1, x, TOP - 1, z1, dx == 11 ? Blocks.GOLD_BLOCK : Blocks.RED_TERRACOTTA);
                continue;
            }
            // the stage may be entered over steps along its whole edge
            this.p.set(x, G + 1, z1, Pen.stair(Blocks.SPRUCE_STAIRS, Direction.NORTH));
            this.p.fill(x, TOP - 2, z1, x, TOP - 1, z1, Blocks.GOLD_BLOCK);
            int drop = dx > 8 ? 9 : dx > 6 ? 5 : 2 + (dx & 1);
            this.p.fill(x, TOP - 2 - drop, z1 - 1, x, TOP - 1, z1 - 1, (dx & 1) == 0 ? Blocks.RED_WOOL : Blocks.RED_CONCRETE);
            // a painted sea with a red sun
            for (int y = G + 2; y < TOP - 1; y++) {
                double sun = Math.hypot(x - CX + 4, y - G - 7);
                double wave = G + 4 + 1.3 * Math.sin(x * 0.7);
                this.p.set(x, y, z0, sun < 2.6 && y > wave ? Blocks.RED_CONCRETE : y > wave ? Blocks.YELLOW_TERRACOTTA : (x + y) % 3 == 0 ? Blocks.WHITE_TERRACOTTA : Blocks.BLUE_TERRACOTTA);
            }
        }
        for (int x = CX - 8; x <= CX + 8; x += 4) {
            this.p.set(x, TOP - 1, z1 - 3, Blocks.SEA_LANTERN);
        }
        this.p.fill(X0 - 2, G + 2, z0 + 2, X0 - 1, G + 3, z0 + 4, Blocks.STRIPPED_OAK_WOOD);
        this.p.fill(X1 + 1, G + 2, z0 + 1, X1 + 2, G + 5, z0 + 1, Blocks.GREEN_WOOL);
    }

    /** Two floors of boxes with golden rails around the hall. */
    private void galleries() {
        for (int f = 0; f < 2; f++) {
            int y = G + 4 + f * 4;
            for (int z = Z0; z <= Z1 + LOBBY; z++) {
                for (int side = -1; side <= 1; side += 2) {
                    int rail = side < 0 ? X0 - 1 : X1 + 1;
                    this.p.fill(rail, y, z, rail + side * 2, y, z, Blocks.DARK_OAK_PLANKS);
                    if (z <= Z1) {
                        this.p.set(rail, y + 1, z, z % 5 == 0 ? Blocks.GOLD_BLOCK : Blocks.MANGROVE_FENCE);
                        if (z % 5 == 0) {
                            this.p.fill(rail, y - 3, z, rail, y - 1, z, Blocks.STRIPPED_DARK_OAK_LOG);
                            this.p.set(rail + side * 2, y + 2, z, Blocks.OCHRE_FROGLIGHT);
                        }
                    }
                }
            }
            for (int x = X0; x <= X1; x++) {
                this.p.fill(x, y, Z1 + 1, x, y, Z1 + LOBBY, Blocks.DARK_OAK_PLANKS);
                this.p.set(x, y + 1, Z1 + 1, x % 5 == 0 ? Blocks.GOLD_BLOCK : Blocks.MANGROVE_FENCE);
                for (int row = 3; row <= 6; row += 2) {
                    if (x % 9 > 1) {
                        this.p.set(x, y + 1, Z1 + row, Pen.stair(Blocks.MANGROVE_STAIRS, Direction.SOUTH));
                    }
                }
            }
            for (int x = X0 + 4; x < X1; x += 6) {
                this.p.set(x, y, Z1 + 4, Blocks.PEARLESCENT_FROGLIGHT);
            }
            // steps from below, in the south-eastern corner
            int a = X1 - 7;
            for (int i = 0; i < 4; i++) {
                int x = f == 0 ? a + i : a + 3 - i;
                this.p.fill(x, G + 1 + f * 4 + i, Z1 + 6, x, G + 1 + f * 4 + i, Z1 + 7, Pen.stair(Blocks.DARK_OAK_STAIRS, f == 0 ? Direction.EAST : Direction.WEST));
                this.p.air(x, G + 2 + f * 4 + i, Z1 + 6, x, G + 5 + f * 4 + i, Z1 + 7);
            }
        }
    }

    private void lobby(int wx0, int wz1) {
        for (int x = X0 - 3; x <= X1 + 3; x++) {
            boolean open = Math.abs(x - CX) <= 3 || x >= X0 + 2 && x <= X0 + 5;
            if (!open && x < X1 - 8) {
                this.p.fill(x, G + 1, Z1 + 1, x, G + 3, Z1 + 1, x % 5 == 0 ? Blocks.GOLD_BLOCK : Blocks.RED_TERRACOTTA);
            }
        }
        this.p.fill(X0 - 2, G + 1, wz1 - 2, X0 + 3, G + 1, wz1 - 2, Blocks.DARK_OAK_PLANKS); // ticket counter
        this.p.set(X0 - 1, G + 2, wz1 - 2, Blocks.CANDLE);
        for (int i = 0; i < 2; i++) {
            this.p.air(CX + i, G + 1, wz1, CX + i, G + 3, wz1);
            this.p.door(CX + i, G + 1, wz1, Blocks.DARK_OAK_DOOR, Direction.NORTH, i == 0 ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT);
            this.p.set(CX + i, G + 3, wz1, Blocks.OCHRE_FROGLIGHT);
            this.p.air(wx0, G + 1, Z1 + 3 + i, wx0, G + 3, Z1 + 3 + i);
            this.p.air(CX + i, G + 1, wz1 + 1, CX + i, G + 3, wz1 + 2);
        }
        this.p.air(wx0, G + 1, Z1 + 5, wx0, G + 3, Z1 + 6);
    }

    /** The lit front on the avenue: a canopy, painted boards of the actors, lanterns, the name in big marks. */
    private void front(int wx0) {
        int x = wx0 - 1;
        this.p.fill(x - 3, G + 5, Z0 - 6, x, G + 5, Z1 + 6, Blocks.RED_NETHER_BRICKS);
        for (int z = Z0 - 6; z <= Z1 + 6; z++) {
            this.p.set(x - 3, G + 6, z, z % 2 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.GOLD_BLOCK);
            if (z % 4 == 0) {
                this.p.set(x - 2, G + 4, z, Pen.hanging(Blocks.LANTERN));
            }
        }
        for (int z = Z0 - 4; z < Z1; z += 6) {
            int k = Pen.hash(z, 5, 5);
            this.p.fill(x, G + 1, z, x, G + 3, z + 2, Pen.pick(k, Blocks.YELLOW_TERRACOTTA, Blocks.WHITE_TERRACOTTA, Blocks.LIGHT_BLUE_TERRACOTTA));
            this.p.set(x, G + 3, z + 1, Blocks.PINK_TERRACOTTA);
            this.p.fill(x, G + 1, z + 1, x, G + 2, z + 1, Pen.pick(k / 3, Blocks.RED_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.BLUE_CONCRETE));
        }
        Signs.board(this.p, x, G + 7, Z0 + 2, Direction.SOUTH, 26, 7, 77);
        for (int z : new int[] {Z0 - 6, Z1 + 6}) {
            this.p.fill(x - 3, G + 1, z, x - 3, G + 4, z, Blocks.RED_CONCRETE);
        }
        Kit.vending(this.p, x, G + 1, Z1 + 1, Direction.WEST, 3);
    }
}
