package com.jjkfruits.world.shibuya;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;

/** All buildings of the district. */
final class City {
    private static final Direction N = Direction.NORTH;
    private static final Direction E = Direction.EAST;
    private static final Direction S = Direction.SOUTH;
    private static final Direction W = Direction.WEST;
    private static final Building.Cut WHOLE = (x, z) -> true;

    // the round fashion tower
    private static final int TX = 63;
    private static final int TZ = 111;
    private static final int TR = 13;

    final List<Building> buildings = new ArrayList<>();
    private final Pen p;

    City(Pen p) {
        this.p = p;
    }

    /** A storey's use. */
    private record Use(Rooms.Group group, Block carpet, boolean tubes) {
    }

    private static final Use FASHION = new Use(Rooms::fashion, null, true);
    private static final Use STORE = new Use(Rooms::store, null, true);
    private static final Use ARCADE = new Use(Rooms::arcade, Blocks.PURPLE_CARPET, true);
    private static final Use CAFE = new Use(Rooms::cafe, null, false);
    private static final Use OFFICE = new Use(Rooms::office, Blocks.LIGHT_GRAY_CARPET, true);
    private static final Use BOOKS = new Use(Rooms::books, null, true);
    private static final Use BAR = new Use(Rooms::bar, null, false);
    private static final Use BOOTH = new Use(Rooms::booth, Blocks.RED_CARPET, false);
    private static final Use FLAT = new Use(Rooms::flat, null, false);

    void draw() {
        List<Runnable> details = new ArrayList<>();
        north(details);
        northWest(details);
        west(details);
        south(details);
        northEast(details);
        east(details);
        this.buildings.forEach(this.p::claim);
        this.buildings.forEach(b -> b.draw(this.p));
        details.forEach(Runnable::run);
        for (Building b : this.buildings) {
            backs(b);
        }
    }

    private Building add(int x0, int z0, int x1, int z1, int ground, int height, int floors, Facades.Style style, Building.Cut cut) {
        Building b = new Building(x0, z0, x1, z1, ground, height, floors, style, cut);
        this.buildings.add(b);
        return b;
    }

    /** Furnish all storeys, the last use repeats. */
    private void use(Building b, Use... uses) {
        for (int f = 0; f < b.floors; f++) {
            Use u = uses[Math.min(f, uses.length - 1)];
            Rooms.furnish(this.p, b, f, u.group, u.carpet, u.tubes);
        }
        Kit.roof(this.p, b, b.seed);
    }

    /** First cell in front of the facade at t along the wall. */
    private int front(Building b, Direction out, int t) {
        boolean alongX = out.getAxis() == Direction.Axis.Z;
        int v = out == E ? b.x1 : out == W ? b.x0 : out == S ? b.z1 : b.z0;
        int step = out.getStepX() + out.getStepZ();
        while (!b.contains(alongX ? t : v, alongX ? v : t)) {
            v -= step;
        }
        return v + step;
    }

    private void blade(Building b, Direction out, int t, int y, int w, int h) {
        int v = front(b, out, t);
        boolean alongX = out.getAxis() == Direction.Axis.Z;
        Signs.blade(this.p, alongX ? t : v, alongX ? v : t, out, y, w, h, b.seed + t * 7 + y);
    }

    /** Lit shop names around the street sides of a building, following every step of the facade. */
    private void names(Building b, boolean alongZ, int y, int rows, int pitch) {
        for (int z = b.z0 - 1; z <= b.z1 + 1; z++) {
            for (int x = b.x0 - 1; x <= b.x1 + 1; x++) {
                if (b.outside(this.p, x, z, 1) && street(x, z)) {
                    int t = longWall(b, x, z, true) || !longWall(b, x, z, false) && !alongZ ? x : z;
                    int k = Math.floorDiv(t, pitch);
                    for (int v = 0; v < rows; v++) {
                        this.p.add(x, y + v, z, Signs.strip(Math.floorMod(t, pitch), pitch, rows, b.seed + k, v));
                    }
                }
            }
        }
    }

    /** Beside a straight wall that runs along z (or x), not just a step in a slanted one. */
    private static boolean longWall(Building b, int x, int z, boolean alongX) {
        for (int side = -1; side <= 1; side += 2) {
            int n = 0;
            for (int i = -4; i <= 4; i++) {
                n += alongX ? b.contains(x + i, z + side) && !b.contains(x + i, z) ? 1 : 0 : b.contains(x + side, z + i) && !b.contains(x, z + i) ? 1 : 0;
            }
            if (n >= 5) {
                return true;
            }
        }
        return false;
    }

    private static boolean street(int x, int z) {
        return Streets.walk(x, z) || Streets.lane(x, z) || Streets.plaza(x, z);
    }

    /** Coolers and pipes on the walls that look at alleys. */
    private void backs(Building b) {
        for (int z = b.z0 - 1; z <= b.z1 + 1; z++) {
            for (int x = b.x0 - 1; x <= b.x1 + 1; x++) {
                if (street(x, z) || this.p.built(x, z)) {
                    continue;
                }
                for (Direction out : Direction.Plane.HORIZONTAL) {
                    if (!b.contains(x - out.getStepX(), z - out.getStepZ())) {
                        continue;
                    }
                    int h = Pen.hash(x, b.seed, z);
                    int top = Math.min(b.roof(), Pen.STREET + 50);
                    if (h % 13 == 0) {
                        for (int y = Pen.STREET + 5; y < top; y++) {
                            this.p.add(x, y, z, Blocks.ANDESITE_WALL);
                        }
                    } else {
                        for (int f = 1; f < b.floors && b.level(f) + 3 < top; f++) {
                            if (Pen.hash(h, f, 1) % 7 == 0) {
                                Kit.cooler(this.p, x, b.level(f) + 2, z, out);
                            }
                        }
                    }
                }
            }
        }
    }

    private void screen(Building b, Direction out, int t, int y, int w, int h, Signs.Picture picture) {
        Signs.screen(this.p, t, y, front(b, out, t), E, out, w, h, picture);
    }

