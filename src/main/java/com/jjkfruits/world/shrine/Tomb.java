package com.jjkfruits.world.shrine;

import com.jjkfruits.world.campus.Noise;
import com.jjkfruits.world.campus.Pen;
import com.jjkfruits.world.campus.Terrain;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HangingMossBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The hall below the mountain: a dome over a round floor, two rings of small shrines in its wall, a pale tree older than the temple. */
final class Tomb {
    static final int FLOOR = 12;
    static final int CZ = 104;
    /** The passage from the valley, east of the great stairs. */
    static final int WAY = 122;
    private static final int CX = ShrineBlueprint.CX;
    private static final int RADIUS = 36;
    private static final int TREE = CZ - 28;

    private final Pen p;

    Tomb(Pen p) {
        this.p = p;
    }

    /** Ground of the hall: the round floor, then two terraces. */
    private static int ground(double r) {
        return r < 23.5 ? FLOOR : r < 29.5 ? FLOOR + 3 : FLOOR + 10;
    }

    private static int ceiling(int x, int z, double r) {
        return FLOOR + (int) (33 * Math.sqrt(Math.max(0, 1 - r * r / (RADIUS * RADIUS))) + Noise.at(x, z, 5, 31) * 3);
    }

    void draw() {
        for (int x = CX - RADIUS - 2; x <= CX + RADIUS + 2; x++) {
            for (int z = CZ - RADIUS - 2; z <= CZ + RADIUS + 2; z++) {
                double r = Math.hypot(x - CX, z - CZ);
                if (r > RADIUS + 1.5) {
                    continue;
                }
                int g = ground(r);
                int top = r >= RADIUS ? g : Math.max(g, ceiling(x, z, r));
                for (int y = FLOOR - 2; y <= top + 2; y++) {
                    if (y <= g || y > top) {
                        this.p.c.set(x, y, z, y > top ? rock(x, y, z) : y == g ? floor(x, z, r) : wall(x, y, z));
                    } else {
                        this.p.c.set(x, y, z, Blocks.AIR);
                    }
                }
                // stone teeth and lamps on long chains
                int h = ShrineBlueprint.hash(x, 32, z);
                if (top - g > 14 && h % 41 == 0) {
                    this.p.box(x, top - h / 41 % 4, z, x, top, z, Blocks.TUFF_WALL);
                } else if (top - g > 14 && h % 97 == 1 && r > 6) {
                    int chain = 3 + h / 97 % 6;
                    this.p.box(x, top - chain, z, x, top, z, Blocks.IRON_CHAIN);
                    this.p.c.set(x, top - chain - 1, z, (h % 2 == 0 ? Blocks.SOUL_LANTERN : Blocks.LANTERN).defaultBlockState().setValue(LanternBlock.HANGING, true));
                }
            }
        }
        shrines();
        tree();
        passage();
    }

    private static Block rock(int x, int y, int z) {
        double n = Noise.at(x + y, z - y, 4, 33);
        return n > 0.7 ? Blocks.TUFF : n < 0.25 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE;
    }

    private static Block wall(int x, int y, int z) {
        int h = ShrineBlueprint.hash(x, y, z) % 10;
        return h == 0 ? Blocks.CRACKED_DEEPSLATE_BRICKS : h == 1 ? Blocks.MOSSY_COBBLESTONE : Blocks.DEEPSLATE_BRICKS;
    }

    /** Rings of paving around a wheel; the roots of the tree have grown into the stones. */
    private static Block floor(int x, int z, double r) {
        double a = Math.atan2(z - TREE, x - CX);
        double d = Math.hypot(x - CX, z - TREE);
        double wave = a * 7 + Math.sin(d * 0.35) * 0.9 + Noise.at(x, z, 5, 34) * 1.6;
        if (r < 23.5 && d < 40 && Math.abs(Math.sin(wave)) < 1.15 / Math.max(4, d * 0.42)) {
            return Blocks.PALE_OAK_WOOD;
        }
        double n = Noise.at(x, z, 1, 35);
        if (r >= 23.5) {
            return n > 0.6 ? Blocks.PALE_MOSS_BLOCK : Blocks.POLISHED_DEEPSLATE;
        }
        if (Math.abs(r - 20.5) < 0.55 || Math.abs(r - 13) < 0.5 || Math.abs(r - 5) < 0.5) {
            return Blocks.CHISELED_DEEPSLATE;
        }
        return Noise.at(x, z, 5, 36) > 0.72 ? Blocks.PALE_MOSS_BLOCK : n > 0.8 ? Blocks.CRACKED_DEEPSLATE_TILES : (int) r % 2 == 0 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE;
    }

