package com.jjkfruits.world.shinjuku;

import java.util.Map;

import com.jjkfruits.world.Blueprint;
import com.jjkfruits.world.Canvas;
import com.jjkfruits.world.campus.Joiner;
import com.jjkfruits.world.campus.Noise;
import com.jjkfruits.world.shibuya.Kit;
import com.jjkfruits.world.shibuya.Pen;
import com.jjkfruits.world.shibuya.ShibuyaBlueprint;
import com.jjkfruits.world.shibuya.Streets;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Shinjuku in ruins: two avenues of 41 blocks meet between towers that were cut, bitten and pushed over. */
public final class ShinjukuBlueprint implements Blueprint {
    static final int SIZE = 224;
    static final int G = Pen.STREET;
    /** The middle of the crossing, in both directions. */
    static final int C = 112;
    /** Half the width of an avenue. */
    static final int HALF = 20;

    @Override
    public Canvas draw() {
        Canvas c = new Canvas(SIZE, 144, SIZE);
        Pen p = new Pen(c);
        ground(p);
        Towers towers = new Towers(p);
        towers.draw();
        new Theatre(p).draw();
        new Park(p).draw();
        new Ruin(p).draw();
        furniture(p);
        glow(p);
        ShibuyaBlueprint.veil(p);
        Joiner.join(c);
        return c;
    }

    @Override
    public Vec3 arrival() {
        return new Vec3(C + 0.5, G + 1, 158.5);
    }

    @Override
    public float arrivalYaw() {
        return 180;
    }

    @Override
    public Map<String, Vec3> spots() {
        return Map.of(
            "avenue", new Vec3(C + 0.5, G + 1, C + 0.5),
            "roof", new Vec3(Towers.ROOF_X + 0.5, Towers.ROOF + 1, Towers.ROOF_Z + 0.5),
            "park", new Vec3(Park.CX + 0.5, G + 1, Park.CZ + 0.5),
            "theatre", new Vec3(Theatre.CX + 0.5, G + 1, Theatre.CZ + 0.5));
    }

    /** On one of the two avenues, pavements included. */
    static boolean avenue(int x, int z) {
        return Math.abs(x - C) <= HALF || Math.abs(z - C) <= HALF;
    }

    static boolean road(int x, int z) {
        int dx = Math.abs(x - C);
        int dz = Math.abs(z - C);
        return dx <= HALF - 5 || dz <= HALF - 5 || dx <= HALF && dz <= HALF && dx + dz <= 35;
    }

