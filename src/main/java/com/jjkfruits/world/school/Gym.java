package com.jjkfruits.world.school;

import com.jjkfruits.world.campus.Noise;
import com.jjkfruits.world.shibuya.Pen;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;

/** The sports hall east of the field: a hall of 27 x 35 under steel trusses, a stage at its north end. */
final class Gym {
    static final int CX = 170;
    static final int CZ = 80;
    private static final int F = SchoolBlueprint.G + 1;
    private static final int X0 = CX - 14;
    private static final int X1 = CX + 14;
    private static final int Z0 = CZ - 18;
    private static final int Z1 = CZ + 18;
    private static final int EAVES = F + 11;

    private final Pen p;

    Gym(Pen p) {
        this.p = p;
    }

    /** Inner height of the curved roof. */
    private static int roof(int x) {
        double t = (x - CX) / 15.0;
        return EAVES + (int) Math.round(5.4 * (1 - t * t));
    }

    void draw() {
        for (int x = X0; x <= X1; x++) {
            for (int z = Z0 - 8; z <= Z1; z++) {
                boolean end = z == Z0 - 8 || z == Z1;
                boolean side = x == X0 || x == X1;
                this.p.set(x, F, z, floor(x, z));
                for (int y = F + 1; y < roof(x); y++) {
                    this.p.set(x, y, z, end || side ? wall(side ? z : x, y, side) : Blocks.AIR);
                }
                this.p.set(x, roof(x), z, z % 6 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.LIGHT_GRAY_CONCRETE);
                this.p.set(x, roof(x) + 1, z, z % 3 == 0 ? Blocks.WAXED_OXIDIZED_CUT_COPPER : Blocks.WAXED_WEATHERED_CUT_COPPER);
            }
        }
        // the roof stands out over the long sides
        for (int z = Z0 - 9; z <= Z1 + 1; z++) {
            for (int x : new int[] {X0 - 1, X1 + 1}) {
                this.p.set(x, EAVES, z, Pen.slabTop(Blocks.WAXED_WEATHERED_CUT_COPPER_SLAB));
            }
        }
        trusses();
        stage();
        hoop(Z1 - 1, -1);
        hoop(Z0 + 1, 1);
        doors();
        corners();
    }

    private static Block floor(int x, int z) {
        int dx = Math.abs(x - CX);
        int dz = Math.abs(z - CZ);
        if (dx == 11 && dz <= 15 || dz == 15 && dx <= 11 || dz == 0 && dx < 11 || Math.abs(Math.hypot(dx, dz) - 3) < 0.45) {
            return Blocks.WHITE_CONCRETE;
        }
        if (dx == 7 && dz <= 13 || dz == 13 && dx <= 7) {
            return Blocks.RED_TERRACOTTA; // the smaller court
        }
        if (dx <= 2 && dz > 10 && dz < 15) {
            return Blocks.GREEN_TERRACOTTA;
        }
        return Noise.at(x * 3, z, 5, 31) > 0.66 ? Blocks.STRIPPED_BIRCH_WOOD : Blocks.BIRCH_PLANKS;
    }

    private static Block wall(int u, int y, boolean side) {
        int h = y - F;
        boolean post = side && Math.floorMod(u - CZ, 6) == 0;
        if (post) {
            return Blocks.WHITE_CONCRETE;
        }
        if (h <= 3) {
            return h == 3 ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.SPRUCE_PLANKS;
        }
        if (side && h >= 7 && h <= 9) {
            return Pen.hash(u, y, 6) % 9 == 0 ? Blocks.TINTED_GLASS : Blocks.WHITE_STAINED_GLASS;
        }
        return Blocks.LIGHT_GRAY_CONCRETE;
    }

    private void trusses() {
        for (int z = Z0; z <= Z1; z += 6) {
            for (int x = X0 + 1; x < X1; x++) {
                this.p.set(x, EAVES, z, Blocks.WAXED_CUT_COPPER_SLAB);
                for (int y = EAVES + 1; y < roof(x); y++) {
                    this.p.set(x, y, z, Blocks.IRON_BARS);
                }
            }
            for (int x : new int[] {CX - 9, CX, CX + 9}) {
                // every fifth lamp is broken
                boolean broken = Pen.hash(x, 2, z) % 5 == 0;
                this.p.set(x, EAVES, z, broken ? Blocks.BLACK_CONCRETE : Blocks.SEA_LANTERN);
            }
        }
    }

