package com.jjkfruits.world.shinjuku;

import java.util.ArrayList;
import java.util.List;

import com.jjkfruits.world.shibuya.Building;
import com.jjkfruits.world.shibuya.Facades;
import com.jjkfruits.world.shibuya.Kit;
import com.jjkfruits.world.shibuya.Pen;
import com.jjkfruits.world.shibuya.Rooms;
import com.jjkfruits.world.shibuya.Signs;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** All buildings of the district while they were whole. {@link Ruin} breaks them afterwards. */
final class Towers {
    private static final int G = Pen.STREET;
    private static final Building.Cut WHOLE = (x, z) -> true;
    /** The flat roof of the department store: middle and height of its top block. */
    static final int ROOF_X = 168;
    static final int ROOF_Z = 62;
    static final int ROOF = G + 36;

    private final Pen p;
    private final List<Building> all = new ArrayList<>();
    private final List<Runnable> details = new ArrayList<>();

    Towers(Pen p) {
        this.p = p;
    }

    void draw() {
        twins();
        north();
        store();
        east();
        south();
        this.all.forEach(this.p::claim);
        this.all.forEach(b -> b.draw(this.p));
        this.details.forEach(Runnable::run);
    }

    private Building add(int x0, int z0, int x1, int z1, int ground, int height, int floors, Facades.Style style, Building.Cut cut) {
        Building b = new Building(x0, z0, x1, z1, ground, height, floors, style, cut);
        this.all.add(b);
        return b;
    }

    private void rooms(Building b, Rooms.Group ground, Rooms.Group above, Block carpet) {
        for (int f = 0; f < b.floors; f++) {
            Rooms.furnish(this.p, b, f, f == 0 ? ground : above, f == 0 ? null : carpet, true);
        }
    }

    private void blade(int x, int z, Direction out, int y, int w, int h, int seed) {
        Signs.blade(this.p, x, z, out, y, w, h, seed);
    }

    /** A row of lit names over the shops along one straight side. */
    private void names(int x, int z, Direction along, int length, int y, int seed) {
        for (int i = 0; i + 9 <= length; i += 10) {
            if (Pen.hash(seed, i, 3) % 4 != 0) { // some are dark for good
                Signs.board(this.p, x + along.getStepX() * i, y, z + along.getStepZ() * i, along, 9, 3, seed + i);
            }
        }
    }

    /** Two plain towers of offices on one broad base. */
    private void twins() {
        Facades.Style stone = Facades.deep(
            Facades.fins(Blocks.LIGHT_GRAY_CONCRETE, Blocks.POLISHED_ANDESITE, Blocks.GRAY_STAINED_GLASS, 3),
            Facades.shopFront(Blocks.POLISHED_ANDESITE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.GLASS), Blocks.POLISHED_ANDESITE, Blocks.POLISHED_DIORITE, Blocks.LIGHT_GRAY_CONCRETE);
        Building left = add(40, 48, 58, 66, 6, 4, 25, stone, WHOLE).stairs(true, 54, 47, 2, Blocks.STONE_STAIRS);
        Building right = add(68, 48, 86, 66, 6, 4, 25, stone, WHOLE).stairs(true, 54, 75, 2, Blocks.STONE_STAIRS);
        Building base = add(40, 48, 88, 88, 6, 5, 5, stone, (x, z) -> !left.contains(x, z) && !right.contains(x, z)).stairs(false, 50, 80, 2, Blocks.STONE_STAIRS);
        this.details.add(() -> {
            rooms(left, Rooms::store, Rooms::office, Blocks.LIGHT_GRAY_CARPET);
            rooms(right, Rooms::store, Rooms::office, Blocks.LIGHT_GRAY_CARPET);
            rooms(base, Rooms::cafe, Rooms::office, Blocks.CYAN_CARPET);
            Kit.roof(this.p, base, 3);
            base.entrance(this.p, Direction.EAST, 74, 4, null).entrance(this.p, Direction.SOUTH, 62, 5, null);
            crown(left);
            crown(right);
        });
    }

    /** Set back upper storey with a ring of light and a mast. */
    private void crown(Building b) {
        int y = b.roof() + 1;
        this.p.fill(b.x0 + 3, y, b.z0 + 3, b.x1 - 3, y + 5, b.z1 - 3, Blocks.LIGHT_GRAY_CONCRETE);
        this.p.fill(b.x0 + 3, y + 3, b.z0 + 3, b.x1 - 3, y + 3, b.z1 - 3, Blocks.OCHRE_FROGLIGHT);
        int x = (b.x0 + b.x1) / 2;
        int z = (b.z0 + b.z1) / 2;
        this.p.fill(x, y + 6, z, x, y + 9, z, Blocks.IRON_BARS);
        this.p.set(x, y + 10, z, Blocks.SHROOMLIGHT);
    }

