package com.jjkfruits.world.shibuya;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Furniture. Every room is tiled with small groups that leave paths of two blocks between them. */
public final class Rooms {
    public static final Block[] WOOL = {
        Blocks.WHITE_WOOL, Blocks.RED_WOOL, Blocks.BLACK_WOOL, Blocks.LIGHT_BLUE_WOOL, Blocks.PINK_WOOL, Blocks.YELLOW_WOOL, Blocks.GREEN_WOOL, Blocks.PURPLE_WOOL
    };
    private static final Block[] GOODS = {
        Blocks.ORANGE_GLAZED_TERRACOTTA, Blocks.LIME_GLAZED_TERRACOTTA, Blocks.LIGHT_BLUE_GLAZED_TERRACOTTA, Blocks.RED_GLAZED_TERRACOTTA,
        Blocks.YELLOW_GLAZED_TERRACOTTA, Blocks.PINK_GLAZED_TERRACOTTA
    };

    /** Draws one group; the 4 x 3 cells from x, z on are free. y is the first level above the floor. */
    public interface Group {
        void draw(Pen p, int x, int y, int z, int h);
    }

    private Rooms() {
    }

    public static void furnish(Pen p, Building b, int storey, Group group, Block carpet, boolean tubes) {
        int y = b.level(storey) + 1;
        int top = b.level(storey + 1) - 1;
        for (int z = b.z0; z <= b.z1; z++) {
            for (int x = b.x0; x <= b.x1; x++) {
                if (!b.interior(x, z)) {
                    continue;
                }
                if (carpet != null && b.room(x, z) && !(storey == 0 && p.isClear(x, z))) {
                    p.add(x, y, z, carpet);
                }
                if ((x - b.x0) % 12 == 6 && (z - b.z0) % 10 == 5 && b.room(x, z) && b.room(x + 1, z) && b.room(x - 1, z) && !(storey == 0 && p.isClear(x, z))) {
                    p.fill(x, y, z, x, top, z, b.pillar());
                    p.set(x, y + 2, z, Blocks.PEARLESCENT_FROGLIGHT);
                    continue;
                }
                int i = Math.floorMod(x - b.x0, 7);
                int j = Math.floorMod(z - b.z0, 5);
                if (tubes) {
                    if (j == 2 && i >= 2 && i <= 4 && b.room(x, z)) {
                        p.set(x, top, z, Pen.rod(Direction.EAST));
                    }
                } else if (j == 2 && i == 3 && b.room(x, z)) {
                    p.set(x, top, z, Pen.hanging(Blocks.LANTERN));
                }
            }
        }
        Block rug = Pen.pick(Pen.hash(b.seed, storey, 31), Blocks.LIGHT_GRAY_CARPET, Blocks.RED_CARPET, Blocks.CYAN_CARPET, Blocks.PINK_CARPET, Blocks.YELLOW_CARPET, Blocks.GREEN_CARPET, Blocks.BLUE_CARPET);
        for (int z = b.z0 + 2; z <= b.z1 - 2; z += 5) {
            for (int x = b.x0 + 2; x <= b.x1 - 2; x += 6) {
                if (free(p, b, storey, x, z, 4, 3)) {
                    if (carpet == null) {
                        p.fill(x, y, z, x + 3, y, z + 2, rug);
                    }
                    group.draw(p, x, y, z, Pen.hash(x, y, z));
                }
            }
        }
    }