    private void shrines() {
        for (int ring = 0; ring < 2; ring++) {
            double r = ring == 0 ? 26.6 : 32.2;
            int y = ring == 0 ? FLOOR + 4 : FLOOR + 11;
            int count = ring == 0 ? 22 : 26;
            for (int i = 0; i < count; i++) {
                double a = (i + 0.5) * 2 * Math.PI / count;
                double dx = Math.cos(a);
                double dz = Math.sin(a);
                int x = CX + (int) Math.round(dx * r);
                int z = CZ + (int) Math.round(dz * r);
                boolean way = ring == 0 && Math.abs(x - WAY) < 6 && z > CZ;
                if (way || Math.hypot(x - CX, z - TREE) < 11) {
                    continue;
                }
                Direction front = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? Pen.W : Pen.E : dz > 0 ? Pen.N : Pen.S;
                ShrineBlueprint.house(this.p, x, y, z, front);
            }
        }
        // steps from the floor to the first ring on both sides
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 3; i++) {
                for (int z = CZ - 2; z <= CZ + 2; z++) {
                    int x = CX + side * (22 + i);
                    this.p.box(x, FLOOR + 1, z, x, FLOOR + 1 + i, z, Blocks.DEEPSLATE_BRICKS);
                    this.p.stair(x, FLOOR + 1 + i, z, Blocks.DEEPSLATE_BRICK_STAIRS, side > 0 ? Pen.E : Pen.W);
                }
            }
        }
    }

    // ---- the tree ----------------------------------------------------------------------------------------------------

    private void tree() {
        BlockState bark = Blocks.PALE_OAK_WOOD.defaultBlockState();
        // the trunk, wide at the foot, twisting
        for (int y = FLOOR - 1; y <= FLOOR + 24; y++) {
            int h = y - FLOOR;
            double radius = 4.2 + 4.5 / (1 + Math.max(0, h) * 0.45) + (h > 18 ? 0.7 : 0);
            for (int x = -10; x <= 10; x++) {
                for (int z = -10; z <= 10; z++) {
                    double a = Math.atan2(z, x);
                    double fold = Math.sin(a * 5 + h * 0.16) * 0.9 + Math.sin(a * 3 - h * 0.1) * 0.5;
                    int wz = TREE + z;
                    if (Math.hypot(x, z) < radius + fold && Math.hypot(x, wz - CZ) > 21) {
                        this.p.c.set(CX + x, y, wz, fold > 1.05 ? Blocks.STRIPPED_PALE_OAK_WOOD.defaultBlockState() : bark);
                    }
                }
            }
        }
        // arms reaching out below the dome
        for (int i = 0; i < 11; i++) {
            double a = Math.PI * (i - 1.2) / 8.6; // most of them southwards over the floor
            double x = CX + Math.cos(a) * 3;
            double z = TREE + Math.sin(a) * 3;
            double y = FLOOR + 17 + i * 5 % 7;
            int length = 16 + i * 7 % 13;
            for (int s = 0; s < length; s++) {
                double thick = 2.1 * (1 - s / (double) length) + 0.5;
                blob(x, y, z, thick, bark, false);
                if (s > 5 && s % 4 == 0 || s == length - 1) {
                    leaves(x, y, z, 3.6 + (s % 3) * 0.5);
                }
                x += Math.cos(a + Math.sin(s * 0.4 + i) * 0.5);
                z += Math.sin(a + Math.sin(s * 0.4 + i) * 0.5);
                y += s < length / 2 ? 0.42 : 0.12;
            }
        }
        // light on the bark, up to the crown
        for (int y = FLOOR + 4; y < FLOOR + 32; y += 5) {
            for (int i = 0; i < 7; i++) {
                double a = Math.PI * i / 6;
                int out = y < FLOOR + 10 ? 12 : 9;
                this.p.ifAir(CX + (int) (Math.cos(a) * out), y, TREE + (int) (Math.sin(a) * out), Blocks.LIGHT);
            }
        }
        // a rope around the trunk
        for (int x = -7; x <= 7; x++) {
            for (int z = 0; z <= 10; z++) {
                if (this.p.c.get(CX + x, FLOOR + 7, TREE + z).isAir() && !this.p.c.get(CX + x, FLOOR + 7, TREE + z - 1).isAir()) {
                    this.p.beamX(CX + x, CX + x, FLOOR + 7, TREE + z, Blocks.STRIPPED_BAMBOO_BLOCK);
                    if (x % 2 == 0) {
                        this.p.box(CX + x, FLOOR + 5, TREE + z, CX + x, FLOOR + 6, TREE + z, Blocks.WHITE_STAINED_GLASS_PANE);
                    }
                    break; // only the first cell before the bark
                }
            }
        }
    }

    private void blob(double x, double y, double z, double radius, BlockState s, boolean onlyAir) {
        int n = (int) Math.ceil(radius);
        for (int i = -n; i <= n; i++) {
            for (int j = -n; j <= n; j++) {
                for (int k = -n; k <= n; k++) {
                    int px = (int) Math.round(x) + i;
                    int py = (int) Math.round(y) + j;
                    int pz = (int) Math.round(z) + k;
                    if (i * i + j * j + k * k <= radius * radius && (!onlyAir || this.p.c.get(px, py, pz).isAir())) {
                        this.p.c.set(px, py, pz, s);
                    }
                }
            }
        }
    }

    /** A flat cloud of pale leaves with moss hanging from it. */
    private void leaves(double x, double y, double z, double radius) {
        BlockState leaf = Terrain.leaves(Blocks.PALE_OAK_LEAVES);
        int n = (int) Math.ceil(radius);
        for (int i = -n; i <= n; i++) {
            for (int k = -n; k <= n; k++) {
                int px = (int) x + i;
                int pz = (int) z + k;
                int h = ShrineBlueprint.hash(px, (int) y, pz);
                double d = Math.hypot(i, k) + h % 10 * 0.09;
                for (int j = -1; j <= 1; j++) {
                    if (d <= radius - Math.abs(j) * 1.2) {
                        this.p.ifAir(px, (int) y + 1 + j, pz, Blocks.PALE_OAK_LEAVES);
                        if (this.p.c.get(px, (int) y + 1 + j, pz).is(Blocks.PALE_OAK_LEAVES)) {
                            this.p.c.set(px, (int) y + 1 + j, pz, leaf);
                        }
                    }
                }
                if (d < radius - 1 && h % 7 == 0) {
                    hang(px, (int) y - 1, pz, 1 + h / 7 % 5);
                }
                if (d < radius - 1 && h % 43 == 2) {
                    this.p.c.set(px, (int) y, pz, Blocks.PEARLESCENT_FROGLIGHT);
                }
            }
        }
    }

    private void hang(int x, int y, int z, int length) {
        for (int i = 0; i < length && this.p.c.get(x, y - i, z).isAir(); i++) {
            this.p.c.set(x, y - i, z, Blocks.PALE_HANGING_MOSS.defaultBlockState()
                .setValue(HangingMossBlock.TIP, i == length - 1 || !this.p.c.get(x, y - i - 1, z).isAir()));
        }
    }

    // ---- the way in --------------------------------------------------------------------------------------------------

    /** Down from the valley: 34 steps in a narrow vault, then a short passage through the wall of the hall. */
    private void passage() {
        int v = ShrineBlueprint.VALLEY;
        int start = 160;
        for (int z = start + 1; z >= CZ + 14; z--) {
            int g = Math.max(FLOOR, v - Math.max(0, start - z));
            for (int x = WAY - 4; x <= WAY + 4; x++) {
                int dx = Math.abs(x - WAY);
                if (Math.hypot(x - CX, z - CZ) < 24) {
                    continue; // already in the hall
                }
                int arch = g + (dx == 2 ? 5 : 6);
                for (int y = g - 1; y <= g + 8; y++) {
                    boolean inside = dx <= 2 && y > g && y <= arch;
                    if (inside) {
                        this.p.c.set(x, y, z, Blocks.AIR);
                    } else if (dx <= 3 && y <= g + 7) {
                        this.p.c.set(x, y, z, wall(x, y, z));
                    }
                }
                if (dx <= 2 && g > FLOOR && z <= start) {
                    this.p.stair(x, g, z, Blocks.DEEPSLATE_BRICK_STAIRS, Pen.S);
                }
                if (dx == 3 && z % 6 == 0) {
                    this.p.c.set(x, g + 3, z, z % 12 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.PEARLESCENT_FROGLIGHT);
                }
            }
        }
        portal(v);
    }

    /** The mouth of the passage: heavy stones, a small torii, a broken seal of ropes. */
    private void portal(int v) {
        for (int x = WAY - 7; x <= WAY + 7; x++) {
            int dx = Math.abs(x - WAY);
            for (int z = 157; z <= 161; z++) {
                int top = v + 9 - Math.max(0, dx - 3) - (161 - z) / 2;
                for (int y = v + 1; y <= top; y++) {
                    if (dx > 2 || y > v + 5) {
                        this.p.c.set(x, y, z, ShrineBlueprint.hash(x / 2, y / 2, z / 2) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : dx == 3 ? Blocks.POLISHED_DEEPSLATE : Blocks.MOSSY_STONE_BRICKS);
                    }
                }
            }
        }
        this.p.box(WAY - 2, v + 1, 157, WAY + 2, v + 5, 162, Blocks.AIR);
        this.p.box(WAY - 2, v, 161, WAY + 2, v, 163, Blocks.DEEPSLATE_TILES);
        ShrineBlueprint.torii(this.p, WAY, v + 1, 163, 4, 8, false);
        ShrineBlueprint.rope(this.p, WAY, v + 6, 162, 4);
        this.p.stoneLantern(WAY - 6, v + 1, 163);
        this.p.stoneLantern(WAY + 6, v + 1, 163);
    }
}