    private void north() {
        Building glass = add(6, 6, 34, 40, 6, 4, 21, Facades.style(
            Facades.curtain(Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS, Blocks.GRAY_CONCRETE, Blocks.POLISHED_DEEPSLATE, 4),
            Facades.shopFront(Blocks.GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.GRAY_CONCRETE, Blocks.SMOOTH_STONE, Blocks.GRAY_CONCRETE), WHOLE)
            .stairs(true, 12, 9, 2, Blocks.STONE_STAIRS);
        Building slab = add(6, 46, 34, 88, 6, 4, 14, Facades.style(
            Facades.holes(Blocks.WHITE_TERRACOTTA, Blocks.LIGHT_GRAY_CONCRETE, Blocks.GRAY_STAINED_GLASS, 4, 2),
            Facades.shopFront(Blocks.POLISHED_GRANITE, Blocks.BROWN_CONCRETE, Blocks.GLASS), Blocks.LIGHT_GRAY_CONCRETE, Blocks.SPRUCE_PLANKS, Blocks.WHITE_TERRACOTTA), WHOLE)
            .stairs(true, 52, 9, 2, Blocks.SPRUCE_STAIRS);
        Building dark = add(40, 6, 88, 40, 6, 5, 16, Facades.style(
            Facades.ribbon(Blocks.CYAN_TERRACOTTA, Blocks.BLACK_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS, 2),
            Facades.shopFront(Blocks.POLISHED_BLACKSTONE, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.BLACK_CONCRETE, Blocks.POLISHED_ANDESITE, Blocks.CYAN_TERRACOTTA), WHOLE)
            .stairs(false, 48, 9, 2, Blocks.POLISHED_DEEPSLATE_STAIRS);
        this.details.add(() -> {
            rooms(glass, Rooms::store, Rooms::office, Blocks.LIGHT_GRAY_CARPET);
            rooms(slab, Rooms::cafe, Rooms::flat, null);
            rooms(dark, Rooms::books, Rooms::office, Blocks.CYAN_CARPET);
            Kit.roof(this.p, glass, 1);
            Kit.roof(this.p, slab, 2);
            slab.entrance(this.p, Direction.SOUTH, 18, 3, null);
            dark.entrance(this.p, Direction.EAST, 20, 3, null);
            names(89, 8, Direction.SOUTH, 32, G + 4, 11);
            names(7, 89, Direction.EAST, 27, G + 4, 12);
            Signs.screen(this.p, 89, G + 18, 13, Direction.SOUTH, Direction.EAST, 20, 26, Signs::eye);
        });
    }

    /** The department store with the open roof, and the neon tower behind it. */
    private void store() {
        Building store = add(136, 38, 188, 88, 6, 5, 7, Facades.deep(
            Facades.store(Blocks.SMOOTH_SANDSTONE, Blocks.WHITE_CONCRETE, Blocks.YELLOW_STAINED_GLASS), Facades.shopFront(Blocks.POLISHED_GRANITE, Blocks.SMOOTH_SANDSTONE, Blocks.GLASS),
            Blocks.SMOOTH_SANDSTONE, Blocks.DARK_OAK_PLANKS, Blocks.SMOOTH_SANDSTONE), WHOLE).stairs(true, 56, 141, 2, Blocks.DARK_OAK_STAIRS);
        Building neon = add(136, 6, 170, 33, 6, 4, 17, Facades.deep(
            Facades.fins(Blocks.BLACK_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.MAGENTA_STAINED_GLASS, 3),
            Facades.shopFront(Blocks.BLACK_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.PINK_STAINED_GLASS), Blocks.BLACK_CONCRETE, Blocks.POLISHED_BLACKSTONE, Blocks.PURPLE_CONCRETE), WHOLE)
            .stairs(true, 12, 162, 2, Blocks.POLISHED_BLACKSTONE_STAIRS);
        this.details.add(() -> {
            for (int f = 0; f < 7; f++) {
                Rooms.furnish(this.p, store, f, f % 3 == 0 ? Rooms::store : f == 6 ? Rooms::cafe : Rooms::fashion, null, true);
            }
            rooms(neon, Rooms::arcade, Rooms::booth, Blocks.RED_CARPET);
            Kit.roof(this.p, neon, 9);
            store.entrance(this.p, Direction.WEST, 60, 5, null).entrance(this.p, Direction.SOUTH, 160, 5, null).entrance(this.p, Direction.EAST, 50, 2, null);
            neon.entrance(this.p, Direction.WEST, 18, 3, null);
            for (int f = 1; f <= 7; f++) {
                store.ledge(this.p, store.level(f), Pen.slabTop(Blocks.SMOOTH_SANDSTONE_SLAB));
            }
            names(135, 39, Direction.SOUTH, 48, G + 4, 21);
            names(137, 89, Direction.EAST, 50, G + 4, 22);
            names(135, 7, Direction.SOUTH, 26, G + 4, 23);
            Signs.screen(this.p, 142, G + 14, 89, Direction.EAST, Direction.SOUTH, 24, 16, Signs::carp);
            blade(135, 8, Direction.WEST, G + 10, 4, 34, 31);
            blade(135, 30, Direction.WEST, G + 12, 3, 45, 32);
            blade(135, 86, Direction.WEST, G + 9, 4, 24, 33);
            roof();
        });
    }

    /** The arena on the roof: tiles, a parapet with a rail, benches, tanks and signs only along the edges. */
    private void roof() {
        for (int x = 137; x < 188; x++) {
            for (int z = 39; z < 88; z++) {
                BlockState old = this.p.c.get(x, ROOF, z);
                if (old.isAir() || old.getBlock() instanceof StairBlock) {
                    continue; // the stairs from below come out here
                }
                double r = Math.hypot(x - ROOF_X, z - ROOF_Z);
                int h = Pen.hash(x, 15, z) % 100;
                Block b = r < 15.5 && r > 14.5 ? Blocks.YELLOW_TERRACOTTA : r < 3.5 && r > 2.5 ? Blocks.WHITE_CONCRETE
                    : h < 5 ? Blocks.CRACKED_STONE_BRICKS : (x / 3 + z / 3) % 2 == 0 ? Blocks.SMOOTH_STONE : Blocks.LIGHT_GRAY_CONCRETE;
                this.p.set(x, ROOF, z, b);
            }
        }
        for (int x = 136; x <= 188; x++) {
            for (int z = 38; z <= 88; z++) {
                if (x == 136 || x == 188 || z == 38 || z == 88) {
                    this.p.set(x, ROOF + 1, z, Blocks.SMOOTH_SANDSTONE);
                    this.p.set(x, ROOF + 2, z, (x + z) % 6 == 0 ? Blocks.POLISHED_DEEPSLATE_WALL : Blocks.IRON_BARS);
                    this.p.set(x, ROOF + 3, z, (x + z) % 12 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.IRON_BARS);
                }
            }
        }
        Kit.tank(this.p, 138, ROOF + 1, 40);
        Kit.tank(this.p, 144, ROOF + 1, 40);
        Kit.tank(this.p, 138, ROOF + 1, 80);
        // a small red shrine, as on many roofs, and a kiosk with its shutter down
        this.p.fill(184, ROOF + 1, 40, 186, ROOF + 1, 42, Blocks.STONE_BRICKS);
        this.p.fill(184, ROOF + 2, 40, 186, ROOF + 3, 41, Blocks.RED_CONCRETE);
        this.p.set(185, ROOF + 2, 41, Blocks.OCHRE_FROGLIGHT);
        this.p.fill(183, ROOF + 4, 39, 187, ROOF + 4, 42, Blocks.DARK_PRISMARINE_SLAB);
        this.p.fill(178, ROOF + 1, 83, 186, ROOF + 3, 86, Blocks.WHITE_CONCRETE);
        this.p.fill(179, ROOF + 1, 83, 185, ROOF + 2, 83, Blocks.LIGHT_GRAY_GLAZED_TERRACOTTA);
        this.p.fill(178, ROOF + 4, 82, 186, ROOF + 4, 86, Blocks.RED_WOOL);
        for (int x = 156; x <= 176; x += 5) {
            this.p.fill(x, ROOF + 1, 40, x + 2, ROOF + 1, 40, Pen.stair(Blocks.SPRUCE_STAIRS, Direction.NORTH));
        }
        for (int[] t : new int[][] {{152, 41}, {181, 41}, {152, 84}, {172, 85}}) {
            this.p.fill(t[0] - 1, ROOF + 1, t[1] - 1, t[0] + 1, ROOF + 1, t[1] + 1, Blocks.POLISHED_GRANITE);
            this.p.set(t[0], ROOF + 1, t[1], Blocks.MOSS_BLOCK);
            Kit.crown(this.p, t[0], ROOF + 2, t[1], Blocks.OAK_LOG, Blocks.OAK_LEAVES, 3);
        }
        Kit.billboard(this.p, 154, ROOF + 4, 88, 18, 10, Direction.SOUTH, Signs::tide);
    }

    private void east() {
        Building high = add(194, 6, 217, 44, 6, 4, 24, Facades.style(
            Facades.curtain(Blocks.CYAN_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, 3),
            Facades.shopFront(Blocks.POLISHED_DEEPSLATE, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_ANDESITE, Blocks.CYAN_TERRACOTTA), WHOLE)
            .stairs(true, 12, 210, 2, Blocks.POLISHED_DEEPSLATE_STAIRS);
        Building brick = add(194, 50, 217, 88, 6, 4, 12, Facades.style(
            Facades.holes(Blocks.BRICKS, Blocks.GRAY_CONCRETE, Blocks.GLASS, 4, 2),
            Facades.shopFront(Blocks.GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.GRAY_CONCRETE, Blocks.OAK_PLANKS, Blocks.BRICKS), WHOLE)
            .stairs(true, 56, 210, 2, Blocks.BRICK_STAIRS);
        this.details.add(() -> {
            rooms(high, Rooms::cafe, Rooms::office, Blocks.LIGHT_GRAY_CARPET);
            rooms(brick, Rooms::bar, Rooms::flat, null);
            Kit.roof(this.p, high, 4);
            Kit.roof(this.p, brick, 5);
            brick.entrance(this.p, Direction.SOUTH, 200, 3, null);
            names(195, 89, Direction.EAST, 22, G + 4, 41);
            blade(216, 89, Direction.SOUTH, G + 9, 3, 25, 42);
        });
    }

    /** Behind the theatre. The one at z 138 is pushed over by {@link Ruin}. */
    private void south() {
        Building leaning = add(186, 140, 208, 164, 6, 4, 17, Facades.style(
            Facades.ribbon(Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS, 2),
            Facades.shopFront(Blocks.LIGHT_GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.LIGHT_GRAY_CONCRETE, Blocks.SMOOTH_STONE, Blocks.WHITE_CONCRETE), WHOLE);
        Building back = add(180, 178, 217, 217, 6, 4, 19, Facades.style(
            Facades.holes(Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.WHITE_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS, 3, 2),
            Facades.shopFront(Blocks.WHITE_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.WHITE_CONCRETE, Blocks.OAK_PLANKS, Blocks.LIGHT_GRAY_TERRACOTTA), WHOLE)
            .stairs(true, 186, 210, 2, Blocks.STONE_STAIRS);
        Building corner = add(138, 198, 174, 217, 6, 4, 13, Facades.style(
            Facades.ribbon(Blocks.RED_TERRACOTTA, Blocks.BLACK_CONCRETE, Blocks.GLASS, 2),
            Facades.shopFront(Blocks.BLACK_CONCRETE, Blocks.RED_CONCRETE, Blocks.GLASS), Blocks.BLACK_CONCRETE, Blocks.DARK_OAK_PLANKS, Blocks.RED_TERRACOTTA), WHOLE)
            .stairs(false, 160, 210, 2, Blocks.DARK_OAK_STAIRS);
        this.details.add(() -> {
            rooms(leaning, Rooms::store, Rooms::office, Blocks.LIGHT_GRAY_CARPET);
            rooms(back, Rooms::store, Rooms::flat, null);
            rooms(corner, Rooms::bar, Rooms::booth, Blocks.PURPLE_CARPET);
            Kit.roof(this.p, back, 6);
            Kit.roof(this.p, corner, 7);
            corner.entrance(this.p, Direction.WEST, 206, 3, null).entrance(this.p, Direction.NORTH, 150, 3, null);
            back.entrance(this.p, Direction.NORTH, 192, 3, null);
            names(137, 199, Direction.SOUTH, 18, G + 4, 51);
            blade(137, 200, Direction.WEST, G + 9, 4, 26, 52);
            blade(137, 215, Direction.WEST, G + 9, 3, 33, 53);
        });
    }
}
