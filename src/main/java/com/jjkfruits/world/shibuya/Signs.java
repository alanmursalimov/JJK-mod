package com.jjkfruits.world.shibuya;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Shop signs and video walls. The marks on them are made up and mean nothing. */
public final class Signs {
    /** A picture: the block at column u, row v (from the bottom) of a w x h wall. */
    public interface Picture {
        Block at(int u, int v, int w, int h);
    }

    /** Background, mark, border. At least one of them shines. */
    private static final Block[][] COLOURS = {
        {Blocks.RED_CONCRETE, Blocks.SEA_LANTERN, Blocks.WHITE_CONCRETE},
        {Blocks.OCHRE_FROGLIGHT, Blocks.PURPLE_CONCRETE, Blocks.ORANGE_CONCRETE},
        {Blocks.BLUE_CONCRETE, Blocks.OCHRE_FROGLIGHT, Blocks.LIGHT_BLUE_CONCRETE},
        {Blocks.PEARLESCENT_FROGLIGHT, Blocks.MAGENTA_CONCRETE, Blocks.PURPLE_CONCRETE},
        {Blocks.BLACK_CONCRETE, Blocks.SHROOMLIGHT, Blocks.ORANGE_CONCRETE},
        {Blocks.SEA_LANTERN, Blocks.BLUE_CONCRETE, Blocks.CYAN_CONCRETE},
        {Blocks.GREEN_CONCRETE, Blocks.VERDANT_FROGLIGHT, Blocks.LIME_CONCRETE},
        {Blocks.VERDANT_FROGLIGHT, Blocks.GREEN_CONCRETE, Blocks.WHITE_CONCRETE},
        {Blocks.PURPLE_CONCRETE, Blocks.PEARLESCENT_FROGLIGHT, Blocks.PINK_CONCRETE},
        {Blocks.SHROOMLIGHT, Blocks.RED_CONCRETE, Blocks.YELLOW_CONCRETE},
        {Blocks.WHITE_CONCRETE, Blocks.RED_CONCRETE, Blocks.SEA_LANTERN},
        {Blocks.CYAN_CONCRETE, Blocks.SEA_LANTERN, Blocks.WHITE_CONCRETE},
    };

    private Signs() {
    }

    /** A sign standing out from a wall: (x, z) is the first cell in front of the wall. */
    public static void blade(Pen p, int x, int z, Direction out, int y, int w, int h, int seed) {
        Block[] col = Pen.pick(Pen.hash(seed, 1, 2), COLOURS);
        for (int u = 0; u < w; u++) {
            for (int v = 0; v < h; v++) {
                p.set(x + out.getStepX() * u, y + v, z + out.getStepZ() * u, cell(col, u, v, w, h, seed));
            }
        }
    }

    /** A flat sign: starts at (x, y, z) and runs along the given side. */
    public static void board(Pen p, int x, int y, int z, Direction along, int w, int h, int seed) {
        Block[] col = Pen.pick(Pen.hash(seed, 3, 4), COLOURS);
        for (int u = 0; u < w; u++) {
            for (int v = 0; v < h; v++) {
                p.set(x + along.getStepX() * u, y + v, z + along.getStepZ() * u, cell(col, u, v, w, h, seed));
            }
        }
    }

    /** One cell of a long flat sign; used where the wall it hangs on is stepped. */
    public static Block strip(int u, int w, int h, int seed, int v) {
        return cell(Pen.pick(Pen.hash(seed, 3, 4), COLOURS), u, v, w, h, seed);
    }

