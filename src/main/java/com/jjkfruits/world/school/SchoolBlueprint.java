package com.jjkfruits.world.school;

import java.util.Map;

import com.jjkfruits.world.Blueprint;
import com.jjkfruits.world.Canvas;
import com.jjkfruits.world.campus.Joiner;
import com.jjkfruits.world.campus.Noise;
import com.jjkfruits.world.shibuya.Kit;
import com.jjkfruits.world.shibuya.Pen;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** A Japanese high school beside a dry river, shut in under a dome of night. */
public final class SchoolBlueprint implements Blueprint {
    static final int G = Pen.STREET;
    /** Middle of the sports field. */
    static final int CX = 118;
    static final int CZ = 74;
    private static final int SX = 192;
    private static final int SY = 96;
    private static final int SZ = 176;

    @Override
    public Canvas draw() {
        Canvas c = new Canvas(SX, SY, SZ);
        Pen p = new Pen(c);
        Riverside river = new Riverside(p);
        river.ground();
        lot(p);
        field(p);
        new SchoolHouse(p).draw();
        new Gym(p).draw();
        pool(p);
        greenery(p);
        street(p);
        river.draw();
        new Cellar(p).draw();
        glow(p);
        night(p);
        Joiner.join(c);
        return c;
    }

    @Override
    public Vec3 arrival() {
        return new Vec3(CX + 0.5, G + 1, 114.5); // just inside the gate
    }

    @Override
    public float arrivalYaw() {
        return 180;
    }

    @Override
    public Map<String, Vec3> spots() {
        return Map.of(
            "yard", new Vec3(CX + 0.5, G + 1, CZ + 0.5),
            "gym", new Vec3(Gym.CX + 0.5, G + 2, Gym.CZ + 0.5),
            "cellar", new Vec3(CX + 0.5, Cellar.FLOOR + 1, CZ + 0.5),
            "bridge", new Vec3(Riverside.CX + 0.5, Riverside.BED + 1, Riverside.CZ + 0.5));
    }

    /** Paving, lawns and beds inside the school fence. */
    private static void lot(Pen p) {
        for (int x = 76; x < 187; x++) {
            for (int z = 5; z <= 120; z++) {
                double n = Noise.at(x, z, 5, 3);
                boolean apron = z > 30 && z < 42 || z > 106 && Math.abs(x - CX) < 9 || x > 149 && z < 60;
                int h = Pen.hash(x, 5, z) % 100;
                Block b = apron ? (x % 4 == 0 && z % 4 == 0 ? Blocks.POLISHED_ANDESITE : h < 10 ? Blocks.CRACKED_STONE_BRICKS : Blocks.SMOOTH_STONE)
                    : n > 0.68 ? Blocks.COARSE_DIRT : n < 0.3 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
                p.set(x, G, z, b);
            }
        }
    }

