package com.jjkfruits.world.shibuya;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;

/** One building: a rectangle, often cut by a slanted street, with a facade, floors, a stair well and rooms. */
public final class Building {
    public interface Cut {
        boolean in(int x, int z);
    }

    public final int x0;
    public final int z0;
    public final int x1;
    public final int z1;
    public final int ground;
    public final int height;
    public final int floors;
    public final int seed;
    private final Cut cut;
    private final Facades.Style style;
    // stair well: runs along z (or x), "a" is the coordinate along it and "b" across it
    private boolean stairs;
    private boolean alongZ;
    private int a0;
    private int b0;
    private int lane;
    private Block step;
    private Direction ladder;
    private int ladderX;
    private int ladderZ;

    public Building(int x0, int z0, int x1, int z1, int ground, int height, int floors, Facades.Style style, Cut cut) {
        this.x0 = x0;
        this.z0 = z0;
        this.x1 = x1;
        this.z1 = z1;
        this.ground = ground;
        this.height = height;
        this.floors = floors;
        this.style = style;
        this.cut = cut;
        this.seed = x0 * 31 + z0;
    }

    /** A stair well with two flights of the given width; "a" is where the flights begin. */
    public Building stairs(boolean alongZ, int a0, int b0, int lane, Block step) {
        this.stairs = true;
        this.alongZ = alongZ;
        this.a0 = a0;
        this.b0 = b0;
        this.lane = lane;
        this.step = step;
        return this;
    }

    /** Small houses have a ladder to the roof instead; the wall behind it is on the side away from "out". */
    public Building ladder(int x, int z, Direction out) {
        this.ladder = out;
        this.ladderX = x;
        this.ladderZ = z;
        return this;
    }

    public boolean contains(int x, int z) {
        return x >= this.x0 && x <= this.x1 && z >= this.z0 && z <= this.z1 && this.cut.in(x, z);
    }

    public boolean edge(int x, int z) {
        return contains(x, z) && !(contains(x + 1, z) && contains(x - 1, z) && contains(x, z + 1) && contains(x, z - 1));
    }

    private boolean secondRing(int x, int z) {
        if (!contains(x, z) || edge(x, z)) {
            return false;
        }
        for (int i = 0; i < 9; i++) {
            if (edge(x + i % 3 - 1, z + i / 3 - 1)) {
                return true;
            }
        }
        return false;
    }

    /** Open for furniture. */
    public boolean room(int x, int z) {
        return contains(x, z) && !edge(x, z) && !(this.style.deep() && secondRing(x, z)) && !nearStairs(x, z);
    }

    public boolean interior(int x, int z) {
        return contains(x, z) && !edge(x, z) && !(this.style.deep() && secondRing(x, z));
    }

    private int run() {
        return Math.max(this.ground, this.height);
    }

    private boolean nearStairs(int x, int z) {
        if (this.ladder != null && Math.abs(x - this.ladderX) <= 1 && Math.abs(z - this.ladderZ) <= 1) {
            return true;
        }
        if (!this.stairs) {
            return false;
        }
        int a = this.alongZ ? z : x;
        int b = this.alongZ ? x : z;
        return a >= this.a0 - 3 && a <= this.a0 + run() + 2 && b >= this.b0 - 2 && b <= this.b0 + 2 * this.lane + 1;
    }

    /** The floor block level of a storey; the level after the last one is the roof. */
    public int level(int storey) {
        return Pen.STREET + (storey == 0 ? 0 : this.ground + (storey - 1) * this.height);
    }

    public BlockState pillar() {
        return this.style.core();
    }

    public int roof() {
        return level(this.floors);
    }