    private static void ground(Pen p) {
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                for (int y = 0; y < G; y++) {
                    p.set(x, y, z, Streets.soil(x, y, z));
                }
                p.set(x, G, z, surface(x, z));
                boolean kerb = avenue(x, z) && !road(x, z) && (road(x + 1, z) || road(x - 1, z) || road(x, z + 1) || road(x, z - 1));
                if (kerb && Math.max(Math.abs(x - C), Math.abs(z - C)) > 34) {
                    p.set(x, G + 1, z, Blocks.SMOOTH_STONE_SLAB);
                }
            }
        }
        // pipes and cables under both avenues: the craters lay them open
        for (int i = 4; i < SIZE - 4; i++) {
            p.fill(C - 9, G - 4, i, C - 8, G - 3, i, Blocks.WAXED_WEATHERED_CUT_COPPER);
            p.set(C + 6, G - 2, i, Blocks.YELLOW_TERRACOTTA);
            p.fill(i, G - 6, C - 9, i, G - 5, C - 8, Blocks.WAXED_EXPOSED_CUT_COPPER);
            p.set(i, G - 2, C + 7, Blocks.RED_TERRACOTTA);
            p.fill(C - 2, 8, i, C + 2, 12, i, Blocks.STONE_BRICKS); // the underground runs below
            p.air(C - 1, 9, i, C + 1, 11, i);
        }
    }

    private static Block surface(int x, int z) {
        int h = Pen.hash(x, 7, z) % 100;
        int dx = x - C;
        int dz = z - C;
        double r = Math.hypot(dx, dz);
        if (road(x, z)) {
            // cracks run out from the middle, where something hit the ground
            double a = Math.atan2(dz, dx);
            double crack = Math.sin(a * 6.5 + Noise.at(x, z, 6, 61) * 5);
            if (r > 3 && r < 46 && Math.abs(crack) < 1.3 / r) {
                return Blocks.BLACK_CONCRETE;
            }
            if (r < 6 + Noise.at(x, z, 2, 62) * 3) {
                return h < 45 ? Blocks.BLACKSTONE : h < 75 ? Blocks.BLACK_CONCRETE : Blocks.GRAY_CONCRETE;
            }
            if (paint(dx, dz) && h > 14) {
                return h < 22 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.WHITE_CONCRETE;
            }
            return h < 4 || Pen.hash(x / 6, 3, z / 5) % 8 == 0 ? Blocks.CYAN_TERRACOTTA : h < 6 ? Blocks.BLACK_CONCRETE : Blocks.GRAY_CONCRETE;
        }
        if (avenue(x, z)) {
            return h < 6 ? Blocks.CRACKED_STONE_BRICKS : x % 5 == 0 || z % 5 == 0 ? Blocks.ANDESITE : Blocks.POLISHED_ANDESITE;
        }
        return h < 14 ? Blocks.CRACKED_STONE_BRICKS : h < 40 ? Blocks.TUFF : Blocks.STONE_BRICKS;
    }

    private static boolean paint(int dx, int dz) {
        int a = Math.abs(dx) <= HALF - 5 ? Math.abs(dz) : Math.abs(dx);
        int b = Math.abs(dx) <= HALF - 5 ? dx : dz;
        if (Math.abs(dx) <= HALF - 5 && Math.abs(dz) <= HALF - 5) {
            return false;
        }
        if (a >= HALF + 2 && a <= HALF + 7) {
            return Math.floorMod(b, 4) < 2; // zebra crossings
        }
        if (a == HALF + 10) {
            return b > 0;
        }
        return a > HALF + 10 && (b == 0 || Math.abs(b) % 5 == 0 && a % 8 < 4);
    }

    private static void furniture(Pen p) {
        for (int i = 36; i < 100; i += 16) {
            for (int side = -1; side <= 1; side += 2) {
                Direction in = side < 0 ? Direction.EAST : Direction.WEST;
                Kit.lamp(p, C + side * 17, C + i, in);
                Kit.lamp(p, C + side * 17, C - i, in);
                Kit.lamp(p, C - i, C + side * 17, side < 0 ? Direction.SOUTH : Direction.NORTH);
                Kit.lamp(p, C + i, C + side * 17, side < 0 ? Direction.SOUTH : Direction.NORTH);
                Kit.tree(p, C + side * 18, C + i + 8, Blocks.OAK_LOG, Blocks.OAK_LEAVES, 5);
                Kit.tree(p, C + side * 18, C - i - 8, Blocks.OAK_LOG, Blocks.OAK_LEAVES, 5);
                Kit.tree(p, C + i + 8, C + side * 18, Blocks.OAK_LOG, Blocks.OAK_LEAVES, 5);
            }
        }
        Kit.trafficLight(p, C - 19, C + 30, Direction.EAST, false);
        Kit.trafficLight(p, C + 19, C - 30, Direction.WEST, false);
        Kit.trafficLight(p, C + 30, C + 19, Direction.NORTH, true);
        // what the drivers left behind
        int[][] cars = {{100, 150, 0, 1}, {118, 172, 2, 0}, {97, 180, 0, 5}, {122, 74, 2, 2}, {98, 66, 0, 1}, {150, 104, 1, 3}, {160, 120, 3, 1}, {70, 118, 1, 0}, {58, 103, 3, 4}, {205, 118, 1, 5}};
        for (int[] car : cars) {
            if (p.isAir(car[0], G + 1, car[1]) && !p.isAir(car[0], G, car[1])) {
                Kit.car(p, car[0], G + 1, car[1], Direction.from2DDataValue(car[2]), car[3]);
            }
        }
        Kit.bus(p, 128, 190, Direction.NORTH, Blocks.GREEN_CONCRETE, Blocks.WHITE_CONCRETE);
        Kit.barrier(p, C - HALF, 208, true, 41);
        Kit.barrier(p, C - HALF, 9, true, 41);
        Kit.barrier(p, 9, C - HALF, false, 41);
        Kit.barrier(p, 214, C - HALF, false, 41);
    }

    /** Few lamps still burn; a dull light hangs in the dust. */
    private static void glow(Pen p) {
        for (int z = 6; z < SIZE - 4; z += 6) {
            for (int x = 6; x < SIZE - 4; x += 6) {
                if (p.built(x, z)) {
                    continue;
                }
                p.add(x, G + 5, z, Pen.glow(avenue(x, z) ? 13 : 10));
                for (int y = 40; y < 110 && avenue(x, z); y += 12) {
                    p.add(x, y, z, Pen.glow(12 - y / 16));
                }
            }
        }
        p.c.glow(C, G + 1, C, 27, 14);
        p.c.glow(Park.CX, G + 1, Park.CZ, 18, 14);
        p.c.glow(Theatre.CX, G + 1, Theatre.CZ, 14, 14);
        p.c.glow(Towers.ROOF_X, Towers.ROOF + 1, Towers.ROOF_Z, 15, 14);
    }
}