    /** The sanded sports field with its running track, goals, floodlights and the headmaster's stand. */
    private static void field(Pen p) {
        for (int x = CX - 32; x <= CX + 30; x++) {
            for (int z = CZ - 29; z <= CZ + 29; z++) {
                double n = Noise.at(x, z, 6, 21) + Noise.at(x, z, 2, 22) * 0.4;
                Block sand = n > 1.02 ? Blocks.PACKED_MUD : n > 0.85 ? Blocks.CUT_SANDSTONE : n < 0.3 ? Blocks.SANDSTONE : Blocks.SMOOTH_SANDSTONE;
                boolean lane = false;
                for (int ring = 0; ring < 4; ring++) {
                    lane |= oval(x, z, ring) && !(oval(x + 1, z, ring) && oval(x - 1, z, ring) && oval(x, z + 1, ring) && oval(x, z - 1, ring));
                }
                boolean circle = Math.abs(Math.hypot(x - CX, z - CZ) - 6) < 0.5;
                boolean half = x == CX && oval(x, z, 0);
                boolean worn = Pen.hash(x, 9, z) % 7 == 0;
                p.set(x, G, z, (lane || circle || half) && !worn ? Blocks.WHITE_CONCRETE : sand);
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            goal(p, CX + side * 28, side);
            for (int z : new int[] {CZ - 31, CZ + 31}) {
                floodlight(p, CX + side * 27, z, z < CZ ? Direction.SOUTH : Direction.NORTH);
            }
        }
        // a net on high posts keeps the balls off the street
        for (int x = 88; x <= 146; x++) {
            boolean post = (x - 88) % 8 == 0;
            if (Math.abs(x - CX) < 6) {
                continue;
            }
            p.fill(x, G + 1, 108, x, G + (post ? 9 : 8), 108, post ? Blocks.POLISHED_DEEPSLATE_WALL : Blocks.IRON_BARS);
        }
        // the stand for the morning assembly
        p.fill(CX - 3, G + 1, 41, CX + 3, G + 1, 43, Blocks.SMOOTH_STONE);
        p.fill(CX - 3, G + 1, 44, CX + 3, G + 1, 44, Pen.stair(Blocks.STONE_STAIRS, Direction.NORTH));
        p.set(CX, G + 2, 43, Blocks.SMOOTH_QUARTZ);
        p.set(CX, G + 3, 43, Blocks.IRON_CHAIN);
        for (int x : new int[] {CX - 8, CX - 6, CX + 6, CX + 8}) {
            p.fill(x, G + 1, 41, x, G + 11, 41, Blocks.IRON_BARS); // flag poles
            p.set(x, G + 12, 41, Blocks.POLISHED_BLACKSTONE_SLAB);
        }
    }

    private static boolean oval(int x, int z, int ring) {
        return Math.hypot((x - CX) / (20.5 + ring * 2.5), (z - CZ) / (18.5 + ring * 2.5)) < 1;
    }

    private static void goal(Pen p, int x, int out) {
        for (int z = CZ - 4; z <= CZ + 4; z++) {
            boolean post = Math.abs(z - CZ) == 4;
            p.fill(x, G + (post ? 1 : 4), z, x, G + 4, z, post ? Blocks.DIORITE_WALL : Blocks.SMOOTH_QUARTZ_SLAB);
            p.fill(x + out * 2, G + 1, z, x + out * 2, G + 2, z, Blocks.IRON_BARS);
            p.set(x + out, G + 3, z, Blocks.IRON_BARS);
        }
    }

    private static void floodlight(Pen p, int x, int z, Direction to) {
        p.set(x, G + 1, z, Blocks.POLISHED_ANDESITE);
        p.fill(x, G + 2, z, x, G + 15, z, Blocks.ANDESITE_WALL);
        p.fill(x - 3, G + 16, z, x + 3, G + 16, z, Blocks.SMOOTH_STONE);
        for (int i = -3; i <= 3; i++) {
            for (int j = 0; j < 2; j++) {
                p.set(x + i, G + 17 + j, z, Blocks.POLISHED_BLACKSTONE);
                p.set(x + i, G + 17 + j, z + to.getStepZ(), (i + j) % 2 == 0 ? Blocks.SEA_LANTERN : Blocks.PEARLESCENT_FROGLIGHT);
            }
        }
        p.fill(x - 3, G + 19, z, x + 3, G + 19, z, Blocks.POLISHED_BLACKSTONE_SLAB);
    }

    /** The swimming pool on its raised deck, green and still. */
    private static void pool(Pen p) {
        int y = G + 2;
        p.fill(77, G + 1, 50, 86, y, 92, Blocks.SMOOTH_STONE);
        p.fill(77, G + 1, 50, 77, y, 92, Blocks.LIGHT_BLUE_TERRACOTTA);
        p.fill(86, G + 1, 50, 86, y, 92, Blocks.LIGHT_BLUE_TERRACOTTA);
        p.fill(79, G, 53, 84, G, 89, Blocks.CYAN_TERRACOTTA);
        p.fill(79, G + 1, 53, 84, y, 89, Blocks.WATER);
        for (int z = 53; z <= 89; z++) {
            p.set(81, G, z, Blocks.WHITE_CONCRETE);
            if (Pen.hash(z, 4, 4) % 3 == 0) {
                p.set(79 + Pen.hash(z, 1, 7) % 6, y + 1, z, Blocks.LILY_PAD);
            }
        }
        for (int z = 50; z <= 92; z++) {
            boolean gate = z == 70 || z == 71;
            if (!gate) {
                p.fill(86, y + 1, z, 86, y + 2, z, Blocks.IRON_BARS);
            }
            p.fill(77, y + 1, z, 77, y + 2, z, Blocks.IRON_BARS);
        }
        p.fill(87, G + 1, 70, 87, G + 1, 71, Pen.stair(Blocks.STONE_STAIRS, Direction.WEST));
        p.fill(86, G + 2, 70, 86, G + 2, 71, Pen.stair(Blocks.STONE_STAIRS, Direction.WEST));
        for (int x = 79; x <= 84; x += 2) {
            p.fill(x, y + 1, 51, x, y + 1, 51, Blocks.QUARTZ_PILLAR); // starting blocks
        }
        p.set(78, y + 1, 91, Blocks.PEARLESCENT_FROGLIGHT);
        p.set(85, y + 1, 51, Blocks.PEARLESCENT_FROGLIGHT);
    }

    private static void greenery(Pen p) {
        for (int[] t : new int[][] {{91, 113}, {99, 113}, {107, 113}, {129, 113}, {137, 113}, {145, 116}, {81, 98}, {81, 106}, {154, 47}, {162, 47}, {181, 47}, {181, 106}, {172, 106}, {162, 106}}) {
            Kit.tree(p, t[0], t[1], Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, 5 + Pen.hash(t[0], 1, t[1]) % 3);
        }
        for (int x = 77; x < 186; x++) {
            for (int z = 6; z < 120; z++) {
                Block b = p.c.get(x, G, z).getBlock();
                if (b != Blocks.GRASS_BLOCK && b != Blocks.MOSS_BLOCK || !p.isAir(x, G + 1, z)) {
                    continue;
                }
                int h = Pen.hash(x, 14, z) % 100;
                if (h < 26) {
                    p.set(x, G + 1, z, h < 20 ? Blocks.SHORT_GRASS : h < 23 ? Blocks.FERN : Blocks.LEAF_LITTER);
                } else if (h < 28) {
                    p.set(x, G + 1, z, Blocks.PINK_PETALS);
                }
            }
        }
        // the bicycle shed
        for (int z = 101; z <= 111; z++) {
            p.set(78, G + 1, z, z % 2 == 0 ? Blocks.IRON_BARS : Blocks.AIR);
            p.fill(77, G + 4, z, 80, G + 4, z, Pen.slabTop(Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB));
            if (z % 5 == 1) {
                p.fill(77, G + 1, z, 77, G + 3, z, Blocks.POLISHED_DEEPSLATE_WALL);
                p.set(78, G + 3, z, Blocks.OCHRE_FROGLIGHT);
            }
        }
    }

    /** Wall, gate and the street in front with its poles and cables. */
    private static void street(Pen p) {
        for (int x = 76; x <= 187; x++) {
            wall(p, x, 120, (x - 76) % 6 == 0, Math.abs(x - CX) <= 4);
        }
        for (int z = 5; z < 120; z++) {
            wall(p, 76, z, z % 6 == 0, false);
        }
        for (int side = -1; side <= 1; side += 2) {
            int x = CX + side * 5;
            p.fill(x, G + 1, 119, x + side, G + 4, 120, Blocks.POLISHED_GRANITE);
            p.fill(x, G + 5, 119, x + side, G + 5, 120, Blocks.OCHRE_FROGLIGHT);
            p.fill(x, G + 6, 119, x + side, G + 6, 120, Blocks.POLISHED_BLACKSTONE_SLAB);
            p.fill(x + side * 2, G + 1, 120, x + side * 5, G + 2, 120, Blocks.IRON_BARS); // the gate, slid open
        }
        for (int x = 64; x < 188; x += 20) {
            pole(p, x, 135, Direction.Axis.X, 20);
        }
        for (int z = 15; z < 130; z += 20) {
            pole(p, 74, z, Direction.Axis.Z, 20);
        }
        Kit.car(p, 140, G + 1, 125, Direction.EAST, 0);
        Kit.car(p, 97, G + 1, 132, Direction.WEST, 1);
        Kit.car(p, 67, G + 1, 60, Direction.SOUTH, 4);
        Kit.car(p, 71, G + 1, 100, Direction.NORTH, 5);
        Kit.vending(p, 75, G + 1, 112, Direction.WEST, 0);
        Kit.vending(p, 75, G + 1, 113, Direction.WEST, 1);
        for (int x : new int[] {84, 116, 150, 176}) {
            Kit.lamp(p, x, 121, Direction.SOUTH);
        }
        for (int z : new int[] {24, 50, 84}) {
            Kit.lamp(p, 65, z, Direction.EAST);
        }
        for (int[] l : new int[][] {{104, 109}, {132, 109}, {90, 38}, {146, 38}, {152, 62}, {157, 104}, {90, 96}}) {
            Kit.lamp(p, l[0], l[1], Direction.NORTH);
        }
    }

    private static void wall(Pen p, int x, int z, boolean post, boolean open) {
        if (!open) {
            p.fill(x, G + 1, z, x, G + 2, z, post ? Blocks.WHITE_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE);
            p.set(x, G + 3, z, post ? Blocks.SMOOTH_STONE_SLAB : Blocks.IRON_BARS);
        }
    }

    /** A concrete pole with cross arms, a transformer and three cables to the next one. */
    private static void pole(Pen p, int x, int z, Direction.Axis along, int gap) {
        int dx = along == Direction.Axis.X ? 1 : 0;
        int dz = 1 - dx;
        p.fill(x, G + 1, z, x, G + 12, z, Blocks.ANDESITE_WALL);
        for (int y : new int[] {G + 10, G + 12}) {
            p.fill(x - dz, y, z - dx, x + dz, y, z + dx, Pen.axis(Blocks.STRIPPED_SPRUCE_LOG, along == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X));
        }
        p.set(x + dx, G + 9, z + dz, Blocks.LIGHT_GRAY_CONCRETE);
        for (int i = 1; i < gap; i++) {
            int sag = i > 5 && i < gap - 5 ? 1 : 0;
            p.add(x + dx * i - dz, G + 12 - sag, z + dz * i - dx, Kit.chain(along));
            p.add(x + dx * i + dz, G + 12 - sag, z + dz * i + dx, Kit.chain(along));
            p.add(x + dx * i, G + 10 - sag, z + dz * i, Kit.chain(along));
        }
    }

    /** A thin haze of light, so that nobody fights in the dark: brighter over the field and below the bridge. */
    private static void glow(Pen p) {
        for (int z = 8; z < SZ - 6; z += 6) {
            for (int x = 10; x < SX - 6; x += 6) {
                p.add(x, G + 5, z, Pen.glow(10));
                if (x < 54) {
                    p.add(x, Riverside.BED + 5, z, Pen.glow(10));
                }
            }
        }
        p.c.glow(CX, G + 1, CZ, 28, 14);
        p.c.glow(Gym.CX, G + 2, Gym.CZ, 17, 14);
        p.c.glow(CX, Cellar.FLOOR + 1, CZ, 13, 12);
        p.c.glow(Riverside.CX, Riverside.BED + 1, Riverside.CZ, 17, 14);
    }

    /** The curtain: a black dome from the ground up. Night never ends below it. */
    private static void night(Pen p) {
        int[][] top = new int[SX][SZ];
        for (int x = 0; x < SX; x++) {
            for (int z = 0; z < SZ; z++) {
                double nx = Math.abs(x - 95.5) / 93;
                double nz = Math.abs(z - 87.5) / 85;
                double m = Math.pow(nx, 6) + Math.pow(nz, 6);
                top[x][z] = m >= 1 ? 0 : (int) (30 + 62 * Math.sqrt(1 - Math.pow(m, 0.7)));
            }
        }
        for (int x = 0; x < SX; x++) {
            for (int z = 0; z < SZ; z++) {
                int low = top[x][z];
                int high = low;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int a = x + d.getStepX();
                    int b = z + d.getStepZ();
                    int t = a < 0 || b < 0 || a >= SX || b >= SZ ? 0 : top[a][b];
                    low = Math.min(low, t);
                    high = Math.max(high, t);
                }
                if (top[x][z] == 0 && high == 0) {
                    p.air(x, 0, z, x, SY - 1, z); // nothing outside
                    continue;
                }
                for (int y = low; y <= (top[x][z] == 0 ? high : top[x][z]) + 1; y++) {
                    int h = Pen.hash(x / 3, y / 5, z / 3) % 23;
                    p.set(x, y, z, h == 0 ? Blocks.OBSIDIAN : h == 1 ? Blocks.COAL_BLOCK : h < 5 ? Blocks.BLACKSTONE : Blocks.BLACK_CONCRETE);
                }
                p.air(x, Math.max(low, top[x][z]) + 2, z, x, SY - 1, z);
            }
        }
    }
}