    private void stage() {
        int z1 = Z0 - 1;
        this.p.fill(X0 + 1, F + 1, z1 - 6, X1 - 1, F + 1, z1, Blocks.SPRUCE_PLANKS);
        for (int x = X0 + 1; x < X1; x++) {
            boolean open = Math.abs(x - CX) <= 9;
            for (int y = F + 1; y < roof(x); y++) {
                if (!open || y > F + 8) {
                    this.p.set(x, y, z1 + 1, y > F + 9 && open ? Blocks.LIGHT_GRAY_CONCRETE : open ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.SPRUCE_PLANKS);
                } else if (y > F + 1 && (Math.abs(x - CX) > 6 || y > F + 7)) {
                    this.p.set(x, y, z1, Blocks.RED_WOOL);
                }
                if (y > F + 1 && y < F + 9 && open) {
                    this.p.set(x, y, z1 - 6, x % 2 == 0 ? Blocks.BLUE_WOOL : Blocks.CYAN_WOOL);
                }
            }
            if (open) {
                this.p.set(x, F + 1, z1 + 1, Pen.stair(Blocks.SPRUCE_STAIRS, Direction.NORTH));
            }
        }
        this.p.fill(CX - 7, F + 8, z1 - 3, CX + 7, F + 8, z1 - 3, Blocks.OCHRE_FROGLIGHT);
        this.p.set(CX, F + 2, z1 - 2, Blocks.DARK_OAK_PLANKS);
        this.p.set(CX, F + 3, z1 - 2, Blocks.DARK_OAK_SLAB);
        this.p.fill(CX - 6, F + 2, z1 - 4, CX - 4, F + 2, z1 - 4, Blocks.POLISHED_BLACKSTONE); // the piano
        this.p.fill(CX - 6, F + 2, z1 - 3, CX - 4, F + 2, z1 - 3, Pen.slabTop(Blocks.SMOOTH_QUARTZ_SLAB));
    }

    /** A basketball basket close to the wall, over everybody's heads. */
    private void hoop(int z, int in) {
        this.p.fill(CX - 2, F + 5, z, CX + 2, F + 7, z, Blocks.WHITE_CONCRETE);
        this.p.fill(CX - 1, F + 5, z, CX + 1, F + 6, z, Blocks.RED_CONCRETE);
        this.p.set(CX, F + 5, z, Blocks.WHITE_CONCRETE);
        this.p.set(CX, F + 5, z + in, Pen.hatch(Blocks.IRON_TRAPDOOR, false));
    }

    private void doors() {
        for (int z : new int[] {CZ - 9, CZ + 9}) {
            for (int i = 0; i < 2; i++) {
                this.p.air(X0, F + 1, z + i, X0, F + 2, z + i);
                this.p.door(X0, F + 1, z + i, Blocks.SPRUCE_DOOR, Direction.EAST, i == 0 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
            }
            this.p.fill(X0 - 1, F, z - 1, X0 - 1, F, z + 2, Pen.stair(Blocks.STONE_STAIRS, Direction.EAST));
            this.p.fill(X0 - 2, F + 4, z - 1, X0 - 1, F + 4, z + 2, Blocks.SMOOTH_STONE_SLAB);
            this.p.set(X0 - 1, F + 3, z - 1, Blocks.OCHRE_FROGLIGHT);
        }
    }

    /** Vaulting box, mats and a ball cage in the corners, off the court. */
    private void corners() {
        this.p.fill(X1 - 2, F + 1, Z1 - 5, X1 - 1, F + 1, Z1 - 1, Blocks.BLUE_WOOL);
        this.p.fill(X1 - 2, F + 2, Z1 - 4, X1 - 1, F + 2, Z1 - 1, Blocks.LIGHT_BLUE_CARPET);
        this.p.fill(X0 + 1, F + 1, Z1 - 3, X0 + 1, F + 2, Z1 - 1, Blocks.IRON_BARS);
        this.p.set(X0 + 2, F + 1, Z1 - 1, Blocks.ORANGE_WOOL);
        this.p.fill(X1 - 1, F + 1, Z0 + 2, X1 - 1, F + 2, Z0 + 5, Blocks.STRIPPED_BIRCH_WOOD);
        this.p.fill(X0 + 1, F + 1, CZ - 4, X0 + 1, F + 1, CZ + 4, Pen.stair(Blocks.BIRCH_STAIRS, Direction.WEST));
        this.p.fill(X1 - 1, F + 1, CZ - 4, X1 - 1, F + 1, CZ + 4, Pen.stair(Blocks.BIRCH_STAIRS, Direction.EAST));
        for (int x : new int[] {X0 + 1, X1 - 1}) {
            this.p.set(x, F + 5, CZ + 15, Blocks.OCHRE_FROGLIGHT);
            this.p.set(x, F + 5, CZ - 15, Blocks.OCHRE_FROGLIGHT);
        }
    }
}
