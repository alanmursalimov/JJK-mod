package com.jjkfruits.world.shibuya;

import java.util.Map;

import com.jjkfruits.world.Blueprint;
import com.jjkfruits.world.Canvas;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** A night city district around a big scramble crossing, closed off by a dark curtain. */
public final class ShibuyaBlueprint implements Blueprint {
    private static final int SIZE = 208;
    private static final int HEIGHT = 128;

    @Override
    public Canvas draw() {
        Canvas c = new Canvas(SIZE, HEIGHT, SIZE);
        Pen p = new Pen(c);
        Streets.draw(p);
        new City(p).draw();
        Rail.draw(p);
        Metro.draw(p);
        furniture(p);
        glow(p);
        veil(p);
        Connect.all(c);
        return c;
    }

    @Override
    public Vec3 arrival() {
        return new Vec3(119.5, Pen.STREET + 1, 115.5);
    }

    @Override
    public float arrivalYaw() {
        return 146;
    }

    @Override
    public Map<String, Vec3> spots() {
        return Map.of("crossing", new Vec3(100.5, Pen.STREET + 1, 100.5), "hall", new Vec3(118.5, 15, 129.5));
    }

    private static void furniture(Pen p) {
        Kit.guardian(p, 116, 130);
        // plaza: trees in planters, benches, a bus at its stop
        for (int[] t : new int[][] {{126, 131}, {126, 141}, {134, 135}, {142, 131}, {150, 135}, {142, 142}, {110, 143}}) {
            Kit.tree(p, t[0], t[1], Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, 5);
        }
        for (int[] b : new int[][] {{122, 141}, {130, 131}, {130, 141}, {138, 139}}) {
            Kit.bench(p, b[0], b[1], Direction.SOUTH);
        }
        Kit.bus(p, 156, 104, Direction.WEST, Blocks.LIGHT_BLUE_CONCRETE, Blocks.WHITE_CONCRETE);
        p.fill(146, 25, 114, 152, 25, 114, Pen.stair(Blocks.WARPED_STAIRS, Direction.SOUTH));
        for (int x : new int[] {145, 153}) {
            p.fill(x, 25, 114, x, 28, 114, Blocks.POLISHED_DEEPSLATE_WALL);
        }
        p.fill(145, 29, 112, 153, 29, 115, Blocks.SMOOTH_STONE_SLAB);
        p.set(149, 28, 114, Pen.rod(Direction.EAST));

        for (int[] l : new int[][] {{106, 122}, {128, 114}, {144, 126}, {112, 140}, {136, 144}, {152, 141}, {81, 124}, {99, 123}}) {
            Kit.lamp(p, l[0], l[1], l[0] % 4 == 0 ? Direction.WEST : Direction.NORTH);
        }
        for (int z = 6; z < 76; z += 14) {
            Kit.lamp(p, Streets.avenueWest(z) + 3, z, Direction.EAST);
            Kit.lamp(p, Streets.avenueEast(z) - 4, z + 3, Direction.WEST);
            Kit.tree(p, Streets.avenueWest(z + 7) + 3, z + 7, Blocks.OAK_LOG, Blocks.OAK_LEAVES, 5);
            Kit.tree(p, Streets.avenueEast(z + 10) - 3, z + 10, Blocks.OAK_LOG, Blocks.OAK_LEAVES, 5);
        }
        for (int x = 8; x < 76; x += 15) {
            Kit.lamp(p, x, Streets.westNorth(x) + 2, Direction.SOUTH);
            Kit.lamp(p, x + 6, Streets.westSouth(x + 6) - 3, Direction.NORTH);
        }
        for (int z = 132; z < 204; z += 14) {
            Kit.lamp(p, Streets.slopeWest(z) + 3, z, Direction.EAST);
            Kit.lamp(p, Streets.slopeEast(z + 5) - 4, z + 5, Direction.WEST);
            Kit.tree(p, Streets.slopeEast(z) - 3, z - 1, Blocks.OAK_LOG, Blocks.OAK_LEAVES, 5);
        }
        for (int x : new int[] {144, 182, 196}) {
            Kit.lamp(p, x, 90, Direction.SOUTH);
            Kit.lamp(p, x - 6, 108, Direction.NORTH);
        }
        Kit.trafficLight(p, 102, 86, Direction.EAST, false);
        Kit.trafficLight(p, 126, 90, Direction.SOUTH, true);
        Kit.trafficLight(p, 81, 87, Direction.SOUTH, true);
        Kit.trafficLight(p, 100, 120, Direction.WEST, false);
        Kit.trafficLight(p, 125, 109, Direction.NORTH, true);

        cars(p);
        alleys(p);
        // the streets are shut before the curtain
        Kit.barrier(p, Streets.avenueWest(9), 9, true, 24);
        Kit.barrier(p, Streets.laneWest(8), 8, true, 10);
        Kit.barrier(p, 8, Streets.westNorth(8), false, 18);
        Kit.barrier(p, Streets.slopeWest(199), 199, true, 24);
        Kit.barrier(p, 199, 87, false, 25);
        Kit.barrier(p, 111, 199, true, 5);
        Kit.barrier(p, 178, 199, true, 4);
        Kit.barrier(p, 178, 8, true, 4);
        Kit.barrier(p, 156, 8, true, 4);
    }

