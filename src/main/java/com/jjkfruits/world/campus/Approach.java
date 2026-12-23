package com.jjkfruits.world.campus;

import com.jjkfruits.world.campus.Pen.Wall;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** From the sealed tunnel where visitors arrive, up the long stairs and through three gates to the gatehouse. */
final class Approach {
    private static final int CX = 80;

    private final Pen p;

    Approach(Pen p) {
        this.p = p;
    }

    void draw() {
        plaza();
        stairs(147, Terrain.PLAZA + 1);
        stairs(133, Terrain.LANDING + 1);
        stairs(117, Terrain.GARDEN + 1);
        landing(134, 141, Terrain.LANDING);
        landing(118, 127, Terrain.GARDEN);
        landing(109, 111, Terrain.COURT);
        gate(149, Terrain.PLAZA + 1, 0);
        gate(138, Terrain.LANDING + 1, 1);
        gate(122, Terrain.GARDEN + 1, 2);
        compoundWall();
        gatehouse();
    }

    private void plaza() {
        int g = Terrain.PLAZA;
        for (int x = 66; x <= 94; x++) {
            for (int z = 148; z <= 159; z++) {
                if (Math.pow((x - CX) / 14.0, 2) + Math.pow((z - 153) / 7.0, 2) <= 1.05) {
                    this.p.c.set(x, g, z, paving(x, z));
                }
            }
        }
        // the tunnel, closed for good behind the visitor
        this.p.box(70, g + 1, 160, 90, g + 11, 164, Blocks.STONE_BRICKS);
        for (int x = 70; x <= 90; x++) {
            for (int y = g + 1; y <= g + 11; y++) {
                for (int z = 160; z <= 164; z++) {
                    this.p.c.set(x, y, z, Terrain.masonry(x, y, z));
                }
            }
            this.p.stair(x, g + 12, 160, Blocks.DEEPSLATE_TILE_STAIRS, Pen.S);
            this.p.box(x, g + 12, 161, x, g + 12, 164, Blocks.DEEPSLATE_TILES);
        }
        for (int x = 76; x <= 84; x++) {
            int h = Math.abs(x - CX) == 4 ? 5 : Math.abs(x - CX) == 3 ? 6 : 7;
            this.p.box(x, g + 1, 160, x, g + h, 160, Blocks.AIR);
            this.p.box(x, g + 1, 161, x, g + h, 161, Math.abs(x - CX) % 4 == 0 ? Blocks.DARK_OAK_LOG : Blocks.DARK_OAK_PLANKS);
            this.p.c.set(x, g + 3, 161, Blocks.POLISHED_BLACKSTONE);
            this.p.c.set(x, g + 6, 161, Blocks.POLISHED_BLACKSTONE);
            this.p.c.set(x, g, 160, Blocks.POLISHED_ANDESITE);
        }
        this.p.hang(77, g + 7, 160, 0);
        this.p.hang(83, g + 7, 160, 0);
        this.p.basket(73, g + 1, 157, 3);
        this.p.basket(87, g + 1, 157, 3);
        this.p.stoneLantern(68, g + 1, 153);
        this.p.stoneLantern(92, g + 1, 153);
    }

    static Block paving(int x, int z) {
        if (Math.abs(x - CX) <= 2) {
            return Math.abs(x - CX) == 2 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_ANDESITE;
        }
        double n = Noise.at(x, z, 1, 11);
        return n > 0.86 ? Blocks.MOSSY_STONE_BRICKS : n > 0.74 ? Blocks.ANDESITE : n > 0.64 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS;
    }

    /** Six steps northwards from row z, with a balustrade and a fire bowl at each end. */
    private void stairs(int z, int y) {
        this.p.flight(75, y, z, Pen.N, 6, 11, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS);
        for (int i = 0; i < 6; i++) {
            this.p.stair(CX, y + i, z - i, Blocks.POLISHED_ANDESITE_STAIRS, Pen.N);
            for (int x : new int[] {74, 86}) {
                this.p.c.set(x, y + i, z - i, Blocks.POLISHED_ANDESITE);
                this.p.c.set(x, y + i + 1, z - i, Blocks.STONE_BRICK_WALL);
            }
        }
        for (int x : new int[] {74, 86}) {
            this.p.c.set(x, y, z + 1, Blocks.CHISELED_STONE_BRICKS);
            this.p.brazier(x, y + 1, z + 1);
        }
    }

    private void landing(int z0, int z1, int y) {
        for (int x = 74; x <= 86; x++) {
            for (int z = z0; z <= z1; z++) {
                this.p.c.set(x, y, z, paving(x, z));
            }
        }
    }

