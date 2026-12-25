package com.jjkfruits.world.shrine;

import java.util.Map;
import java.util.Random;

import com.jjkfruits.world.Blueprint;
import com.jjkfruits.world.Canvas;
import com.jjkfruits.world.campus.Joiner;
import com.jjkfruits.world.campus.Noise;
import com.jjkfruits.world.campus.Pen;
import com.jjkfruits.world.campus.Roof;
import com.jjkfruits.world.campus.Terrain;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** An old temple on a mountain in the middle of a ring of ridges; cedar woods below it and a tomb deep inside. */
public final class ShrineBlueprint implements Blueprint {
    static final int SIZE = 208;
    static final int COURT = 72;
    static final int VALLEY = 46;
    /** The axis of the temple. */
    static final int CX = 104;
    /** Middle of the court. */
    static final int CZ = 92;
    /** Middle of the clearing. */
    private static final int FX = 44;
    private static final int FZ = 150;
    private static final int TORII = 170;

    @Override
    public Canvas draw() {
        Canvas c = new Canvas(SIZE, 128, SIZE);
        Pen p = new Pen(c);
        int[][] ground = new int[SIZE][SIZE];
        land(p, ground);
        new Tomb(p).draw();
        new Temple(p).draw();
        way(p);
        clearing(p);
        woods(p, ground);
        c.glow(CX, COURT + 1, CZ, 23, 14);
        c.glow(FX, VALLEY + 1, FZ, 17, 14);
        c.glow(CX, Tomb.FLOOR + 1, Tomb.CZ, 23, 14);
        c.glow(CX, VALLEY + 1, 174, 13, 11);
        Joiner.join(c);
        return c;
    }

    @Override
    public Vec3 arrival() {
        return new Vec3(CX + 0.5, VALLEY + 1, 181.5); // before the great torii
    }

    @Override
    public float arrivalYaw() {
        return 180;
    }

    @Override
    public Map<String, Vec3> spots() {
        return Map.of(
            "court", new Vec3(CX + 0.5, COURT + 1, CZ + 0.5),
            "forest", new Vec3(FX + 0.5, VALLEY + 1, FZ + 0.5),
            "tomb", new Vec3(CX + 0.5, Tomb.FLOOR + 1, Tomb.CZ + 0.5));
    }

    static int hash(int a, int b, int c) {
        return com.jjkfruits.world.shibuya.Pen.hash(a, b, c);
    }

    // ---- the mountain ------------------------------------------------------------------------------------------------

    private static double outside(int x, int z, int x0, int z0, int x1, int z1) {
        return Math.hypot(Math.max(0, Math.max(x0 - x, x - x1)), Math.max(0, Math.max(z0 - z, z - z1)));
    }

    /** Distance from the levelled ground of the temple. */
    private static double temple(int x, int z) {
        return Math.min(outside(x, z, 76, 66, 132, 122), outside(x, z, 54, 38, 154, 66));
    }

    /** Distance from the levelled ground in the valley: square before the stairs, clearing, the path between them. */
    private static double valley(int x, int z) {
        double path = outside(x, z, FX, 163, 90, 168);
        return Math.min(Math.min(outside(x, z, 86, 160, 130, 188), path), Math.max(0, Math.hypot(x - FX, z - FZ) - 19));
    }

    /** Height of the great stairs in row z: three flights and two landings. */
    static int stairs(int z) {
        int i = 160 - z;
        return VALLEY + (i <= 9 ? i : i <= 14 ? 9 : i <= 23 ? i - 5 : i <= 28 ? 18 : Math.min(26, i - 10));
    }

    private static int height(int x, int z) {
        double t = temple(x, z);
        double v = valley(x, z);
        if (t == 0) {
            return COURT;
        }
        if (v == 0) {
            return VALLEY;
        }
        double rough = Noise.at(x, z, 9, 1) * 6 + Noise.at(x, z, 4, 2) * 3 - 4;
        double mountain = COURT - (t < 5 ? t * 2.4 : 12 + (t - 5) * 0.85) + rough * Math.min(1, t / 6);
        double rim = Math.min(Math.min(x, SIZE - 1 - x), Math.min(z, SIZE - 1 - z));
        double ridge = VALLEY + 2 + Noise.at(x, z, 19, 3) * 7 + Math.max(0, 36 - rim) * (0.75 + Noise.at(x, z, 23, 4) * 0.7) + rough * 0.7;
        double h = Math.max(mountain, ridge);
        h = Math.min(h, COURT + Math.max(0, t - 6) * 0.8);
        h = Math.min(h, VALLEY + v * (v < 6 ? 0.8 : 1.3) + (v > 6 ? -3 : 0));
        if (z > 122 && z < 160) {
            // banks beside the great stairs, half a man higher than the steps
            double side = Math.max(0, Math.abs(x - CX) - 8);
            h = Math.min(h, stairs(z) + 1 + side * 0.9);
            h = Math.max(h, stairs(z) + 1 - side * 1.1);
        }
        return (int) Math.max(VALLEY - 2, h);
    }

