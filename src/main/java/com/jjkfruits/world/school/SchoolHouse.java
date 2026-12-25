package com.jjkfruits.world.school;

import com.jjkfruits.world.shibuya.Building;
import com.jjkfruits.world.shibuya.Facades;
import com.jjkfruits.world.shibuya.Kit;
import com.jjkfruits.world.shibuya.Pen;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;

/** The long white class building north of the field, with a clock over the entrance and a wing behind the pool. */
final class SchoolHouse {
    private static final int G = SchoolBlueprint.G;
    private static final int CX = SchoolBlueprint.CX;

    private final Pen p;

    SchoolHouse(Pen p) {
        this.p = p;
    }

    void draw() {
        Facades.Style style = Facades.style(
            Facades.ribbon(Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS, 2),
            Facades.ribbon(Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.GLASS, 2), Blocks.LIGHT_GRAY_CONCRETE, Blocks.BIRCH_PLANKS, Blocks.WHITE_CONCRETE);
        Building main = new Building(80, 14, 156, 30, 5, 5, 4, style, (x, z) -> true).stairs(false, 136, 21, 2, Blocks.STONE_STAIRS);
        Building wing = new Building(80, 31, 92, 47, 5, 5, 3, style, (x, z) -> true).stairs(true, 38, 82, 2, Blocks.STONE_STAIRS);
        this.p.claim(main);
        this.p.claim(wing);
        main.draw(this.p);
        wing.draw(this.p);
        balconies(main);
        for (int f = 0; f < 4; f++) {
            corridor(main, f);
        }
        for (int f = 0; f < 3; f++) {
            int y = wing.level(f) + 1;
            for (int z = 33; z <= 45; z += 4) {
                this.p.fill(89, y, z, 90, y, z + 1, Pen.slabTop(Blocks.SMOOTH_STONE_SLAB)); // benches of the workshop
                this.p.set(90, y + 1, z, Pen.pick(z + f, Blocks.CAULDRON, Blocks.POTTED_FERN, Blocks.CANDLE, Blocks.AIR));
            }
            this.p.set(88, y + 3, 40, Blocks.SEA_LANTERN);
            // through to the main building
            this.p.air(87, y, 30, 88, y + 2, 31);
        }
        porch();
        Kit.roof(this.p, main, 7);
        Kit.roof(this.p, wing, 7);
        for (Building b : new Building[] {main, wing}) {
            for (int x = b.x0; x <= b.x1; x++) {
                for (int z = b.z0; z <= b.z1; z++) {
                    if (b.edge(x, z)) {
                        this.p.fill(x, b.roof() + 2, z, x, b.roof() + 3, z, Blocks.IRON_BARS);
                    }
                }
            }
        }
        main.entrance(this.p, Direction.EAST, 17, 1, Blocks.SPRUCE_DOOR);
        wing.entrance(this.p, Direction.EAST, 42, 2, Blocks.SPRUCE_DOOR);
    }

    /** A narrow balcony along the classes, broken by white piers. */
    private void balconies(Building b) {
        for (int f = 1; f < 4; f++) {
            int y = b.level(f);
            for (int x = 94; x <= 155; x++) {
                if (Math.abs(x - CX) <= 7) {
                    continue;
                }
                this.p.set(x, y, 31, Pen.slabTop(Blocks.SMOOTH_STONE_SLAB));
                this.p.set(x, y + 1, 31, (x - 94) % 10 == 0 ? Blocks.WHITE_CONCRETE : Blocks.IRON_BARS);
            }
        }
        for (int x = 94; x <= 155; x += 10) {
            if (Math.abs(x - CX) > 7) {
                this.p.fill(x, G + 1, 31, x, b.roof() + 1, 31, Blocks.WHITE_CONCRETE);
            }
        }
    }