    /** Own design: twin dark pillars, a stepped triple beam with lattice, a small tiled cap and a fire bowl in the middle. */
    private void gate(int z, int y, int rank) {
        int half = 6;
        int top = y + 7 + rank;
        for (int side : new int[] {-1, 1}) {
            for (int dz : new int[] {-1, 1}) {
                int x = CX + side * half;
                this.p.c.set(x, y, z + dz, Blocks.POLISHED_DEEPSLATE);
                this.p.box(x, y + 1, z + dz, x, top + 1, z + dz, Blocks.DARK_OAK_LOG);
                this.p.bracket(x - side, top - 2, z + dz, Blocks.DARK_OAK_STAIRS, side > 0 ? Pen.E : Pen.W);
            }
            int x = CX + side * half;
            this.p.box(x, y, z, x, y, z, Blocks.POLISHED_DEEPSLATE);
            for (int h = y + 1; h < top - 1; h++) {
                this.p.c.set(x, h, z, h % 3 == 0 ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DARK_OAK_FENCE);
            }
            this.p.basket(CX + side * (half + 3), y, z + 2, 2 + rank);
        }
        for (int dz : new int[] {-1, 1}) {
            this.p.beamX(CX - half - 1, CX + half + 1, top - 1, z + dz, Blocks.STRIPPED_DARK_OAK_LOG);
            this.p.beamX(CX - half - 2, CX + half + 2, top + 1, z + dz, Blocks.STRIPPED_DARK_OAK_LOG);
        }
        this.p.beamX(CX - half - 1, CX + half + 1, top - 1, z, Blocks.DARK_OAK_LOG);
        for (int x = CX - half + 1; x < CX + half; x++) {
            this.p.c.set(x, top, z, (x - CX) % 3 == 0 ? Blocks.DARK_OAK_PLANKS : Blocks.DARK_OAK_FENCE);
        }
        this.p.box(CX - half - 1, top + 1, z, CX + half + 1, top + 1, z, Blocks.DARK_OAK_PLANKS);
        new Roof(this.p, CX - half - 4, z - 3, CX + half + 4, z + 3, top + 2, 2).full(true, 2);
        this.p.hang(CX - 3, top - 1, z, 0);
        this.p.hang(CX + 3, top - 1, z, 0);
        // the middle bowl
        this.p.c.set(CX, top - 2, z, Blocks.IRON_CHAIN);
        this.p.box(CX - 1, top - 3, z - 1, CX + 1, top - 3, z + 1, Blocks.IRON_BARS);
        this.p.c.set(CX, top - 3, z, Blocks.SHROOMLIGHT);
    }

    /** A plastered wall with a tiled cap along the front of the school and down both sides. */
    private void compoundWall() {
        int y = Terrain.COURT + 1;
        for (int x = 19; x <= 141; x++) {
            boolean sideGate = x >= 26 && x <= 28 || x >= 132 && x <= 134;
            if (x >= 66 && x <= 94 || sideGate) {
                continue;
            }
            panel(x, y, 104, x % 6 == 0 || x == 25 || x == 29 || x == 131 || x == 135);
            for (int side : new int[] {-1, 1}) {
                this.p.stair(x, y + 4, 104 + side, Blocks.DEEPSLATE_TILE_STAIRS, side < 0 ? Pen.S : Pen.N);
            }
            this.p.c.set(x, y + 4, 104, Blocks.DEEPSLATE_TILES);
            this.p.c.set(x, y + 5, 104, Blocks.DEEPSLATE_TILE_SLAB);
        }
        for (int x : new int[] {27, 133}) {
            sideGate(x, y);
        }
    }

    private void panel(int x, int y, int z, boolean post) {
        this.p.c.set(x, y, z, post ? Blocks.DARK_OAK_LOG : Blocks.STONE_BRICKS);
        this.p.box(x, y + 1, z, x, y + 3, z, post ? Blocks.DARK_OAK_LOG : Blocks.CALCITE);
        if (!post) {
            this.p.beamX(x, x, y + 3, z, Blocks.STRIPPED_DARK_OAK_LOG);
        }
    }

    /** The way from the lower gardens: a flight of steps and a roofed opening in the wall. */
    private void sideGate(int x, int y) {
        this.p.flight(x - 1, Terrain.GARDEN + 1, 117, Pen.N, 6, 3, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS);
        for (int i = 0; i < 6; i++) {
            for (int side : new int[] {-2, 2}) {
                for (int h = Terrain.GARDEN + 1; h <= Terrain.GARDEN + 1 + i; h++) {
                    this.p.c.set(x + side, h, 117 - i, Terrain.masonry(x + side, h, 117 - i));
                }
                this.p.c.set(x + side, Terrain.GARDEN + 2 + i, 117 - i, Blocks.STONE_BRICK_WALL);
            }
        }
        for (int z = 101; z <= 111; z++) {
            for (int dx = -1; dx <= 1; dx++) {
                this.p.c.set(x + dx, y - 1, z, paving(x + dx, z));
            }
        }
        for (int side : new int[] {-2, 2}) {
            this.p.box(x + side, y, 104, x + side, y + 5, 104, Blocks.DARK_OAK_LOG);
        }
        this.p.beamX(x - 2, x + 2, y + 4, 104, Blocks.STRIPPED_DARK_OAK_LOG);
        this.p.box(x - 1, y + 5, 104, x + 1, y + 5, 104, Blocks.DARK_OAK_PLANKS);
        new Roof(this.p, x - 4, 102, x + 4, 106, y + 5, 2).full(true, 1);
        this.p.hang(x, y + 4, 104, 0);
    }