    public static boolean free(Pen p, Building b, int storey, int x, int z, int w, int d) {
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < d; j++) {
                if (!b.room(x + i, z + j) || storey == 0 && p.isClear(x + i, z + j)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Clothes: rails, folded piles, a mirror. */
    public static void fashion(Pen p, int x, int y, int z, int h) {
        if (h % 3 == 0) {
            for (int i = 0; i < 3; i++) {
                p.set(x + i, y, z + 1, Pen.slabTop(Blocks.SMOOTH_QUARTZ_SLAB));
                p.set(x + i, y + 1, z + 1, Pen.pick(h + i * 7, Blocks.WHITE_CARPET, Blocks.PINK_CARPET, Blocks.BLACK_CARPET, Blocks.LIGHT_BLUE_CARPET));
            }
        } else if (h % 3 == 1) {
            p.set(x, y, z, Blocks.IRON_BARS);
            p.set(x, y + 1, z, Blocks.IRON_BARS);
            p.set(x + 1, y + 1, z, Pen.pick(h, WOOL));
            p.set(x + 2, y + 1, z, Pen.pick(h / 3, WOOL));
            p.set(x + 1, y, z, Pen.pick(h, WOOL));
            p.set(x + 2, y, z, Pen.pick(h / 3, WOOL));
            p.set(x + 3, y, z, Blocks.IRON_BARS);
            p.set(x + 3, y + 1, z, Blocks.IRON_BARS);
        } else {
            p.set(x + 1, y, z + 1, Blocks.POLISHED_BLACKSTONE);
            p.set(x + 1, y + 1, z + 1, Pen.pick(h, WOOL));
            p.set(x + 3, y, z + 1, Blocks.POLISHED_BLACKSTONE);
            p.set(x + 3, y + 1, z + 1, Pen.pick(h / 5, WOOL));
        }
    }

    /** Food shelves and a cold cabinet with light. */
    public static void store(Pen p, int x, int y, int z, int h) {
        for (int i = 0; i < 3; i++) {
            if (h % 4 == 0) {
                p.set(x + i, y, z, Blocks.WHITE_CONCRETE);
                p.set(x + i, y + 1, z, i == 1 ? Blocks.SEA_LANTERN : Blocks.LIGHT_BLUE_STAINED_GLASS);
            } else {
                p.set(x + i, y, z, Pen.pick(h + i * 11, GOODS));
                p.set(x + i, y + 1, z, Pen.pick(h + i * 5, GOODS));
            }
        }
    }

    public static void arcade(Pen p, int x, int y, int z, int h) {
        if (h % 5 == 0) {
            // a crane game
            p.fill(x + 1, y, z, x + 2, y, z + 1, Pen.pick(h, Blocks.MAGENTA_CONCRETE, Blocks.CYAN_CONCRETE, Blocks.YELLOW_CONCRETE));
            p.fill(x + 1, y + 1, z, x + 2, y + 1, z + 1, Blocks.GLASS);
            p.set(x + 1, y + 1, z + 1, Pen.pick(h / 5, WOOL));
            p.fill(x + 1, y + 2, z, x + 2, y + 2, z + 1, Blocks.PEARLESCENT_FROGLIGHT);
            return;
        }
        for (int i = 0; i < 4; i++) {
            if (i == 2) {
                continue;
            }
            p.set(x + i, y, z, Blocks.BLACK_CONCRETE);
            p.set(x + i, y + 1, z, Pen.pick(h + i * 3, Blocks.VERDANT_FROGLIGHT, Blocks.PEARLESCENT_FROGLIGHT, Blocks.SEA_LANTERN, Blocks.OCHRE_FROGLIGHT));
            p.set(x + i, y + 2, z, Pen.pick(h + i, Blocks.PURPLE_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.RED_CONCRETE));
            p.set(x + i, y, z + 1, Pen.stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.SOUTH));
        }
    }

    public static void cafe(Pen p, int x, int y, int z, int h) {
        p.set(x, y, z + 1, Pen.stair(Blocks.DARK_OAK_STAIRS, Direction.WEST));
        p.set(x + 1, y, z + 1, Pen.slabTop(Blocks.BIRCH_SLAB));
        p.set(x + 2, y, z + 1, Pen.stair(Blocks.DARK_OAK_STAIRS, Direction.EAST));
        p.set(x + 1, y + 1, z + 1, h % 3 == 0 ? Blocks.POTTED_AZURE_BLUET : h % 3 == 1 ? Blocks.CAKE : Blocks.CANDLE);
    }

    public static void office(Pen p, int x, int y, int z, int h) {
        for (int i = 0; i < 3; i++) {
            p.set(x + i, y, z + 1, Pen.slabTop(i == 1 ? Blocks.SMOOTH_QUARTZ_SLAB : Blocks.SMOOTH_STONE_SLAB));
        }
        p.set(x, y + 1, z + 1, Pen.flap(Blocks.IRON_TRAPDOOR, Direction.SOUTH));
        p.set(x + 2, y + 1, z + 1, Pen.flap(Blocks.IRON_TRAPDOOR, Direction.SOUTH));
        p.set(x, y, z + 2, Pen.stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.SOUTH));
        p.set(x + 2, y, z + 2, Pen.stair(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.SOUTH));
        if (h % 4 == 0) {
            p.set(x + 3, y, z + 1, Blocks.MOSS_BLOCK);
            p.set(x + 3, y + 1, z + 1, Blocks.AZALEA);
        } else if (h % 4 == 1) {
            p.set(x + 3, y, z + 1, Blocks.BOOKSHELF);
        }
    }