    /** One storey: the corridor on the north side, class rooms on the sunny side. */
    private void corridor(Building b, int f) {
        int y = b.level(f) + 1;
        for (int x = 81; x <= 155; x++) {
            boolean stairs = x >= 134 && x <= 143;
            if (!stairs) {
                this.p.fill(x, y, 19, x, y + 3, 19, x % 10 < 2 ? Blocks.STRIPPED_BIRCH_WOOD : Blocks.WHITE_CONCRETE);
                if (x % 10 > 3 && x % 10 < 8) {
                    this.p.set(x, y + 2, 19, Blocks.WHITE_STAINED_GLASS);
                }
            }
            this.p.set(x, y - 1, 16, Blocks.SPRUCE_PLANKS);
            if (x % 12 == 5 && !stairs) {
                this.p.set(x, y + 3, 17, Pen.hash(x, f, 3) % 3 == 0 ? Blocks.REDSTONE_LAMP : Blocks.PEARLESCENT_FROGLIGHT);
            }
            if (x % 10 == 5 && !stairs) {
                this.p.fill(x - 1, y, 18, x + 1, y + 1, 18, Blocks.LIGHT_GRAY_GLAZED_TERRACOTTA); // lockers
            }
        }
        for (int x0 = 84; x0 <= 144; x0 += 10) {
            int x1 = x0 + 9;
            if (x0 == 134 || f == 0 && x0 == 114) {
                continue; // stairs, entrance hall
            }
            this.p.fill(x1 + 1, y, 20, x1 + 1, y + 3, 29, Blocks.WHITE_CONCRETE);
            this.p.air(x0 + 2, y, 19, x0 + 2, y + 1, 19);
            this.p.door(x0 + 2, y, 19, Blocks.BIRCH_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
            boolean dark = Pen.hash(x0, f, 9) % 3 != 0;
            this.p.set(x0 + 5, y + 3, 24, dark ? Blocks.OCHRE_FROGLIGHT : Blocks.SEA_LANTERN);
            // blackboard and rows of desks
            this.p.fill(x0 + 9, y + 1, 22, x0 + 9, y + 2, 27, Blocks.GREEN_TERRACOTTA);
            for (int x = x0 + 1; x <= x0 + 6; x += 3) {
                for (int z = 22; z <= 28; z += 2) {
                    boolean fallen = Pen.hash(x, y, z) % 9 == 0;
                    this.p.set(x + 1, y, z, fallen ? Pen.stair(Blocks.BIRCH_STAIRS, Direction.SOUTH) : Pen.slabTop(Blocks.BIRCH_SLAB));
                    if (!fallen) {
                        this.p.set(x, y, z, Pen.stair(Blocks.SPRUCE_STAIRS, Direction.WEST));
                    }
                }
            }
        }
    }

    /** The entrance block in the middle, one storey higher, with the school clock. */
    private void porch() {
        int x0 = CX - 7;
        int x1 = CX + 7;
        int top = G + 27;
        this.p.fill(x0, G + 6, 29, x1, top, 34, Blocks.WHITE_CONCRETE);
        this.p.air(x0 + 1, G + 6, 30, x1 - 1, top - 1, 33);
        for (int x = x0; x <= x1; x++) {
            boolean pier = (x - CX) % 7 == 0;
            for (int y = G + 6; y < top; y++) {
                if (!pier && y < G + 19 && (y - G) % 5 != 0) {
                    this.p.set(x, y, 34, Pen.hash(x / 2, y / 5, 2) % 4 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.LIGHT_BLUE_STAINED_GLASS);
                }
            }
            this.p.set(x, top + 1, 34, Blocks.LIGHT_GRAY_CONCRETE);
            this.p.set(x, top + 1, 29, Blocks.LIGHT_GRAY_CONCRETE);
        }
        // landings behind the big windows, open to the building
        for (int y = G + 5; y <= G + 15; y += 5) {
            this.p.fill(x0 + 1, y, 30, x1 - 1, y, 33, Blocks.BIRCH_PLANKS);
            this.p.air(x0 + 3, y + 1, 29, x1 - 3, y + 3, 30);
        }
        this.p.fill(x0 + 1, G + 20, 30, x1 - 1, G + 20, 33, Blocks.BIRCH_PLANKS);
        for (int i = -4; i <= 4; i++) {
            for (int j = -4; j <= 4; j++) {
                double r = Math.hypot(i, j);
                if (r < 4.4) {
                    // twenty-five to twelve
                    boolean hand = i == 0 && j >= 0 && j < 3 || j == 0 && i <= 0 && i > -3;
                    this.p.set(CX + i, G + 23 + j, 35, r > 3.4 ? Blocks.POLISHED_BLACKSTONE : hand ? Blocks.BLACK_CONCRETE : Blocks.SEA_LANTERN);
                }
            }
        }
        // open entrance hall with shoe lockers
        this.p.air(x0 + 1, G + 1, 30, x1 - 1, G + 4, 36);
        this.p.fill(x0, G, 30, x1, G, 38, Blocks.POLISHED_ANDESITE);
        this.p.fill(x0, G + 5, 30, x1, G + 5, 38, Blocks.LIGHT_GRAY_CONCRETE);
        for (int x : new int[] {x0, CX - 3, CX + 3, x1}) {
            this.p.fill(x, G + 1, 38, x, G + 4, 38, Blocks.WHITE_CONCRETE);
        }
        for (int x = x0 + 2; x < x1; x += 4) {
            this.p.set(x, G + 5, 36, Blocks.SEA_LANTERN);
            this.p.set(x, G + 5, 26, Blocks.PEARLESCENT_FROGLIGHT);
            this.p.fill(x, G + 1, 22, x, G + 2, 27, Blocks.LIGHT_GRAY_GLAZED_TERRACOTTA);
        }
        this.p.air(CX - 2, G + 1, 19, CX + 2, G + 3, 19);
        this.p.fill(x0 + 1, G + 1, 30, CX - 3, G + 4, 30, Blocks.GLASS_PANE);
        this.p.fill(CX + 3, G + 1, 30, x1 - 1, G + 4, 30, Blocks.GLASS_PANE);
    }
}