    // ---- between lane and avenue -------------------------------------------------------------------------------------

    private void north(List<Runnable> details) {
        Building.Cut wedge = (x, z) -> x >= Streets.laneEast(z) && x < Streets.avenueWest(z);
        Building media = add(60, 54, 112, 77, 6, 5, 9, Facades.style(
            Facades.curtain(Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS, Blocks.GRAY_CONCRETE, Blocks.BLACK_CONCRETE, 4),
            Facades.shopFront(Blocks.SMOOTH_QUARTZ, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.BLACK_CONCRETE, Blocks.BIRCH_PLANKS, Blocks.WHITE_CONCRETE), wedge)
            .stairs(false, 85, 56, 2, Blocks.QUARTZ_STAIRS);
        details.add(() -> {
            media.entrance(this.p, S, 83, 3, null).entrance(this.p, S, 100, 3, null).entrance(this.p, E, 64, 2, null).entrance(this.p, W, 70, 2, null);
            use(media, BOOKS, CAFE, BOOKS, FASHION, FASHION, BOOKS, CAFE, OFFICE, CAFE);
            screen(media, S, 84, 36, 18, 28, Signs::eye);
            names(media, true, 28, 3, 13);
            Kit.billboard(this.p, 85, media.roof() + 1, 74, 16, 9, S, Signs::bars);
        });
        Building arcade = add(88, 30, 121, 50, 6, 5, 11, Facades.deep(
            Facades.fins(Blocks.BLACK_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.MAGENTA_STAINED_GLASS, 3),
            Facades.shopFront(Blocks.BLACK_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.PINK_STAINED_GLASS), Blocks.BLACK_CONCRETE, Blocks.POLISHED_BLACKSTONE, Blocks.PURPLE_CONCRETE),
            (x, z) -> x < Streets.avenueWest(z)).stairs(true, 36, 91, 2, Blocks.POLISHED_BLACKSTONE_STAIRS);
        details.add(() -> {
            arcade.entrance(this.p, E, 39, 3, null).entrance(this.p, W, 47, 2, null).entrance(this.p, S, 100, 2, null);
            use(arcade, ARCADE, ARCADE, ARCADE, BOOTH, BOOTH, BOOTH, BAR, BOOTH, ARCADE, CAFE);
            names(arcade, true, 28, 3, 11);
            blade(arcade, E, 48, 36, 4, 26);
            blade(arcade, E, 33, 40, 5, 31);
        });
        Building hotel = add(84, 4, 129, 27, 6, 4, 19, Facades.style(
            Facades.holes(Blocks.WHITE_TERRACOTTA, Blocks.LIGHT_GRAY_CONCRETE, Blocks.GRAY_STAINED_GLASS, 4, 2),
            Facades.shopFront(Blocks.POLISHED_GRANITE, Blocks.BROWN_CONCRETE, Blocks.GLASS), Blocks.LIGHT_GRAY_CONCRETE, Blocks.SPRUCE_PLANKS, Blocks.WHITE_TERRACOTTA),
            (x, z) -> x < Streets.avenueWest(z)).stairs(true, 9, 87, 2, Blocks.SPRUCE_STAIRS);
        details.add(() -> {
            hotel.entrance(this.p, E, 15, 2, null).entrance(this.p, W, 22, 2, Blocks.DARK_OAK_DOOR);
            use(hotel, CAFE, FLAT);
            names(hotel, true, 28, 3, 12);
            blade(hotel, E, 25, 34, 5, 25);
        });
        Building.Cut lane = (x, z) -> x >= Streets.laneEast(z);
        Block[][] looks = {
            {Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS}, {Blocks.BRICKS, Blocks.GRAY_CONCRETE, Blocks.GLASS},
            {Blocks.CYAN_TERRACOTTA, Blocks.POLISHED_DEEPSLATE, Blocks.YELLOW_STAINED_GLASS}, {Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.SMOOTH_STONE, Blocks.WHITE_STAINED_GLASS},
        };
        int[][] rows = {{40, 50, 8}, {29, 39, 11}, {17, 27, 9}, {4, 15, 15}};
        for (int i = 0; i < 4; i++) {
            Block[] look = looks[i];
            int z0 = rows[i][0];
            int z1 = rows[i][1];
            Building b = add(44, z0, 80, z1, 5, 4, rows[i][2], Facades.style(
                i % 2 == 0 ? Facades.ribbon(look[0], look[1], look[2], 2) : Facades.holes(look[0], look[1], look[2], 3, 2),
                Facades.shopFront(look[1], Blocks.BLACK_CONCRETE, Blocks.GLASS), look[1], Blocks.SPRUCE_PLANKS, look[0]), lane)
                .stairs(true, z0 + 3, 75, 2, Blocks.STONE_BRICK_STAIRS);
            details.add(() -> {
                b.entrance(this.p, W, z0 + 4, 2, null).entrance(this.p, E, z1 - 1 - (z1 - z0 > 10 ? 0 : 1), 1, Blocks.SPRUCE_DOOR);
                use(b, STORE, BAR, CAFE, BOOTH, BAR, OFFICE);
                names(b, true, 27, 3, z1 - z0 + 1);
                blade(b, W, z0 + 2, 32, 3, 17);
                blade(b, W, z1 - 1, 33, 3, 13);
            });
        }
    }

    // ---- between west road and lane ------------------------------------------------------------------------------------

    private void northWest(List<Runnable> details) {
        Building.Cut both = (x, z) -> x < Streets.laneWest(z) && z < Streets.westNorth(x);
        Building corner = add(56, 60, 77, 83, 6, 5, 8, Facades.style(
            Facades.ribbon(Blocks.SMOOTH_QUARTZ, Blocks.BLACK_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS, 2),
            Facades.shopFront(Blocks.WHITE_CONCRETE, Blocks.RED_CONCRETE, Blocks.GLASS), Blocks.SMOOTH_QUARTZ, Blocks.BIRCH_PLANKS, Blocks.WHITE_CONCRETE), both)
            .stairs(true, 65, 58, 2, Blocks.QUARTZ_STAIRS);
        details.add(() -> {
            corner.entrance(this.p, E, 70, 2, null).entrance(this.p, S, 62, 2, null);
            use(corner, STORE, CAFE, CAFE, BOOKS, FASHION);
            names(corner, true, 28, 3, 9);
            blade(corner, E, 66, 34, 3, 25);
            blade(corner, E, 61, 34, 3, 21);
            blade(corner, S, 58, 34, 3, 25);
            Kit.billboard(this.p, 58, corner.roof() + 1, 73, 9, 9, S, Signs::carp);
        });
        Building tiles = add(42, 56, 54, 77, 6, 4, 13, Facades.style(
            Facades.holes(Blocks.ORANGE_TERRACOTTA, Blocks.BROWN_CONCRETE, Blocks.GLASS, 4, 3),
            Facades.shopFront(Blocks.POLISHED_BLACKSTONE, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.BROWN_CONCRETE, Blocks.SPRUCE_PLANKS, Blocks.ORANGE_TERRACOTTA),
            (x, z) -> z < Streets.westNorth(x)).stairs(true, 60, 44, 2, Blocks.BRICK_STAIRS);
        details.add(() -> {
            tiles.entrance(this.p, S, 46, 2, null).entrance(this.p, N, 51, 1, Blocks.DARK_OAK_DOOR);
            use(tiles, BAR, CAFE, BOOTH, BAR, OFFICE);
            names(tiles, false, 28, 3, 13);
            blade(tiles, S, 43, 34, 3, 33);
            blade(tiles, S, 53, 35, 3, 21);
        });
        Building glass = add(22, 50, 38, 72, 6, 5, 7, Facades.style(
            Facades.curtain(Blocks.CYAN_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, 3),
            Facades.shopFront(Blocks.POLISHED_DEEPSLATE, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_ANDESITE, Blocks.CYAN_TERRACOTTA),
            (x, z) -> z < Streets.westNorth(x)).stairs(true, 55, 24, 2, Blocks.POLISHED_DEEPSLATE_STAIRS);
        details.add(() -> {
            glass.entrance(this.p, S, 32, 3, null).entrance(this.p, E, 57, 2, null);
            use(glass, FASHION, FASHION, BOOKS, OFFICE);
            names(glass, false, 28, 3, 12);
            blade(glass, S, 24, 34, 4, 22);
        });
        Building block = add(4, 44, 20, 66, 6, 4, 20, Facades.style(
            Facades.holes(Blocks.LIGHT_GRAY_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.GRAY_STAINED_GLASS, 3, 2),
            Facades.shopFront(Blocks.GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.GRAY_CONCRETE, Blocks.OAK_PLANKS, Blocks.LIGHT_GRAY_CONCRETE),
            (x, z) -> z < Streets.westNorth(x)).stairs(true, 49, 6, 2, Blocks.STONE_STAIRS);
        details.add(() -> {
            block.entrance(this.p, S, 13, 2, null);
            use(block, STORE, FLAT);
            names(block, false, 28, 3, 8);
            blade(block, S, 18, 34, 3, 17);
        });
        Building.Cut lane = (x, z) -> x < Streets.laneWest(z);
        Building red = add(42, 43, 63, 53, 5, 4, 10, Facades.style(
            Facades.ribbon(Blocks.RED_TERRACOTTA, Blocks.BLACK_CONCRETE, Blocks.GLASS, 2), Facades.shopFront(Blocks.BLACK_CONCRETE, Blocks.RED_CONCRETE, Blocks.GLASS),
            Blocks.BLACK_CONCRETE, Blocks.DARK_OAK_PLANKS, Blocks.RED_TERRACOTTA), lane).stairs(true, 46, 44, 2, Blocks.DARK_OAK_STAIRS);
        details.add(() -> {
            red.entrance(this.p, E, 48, 2, null).entrance(this.p, N, 50, 1, Blocks.DARK_OAK_DOOR);
            use(red, STORE, BOOTH, BAR, BOOTH);
            names(red, true, 27, 3, 11);
            blade(red, E, 52, 32, 3, 21);
            blade(red, E, 44, 32, 3, 25);
        });
        Building white = add(30, 24, 53, 38, 5, 4, 12, Facades.style(
            Facades.holes(Blocks.WHITE_CONCRETE, Blocks.CYAN_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS, 3, 2), Facades.shopFront(Blocks.CYAN_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS),
            Blocks.CYAN_CONCRETE, Blocks.BIRCH_PLANKS, Blocks.WHITE_CONCRETE), lane).stairs(true, 28, 32, 2, Blocks.QUARTZ_STAIRS);
        details.add(() -> {
            white.entrance(this.p, E, 32, 2, null).entrance(this.p, S, 42, 1, Blocks.BIRCH_DOOR);
            use(white, FASHION, FASHION, CAFE, OFFICE);
            names(white, true, 27, 3, 15);
            blade(white, E, 37, 32, 3, 25);
            blade(white, E, 27, 32, 4, 26);
        });
        Building back = add(4, 4, 44, 21, 6, 4, 17, Facades.style(
            Facades.ribbon(Blocks.GRAY_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS, 2), Facades.shopFront(Blocks.GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS),
            Blocks.GRAY_CONCRETE, Blocks.SMOOTH_STONE, Blocks.LIGHT_GRAY_CONCRETE), lane).stairs(false, 10, 6, 2, Blocks.STONE_STAIRS);
        details.add(() -> {
            back.entrance(this.p, E, 14, 2, null).entrance(this.p, S, 24, 2, Blocks.SPRUCE_DOOR);
            use(back, STORE, OFFICE);
            names(back, true, 28, 3, 9);
            blade(back, E, 20, 34, 3, 29);
        });
        // the bar alley: small wooden houses
        int[][] houses = {{4, 31, 10, 37}, {12, 31, 18, 37}, {20, 31, 27, 37}, {4, 24, 12, 28}, {14, 24, 21, 28}, {23, 24, 28, 28}, {23, 42, 29, 48}, {31, 42, 37, 48}};
        for (int i = 0; i < houses.length; i++) {
            int[] h = houses[i];
            int seed = i;
            Block wood = Pen.pick(i, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.MUD_BRICKS, Blocks.STRIPPED_SPRUCE_WOOD);
            boolean north = h[1] == 42;
            Building b = add(h[0], h[1], h[2], h[3], 4, 4, 2 + i % 2, Facades.style(
                Facades.holes(wood, Blocks.DARK_OAK_WOOD, Blocks.YELLOW_STAINED_GLASS, 3, 2), Facades.holes(wood, Blocks.DARK_OAK_WOOD, Blocks.YELLOW_STAINED_GLASS, 3, 2),
                Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, wood), WHOLE).ladder(h[0] + 1, north ? h[3] - 1 : h[1] + 1, north ? N : S);
            details.add(() -> {
                Direction out = north ? N : S;
                b.entrance(this.p, out, h[0] + 3, 1, Pen.pick(seed, Blocks.SPRUCE_DOOR, Blocks.DARK_OAK_DOOR, Blocks.ACACIA_DOOR));
                int zf = north ? h[1] - 1 : h[3] + 1;
                for (int x = h[0]; x <= h[2]; x++) {
                    this.p.add(x, Pen.STREET + 4, zf, Blocks.DARK_OAK_SLAB);
                    if ((x - h[0]) % 3 == 1) {
                        this.p.add(x, Pen.STREET + 3, zf, Pen.hanging(Blocks.LANTERN));
                    }
                }
                Signs.board(this.p, h[0] + 1, Pen.STREET + 5, zf, E, h[2] - h[0] - 1, 3, 900 + seed);
                for (int f = 0; f < b.floors; f++) {
                    int y = b.level(f) + 1;
                    int cz = (h[1] + h[3]) / 2;
                    this.p.fill(h[0] + 4, y, cz, h[2] - 1, y, cz, Blocks.DARK_OAK_PLANKS);
                    this.p.set(h[2] - 1, y + 1, cz, Blocks.CANDLE);
                    this.p.set(h[0] + 3, y + 2, cz, Pen.hanging(Blocks.LANTERN));
                }
            });
        }
    }

    // ---- between slope and west road -----------------------------------------------------------------------------------

    private void west(List<Runnable> details) {
        Building round = add(40, 90, TX + TR, TZ + TR, 7, 5, 12, Facades.style(
            Facades.ribbon(Blocks.SMOOTH_QUARTZ, Blocks.WHITE_CONCRETE, Blocks.WHITE_STAINED_GLASS, 2),
            Facades.shopFront(Blocks.SMOOTH_QUARTZ, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.SMOOTH_QUARTZ, Blocks.POLISHED_DIORITE, Blocks.WHITE_CONCRETE), City::tower)
            .stairs(true, 108, 42, 2, Blocks.QUARTZ_STAIRS);
        details.add(() -> {
            round.entrance(this.p, E, 110, 3, null).entrance(this.p, N, 47, 3, null).entrance(this.p, S, 52, 2, null);
            use(round, FASHION, FASHION, FASHION, STORE, FASHION, FASHION, FASHION, FASHION, FASHION, FASHION, FASHION, CAFE);
            towerSkin(round);
            names(round, false, 28, 3, 12);
        });
        Building.Cut road = (x, z) -> z >= Streets.westSouth(x);
        Building stripes = add(22, 83, 38, 110, 6, 4, 14, Facades.deep(
            Facades.fins(Blocks.LIGHT_GRAY_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS, 3),
            Facades.shopFront(Blocks.LIGHT_GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.LIGHT_GRAY_CONCRETE, Blocks.POLISHED_ANDESITE, Blocks.LIGHT_GRAY_CONCRETE), road)
            .stairs(true, 98, 25, 2, Blocks.STONE_STAIRS);
        details.add(() -> {
            stripes.entrance(this.p, N, 32, 2, null).entrance(this.p, S, 34, 2, Blocks.SPRUCE_DOOR);
            use(stripes, STORE, CAFE, OFFICE);
            names(stripes, false, 28, 3, 9);
            blade(stripes, N, 24, 34, 4, 31);
            blade(stripes, N, 37, 34, 3, 25);
        });
        Building far = add(4, 77, 20, 110, 6, 4, 22, Facades.style(
            Facades.curtain(Blocks.BLUE_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.GRAY_CONCRETE, Blocks.POLISHED_DEEPSLATE, 4),
            Facades.shopFront(Blocks.GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.GRAY_CONCRETE, Blocks.SMOOTH_STONE, Blocks.GRAY_CONCRETE), road)
            .stairs(true, 96, 6, 2, Blocks.STONE_STAIRS);
        details.add(() -> {
            far.entrance(this.p, N, 13, 2, null);
            use(far, CAFE, OFFICE);
            names(far, false, 28, 3, 8);
        });
        Building.Cut slope = (x, z) -> x < Streets.slopeWest(z);
        Building flats = add(42, 128, 73, 150, 5, 4, 11, Facades.style(
            Facades.holes(Blocks.MUD_BRICKS, Blocks.WHITE_CONCRETE, Blocks.GLASS, 4, 3), Facades.shopFront(Blocks.WHITE_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS),
            Blocks.WHITE_CONCRETE, Blocks.OAK_PLANKS, Blocks.MUD_BRICKS), slope).stairs(true, 134, 44, 2, Blocks.OAK_STAIRS);
        details.add(() -> {
            flats.entrance(this.p, E, 134, 2, null).entrance(this.p, E, 146, 2, null).entrance(this.p, W, 131, 1, Blocks.OAK_DOOR);
            use(flats, STORE, FLAT);
            flatWalls(flats);
            names(flats, true, 27, 3, 8);
            for (int f = 1; f < flats.floors; f++) {
                balcony(flats, flats.level(f));
            }
        });
        Building tile = add(38, 153, 61, 173, 6, 5, 8, Facades.deep(
            Facades.store(Blocks.MUD_BRICKS, Blocks.SMOOTH_SANDSTONE, Blocks.GLASS), Facades.shopFront(Blocks.SMOOTH_SANDSTONE, Blocks.BLACK_CONCRETE, Blocks.GLASS),
            Blocks.SMOOTH_SANDSTONE, Blocks.SPRUCE_PLANKS, Blocks.MUD_BRICKS), slope).stairs(true, 160, 41, 2, Blocks.SANDSTONE_STAIRS);
        details.add(() -> {
            tile.entrance(this.p, E, 162, 2, null).entrance(this.p, W, 156, 2, Blocks.SPRUCE_DOOR);
            use(tile, BAR, BAR, CAFE, BOOTH);
            names(tile, true, 28, 3, 10);
            blade(tile, E, 155, 34, 4, 26);
            blade(tile, E, 171, 34, 3, 21);
        });
        Building tall = add(24, 176, 50, 203, 6, 4, 19, Facades.style(
            Facades.ribbon(Blocks.LIGHT_BLUE_TERRACOTTA, Blocks.LIGHT_GRAY_CONCRETE, Blocks.GLASS, 2), Facades.shopFront(Blocks.LIGHT_GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS),
            Blocks.LIGHT_GRAY_CONCRETE, Blocks.SMOOTH_STONE, Blocks.LIGHT_GRAY_CONCRETE), slope).stairs(true, 182, 27, 2, Blocks.STONE_STAIRS);
        details.add(() -> {
            tall.entrance(this.p, E, 184, 2, null);
            use(tall, STORE, OFFICE);
            names(tall, true, 28, 3, 9);
            blade(tall, E, 178, 34, 4, 31);
        });
        Building low = add(4, 153, 34, 173, 5, 4, 13, Facades.style(
            Facades.holes(Blocks.TERRACOTTA, Blocks.BROWN_CONCRETE, Blocks.YELLOW_STAINED_GLASS, 4, 2), Facades.holes(Blocks.TERRACOTTA, Blocks.BROWN_CONCRETE, Blocks.GLASS, 4, 2),
            Blocks.BROWN_CONCRETE, Blocks.OAK_PLANKS, Blocks.TERRACOTTA), WHOLE).stairs(true, 158, 28, 2, Blocks.OAK_STAIRS);
        details.add(() -> {
            low.entrance(this.p, E, 155, 1, Blocks.OAK_DOOR).entrance(this.p, N, 14, 2, Blocks.OAK_DOOR);
            use(low, FLAT);
        });
        Building end = add(4, 176, 21, 203, 5, 4, 23, Facades.style(
            Facades.holes(Blocks.GRAY_TERRACOTTA, Blocks.BLACK_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS, 3, 2), Facades.holes(Blocks.GRAY_TERRACOTTA, Blocks.BLACK_CONCRETE, Blocks.GLASS, 3, 2),
            Blocks.BLACK_CONCRETE, Blocks.SPRUCE_PLANKS, Blocks.GRAY_TERRACOTTA), WHOLE).stairs(true, 182, 7, 2, Blocks.STONE_STAIRS);
        details.add(() -> {
            end.entrance(this.p, N, 14, 2, Blocks.SPRUCE_DOOR);
            use(end, FLAT);
        });
        details.add(() -> Parking.draw(this.p, 4, 114, 36, 150));
    }

    private static boolean tower(int x, int z) {
        int dx = x - TX;
        int dz = z - TZ;
        return dx * dx + dz * dz <= TR * TR + 6 || x <= TX && z >= Streets.westSouth(x) && z <= TZ + TR;
    }

    /** White skin of the round tower: narrow windows, a ribbon of pink light winding up, a crown of lights. */
    private void towerSkin(Building b) {
        int roof = b.roof();
        for (int z = TZ - TR; z <= TZ + TR; z++) {
            for (int x = TX; x <= TX + TR; x++) {
                if (!b.edge(x, z)) {
                    continue;
                }
                double angle = Math.atan2(z - TZ, x - TX) / Math.PI + 0.5;
                int k = (int) Math.round(angle * 40);
                for (int y = b.level(1); y <= roof + 9; y++) {
                    int turn = Math.floorMod(y - k, 26);
                    boolean slab = y <= roof && (y - b.level(1)) % 5 == 0;
                    Block s = turn < 2 ? Blocks.PEARLESCENT_FROGLIGHT : turn == 2 || turn == 25 ? Blocks.MAGENTA_CONCRETE
                        : y > roof ? y == roof + 9 || y == roof + 1 ? Blocks.SMOOTH_QUARTZ : k % 5 < 3 && y < roof + 8 && y > roof + 2 ? Blocks.OCHRE_FROGLIGHT : Blocks.RED_CONCRETE
                        : slab ? Blocks.SMOOTH_QUARTZ : k % 3 == 0 ? Blocks.QUARTZ_BRICKS : Blocks.WHITE_STAINED_GLASS;
                    this.p.set(x, y, z, s);
                }
            }
        }
        // the wing behind closes the crown
        for (int z = TZ - TR; z <= TZ + TR; z++) {
            for (int y = roof + 2; y <= roof + 9; y++) {
                if (b.contains(TX - 1, z) && y != roof + 2 && y != roof + 3) {
                    this.p.set(TX - 1, y, z, y == roof + 9 ? Blocks.SMOOTH_QUARTZ : Blocks.WHITE_CONCRETE);
                }
            }
        }
        for (int z = TZ - TR + 1; z < TZ + TR; z += 4) {
            this.p.air(TX - 1, roof + 1, z, TX - 1, roof + 3, z + 1);
        }
    }

    /** Inner walls between the flats, each with a door to the corridor behind the stairs. */
    private void flatWalls(Building b) {
        for (int f = 1; f < b.floors; f++) {
            int y = b.level(f) + 1;
            for (int z = b.z0 + 1; z < b.z1; z++) {
                this.p.fill(51, y, z, 51, y + 2, z, Blocks.WHITE_CONCRETE);
            }
            for (int z : new int[] {135, 143}) {
                for (int x = 52; b.interior(x, z); x++) {
                    this.p.fill(x, y, z, x, y + 2, z, Blocks.WHITE_CONCRETE);
                }
            }
            for (int z : new int[] {131, 139, 147}) {
                this.p.air(50, y, z, 53, y + 1, z);
                this.p.door(51, y, z, Blocks.OAK_DOOR, E, DoorHingeSide.LEFT);
                this.p.set(53, y + 2, z, Pen.hanging(Blocks.LANTERN));
            }
            for (int z = b.z0 + 2; z < b.z1; z += 6) {
                this.p.set(50, y + 2, z, Pen.hanging(Blocks.LANTERN));
            }
        }
    }

    private void balcony(Building b, int y) {
        for (int z = b.z0; z <= b.z1; z++) {
            for (int x = b.x0; x <= b.x1 + 1; x++) {
                if (b.outside(this.p, x, z, 1) && Streets.walk(x, z)) {
                    this.p.add(x, y, z, Pen.slabTop(Blocks.SMOOTH_STONE_SLAB));
                    if (Math.floorMod(z, 8) == 7) {
                        this.p.add(x, y + 1, z, Blocks.WHITE_CONCRETE);
                        this.p.add(x, y + 2, z, Blocks.WHITE_CONCRETE);
                    }
                }
            }
        }
    }

    // ---- south of the crossing -----------------------------------------------------------------------------------------

    private void south(List<Runnable> details) {
        Building.Cut slope = (x, z) -> x >= Streets.slopeEast(z);
        Building cafe = add(83, 134, 107, 154, 5, 5, 4, Facades.style(
            Facades.ribbon(Blocks.STRIPPED_SPRUCE_WOOD, Blocks.BLACK_CONCRETE, Blocks.GLASS, 1), Facades.shopFront(Blocks.DARK_OAK_WOOD, Blocks.BLACK_CONCRETE, Blocks.GLASS),
            Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.BRICKS), slope).stairs(false, 97, 149, 2, Blocks.SPRUCE_STAIRS);
        details.add(() -> {
            cafe.entrance(this.p, N, 98, 3, null).entrance(this.p, E, 142, 2, null).entrance(this.p, W, 144, 2, null);
            use(cafe, CAFE, CAFE, BOOKS, CAFE);
            names(cafe, false, 27, 3, 12);
            screen(cafe, N, 96, 33, 11, 10, Signs::bars);
            garden(cafe);
        });
        Building office = add(59, 161, 110, 202, 6, 4, 24, Facades.style(
            Facades.curtain(Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS, Blocks.IRON_BLOCK, Blocks.CYAN_TERRACOTTA, 5),
            Facades.shopFront(Blocks.IRON_BLOCK, Blocks.CYAN_TERRACOTTA, Blocks.GLASS), Blocks.IRON_BLOCK, Blocks.SMOOTH_STONE, Blocks.LIGHT_GRAY_CONCRETE), slope)
            .stairs(true, 178, 88, 2, Blocks.POLISHED_ANDESITE_STAIRS);
        details.add(() -> {
            office.entrance(this.p, N, 92, 4, null).entrance(this.p, W, 176, 2, null).entrance(this.p, E, 184, 2, null);
            use(office, CAFE, OFFICE);
            // light lines up the corners, a landing circle on the roof
            for (int y = Pen.STREET + 7; y <= office.roof() + 1; y++) {
                this.p.set(110, y, 161, Blocks.SEA_LANTERN);
                this.p.set(110, y, 202, Blocks.SEA_LANTERN);
            }
            int roof = office.roof();
            for (int x = 95; x <= 109; x++) {
                for (int z = 163; z <= 177; z++) {
                    double r = Math.hypot(x - 102, z - 170);
                    this.p.air(x, roof + 1, z, x, roof + 4, z);
                    if (r < 7.2) {
                        this.p.set(x, roof, z, r > 6 ? Blocks.OCHRE_FROGLIGHT : Math.abs(x - 102) == 2 && Math.abs(z - 170) < 4 || z == 170 && Math.abs(x - 102) < 2 ? Blocks.WHITE_CONCRETE : Blocks.GRAY_CONCRETE);
                    }
                }
            }
        });
        Building station = add(116, 150, 159, 203, 9, 5, 7, Facades.style(
            Facades.ribbon(Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS, 2),
            Facades.shopFront(Blocks.WHITE_CONCRETE, Blocks.WHITE_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS), Blocks.WHITE_CONCRETE, Blocks.POLISHED_DIORITE, Blocks.WHITE_CONCRETE), WHOLE)
            .stairs(true, 176, 120, 2, Blocks.QUARTZ_STAIRS);
        details.add(() -> {
            station.entrance(this.p, N, 124, 4, null).entrance(this.p, N, 134, 5, null).entrance(this.p, N, 148, 4, null).entrance(this.p, W, 168, 3, null);
            for (int f = 1; f < station.floors; f++) {
                Use u = Pen.pick(f, FASHION, STORE, CAFE, FASHION, BOOKS);
                Rooms.furnish(this.p, station, f, u.group, u.carpet, u.tubes);
            }
            Kit.roof(this.p, station, 5);
            concourse();
            // canopy and the sign over the doors: a ring crossed by two lines
            this.p.fill(118, 30, 147, 157, 30, 149, Blocks.SMOOTH_STONE);
            this.p.fill(118, 30, 146, 157, 31, 146, Blocks.CYAN_CONCRETE);
            for (int x = 120; x < 157; x += 4) {
                this.p.set(x, 30, 148, Blocks.SEA_LANTERN);
            }
            for (int x : new int[] {118, 130, 144, 157}) {
                this.p.fill(x, 25, 147, x, 29, 147, Blocks.POLISHED_DEEPSLATE_WALL);
            }
            for (int i = -6; i <= 6; i++) {
                for (int j = -6; j <= 6; j++) {
                    double r = Math.hypot(i, j);
                    if (r < 6.4) {
                        boolean light = r > 4.6 || Math.abs(j) == 1 && Math.abs(i) < 5;
                        this.p.set(137 + i, 45 + j, 149, light ? Blocks.SEA_LANTERN : Blocks.CYAN_CONCRETE);
                    }
                }
            }
            Kit.billboard(this.p, 119, station.roof() + 1, 153, 15, 11, N, Signs::carp);
            Kit.billboard(this.p, 140, station.roof() + 1, 153, 16, 9, N, Signs::tide);
            // the way over to the trains
            this.p.air(158, Rail.FLOOR + 1, 168, 160, Rail.FLOOR + 3, 173);
            this.p.fill(159, Rail.FLOOR, 168, 160, Rail.FLOOR, 173, Blocks.YELLOW_TERRACOTTA);
        });
    }

    /** The station hall on the ground: ticket gates, kiosks, a hanging board. */
    private void concourse() {
        for (int x = 124; x < 158; x += 8) {
            for (int z : new int[] {158, 172, 186, 198}) {
                if (x > 130 || z < 170 || z > 190) {
                    this.p.fill(x, 25, z, x + 1, 32, z + 1, Blocks.SMOOTH_QUARTZ);
                    this.p.fill(x, 28, z, x + 1, 28, z + 1, Blocks.CYAN_CONCRETE);
                }
            }
        }
        for (int z = 153; z < 202; z += 6) {
            for (int x = 119; x < 158; x += 5) {
                if (this.p.isAir(x, 32, z)) {
                    this.p.set(x, 33, z, Blocks.SEA_LANTERN);
                }
            }
        }
        for (int x = 130; x < 157; x += 2) {
            this.p.fill(x, 25, 178, x, 25, 180, Blocks.IRON_BLOCK);
            this.p.set(x, 26, 178, Blocks.VERDANT_FROGLIGHT);
        }
        for (int i = 0; i < 3; i++) {
            int z = 183 + i * 6;
            this.p.fill(154, 25, z, 157, 28, z, Blocks.SPRUCE_PLANKS);
            this.p.fill(154, 25, z + 1, 154, 25, z + 4, Pen.slabTop(Blocks.SMOOTH_QUARTZ_SLAB));
            this.p.fill(157, 25, z + 1, 157, 26, z + 4, Blocks.BOOKSHELF);
            this.p.set(157, 27, z + 2, Blocks.OCHRE_FROGLIGHT);
            this.p.fill(154, 28, z + 1, 154, 28, z + 4, Pen.pick(i, Blocks.RED_WOOL, Blocks.GREEN_WOOL, Blocks.BLUE_WOOL));
        }
        Signs.board(this.p, 134, 29, 176, E, 18, 4, 55);
        for (int x = 134; x < 146; x += 5) {
            this.p.fill(x, 25, 166, x + 2, 25, 166, Pen.stair(Blocks.WARPED_STAIRS, S));
            this.p.fill(x, 25, 167, x + 2, 25, 167, Pen.stair(Blocks.WARPED_STAIRS, N));
        }
    }

    /** Roof garden of the cafe: lawn of moss, trees, a pond, tables. */
    private void garden(Building b) {
        int r = b.roof();
        for (int z = b.z0 + 1; z < b.z1; z++) {
            for (int x = b.x0 + 1; x < b.x1; x++) {
                if (b.room(x, z)) {
                    this.p.air(x, r + 1, z, x, r + 8, z);
                    boolean path = z == 141 || x == 100;
                    this.p.set(x, r, z, path ? Blocks.SPRUCE_PLANKS : Blocks.MOSS_BLOCK);
                    if (!path && Pen.hash(x, 8, z) % 6 == 0) {
                        this.p.set(x, r + 1, z, Pen.pick(Pen.hash(z, 8, x), Blocks.AZALEA, Blocks.FLOWERING_AZALEA, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.MOSS_CARPET));
                    }
                }
            }
        }
        this.p.fill(102, r - 1, 143, 106, r - 1, 147, Blocks.SMOOTH_STONE);
        for (int x = 102; x <= 106; x++) {
            for (int z = 143; z <= 147; z++) {
                boolean rim = x == 102 || x == 106 || z == 143 || z == 147;
                this.p.set(x, r + 1, z, Blocks.AIR);
                this.p.set(x, r, z, rim ? Blocks.STONE_BRICKS : Blocks.WATER);
            }
        }
        this.p.set(104, r - 1, 145, Blocks.SEA_LANTERN);
        for (int[] t : new int[][] {{96, 137}, {104, 137}, {93, 146}}) {
            this.p.set(t[0], r, t[1], Blocks.ROOTED_DIRT);
            Kit.crown(this.p, t[0], r + 1, t[1], Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, 4);
            this.p.set(t[0] + 1, r, t[1] + 1, Blocks.OCHRE_FROGLIGHT);
            this.p.set(t[0] + 1, r + 1, t[1] + 1, Blocks.AIR);
        }
        for (int x = b.x0; x <= b.x1; x++) {
            for (int z = b.z0; z <= b.z1; z++) {
                if (b.edge(x, z)) {
                    this.p.set(x, r + 2, z, Blocks.GLASS_PANE);
                }
            }
        }
    }

    // ---- between avenue and railway ------------------------------------------------------------------------------------

    private void northEast(List<Runnable> details) {
        Building.Cut avenue = (x, z) -> x >= Streets.avenueEast(z);
        Building store = add(128, 54, 155, 86, 6, 5, 8, Facades.deep(
            Facades.store(Blocks.BRICKS, Blocks.SMOOTH_SANDSTONE, Blocks.YELLOW_STAINED_GLASS), Facades.shopFront(Blocks.POLISHED_GRANITE, Blocks.SMOOTH_SANDSTONE, Blocks.GLASS),
            Blocks.SMOOTH_SANDSTONE, Blocks.DARK_OAK_PLANKS, Blocks.BRICKS), avenue).stairs(true, 60, 149, 2, Blocks.DARK_OAK_STAIRS);
        details.add(() -> {
            store.entrance(this.p, S, 145, 4, null).entrance(this.p, W, 76, 3, null).entrance(this.p, E, 72, 2, null);
            use(store, FASHION, STORE, FASHION, FASHION, BOOKS, FASHION, CAFE);
            names(store, true, 28, 3, 11);
            screen(store, S, 131, 42, 21, 15, Signs::tide);
            for (int f = 1; f <= store.floors; f++) {
                store.ledge(this.p, store.level(f), Pen.slabTop(Blocks.SMOOTH_SANDSTONE_SLAB));
            }
            store.ledge(this.p, store.roof() + 1, Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState());
        });
        Building thin = add(136, 38, 155, 50, 6, 4, 11, Facades.style(
            Facades.curtain(Blocks.WHITE_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.BLACK_CONCRETE, Blocks.BLACK_CONCRETE, 3),
            Facades.shopFront(Blocks.BLACK_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS), Blocks.BLACK_CONCRETE, Blocks.BIRCH_PLANKS, Blocks.WHITE_CONCRETE), avenue)
            .stairs(true, 41, 151, 2, Blocks.QUARTZ_STAIRS);
        details.add(() -> {
            thin.entrance(this.p, W, 43, 2, null).entrance(this.p, E, 48, 1, Blocks.BIRCH_DOOR);
            use(thin, CAFE, FASHION, BAR, OFFICE);
            names(thin, true, 28, 3, 13);
            blade(thin, W, 40, 34, 4, 31);
            blade(thin, W, 49, 34, 3, 25);
        });
        Building green = add(140, 26, 155, 36, 6, 4, 14, Facades.style(
            Facades.ribbon(Blocks.GREEN_TERRACOTTA, Blocks.GRAY_CONCRETE, Blocks.GLASS, 2), Facades.shopFront(Blocks.GRAY_CONCRETE, Blocks.GREEN_CONCRETE, Blocks.GLASS),
            Blocks.GRAY_CONCRETE, Blocks.SPRUCE_PLANKS, Blocks.GRAY_CONCRETE), avenue).stairs(true, 28, 151, 2, Blocks.STONE_STAIRS);
        details.add(() -> {
            green.entrance(this.p, W, 30, 2, null).entrance(this.p, E, 35, 1, Blocks.SPRUCE_DOOR);
            use(green, STORE, BAR, CAFE, OFFICE);
            names(green, true, 28, 3, 11);
            blade(green, W, 27, 34, 3, 33);
            blade(green, W, 35, 34, 4, 26);
        });
        Building end = add(145, 4, 155, 24, 6, 4, 21, Facades.style(
            Facades.holes(Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.WHITE_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS, 3, 2), Facades.shopFront(Blocks.WHITE_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.GLASS),
            Blocks.WHITE_CONCRETE, Blocks.OAK_PLANKS, Blocks.LIGHT_GRAY_TERRACOTTA), avenue).ladder(154, 5, S);
        details.add(() -> {
            end.entrance(this.p, W, 18, 2, null);
            use(end, STORE, FLAT);
            names(end, true, 28, 3, 9);
            blade(end, W, 22, 34, 3, 25);
        });
    }

    // ---- behind the railway --------------------------------------------------------------------------------------------

    private void east(List<Runnable> details) {
        int[][] rows = {{4, 30, 23}, {33, 58, 15}, {61, 86, 19}, {112, 138, 17}, {141, 168, 22}, {171, 203, 13}};
        Block[][] looks = {
            {Blocks.GRAY_CONCRETE, Blocks.POLISHED_DEEPSLATE, Blocks.LIGHT_BLUE_STAINED_GLASS}, {Blocks.BRICKS, Blocks.WHITE_CONCRETE, Blocks.GLASS},
            {Blocks.WHITE_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE, Blocks.LIGHT_BLUE_STAINED_GLASS}, {Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.BLACK_CONCRETE, Blocks.YELLOW_STAINED_GLASS},
            {Blocks.CYAN_TERRACOTTA, Blocks.LIGHT_GRAY_CONCRETE, Blocks.WHITE_STAINED_GLASS}, {Blocks.WHITE_TERRACOTTA, Blocks.BROWN_CONCRETE, Blocks.GLASS},
        };
        for (int i = 0; i < rows.length; i++) {
            int z0 = rows[i][0];
            int z1 = rows[i][1];
            Block[] look = looks[i];
            Building b = add(182, z0, 203, z1, 6, 4, rows[i][2], Facades.style(
                i % 3 == 0 ? Facades.ribbon(look[0], look[1], look[2], 2) : i % 3 == 1 ? Facades.holes(look[0], look[1], look[2], 4, 2) : Facades.curtain(look[2], Blocks.WHITE_STAINED_GLASS, look[0], look[1], 4),
                Facades.shopFront(look[1], Blocks.BLACK_CONCRETE, Blocks.GLASS), look[1], Blocks.SMOOTH_STONE, look[0]), WHOLE).stairs(true, z0 + 6, 196, 2, Blocks.STONE_STAIRS);
            details.add(() -> {
                b.entrance(this.p, W, z0 + 6, 2, null);
                use(b, STORE, z0 % 2 == 0 ? OFFICE : FLAT);
                if (z1 == 86) {
                    b.entrance(this.p, S, 188, 3, null);
                    names(b, false, 28, 3, 11);
                    blade(b, S, 183, 34, 4, 31);
                    blade(b, S, 199, 34, 3, 25);
                } else if (z0 == 112) {
                    b.entrance(this.p, N, 188, 3, null);
                    names(b, false, 28, 3, 11);
                    blade(b, N, 184, 34, 4, 26);
                    blade(b, N, 194, 34, 5, 25);
                }
            });
        }
    }
}
