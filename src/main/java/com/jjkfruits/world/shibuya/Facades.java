package com.jjkfruits.world.shibuya;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** What the walls of the buildings look like. */
public final class Facades {
    /**
     * One look: the wall block, the shop front on the ground, floors and roof. A deep style may leave the outer
     * wall open (null) and answers a second time for the wall one block further in.
     */
    public record Style(Pattern pattern, Pattern shop, boolean deep, Block trimBlock, Block floorBlock, Block coreBlock) {
        BlockState wall(Building b, int u, int y, int floor, int fy, int tall, boolean corner, boolean second) {
            Block s = (floor == 0 ? this.shop : this.pattern).at(b, u, floor, fy, tall, corner, second);
            return s == null ? null : s.defaultBlockState();
        }

        BlockState floor() {
            return this.floorBlock.defaultBlockState();
        }

        BlockState trim() {
            return this.trimBlock.defaultBlockState();
        }

        BlockState roofing(int seed) {
            return Pen.pick(seed, Blocks.LIGHT_GRAY_CONCRETE, Blocks.GREEN_TERRACOTTA, Blocks.CYAN_TERRACOTTA, Blocks.SMOOTH_STONE, Blocks.GRAY_CONCRETE).defaultBlockState();
        }

        BlockState core() {
            return this.coreBlock.defaultBlockState();
        }
    }

    public interface Pattern {
        Block at(Building b, int u, int floor, int fy, int tall, boolean corner, boolean second);
    }

    private Facades() {
    }

    /** Window glass: some rooms are clear, some dark, some have a drawn blind with the light on behind it. */
    public static Block pane(Building b, int u, int floor, Block plain) {
        int h = Pen.hash(b.seed + u, floor, 11) % 20;
        return h < 3 ? Blocks.OCHRE_FROGLIGHT : h == 3 ? Blocks.PEARLESCENT_FROGLIGHT : h < 7 ? Blocks.TINTED_GLASS : h < 10 ? Blocks.YELLOW_STAINED_GLASS : h < 12 ? Blocks.WHITE_STAINED_GLASS : plain;
    }

    /** Big shop windows between posts, a dark band for the signs above. */
    public static Pattern shopFront(Block post, Block band, Block glass) {
        return (b, u, floor, fy, tall, corner, second) -> fy == 0 ? post
            : fy == tall - 1 ? band
            : corner || Math.floorMod(u, 6) == 0 ? post
            : fy == tall - 2 ? Blocks.BLACK_CONCRETE : glass;
    }

    /** Glass from slab to slab with thin posts. */
    public static Pattern curtain(Block glass, Block other, Block post, Block slab, int every) {
        return (b, u, floor, fy, tall, corner, second) -> fy == 0 ? slab
            : Math.floorMod(u, every) == 0 ? post
            : Pen.hash(b.seed + Math.floorDiv(u, every), floor, 5) % 12 == 0 ? Blocks.TINTED_GLASS
            : Pen.hash(b.seed + Math.floorDiv(u, every), floor, 5) % 12 == 1 ? Blocks.OCHRE_FROGLIGHT
            : Pen.hash(Math.floorDiv(u, every), floor, 6) % 4 == 0 ? other : glass;
    }

    /** Level bands of wall and window. */
    public static Pattern ribbon(Block wall, Block line, Block glass, int sill) {
        return (b, u, floor, fy, tall, corner, second) -> fy < sill ? wall
            : fy == tall - 1 && tall > 4 ? line
            : Math.floorMod(u, 5) == 0 ? line : pane(b, Math.floorDiv(u, 5), floor, glass);
    }

    /** Single windows in a solid wall. */
    public static Pattern holes(Block wall, Block frame, Block glass, int every, int width) {
        return (b, u, floor, fy, tall, corner, second) -> {
            int m = Math.floorMod(u, every);
            boolean window = !corner && m >= 1 && m <= width;
            return fy == 0 ? frame : window && fy == 1 ? wall : window && fy < tall - (tall > 4 ? 1 : 0) ? pane(b, Math.floorDiv(u, every), floor, glass) : wall;
        };
    }

    /** Upright fins with glass set back between them. */
    public static Pattern fins(Block fin, Block slab, Block glass, int every) {
        return (b, u, floor, fy, tall, corner, second) -> {
            boolean post = corner || Math.floorMod(u, every) == 0;
            if (second) {
                return post || fy == 0 ? slab : pane(b, Math.floorDiv(u, every), floor, glass);
            }
            return post ? fin : fy == 0 ? slab : null;
        };
    }

    /** Heavy brick piers, stone lintels, windows set back behind sills. */
    public static Pattern store(Block brick, Block stone, Block glass) {
        return (b, u, floor, fy, tall, corner, second) -> {
            int m = Math.floorMod(u, 6);
            boolean pier = corner || m == 0;
            boolean mullion = m == 3;
            if (second) {
                return pier ? brick : mullion ? Blocks.POLISHED_BLACKSTONE : pane(b, Math.floorDiv(u, 6), floor, glass);
            }
            if (fy == 0) {
                return stone;
            }
            return pier || fy == 1 ? brick : fy == tall - 1 ? stone : null;
        };
    }

    public static Style style(Pattern pattern, Pattern shop, Block trim, Block floor, Block core) {
        return new Style(pattern, shop, false, trim, floor, core);
    }

    public static Style deep(Pattern pattern, Pattern shop, Block trim, Block floor, Block core) {
        return new Style(pattern, shop, true, trim, floor, core);
    }
}