    private static void land(Pen p, int[][] ground) {
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                ground[x][z] = height(x, z);
            }
        }
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                int top = ground[x][z];
                int low = top;
                for (int i = 0; i < 4; i++) {
                    int a = x + (i == 0 ? 1 : i == 1 ? -1 : 0);
                    int b = z + (i == 2 ? 1 : i == 3 ? -1 : 0);
                    low = Math.min(low, a < 0 || b < 0 || a >= SIZE || b >= SIZE ? top : ground[a][b]);
                }
                p.box(x, 0, z, x, Math.max(0, low - 4), z, Blocks.STONE);
                boolean steep = top - low >= 3;
                for (int y = Math.max(1, low - 3); y <= top; y++) {
                    p.c.set(x, y, z, steep || y < top - 2 ? Terrain.rock(x, y, z) : Blocks.DIRT);
                }
                double n = Noise.at(x, z, 6, 5);
                if (!steep) {
                    p.c.set(x, top, z, n > 0.58 ? Blocks.PODZOL : n < 0.36 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
                } else if (n > 0.5) {
                    p.c.set(x, top, z, Blocks.MOSS_BLOCK);
                }
            }
        }
    }

    // ---- the way up --------------------------------------------------------------------------------------------------

    private static Block paving(int x, int z) {
        double n = Noise.at(x, z, 1, 11);
        return n > 0.84 ? Blocks.MOSSY_STONE_BRICKS : n > 0.72 ? Blocks.ANDESITE : n > 0.6 ? Blocks.CRACKED_STONE_BRICKS : n < 0.12 ? Blocks.MOSS_BLOCK : Blocks.STONE_BRICKS;
    }

    private static void way(Pen p) {
        for (int x = 88; x <= 128; x++) {
            for (int z = 161; z <= 186; z++) {
                boolean main = Math.abs(x - CX) <= 3;
                double r = Math.hypot((x - 108) / 21.0, (z - 173) / 13.5);
                if (main || r + Noise.at(x, z, 3, 12) * 0.2 < 1.05) {
                    p.c.set(x, VALLEY, z, main && Math.abs(x - CX) == 3 ? Blocks.DEEPSLATE_TILES : paving(x, z));
                }
            }
        }
        for (int x = FX + 14; x < 90; x++) {
            for (int z = 163; z <= 167; z++) {
                if (Noise.at(x, z, 2, 13) > 0.3 || z == 165) {
                    p.c.set(x, VALLEY, z, paving(x, z));
                }
            }
            if (x % 9 == 0) {
                p.stoneLantern(x, VALLEY + 1, x % 2 == 0 ? 162 : 168);
            }
        }
        for (int z = 160; z > 122; z--) {
            int y = stairs(z);
            boolean step = stairs(z - 1) != y;
            for (int x = CX - 6; x <= CX + 6; x++) {
                p.box(x, y - 3, z - 1, x, stairs(z - 1), z - 1, Blocks.STONE_BRICKS);
                p.box(x, stairs(z - 1) + 1, z - 1, x, stairs(z - 1) + 9, z - 1, Blocks.AIR);
                if (step) {
                    p.stair(x, y + 1, z - 1, Math.abs(x - CX) <= 1 ? Blocks.POLISHED_ANDESITE_STAIRS
                        : Noise.at(x, z, 1, 14) > 0.7 ? Blocks.MOSSY_STONE_BRICK_STAIRS : Blocks.STONE_BRICK_STAIRS, Pen.N);
                } else {
                    p.c.set(x, y, z - 1, paving(x, z));
                }
            }
            for (int x : new int[] {CX - 7, CX + 7}) {
                p.box(x, y - 3, z - 1, x, stairs(z - 1) + 1, z - 1, Blocks.MOSSY_STONE_BRICKS);
                p.box(x, stairs(z - 1) + 2, z - 1, x, stairs(z - 1) + 9, z - 1, Blocks.AIR);
                if (z % 7 == 0) {
                    p.stoneLantern(x, stairs(z - 1) + 2, z - 1);
                }
            }
        }
        for (int z = 158; z > 125; z -= 3) {
            torii(p, CX, stairs(z) + 1, z, 5, 6 + stairs(z + 2) - stairs(z) + 2, false);
        }
        torii(p, CX, VALLEY + 1, TORII, 8, 14, true);
        for (int side = -1; side <= 1; side += 2) {
            for (int z = 163; z <= 185; z += 7) {
                p.stoneLantern(CX + side * 5, VALLEY + 1, z);
            }
            guard(p, CX + side * 11, VALLEY + 1, 164, side);
        }
        torii(p, 66, VALLEY + 1, 165, 4, 7, false, true);
        basin(p, 92, VALLEY + 1, 176);
    }

    /** A vermilion gate across the way north, its pillars "half" from the middle. */
    static void torii(Pen p, int cx, int y, int cz, int half, int h, boolean great) {
        torii(p, cx, y, cz, half, h, great, false);
    }

    private static void torii(Pen p, int cx, int y, int cz, int half, int h, boolean great, boolean alongX) {
        int w = great ? 1 : 0;
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i <= w; i++) {
                for (int j = 0; j <= w; j++) {
                    int a = side * (half + i);
                    pillar(p, alongX ? cx + j : cx + a, y, alongX ? cz + a : cz + j, h);
                }
            }
        }
        for (int a = -half - w - 3; a <= half + w + 3; a++) {
            int over = Math.abs(a) - half - w;
            for (int j = 0; j <= w; j++) {
                int x = alongX ? cx + j : cx + a;
                int z = alongX ? cz + a : cz + j;
                if (over <= 1 && over != 0) {
                    p.c.set(x, y + h - 3, z, Blocks.MANGROVE_PLANKS); // the lower beam
                }
                if (over <= 2) {
                    p.c.set(x, y + h, z, Blocks.MANGROVE_PLANKS);
                }
                p.c.set(x, y + h + 1, z, over >= 2 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
                if (over == 3) {
                    p.c.set(x, y + h + 2, z, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB); // lifted ends
                }
            }
        }
        p.box(cx, y + h - 2, cz, cx, y + h - 1, cz, great ? Blocks.GOLD_BLOCK : Blocks.MANGROVE_PLANKS);
        if (great) {
            rope(p, cx, y + h - 4, cz, half);
        }
    }

    private static void pillar(Pen p, int x, int y, int z, int h) {
        p.box(x, y - 1, z, x, y, z, Blocks.POLISHED_BLACKSTONE);
        for (int i = 1; i < h; i++) {
            p.c.set(x, y + i, z, Pen.log(hash(x, y + i, z) % 6 == 0 ? Blocks.STRIPPED_MANGROVE_LOG : Blocks.STRIPPED_MANGROVE_WOOD, Direction.Axis.Y));
        }
    }

    /** A sagging rope of straw with strips of white paper. */
    static void rope(Pen p, int cx, int y, int cz, int half) {
        for (int a = -half + 1; a < half; a++) {
            int sag = Math.abs(a) < half / 3 ? 2 : Math.abs(a) < half * 2 / 3 ? 1 : 0;
            p.beamX(cx + a, cx + a, y - sag, cz, Blocks.STRIPPED_BAMBOO_BLOCK);
            if (a % 3 == 0) {
                p.box(cx + a, y - sag - 2, cz, cx + a, y - sag - 1, cz, Blocks.WHITE_STAINED_GLASS_PANE);
            }
        }
    }

    /** A stone lion dog on its base. */
    private static void guard(Pen p, int x, int y, int z, int side) {
        p.box(x - 1, y, z - 1, x + 1, y, z + 2, Blocks.POLISHED_ANDESITE);
        p.box(x - 1, y + 1, z - 1, x + 1, y + 1, z + 2, Blocks.CHISELED_STONE_BRICKS);
        p.box(x, y + 2, z - 1, x, y + 3, z, Blocks.ANDESITE);
        p.box(x, y + 2, z + 1, x, y + 4, z + 1, Blocks.ANDESITE);
        p.c.set(x, y + 5, z + 1, Blocks.POLISHED_ANDESITE);
        p.stair(x, y + 5, z + 2, Blocks.ANDESITE_STAIRS, Pen.N);
        p.c.set(x - side, y + 5, z + 1, Blocks.ANDESITE_WALL);
        p.c.set(x, y + 4, z - 1, Blocks.ANDESITE_WALL);
    }

    /** The basin where visitors wash their hands, under its own little roof. */
    private static void basin(Pen p, int x, int y, int z) {
        for (int i : new int[] {-3, 3}) {
            for (int j : new int[] {-2, 2}) {
                p.box(x + i, y, z + j, x + i, y + 4, z + j, Blocks.DARK_OAK_LOG);
            }
        }
        p.box(x - 2, y, z - 1, x + 2, y, z + 1, Blocks.MOSSY_COBBLESTONE);
        p.box(x - 1, y, z, x + 1, y, z, Blocks.WATER);
        p.box(x - 3, y + 5, z - 2, x + 3, y + 5, z + 2, Blocks.DARK_OAK_PLANKS);
        new Roof(p, x - 5, z - 4, x + 5, z + 4, y + 5, 2).full(true, 2);
        p.hang(x, y + 5, z, 0);
    }

    // ---- the clearing ------------------------------------------------------------------------------------------------

    private static void clearing(Pen p) {
        int g = VALLEY;
        for (int x = FX - 19; x <= FX + 19; x++) {
            for (int z = FZ - 19; z <= FZ + 19; z++) {
                double r = Math.hypot(x - FX, z - FZ);
                if (r > 19) {
                    continue;
                }
                double n = Noise.at(x, z, 5, 15) + Noise.at(x, z, 2, 16) * 0.3;
                Block b = n > 0.92 ? Blocks.COARSE_DIRT : n > 0.72 ? Blocks.PODZOL : n < 0.42 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
                boolean ring = Math.abs(r - 9) < 0.6 && hash(x, 3, z) % 3 != 0;
                p.c.set(x, g, z, ring ? Blocks.MOSSY_COBBLESTONE : b); // an old circle of stones, sunk into the ground
                int h = hash(x, 17, z) % 100;
                if (!ring && h < 13) {
                    p.c.set(x, g + 1, z, h < 4 ? Blocks.FERN : h < 11 ? Blocks.SHORT_GRASS : Blocks.LEAF_LITTER);
                }
            }
        }
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + 0.3;
            p.stoneLantern(FX + (int) Math.round(17.4 * Math.cos(a)), g + 1, FZ + (int) Math.round(17.4 * Math.sin(a)));
        }
        // a small forgotten shrine at the north end and a fallen cedar beside it
        house(p, FX, g + 1, FZ - 19, Pen.S);
        p.beamX(FX + 6, FX + 15, g + 1, FZ - 18, Blocks.SPRUCE_LOG);
        p.beamX(FX + 8, FX + 15, g + 2, FZ - 19, Blocks.SPRUCE_LOG);
        p.box(FX + 7, g + 2, FZ - 18, FX + 9, g + 2, FZ - 18, Blocks.MOSS_CARPET);
        p.c.set(FX + 12, g + 2, FZ - 18, Blocks.RED_MUSHROOM);
    }

    /** A little shrine, five wide, looking to "front". (x, z) is the middle of its floor. */
    static void house(Pen p, int x, int y, int z, Direction front) {
        Direction right = front.getClockWise();
        for (int a = -2; a <= 2; a++) {
            for (int b = -2; b <= 2; b++) {
                int px = x + right.getStepX() * a + front.getStepX() * b;
                int pz = z + right.getStepZ() * a + front.getStepZ() * b;
                boolean body = Math.abs(a) <= 1 && b <= 1;
                p.c.set(px, y, pz, Blocks.MOSSY_STONE_BRICKS);
                if (body) {
                    boolean post = Math.abs(a) == 1 && b != 0;
                    p.box(px, y + 1, pz, px, y + 3, pz, post ? Blocks.STRIPPED_MANGROVE_WOOD : Blocks.DARK_OAK_PLANKS);
                    if (a == 0 && b == 1) {
                        p.c.set(px, y + 2, pz, Blocks.OCHRE_FROGLIGHT);
                        p.c.set(px, y + 1, pz, Blocks.DARK_OAK_FENCE);
                    }
                } else {
                    p.box(px, y + 1, pz, px, y + 3, pz, Blocks.AIR);
                }
                // a roof falling to both sides, with a ridge
                int rise = 2 - Math.abs(a);
                if (rise == 2) {
                    p.c.set(px, y + 5, pz, Blocks.DEEPSLATE_TILES);
                    p.c.set(px, y + 6, pz, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
                    p.c.set(px, y + 4, pz, Blocks.DARK_OAK_PLANKS);
                } else {
                    p.stair(px, y + 3 + rise, pz, Blocks.DEEPSLATE_TILE_STAIRS, a < 0 ? right : right.getOpposite());
                }
            }
        }
        int fx = x + front.getStepX() * 2;
        int fz = z + front.getStepZ() * 2;
        p.stair(fx, y, fz, Blocks.MOSSY_STONE_BRICK_STAIRS, front.getOpposite());
        p.c.set(fx + right.getStepX() * 2, y + 1, fz + right.getStepZ() * 2, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
    }

    // ---- the woods ---------------------------------------------------------------------------------------------------

    private static void woods(Pen p, int[][] ground) {
        Random r = new Random(41);
        boolean[][] taken = new boolean[SIZE][SIZE];
        for (int i = 0; i < 14000; i++) {
            int x = 2 + r.nextInt(SIZE - 4);
            int z = 2 + r.nextInt(SIZE - 4);
            int y = ground[x][z];
            double v = valley(x, z);
            boolean stairs = z > 120 && z < 162 && Math.abs(x - CX) < 12 || z > 125 && z < 162 && Math.abs(x - Tomb.WAY) < 6;
            boolean giant = v < 26 && r.nextInt(3) == 0;
            if (temple(x, z) < 4 || v < 2 || stairs || taken[x][z] || !p.c.get(x, y + 1, z).isAir()) {
                continue;
            }
            int gap = giant ? 4 : 3;
            for (int a = Math.max(0, x - gap); a <= Math.min(SIZE - 1, x + gap); a++) {
                for (int b = Math.max(0, z - gap); b <= Math.min(SIZE - 1, z + gap); b++) {
                    taken[a][b] = true;
                }
            }
            if (giant) {
                cedar(p, x, Math.min(y, ground[x + 1][z + 1]) + 1, z, 26 + r.nextInt(10), r);
            } else {
                Terrain.pine(p, x, y + 1, z, 11 + r.nextInt(10), r);
            }
        }
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                int y = ground[x][z];
                BlockState s = p.c.get(x, y, z);
                boolean earth = s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.MOSS_BLOCK);
                if (earth && p.c.get(x, y + 1, z).isAir() && Math.hypot(x - FX, z - FZ) > 19) {
                    int h = r.nextInt(temple(x, z) == 0 ? 400 : 100);
                    if (h < 30) {
                        p.c.set(x, y + 1, z, h < 13 ? Blocks.FERN : h < 26 ? Blocks.SHORT_GRASS : h < 28 ? Blocks.LEAF_LITTER : Blocks.FIREFLY_BUSH);
                    }
                }
            }
        }
    }

    /** An old cedar: a trunk of 2 x 2, bare to half its height, a narrow crown in tiers. */
    private static void cedar(Pen p, int x, int y, int z, int h, Random r) {
        BlockState leaves = Terrain.leaves(Blocks.SPRUCE_LEAVES);
        int bare = h * 2 / 5;
        for (int i = h + 2; i >= bare; i--) {
            int down = h + 2 - i;
            double radius = down < 2 ? 0.8 : Math.min(4.3, 1.1 + down * 0.24) - (down % 4 == 0 ? 1.5 : down % 4 == 1 ? 0.7 : 0);
            for (int dx = -5; dx <= 6; dx++) {
                for (int dz = -5; dz <= 6; dz++) {
                    double d = Math.hypot(dx - 0.5, dz - 0.5);
                    if (d <= radius + r.nextDouble() * 0.7 && p.c.get(x + dx, y + i, z + dz).isAir()) {
                        p.c.set(x + dx, y + i, z + dz, leaves);
                    }
                }
            }
        }
        p.box(x, y - 3, z, x + 1, y + h, z + 1, Blocks.SPRUCE_LOG);
        for (int i = 0; i < 5; i++) {
            int a = x - 1 + r.nextInt(4);
            int b = z - 1 + r.nextInt(4);
            if (p.c.get(a, y, b).isAir()) {
                p.box(a, y - 2, b, a, y + r.nextInt(2), b, Blocks.SPRUCE_WOOD); // roots
            }
        }
    }
}
