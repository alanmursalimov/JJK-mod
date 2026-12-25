package com.jjkfruits.world.shibuya;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.GlazedTerracottaBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Everything that stands on streets and roofs. y is always the first free level above the ground. */
public final class Kit {
    private static final int Y = Pen.STREET + 1;

    private Kit() {
    }

    public static void lamp(Pen p, int x, int z, Direction arm) {
        if (!clear(p, x, z, 7)) {
            return;
        }
        p.set(x, Y, z, Blocks.POLISHED_BLACKSTONE);
        p.fill(x, Y + 1, z, x, Y + 6, z, Blocks.POLISHED_DEEPSLATE_WALL);
        int dx = arm.getStepX();
        int dz = arm.getStepZ();
        for (int i = 0; i < 3; i++) {
            p.add(x + dx * i, Y + 7, z + dz * i, Blocks.POLISHED_DEEPSLATE_SLAB);
        }
        p.add(x + dx * 2, Y + 6, z + dz * 2, Blocks.SEA_LANTERN);
        p.add(x + dx, Y + 6, z + dz, Blocks.POLISHED_DEEPSLATE_WALL);
        p.add(x - dx, Y + 4, z - dz, Blocks.PEARLESCENT_FROGLIGHT);
    }

    public static boolean clear(Pen p, int x, int z, int h) {
        if (p.built(x, z) || p.isClear(x, z)) {
            return false;
        }
        for (int i = 0; i < h; i++) {
            BlockState s = p.c.get(x, Y + i, z);
            if (!s.isAir() && !s.is(Blocks.SMOOTH_STONE_SLAB)) {
                return false;
            }
        }
        return true;
    }

    /** Lights lie side by side over the road; go: which one shines. */
    public static void trafficLight(Pen p, int x, int z, Direction arm, boolean go) {
        p.set(x, Y, z, Blocks.POLISHED_BLACKSTONE);
        p.fill(x, Y + 1, z, x, Y + 6, z, Blocks.POLISHED_BLACKSTONE_WALL);
        int dx = arm.getStepX();
        int dz = arm.getStepZ();
        p.fill(x + dx, Y + 6, z + dz, x + dx * 2, Y + 6, z + dz * 2, Blocks.POLISHED_BLACKSTONE_WALL);
        p.set(x + dx * 3, Y + 6, z + dz * 3, go ? Blocks.VERDANT_FROGLIGHT : Blocks.GREEN_TERRACOTTA);
        p.set(x + dx * 4, Y + 6, z + dz * 4, Blocks.YELLOW_TERRACOTTA);
        p.set(x + dx * 5, Y + 6, z + dz * 5, go ? Blocks.RED_TERRACOTTA : Blocks.SHROOMLIGHT);
        for (int i = 3; i < 6; i++) {
            p.set(x + dx * i, Y + 7, z + dz * i, Blocks.POLISHED_BLACKSTONE_SLAB);
        }
        // the light for people on foot
        p.set(x - dx, Y + 2, z - dz, go ? Blocks.SHROOMLIGHT : Blocks.VERDANT_FROGLIGHT);
    }