    public void draw(Pen p) {
        int roof = roof();
        for (int z = this.z0; z <= this.z1; z++) {
            for (int x = this.x0; x <= this.x1; x++) {
                if (!contains(x, z)) {
                    continue;
                }
                p.fill(x, Pen.STREET - 3, z, x, Pen.STREET - 1, z, Blocks.SMOOTH_STONE);
                boolean outer = edge(x, z);
                boolean second = !outer && this.style.deep() && secondRing(x, z);
                boolean sideX = !contains(x + 1, z) || !contains(x - 1, z);
                boolean sideZ = !contains(x, z + 1) || !contains(x, z - 1);
                if (second) {
                    sideX = edge(x + 1, z) || edge(x - 1, z);
                    sideZ = edge(x, z + 1) || edge(x, z - 1);
                }
                boolean corner = sideX == sideZ;
                int u = sideX ? z : x;
                for (int f = 0; f < this.floors; f++) {
                    int base = level(f);
                    int tall = level(f + 1) - base;
                    p.set(x, base, z, this.style.floor());
                    for (int fy = outer || second ? 0 : 1; fy < tall; fy++) {
                        BlockState s = outer || second && fy > 0 ? this.style.wall(this, u, base + fy, f, fy, tall, corner, second) : null;
                        if (s != null || fy > 0) {
                            p.set(x, base + fy, z, s != null ? s : Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                p.set(x, roof, z, outer ? this.style.trim() : this.style.roofing(this.seed));
                if (outer) {
                    p.set(x, roof + 1, z, this.style.trim());
                }
            }
        }
        if (this.stairs) {
            drawStairs(p);
        }
        if (this.ladder != null) {
            p.fill(this.ladderX, Pen.STREET + 1, this.ladderZ, this.ladderX, roof, this.ladderZ, Pen.ladder(this.ladder));
            int bx = this.ladderX - this.ladder.getStepX();
            int bz = this.ladderZ - this.ladder.getStepZ();
            p.fill(bx, Pen.STREET + 1, bz, bx, roof, bz, this.style.core());
        }
    }

    /** Set a block beside the facade, one cell outside, where no other building stands. */
    public void ledge(Pen p, int y, BlockState s) {
        for (int z = this.z0 - 1; z <= this.z1 + 1; z++) {
            for (int x = this.x0 - 1; x <= this.x1 + 1; x++) {
                if (outside(p, x, z, 1)) {
                    p.add(x, y, z, s);
                }
            }
        }
    }

    /** Not in any building but within d of this one. */
    public boolean outside(Pen p, int x, int z, int d) {
        if (p.built(x, z)) {
            return false;
        }
        for (int i = -d; i <= d; i++) {
            for (int j = -d; j <= d; j++) {
                if (contains(x + i, z + j)) {
                    return true;
                }
            }
        }
        return false;
    }

    private int px(int a, int b) {
        return this.alongZ ? b : a;
    }

    private int pz(int a, int b) {
        return this.alongZ ? a : b;
    }

    private void drawStairs(Pen p) {
        int run = run();
        int width = 2 * this.lane;
        Direction plus = this.alongZ ? Direction.SOUTH : Direction.EAST;
        BlockState wall = this.style.core();
        for (int f = 0; f < this.floors; f++) {
            for (int b : new int[] {this.b0 - 1, this.b0 + width}) {
                for (int a = this.a0; a < this.a0 + run; a++) {
                    if (interior(px(a, b), pz(a, b))) {
                        p.fill(px(a, b), level(f) + 1, pz(a, b), px(a, b), level(f + 1) - 1, pz(a, b), wall);
                        if (a == this.a0 || a == this.a0 + run - 1) {
                            p.set(px(a, b), level(f) + 3, pz(a, b), Blocks.PEARLESCENT_FROGLIGHT);
                        }
                    }
                }
            }
        }
        for (int f = 0; f < this.floors; f++) {
            int n = level(f + 1) - level(f);
            boolean forward = f % 2 == 0;
            for (int i = 0; i < n; i++) {
                int a = forward ? this.a0 + run - n + i : this.a0 + n - 1 - i;
                int y = level(f) + 1 + i;
                for (int w = 0; w < this.lane; w++) {
                    int b = this.b0 + w + (forward ? 0 : this.lane);
                    int x = px(a, b);
                    int z = pz(a, b);
                    p.air(x, y + 1, z, x, Math.max(y + 3, level(f + 1)), z);
                    p.set(x, y, z, Pen.stair(this.step, forward ? plus : plus.getOpposite()));
                    if (i > 0) {
                        p.set(x, y - 1, z, wall);
                    } else {
                        p.set(x, level(f + 1) + 1, z, Blocks.IRON_BARS);
                    }
                }
            }
        }
        penthouse(p, run, width, wall);
    }

    /** The little house on the roof where the stairs come out. */
    private void penthouse(Pen p, int run, int width, BlockState wall) {
        int roof = roof();
        int landing = this.floors % 2 == 1 ? this.a0 + run : this.a0 - 1;
        for (int a = this.a0 - 2; a <= this.a0 + run + 1; a++) {
            for (int b = this.b0 - 1; b <= this.b0 + width; b++) {
                int x = px(a, b);
                int z = pz(a, b);
                if (!contains(x, z)) {
                    continue;
                }
                boolean side = a == this.a0 - 2 || a == this.a0 + run + 1 || b == this.b0 - 1 || b == this.b0 + width;
                if (side) {
                    boolean gap = a == landing && !edge(x, z);
                    p.fill(x, roof + (gap ? 3 : 1), z, x, roof + 3, z, wall);
                    if (gap) {
                        p.air(x, roof + 1, z, x, roof + 2, z);
                    }
                }
                p.set(x, roof + 4, z, a == landing && b == this.b0 + this.lane ? Blocks.SEA_LANTERN.defaultBlockState() : this.style.trim());
            }
        }
    }

    /**
     * An opening in the street wall, "out" is the way out of the building and t the first cell along the wall.
     * A null door block leaves a wide open shop front.
     */
    public Building entrance(Pen p, Direction out, int t, int width, Block door) {
        boolean alongX = out.getAxis() == Direction.Axis.Z;
        for (int w = 0; w < width; w++) {
            int x = alongX ? t + w : out == Direction.EAST ? this.x1 : this.x0;
            int z = alongX ? out == Direction.SOUTH ? this.z1 : this.z0 : t + w;
            while (!contains(x, z)) {
                x -= out.getStepX();
                z -= out.getStepZ();
            }
            int tall = door == null ? 3 : 2;
            int sx = x + out.getStepX();
            int sz = z + out.getStepZ();
            for (int k = 0; k < 3; k++) {
                if (!p.built(sx, sz)) {
                    p.air(sx, Pen.STREET + 1, sz, sx, Pen.STREET + tall, sz);
                    p.keepClear(sx, sz);
                }
                sx += out.getStepX();
                sz += out.getStepZ();
            }
            int doorX = x;
            int doorZ = z;
            for (int k = 0; k < 4; k++) {
                p.air(x, Pen.STREET + 1, z, x, Pen.STREET + tall, z);
                p.keepClear(x, z);
                x -= out.getStepX();
                z -= out.getStepZ();
                if (interior(x, z)) {
                    p.keepClear(x, z);
                    break;
                }
            }
            if (door != null) {
                boolean right = w == 1 == (out == Direction.NORTH || out == Direction.EAST);
                p.door(doorX, Pen.STREET + 1, doorZ, door, out.getOpposite(), right ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
            }
        }
        return this;
    }
}