    private static Block cell(Block[] col, int u, int v, int w, int h, int seed) {
        boolean narrow = w <= 3 || h <= 3;
        if (narrow) {
            // three wide: marks fill the width, a border only at the ends
            int along = w <= 3 ? v : u;
            int length = w <= 3 ? h : w;
            int across = w <= 3 ? u : v;
            int wide = w <= 3 ? w : h;
            if (along == 0 || along == length - 1) {
                return col[2];
            }
            int m = (along - 1) % 4;
            return m == 3 ? col[0] : mark(seed + (along - 1) / 4, Math.min(across, wide - 1 - across), m, 3) ? col[1] : col[0];
        }
        if (u == 0 || v == 0 || u == w - 1 || v == h - 1) {
            return col[2];
        }
        // square marks of 5 x 5, or 3 x 3 on small signs, stacked along the longer side
        int size = Math.min(w, h) - 2 >= 5 ? 5 : 3;
        int iu = u - 1 - (h >= w ? (w - 2 - size) / 2 : 0);
        int iv = v - 1 - (w > h ? (h - 2 - size) / 2 : 0);
        int k = h >= w ? Math.floorDiv(iv, size + 1) : Math.floorDiv(iu, size + 1);
        int a = h >= w ? iu : Math.floorMod(iu, size + 1);
        int b = h >= w ? Math.floorMod(iv, size + 1) : iv;
        int last = h >= w ? (h - 2 + 1) / (size + 1) : (w - 2 + 1) / (size + 1);
        if (a < 0 || b < 0 || a >= size || b >= size || k >= last) {
            return col[0];
        }
        return mark(seed + k, Math.min(a, size - 1 - a), b, size) ? col[1] : col[0];
    }

    /** A made-up symbol, mirrored left to right. */
    private static boolean mark(int seed, int a, int b, int size) {
        int h = Pen.hash(seed, 9, 9);
        // small marks never become a cross: with both corners empty the first one is filled
        boolean bit = (h >> (a * size + b) & 1) == 1 || size == 3 && a == 0 && b == 0 && (h & 5) == 0;
        // a stem or a bar keeps the symbol in one piece
        return bit || (h >> 20 & 1) == 0 && a == size / 2 || (h >> 20 & 1) == 1 && b == size / 2;
    }

    /**
     * A video wall on a flat facade that looks north or south: the picture in lights and concrete, tinted glass of the same
     * colours before it, a black frame. z is the first cell in front of the facade.
     */
    public static void screen(Pen p, int x, int y, int z, Direction along, Direction out, int w, int h, Picture picture) {
        for (int u = -1; u <= w; u++) {
            for (int v = -1; v <= h; v++) {
                int bx = x + along.getStepX() * u;
                int bz = z + along.getStepZ() * u;
                int fx = bx + out.getStepX();
                int fz = bz + out.getStepZ();
                boolean frame = u < 0 || v < 0 || u == w || v == h;
                Block colour = frame ? Blocks.POLISHED_BLACKSTONE : picture.at(u, v, w, h);
                p.set(bx, y + v, bz, frame ? Blocks.BLACK_CONCRETE : behind(colour));
                p.set(fx, y + v, fz, colour);
                if (u % 4 == 1 && v % 4 == 1) {
                    p.add(fx + out.getStepX(), y + v, fz + out.getStepZ(), Pen.glow(15));
                }
            }
        }
    }

    /** What shines through a tinted pane. */
    private static Block behind(Block glass) {
        return glass == Blocks.WHITE_STAINED_GLASS ? Blocks.SEA_LANTERN : glass == Blocks.YELLOW_STAINED_GLASS ? Blocks.OCHRE_FROGLIGHT
            : glass == Blocks.ORANGE_STAINED_GLASS ? Blocks.ORANGE_CONCRETE : glass == Blocks.RED_STAINED_GLASS ? Blocks.RED_CONCRETE
            : glass == Blocks.PINK_STAINED_GLASS ? Blocks.PINK_CONCRETE : glass == Blocks.MAGENTA_STAINED_GLASS ? Blocks.MAGENTA_CONCRETE
            : glass == Blocks.PURPLE_STAINED_GLASS ? Blocks.PURPLE_CONCRETE : glass == Blocks.BLUE_STAINED_GLASS ? Blocks.BLUE_CONCRETE
            : glass == Blocks.LIGHT_BLUE_STAINED_GLASS ? Blocks.LIGHT_BLUE_CONCRETE : glass == Blocks.CYAN_STAINED_GLASS ? Blocks.CYAN_CONCRETE
            : glass == Blocks.LIME_STAINED_GLASS ? Blocks.LIME_CONCRETE : Blocks.BLACK_CONCRETE;
    }

