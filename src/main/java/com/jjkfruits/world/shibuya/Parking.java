package com.jjkfruits.world.shibuya;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;

/** An open car park: four decks on pillars, a ramp of slabs from deck to deck, parked cars for cover. */
final class Parking {
    private static final int DECKS = 4;
    private static final int HEIGHT = 5;

    private Parking() {
    }

    static void draw(Pen p, int x0, int z0, int x1, int z1) {
        for (int d = 0; d <= DECKS; d++) {
            int y = Pen.STREET + d * HEIGHT;
            for (int z = z0; z <= z1; z++) {
                for (int x = x0; x <= x1; x++) {
                    boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                    p.set(x, y, z, rim ? Blocks.LIGHT_GRAY_CONCRETE : paint(x, z, x0, z0) ? Blocks.WHITE_CONCRETE : Blocks.CYAN_TERRACOTTA);
                    if (rim && d > 0) {
                        p.set(x, y + 1, z, (x + z) % 2 == 0 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.SMOOTH_STONE);
                    }
                    boolean pillar = (x == x0 || x == x1 || x == x0 + 16) && (z - z0) % 12 == 0 || (z == z0 || z == z1) && (x - x0) % 8 == 0;
                    if (d < DECKS && pillar) {
                        p.fill(x, y + 1, z, x, y + HEIGHT - 1, z, Blocks.LIGHT_GRAY_CONCRETE);
                    }
                }
            }
        }
        for (int d = 0; d < DECKS; d++) {
            int y = Pen.STREET + d * HEIGHT;
            for (int z = z0 + 4; z < z1; z += 6) {
                for (int x = x0 + 5; x < x1; x += 11) {
                    p.set(x, y + HEIGHT, z, d == DECKS - 1 ? Blocks.OCHRE_FROGLIGHT : Blocks.SEA_LANTERN);
                }
            }
        }
        // ramps go up along the back wall, changing direction on every deck
        for (int d = 0; d < DECKS; d++) {
            int y = Pen.STREET + d * HEIGHT;
            boolean south = d % 2 == 0;
            int lane = x0 + 1 + (south ? 0 : 4);
            for (int i = 0; i < HEIGHT * 2; i++) {
                int z = south ? z0 + 12 + i : z0 + 21 - i;
                for (int x = lane; x < lane + 4; x++) {
                    int sy = y + 1 + i / 2;
                    p.air(x, sy, z, x, y + HEIGHT + (i > HEIGHT * 2 - 3 ? 0 : 1), z);
                    if (i / 2 > 0) {
                        p.fill(x, y + 1, z, x, sy - 1, z, Blocks.LIGHT_GRAY_CONCRETE);
                    }
                    p.set(x, sy, z, i % 2 == 0 ? Blocks.SMOOTH_STONE_SLAB : Blocks.SMOOTH_STONE);
                }
                if (i < 7) {
                    p.set(south ? lane + 4 : lane - 1, y + HEIGHT + 1, z, Blocks.IRON_BARS);
                }
            }
        }
        for (int d = 0; d <= DECKS; d++) {
            int y = Pen.STREET + 1 + d * HEIGHT;
            for (int i = 0; i < 5; i++) {
                int h = Pen.hash(d, i, 21);
                if (h % 3 != 0) {
                    Kit.car(p, x1 - 1, y, z0 + 3 + i * 6, Direction.WEST, h / 3);
                }
                if (h % 5 > 1) {
                    Kit.car(p, x0 + 15, y, z0 + 3 + i * 6, Direction.EAST, h / 7);
                }
            }
        }
        // ways in, and a sign on the street corner
        p.air(x1, Pen.STREET + 1, z0 + 32, x1, Pen.STREET + 3, z0 + 35);
        p.air(x0 + 9, Pen.STREET + 1, z0, x0 + 14, Pen.STREET + 3, z0);
        p.air(x0 + 9, Pen.STREET + 1, z1, x0 + 14, Pen.STREET + 3, z1);
        Signs.board(p, x1 + 1, Pen.STREET + 5, z0 + 26, Direction.SOUTH, 7, 7, 412);
    }

    private static boolean paint(int x, int z, int x0, int z0) {
        boolean stall = x > x0 + 13 && x < x0 + 22 || x > x0 + 24;
        return stall && (z - z0) % 6 == 1 && z - z0 < 34;
    }
}