    private void gatehouse() {
        int y = Terrain.COURT + 1;
        this.p.box(65, y - 1, 100, 95, y - 1, 108, Blocks.STONE_BRICKS);
        for (int x = 76; x <= 84; x++) {
            for (int z = 100; z <= 108; z++) {
                this.p.c.set(x, y - 1, z, paving(x, z));
            }
        }
        for (int[] room : new int[][] {{66, 75}, {85, 94}}) {
            this.p.box(room[0], y - 1, 101, room[1], y - 1, 107, Blocks.SPRUCE_PLANKS);
            this.p.wall(room[0], 101, room[1], 101, y, 7, 3, Wall.SHOJI);
            this.p.wall(room[0], 107, room[1], 107, y, 7, 3, Wall.PLASTER);
            this.p.wall(room[0], 101, room[0], 107, y, 7, 3, Wall.PLASTER);
            this.p.wall(room[1], 101, room[1], 107, y, 7, 3, Wall.PLASTER);
            guardRoom(room[0] + 1, room[1] - 1, y);
        }
        this.p.door(75, y, 105, Blocks.SPRUCE_DOOR, Pen.W, false);
        this.p.door(85, y, 105, Blocks.SPRUCE_DOOR, Pen.E, false);
        // the passage: beams, brackets and the two open leaves of the great door
        this.p.box(76, y + 6, 101, 84, y + 6, 107, Blocks.DARK_OAK_PLANKS);
        for (int z = 101; z <= 107; z += 3) {
            this.p.beamX(76, 84, y + 5, z, Blocks.STRIPPED_DARK_OAK_LOG);
            this.p.bracket(76, y + 4, z, Blocks.DARK_OAK_STAIRS, Pen.W);
            this.p.bracket(84, y + 4, z, Blocks.DARK_OAK_STAIRS, Pen.E);
            this.p.hang(78, y + 5, z, 0);
            this.p.hang(82, y + 5, z, 0);
        }
        for (int z = 102; z <= 103; z++) {
            for (int h = 0; h < 4; h++) {
                this.p.trapdoor(76, y + h, z, Blocks.DARK_OAK_TRAPDOOR, Pen.E, true, false);
                this.p.trapdoor(84, y + h, z, Blocks.DARK_OAK_TRAPDOOR, Pen.W, true, false);
            }
        }
        new Roof(this.p, 63, 98, 97, 110, y + 6, 3).full(true, 4);
        lanternLoft(y + 11);
        this.p.basket(72, y, 110, 4);
        this.p.basket(88, y, 110, 4);
    }

    /** The glowing paper storey on the gatehouse roof; filled with light, nobody can enter it. */
    private void lanternLoft(int y) {
        this.p.box(73, y, 102, 87, y + 3, 106, Blocks.DARK_OAK_PLANKS);
        for (int x = 73; x <= 87; x++) {
            for (int z : new int[] {102, 106}) {
                if ((x - 73) % 2 == 0) {
                    this.p.box(x, y, z, x, y + 3, z, Blocks.DARK_OAK_LOG);
                } else {
                    this.p.box(x, y + 1, z, x, y + 3, z, Blocks.WHITE_STAINED_GLASS_PANE);
                    this.p.box(x, y + 1, z < 104 ? 103 : 105, x, y + 3, z < 104 ? 103 : 105, Blocks.SHROOMLIGHT);
                }
            }
        }
        for (int x : new int[] {73, 87}) {
            this.p.box(x, y + 1, 104, x, y + 3, 104, Blocks.WHITE_STAINED_GLASS_PANE);
            this.p.box(x == 73 ? 74 : 86, y + 1, 104, x == 73 ? 74 : 86, y + 3, 104, Blocks.SHROOMLIGHT);
        }
        new Roof(this.p, 70, 99, 90, 109, y + 4, 3).full(true, 3);
    }

    private void guardRoom(int x0, int x1, int y) {
        this.p.box(x0, y + 6, 102, x1, y + 6, 106, Blocks.DARK_OAK_PLANKS);
        this.p.hang(x0 + 2, y + 6, 104, 1);
        this.p.hang(x1 - 2, y + 6, 104, 1);
        this.p.box(x0 + 1, y, 106, x1 - 3, y, 106, Blocks.BOOKSHELF);
        this.p.table(x0 + 3, y, 104);
        this.p.table(x0 + 4, y, 104);
        this.p.candles(x0 + 3, y + 1, 104, 2);
        this.p.stair(x0 + 3, y, 103, Blocks.SPRUCE_STAIRS, Pen.N);
        this.p.stair(x0 + 4, y, 103, Blocks.SPRUCE_STAIRS, Pen.N);
        this.p.c.set(x0 + 1, y + 1, 106, Blocks.POTTED_FERN);
        this.p.box(x0 + 2, y, 105, x1 - 2, y, 105, Blocks.ORANGE_CARPET);
    }
}