    public static void books(Pen p, int x, int y, int z, int h) {
        p.fill(x, y, z, x + 3, y + 1, z, Blocks.BOOKSHELF);
        if (h % 3 == 0) {
            p.set(x + 1, y, z + 2, Pen.stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH));
        }
    }

    /** A bar corner: high counter, stools, coloured light. */
    public static void bar(Pen p, int x, int y, int z, int h) {
        p.fill(x, y, z, x + 3, y, z, Blocks.DARK_OAK_PLANKS);
        p.set(x, y + 1, z, Pen.pick(h, Blocks.CANDLE, Blocks.POTTED_FERN, Blocks.POTTED_RED_TULIP));
        for (int i = 0; i < 4; i += 2) {
            p.set(x + i, y, z + 1, Blocks.SPRUCE_FENCE);
            p.set(x + i, y + 1, z + 1, Blocks.RED_CARPET);
        }
    }

    /** Singing booth: sofa, low table, screen. */
    public static void booth(Pen p, int x, int y, int z, int h) {
        Block wall = Pen.pick(h, Blocks.PURPLE_CONCRETE, Blocks.MAGENTA_CONCRETE, Blocks.BLUE_CONCRETE);
        p.fill(x, y, z, x + 3, y + 1, z, wall);
        p.set(x + 1, y + 1, z, Blocks.PEARLESCENT_FROGLIGHT);
        p.set(x + 1, y, z + 2, Pen.stair(Blocks.NETHER_BRICK_STAIRS, Direction.SOUTH));
        p.set(x + 2, y, z + 2, Pen.stair(Blocks.NETHER_BRICK_STAIRS, Direction.SOUTH));
    }

    public static void flat(Pen p, int x, int y, int z, int h) {
        if (h % 2 == 0) {
            // a futon on a low frame, a chest of drawers
            p.fill(x, y, z, x + 1, y, z, Blocks.SMOOTH_QUARTZ_SLAB);
            p.fill(x, y, z + 1, x + 1, y, z + 2, Pen.pick(h, Blocks.RED_NETHER_BRICK_SLAB, Blocks.DARK_PRISMARINE_SLAB, Blocks.PURPUR_SLAB));
            p.set(x + 3, y, z, Blocks.STRIPPED_SPRUCE_WOOD);
            p.set(x + 3, y + 1, z, Blocks.POTTED_BLUE_ORCHID);
        } else {
            // kitchen
            p.fill(x, y, z, x + 3, y, z, Blocks.SMOOTH_QUARTZ);
            p.set(x + 1, y, z, Blocks.CAULDRON);
            p.set(x + 3, y, z, Blocks.IRON_BLOCK);
            p.set(x + 3, y + 1, z, Blocks.IRON_BLOCK);
            p.set(x + 1, y, z + 2, Pen.slabTop(Blocks.OAK_SLAB));
            p.set(x, y, z + 2, Pen.stair(Blocks.OAK_STAIRS, Direction.WEST));
            p.set(x + 2, y, z + 2, Pen.stair(Blocks.OAK_STAIRS, Direction.EAST));
        }
    }
}