    public static void tree(Pen p, int x, int z, Block log, Block leaf, int trunk) {
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                if (!clear(p, x + i, z + j, 3)) {
                    return;
                }
            }
        }
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                boolean corner = i != 0 && j != 0;
                p.set(x + i, Y, z + j, corner ? Blocks.STONE_BRICK_SLAB : Blocks.MOSS_BLOCK);
            }
        }
        p.set(x + 1, Y, z + 1, Blocks.OCHRE_FROGLIGHT);
        p.set(x - 1, Y + 1, z, Blocks.AZALEA);
        crown(p, x, Y, z, log, leaf, trunk);
    }

    public static void crown(Pen p, int x, int y, int z, Block log, Block leaf, int trunk) {
        BlockState leaves = leaf.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        p.fill(x, y, z, x, y + trunk, z, log);
        for (int i = -3; i <= 3; i++) {
            for (int j = -3; j <= 3; j++) {
                for (int k = -2; k <= 2; k++) {
                    double r = i * i + j * j + k * k * 2.2;
                    if (r < 7.5 + Pen.hash(x + i, k, z + j) % 3) {
                        p.add(x + i, y + trunk + k, z + j, leaves);
                    }
                }
            }
        }
    }

    /** Drinks machine: lit window above, slot below. */
    public static void vending(Pen p, int x, int y, int z, Direction out, int seed) {
        if (!p.isAir(x, y, z) || !p.isAir(x, y + 1, z) || p.isClear(x, z)) {
            return;
        }
        p.set(x, y, z, Pen.pick(seed, Blocks.RED_CONCRETE, Blocks.WHITE_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.GREEN_CONCRETE));
        p.set(x, y + 1, z, seed % 2 == 0 ? Blocks.SEA_LANTERN : Blocks.PEARLESCENT_FROGLIGHT);
        p.set(x, y + 2, z, Pen.pick(seed, Blocks.RED_NETHER_BRICK_SLAB, Blocks.SMOOTH_QUARTZ_SLAB, Blocks.DARK_PRISMARINE_SLAB));
        p.add(x + out.getStepX(), y, z + out.getStepZ(), Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACING, out));
    }

    /** Air conditioner on a wall: (x, z) is the first cell before it. */
    public static void cooler(Pen p, int x, int y, int z, Direction out) {
        if (p.isAir(x, y, z)) {
            p.set(x, y, z, Blocks.LIGHT_GRAY_GLAZED_TERRACOTTA.defaultBlockState().setValue(GlazedTerracottaBlock.FACING, out));
            p.add(x, y - 1, z, Pen.hatch(Blocks.IRON_TRAPDOOR, true));
        }
    }

    /** Looks: body, stairs for the windscreen, slab roof. */
    private static final Block[][] PAINT = {
        {Blocks.WHITE_CONCRETE, Blocks.SMOOTH_QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ_SLAB},
        {Blocks.BLACK_CONCRETE, Blocks.POLISHED_BLACKSTONE_STAIRS, Blocks.POLISHED_BLACKSTONE_SLAB},
        {Blocks.RED_NETHER_BRICKS, Blocks.RED_NETHER_BRICK_STAIRS, Blocks.RED_NETHER_BRICK_SLAB},
        {Blocks.BAMBOO_PLANKS, Blocks.BAMBOO_STAIRS, Blocks.BAMBOO_SLAB},
        {Blocks.DARK_PRISMARINE, Blocks.DARK_PRISMARINE_STAIRS, Blocks.DARK_PRISMARINE_SLAB},
        {Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE_STAIRS, Blocks.POLISHED_ANDESITE_SLAB},
    };

    /** A car 6 long and 3 wide with its rear left corner at (x, z), driving towards "front". */
    public static void car(Pen p, int x, int y, int z, Direction front, int paint) {
        Block[] look = PAINT[paint % PAINT.length];
        Direction right = front.getClockWise();
        for (int l = 0; l < 6; l++) {
            for (int s = 0; s < 3; s++) {
                int cx = x + front.getStepX() * l + right.getStepX() * s;
                int cz = z + front.getStepZ() * l + right.getStepZ() * s;
                boolean side = s != 1;
                boolean wheel = side && (l == 1 || l == 4);
                boolean lamp = side && l == 5;
                p.set(cx, y, cz, wheel ? Blocks.BLACK_WOOL : lamp ? Blocks.OCHRE_FROGLIGHT : side && l == 0 ? Blocks.RED_GLAZED_TERRACOTTA : look[0]);
                if (l == 1 || l == 4) {
                    p.set(cx, y + 1, cz, Pen.stair(look[1], l == 1 ? front : front.getOpposite()));
                } else if (l == 2 || l == 3) {
                    p.set(cx, y + 1, cz, Blocks.BLACK_STAINED_GLASS);
                    p.set(cx, y + 2, cz, l == 2 && s == 1 && paint % PAINT.length == 3 ? Blocks.SHROOMLIGHT.defaultBlockState() : look[2].defaultBlockState());
                }
            }
        }
    }

    /** A bus 13 long, 4 wide, open doors on its left side, seats inside. */
    public static void bus(Pen p, int x, int z, Direction front, Block body, Block stripe) {
        Direction right = front.getClockWise();
        for (int l = 0; l < 13; l++) {
            for (int s = 0; s < 4; s++) {
                int cx = x + front.getStepX() * l + right.getStepX() * s;
                int cz = z + front.getStepZ() * l + right.getStepZ() * s;
                boolean end = l == 0 || l == 12;
                boolean side = s == 0 || s == 3;
                boolean door = s == 0 && (l == 3 || l == 10);
                boolean wheel = side && (l == 2 || l == 9);
                p.set(cx, Y, cz, wheel ? Blocks.BLACK_WOOL : door ? Blocks.SMOOTH_STONE_SLAB : end && side ? l == 12 ? Blocks.OCHRE_FROGLIGHT : Blocks.RED_CONCRETE : end || side ? stripe : Blocks.POLISHED_ANDESITE);
                if (end || side) {
                    if (door) {
                        p.air(cx, Y + 1, cz, cx, Y + 3, cz);
                    } else {
                        p.set(cx, Y + 1, cz, end && !side ? Blocks.BLACK_STAINED_GLASS : body);
                        p.set(cx, Y + 2, cz, end && side || l % 4 == 0 ? body : Blocks.LIGHT_GRAY_STAINED_GLASS);
                    }
                    p.set(cx, Y + 3, cz, end && !side ? Blocks.SHROOMLIGHT : body);
                } else {
                    p.air(cx, Y + 1, cz, cx, Y + 3, cz);
                    if (s == 2 && l > 3 && l < 10 && l % 2 == 0) {
                        p.set(cx, Y + 1, cz, Pen.stair(Blocks.WARPED_STAIRS, front.getOpposite()));
                    }
                    if (l % 4 == 2 && s == 1) {
                        p.set(cx, Y + 3, cz, Pen.rod(front));
                    }
                }
                p.set(cx, Y + 4, cz, end || side ? Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState() : body.defaultBlockState());
            }
        }
    }

    /** Barriers over a whole street: along x or z, with warning lights. */
    public static void barrier(Pen p, int x, int z, boolean alongX, int length) {
        for (int i = 0; i < length; i++) {
            int cx = alongX ? x + i : x;
            int cz = alongX ? z : z + i;
            if (p.built(cx, cz)) {
                continue;
            }
            p.set(cx, Y, cz, i % 4 < 2 ? Blocks.ORANGE_CONCRETE : Blocks.WHITE_CONCRETE);
            p.set(cx, Y + 1, cz, i % 8 == 3 ? Blocks.SHROOMLIGHT.defaultBlockState() : Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        }
    }

    public static void bench(Pen p, int x, int z, Direction back) {
        Direction along = back.getClockWise();
        for (int i = 0; i < 3; i++) {
            int cx = x + along.getStepX() * i;
            int cz = z + along.getStepZ() * i;
            if (clear(p, cx, cz, 2)) {
                p.set(cx, Y, cz, Pen.stair(Blocks.SPRUCE_STAIRS, back));
            }
        }
    }

    /** Water tank on legs. */
    public static void tank(Pen p, int x, int y, int z) {
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                boolean corner = (i == 0 || i == 3) && (j == 0 || j == 3);
                if (corner) {
                    p.fill(x + i, y, z + j, x + i, y + 1, z + j, Blocks.ANDESITE_WALL);
                }
                p.set(x + i, y + 2, z + j, Blocks.SMOOTH_STONE);
                if (!corner) {
                    p.fill(x + i, y + 3, z + j, x + i, y + 5, z + j, Blocks.WAXED_EXPOSED_CUT_COPPER);
                }
                p.set(x + i, y + 6, z + j, corner ? Blocks.AIR.defaultBlockState() : Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB.defaultBlockState());
            }
        }
    }

    /** Roof machines, a mast with a red light, and a tank where there is room. */
    public static void roof(Pen p, Building b, int seed) {
        int y = b.roof() + 1;
        for (int x = b.x0 + 1; x < b.x1; x++) {
            // one mast, close to the first corner that is free
            if (b.room(x, b.z0 + 1)) {
                p.fill(x, y, b.z0 + 1, x, y + 7, b.z0 + 1, Blocks.IRON_BARS);
                p.set(x, y + 8, b.z0 + 1, Blocks.SHROOMLIGHT);
                break;
            }
        }
        for (int z = b.z0 + 2; z <= b.z1 - 3; z += 5) {
            for (int x = b.x0 + 2; x <= b.x1 - 4; x += 6) {
                int h = Pen.hash(x, seed, z);
                p.add(x + 1, y + 3, z + 2, Pen.glow(11));
                if (!Rooms.free(p, b, 1, x, z, 4, 4)) {
                    continue;
                }
                if (h % 11 == 0) {
                    tank(p, x, y, z);
                } else if (h % 11 < 4) {
                    p.fill(x, y, z, x + 2, y + 1, z + 1, Blocks.LIGHT_GRAY_CONCRETE);
                    p.set(x, y + 1, z + 1, Blocks.LIGHT_GRAY_GLAZED_TERRACOTTA);
                    p.set(x + 2, y + 1, z + 1, Blocks.LIGHT_GRAY_GLAZED_TERRACOTTA);
                    p.fill(x, y + 2, z, x + 2, y + 2, z + 1, Pen.hatch(Blocks.IRON_TRAPDOOR, false));
                } else if (h % 11 == 4) {
                    // a skylight
                    p.fill(x, y, z, x + 3, y, z + 2, Blocks.SMOOTH_STONE);
                    p.fill(x + 1, y, z + 1, x + 2, y, z + 1, Blocks.SEA_LANTERN);
                    p.fill(x + 1, y + 1, z + 1, x + 2, y + 1, z + 1, Blocks.WHITE_STAINED_GLASS);
                } else if (h % 11 == 5) {
                    // planks to sit on under a wind break
                    p.fill(x, y, z, x + 3, y + 1, z, Blocks.CYAN_TERRACOTTA);
                    p.fill(x, y, z + 1, x + 3, y, z + 1, Pen.stair(Blocks.SPRUCE_STAIRS, Direction.NORTH));
                } else if (h % 11 == 6) {
                    p.set(x, y, z, Blocks.OCHRE_FROGLIGHT);
                    p.fill(x + 1, y, z, x + 3, y, z, Pen.axis(Blocks.QUARTZ_PILLAR, Direction.Axis.X));
                }
            }
        }
    }

    /** Lit frame with a picture on a roof edge, looking north or south. */
    public static void billboard(Pen p, int x, int y, int z, int w, int h, Direction out, Signs.Picture picture) {
        for (int i = 0; i < w; i += 3) {
            p.fill(x + i, y, z - out.getStepZ(), x + i, y + h + 1, z - out.getStepZ(), Blocks.IRON_BARS);
        }
        Signs.screen(p, x, y + 2, z, Direction.EAST, out, w, h, picture);
    }

    /**
     * The guardian of the plaza: a sitting fox of white stone with three tails and a red scarf, looking north.
     * (x, z) is the middle of its chest.
     */
    public static void guardian(Pen p, int x, int z) {
        for (int i = -5; i <= 5; i++) {
            for (int j = -4; j <= 7; j++) {
                boolean rim = Math.abs(i) == 5 || j == -4 || j == 7;
                boolean corner = Math.abs(i) == 5 && (j == -4 || j == 7);
                if (corner) {
                    p.set(x + i, Y, z + j, Blocks.OCHRE_FROGLIGHT);
                } else if (rim) {
                    p.set(x + i, Y, z + j, Pen.stair(Blocks.POLISHED_BLACKSTONE_STAIRS, i == -5 ? Direction.EAST : i == 5 ? Direction.WEST : j == -4 ? Direction.SOUTH : Direction.NORTH));
                } else {
                    p.set(x + i, Y, z + j, Blocks.POLISHED_BLACKSTONE);
                    if (Math.abs(i) <= 3 && j >= -2 && j <= 5) {
                        p.set(x + i, Y + 1, z + j, Math.abs(i) == 3 || j == -2 || j == 5 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
                    }
                }
            }
        }
        int y = Y + 2;
        Block w = Blocks.SMOOTH_QUARTZ;
        BlockState step = Pen.stair(Blocks.SMOOTH_QUARTZ_STAIRS, Direction.SOUTH);
        // hips and back, chest, front legs with paws
        p.fill(x - 2, y, z + 2, x + 2, y + 1, z + 4, w);
        p.fill(x - 2, y + 2, z + 3, x + 2, y + 2, z + 3, w);
        p.fill(x - 1, y + 2, z + 1, x + 1, y + 3, z + 4, w);
        p.fill(x - 1, y + 4, z + 1, x + 1, y + 5, z + 3, w);
        p.fill(x - 1, y + 2, z, x + 1, y + 6, z + 1, w);
        for (int i = -1; i <= 1; i += 2) {
            p.fill(x + i, y, z, x + i, y + 1, z, w);
            p.set(x + i, y, z - 1, Blocks.SMOOTH_QUARTZ_SLAB);
            p.set(x + i * 2, y, z + 1, Blocks.SMOOTH_QUARTZ_SLAB);
            p.set(x + i * 2, y + 2, z + 2, step);
        }
        // scarf
        p.fill(x - 1, y + 6, z, x + 1, y + 6, z + 2, Blocks.RED_CONCRETE);
        p.set(x, y + 5, z - 1, Blocks.RED_CONCRETE);
        p.set(x, y + 4, z - 1, Pen.slabTop(Blocks.RED_NETHER_BRICK_SLAB));
        // head, long muzzle, ears
        p.fill(x - 1, y + 7, z - 1, x + 1, y + 8, z + 2, w);
        p.set(x - 2, y + 7, z + 1, w);
        p.set(x + 2, y + 7, z + 1, w);
        p.set(x, y + 7, z - 2, w);
        p.set(x, y + 7, z - 3, Blocks.POLISHED_BLACKSTONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACING, Direction.NORTH));
        p.set(x - 1, y + 8, z - 1, Blocks.SHROOMLIGHT);
        p.set(x + 1, y + 8, z - 1, Blocks.SHROOMLIGHT);
        for (int i = -1; i <= 1; i += 2) {
            p.set(x + i, y + 9, z + 1, w);
            p.set(x + i, y + 9, z, step);
            p.set(x + i, y + 10, z + 1, Pen.stair(Blocks.SMOOTH_QUARTZ_STAIRS, i < 0 ? Direction.EAST : Direction.WEST));
        }
        // tails fan out behind
        int[][] tail = {{0, 5, 1}, {0, 6, 2}, {1, 6, 3}, {1, 6, 4}, {2, 6, 5}, {2, 6, 6}, {2, 5, 7}, {1, 5, 8}};
        for (int side = -1; side <= 1; side++) {
            for (int i = 0; i < tail.length; i++) {
                int tx = x + side * (tail[i][0] + 1);
                int tz = z + tail[i][1];
                int ty = y + tail[i][2] + (side == 0 ? 1 : 0);
                p.fill(tx, ty - 1, tz, tx, ty, tz, i > 5 ? Blocks.RED_CONCRETE : w);
            }
        }
        p.set(x, y, z + 5, w);
    }

    public static BlockState chain(Direction.Axis axis) {
        return Blocks.IRON_CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }
}