    private static void cars(Pen p) {
        int[][] ns = {{43, 0, 3}, {60, 1, 0}, {24, 2, 1}, {30, 0, 4}};
        for (int[] n : ns) {
            Kit.car(p, Streets.avenueWest(n[0]) + 7 + n[1] * 5, 25, n[0], Direction.SOUTH, n[2]);
        }
        Kit.car(p, 64, 25, Streets.westNorth(64) + 5, Direction.EAST, 3);
        Kit.car(p, 40, 25, Streets.westSouth(40) - 8, Direction.WEST, 5);
        Kit.car(p, 24, 25, Streets.westNorth(24) + 6, Direction.EAST, 2);
        Kit.car(p, Streets.slopeWest(140) + 8, 25, 140, Direction.NORTH, 0);
        Kit.car(p, Streets.slopeWest(160) + 14, 25, 160, Direction.SOUTH, 4);
        Kit.car(p, Streets.slopeWest(178) + 8, 25, 178, Direction.NORTH, 3);
        Kit.car(p, 140, 25, 93, Direction.WEST, 1);
        Kit.car(p, 190, 25, 101, Direction.EAST, 2);
        Kit.car(p, 184, 25, 94, Direction.WEST, 3);
    }

    private static void alleys(Pen p) {
        // drinks machines where walls and alleys meet
        int[][] v = {{82, 43}, {82, 44}, {82, 30}, {83, 18}, {87, 34}, {39, 58}, {39, 59}, {21, 100}, {39, 100}, {39, 101}, {37, 156}, {37, 157}, {157, 30}, {157, 60}, {157, 61}, {111, 170}, {111, 171}};
        for (int[] at : v) {
            for (Direction out : new Direction[] {Direction.WEST, Direction.EAST}) {
                if (p.built(at[0] - out.getStepX(), at[1])) {
                    Kit.vending(p, at[0], 25, at[1], out, at[0] + at[1]);
                    break;
                }
            }
        }
        // wall lamps along every alley, crates here and there
        for (int z = 5; z < 203; z++) {
            for (int x = 5; x < 203; x++) {
                if (p.built(x, z) || Streets.walk(x, z) || Streets.road(x, z) || Streets.plaza(x, z) || x >= 159 && x <= 178) {
                    continue;
                }
                boolean beside = p.built(x + 1, z) || p.built(x - 1, z) || p.built(x, z + 1) || p.built(x, z - 1);
                int h = Pen.hash(x, 77, z);
                if (beside && (x * 3 + z) % 9 == 0) {
                    p.add(x, 29, z, h % 2 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.PEARLESCENT_FROGLIGHT);
                } else if (beside && h % 37 == 0 && !p.isClear(x, z) && !Streets.lane(x, z)) {
                    p.add(x, 25, z, Pen.pick(h / 37, Blocks.COMPOSTER, Blocks.STRIPPED_OAK_WOOD, Blocks.HAY_BLOCK));
                }
            }
        }
        laneGate(p);
    }

    /** The arch at the mouth of the pedestrian lane and light strings above it. */
    private static void laneGate(Pen p) {
        int west = Streets.laneWest(77);
        for (int x : new int[] {west, west + 9}) {
            p.fill(x, 25, 78, x, 33, 78, Blocks.RED_CONCRETE);
            p.set(x, 25, 78, Blocks.POLISHED_BLACKSTONE);
        }
        for (int i = -1; i <= 10; i++) {
            int rise = i < 2 || i > 7 ? 0 : i < 4 || i > 5 ? 1 : 2;
            p.fill(west + i, 34, 78, west + i, 37 + rise, 78, i % 3 == 1 ? Blocks.RED_CONCRETE : Blocks.OCHRE_FROGLIGHT);
            p.set(west + i, 38 + rise, 78, Blocks.WAXED_CUT_COPPER);
            p.set(west + i, 33, 78, i == 0 || i == 9 ? Blocks.RED_CONCRETE : Blocks.WAXED_CUT_COPPER);
        }
        for (int z = 12; z < 74; z += 9) {
            int x0 = Streets.laneWest(z);
            for (int i = 0; i < 10; i++) {
                p.add(x0 + i, 35, z, i % 3 == 1 ? Pen.pick(z + i, Blocks.OCHRE_FROGLIGHT, Blocks.SHROOMLIGHT, Blocks.PEARLESCENT_FROGLIGHT).defaultBlockState() : Kit.chain(Direction.Axis.X));
            }
        }
    }

    /** The haze of light over the streets, thinner towards the roofs. */
    private static void glow(Pen p) {
        for (int z = 6; z < SIZE - 4; z += 6) {
            for (int x = 6; x < SIZE - 4; x += 6) {
                if (p.built(x, z)) {
                    continue;
                }
                boolean street = Streets.road(x, z) || Streets.walk(x, z) || Streets.lane(x, z) || Streets.plaza(x, z);
                p.add(x, 29, z, Pen.glow(street ? 15 : 11));
                for (int y = 40; y < 100 && street; y += 11) {
                    p.add(x, y, z, Pen.glow(16 - y / 10));
                }
            }
        }
    }

    /** A black curtain in folds around a whole square district, up to the top. */
    public static void veil(Pen p) {
        int size = p.c.sx;
        for (int i = 0; i < size; i++) {
            int fold = (int) Math.round(1.6 + Math.sin(i * 0.52) + 0.6 * Math.sin(i * 0.19 + 2));
            for (int d = 0; d < 4; d++) {
                if (d > 0 && d > fold) {
                    continue;
                }
                for (int y = d == 0 ? 0 : Pen.STREET - 3; y < p.c.sy; y++) {
                    int h = Pen.hash(i, y / 7, d) % 23;
                    Block b = h == 0 ? Blocks.OBSIDIAN : h == 1 ? Blocks.COAL_BLOCK : d == fold && d > 0 ? Blocks.BLACKSTONE : Blocks.BLACK_CONCRETE;
                    p.set(i, y, d, b);
                    p.set(i, y, size - 1 - d, b);
                    p.set(d, y, i, b);
                    p.set(size - 1 - d, y, i, b);
                }
            }
        }
    }
}