    /** A red sun over waves. */
    public static Block tide(int u, int v, int w, int h) {
        double x = u - w * 0.62;
        double y = v - h * 0.66;
        double wave = h * 0.36 + Math.sin(u * 0.55) * 1.6 + Math.sin(u * 0.23 + 1) * 1.4;
        if (v < wave - 6) {
            return Blocks.BLUE_STAINED_GLASS;
        }
        if (v < wave - 3) {
            return (u + v) % 5 == 0 ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.CYAN_STAINED_GLASS;
        }
        if (v < wave - 1) {
            return Blocks.LIGHT_BLUE_STAINED_GLASS;
        }
        if (v < wave) {
            return Blocks.WHITE_STAINED_GLASS;
        }
        double r = Math.sqrt(x * x + y * y);
        return r < h * 0.21 ? Blocks.RED_STAINED_GLASS : r < h * 0.27 ? Blocks.ORANGE_STAINED_GLASS
            : v > h * 0.85 ? Blocks.PURPLE_STAINED_GLASS : v > h * 0.62 ? Blocks.MAGENTA_STAINED_GLASS : Blocks.PINK_STAINED_GLASS;
    }

    /** A huge slit eye in a whirl of colour. */
    public static Block eye(int u, int v, int w, int h) {
        double x = (u - (w - 1) / 2.0) / (w / 2.0);
        double y = (v - (h - 1) / 2.0) / (w / 2.0);
        double lid = 0.68 * (1 - x * x);
        double r = Math.hypot(x, y);
        if (Math.abs(y) < lid) {
            return Math.abs(x) < 0.12 - Math.abs(y) * 0.1 ? Blocks.BLACK_STAINED_GLASS : r < 0.34 ? Blocks.YELLOW_STAINED_GLASS : r < 0.52 ? Blocks.ORANGE_STAINED_GLASS
                : r < 0.62 ? Blocks.RED_STAINED_GLASS : Blocks.WHITE_STAINED_GLASS;
        }
        if (Math.abs(y) < lid + 0.17) {
            return Blocks.BLACK_STAINED_GLASS;
        }
        double turn = Math.sin(Math.atan2(y, x) * 4 + r * 5);
        return turn > 0.45 ? Blocks.MAGENTA_STAINED_GLASS : turn > -0.1 ? Blocks.PURPLE_STAINED_GLASS : turn > -0.6 ? Blocks.BLUE_STAINED_GLASS : Blocks.LIGHT_BLUE_STAINED_GLASS;
    }

    /** Coloured bars like music. */
    public static Block bars(int u, int v, int w, int h) {
        double top = h * (0.35 + 0.3 * Math.sin(u / 2 * 0.9) + 0.2 * Math.sin(u / 2 * 2.3 + 1));
        if (u % 2 == 1 && w > 12 && u % 4 == 3 || v > top) {
            return v > h - 3 && u > w / 2 ? Blocks.PINK_STAINED_GLASS : Blocks.BLACK_STAINED_GLASS;
        }
        return v < h * 0.3 ? Blocks.LIME_STAINED_GLASS : v < h * 0.55 ? Blocks.YELLOW_STAINED_GLASS : v < h * 0.75 ? Blocks.ORANGE_STAINED_GLASS : Blocks.RED_STAINED_GLASS;
    }

    /** Two carp circling. */
    public static Block carp(int u, int v, int w, int h) {
        double x = u - (w - 1) / 2.0;
        double y = v - (h - 1) / 2.0;
        double r = Math.hypot(x, y) / (Math.min(w, h) / 2.0);
        double a = Math.atan2(y, x) / Math.PI;
        double along = Math.floorMod((int) ((a + 1) * 50), 50) / 50.0;
        double thick = along < 0.12 ? 0.05 + along : along < 0.6 ? 0.22 : along < 0.78 ? 0.22 - (along - 0.6) : along < 0.95 ? 0.05 + (along - 0.78) * 1.2 : 0;
        if (Math.abs(r - 0.62) < thick) {
            boolean red = a > 0;
            int spot = Pen.hash(u / 2, v / 2, 3) % 3;
            return along < 0.08 ? Blocks.YELLOW_STAINED_GLASS : red ? spot == 0 ? Blocks.WHITE_STAINED_GLASS : Blocks.RED_STAINED_GLASS : spot == 0 ? Blocks.ORANGE_STAINED_GLASS : Blocks.WHITE_STAINED_GLASS;
        }
        return Math.abs(r - 1.05) < 0.07 || Math.abs(r - 0.2) < 0.06 ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.CYAN_STAINED_GLASS;
    }
}
