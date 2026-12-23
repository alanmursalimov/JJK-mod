package com.jjkfruits.world.campus;

import com.jjkfruits.world.campus.Pen.Wall;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The assembly hall on its stone base at the head of the court. */
final class MainHall {
    /** A bowl of fire, drawn in clay and light: k frame, r/o/y flames, w glow, i iron, . plain. */
    private static final String[] MURAL = {
            "kkkkkkkkkkkkk",
            "k.....r.....k",
            "k..r..rr....k",
            "k..rr.ror...k",
            "k...rrooor..k",
            "k..rroyyor..k",
            "k..roywwyor.k",
            "k.iiiiiiiii.k",
            "k..iwwwwwi..k",
            "k...iiiii...k",
            "kkkkkkkkkkkkk"};

    private final Pen p;

    MainHall(Pen p) {
        this.p = p;
    }

    void draw() {
        base();
        walls();
        new Roof(this.p, 60, 47, 100, 69, 40, 4).skirt(4);
        new Roof(this.p, 61, 48, 99, 68, 45, 3).full(true, 5);
        inside();
        for (int x = 63; x <= 97; x += 4) {
            this.p.hang(x, 41, 67, 0);
            this.p.hang(x, 41, 49, 0);
        }
        for (int z = 53; z <= 65; z += 4) {
            this.p.hang(62, 41, z, 0);
            this.p.hang(98, 41, z, 0);
        }
        this.p.basket(66, 31, 72, 5);
        this.p.basket(94, 31, 72, 5);
    }

    private void base() {
        int g = Terrain.COURT;
        for (int x = 59; x <= 101; x++) {
            for (int z = 45; z <= 70; z++) {
                this.p.c.set(x, g + 1, z, Terrain.masonry(x, g + 1, z));
                this.p.c.set(x, g + 2, z, x == 59 || x == 101 || z == 45 || z == 70 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS);
            }
        }
        this.p.box(61, 33, 48, 99, 33, 68, Blocks.SPRUCE_PLANKS);
        for (int x = 61; x <= 99; x++) {
            this.p.beamX(x, x, 33, 48, Blocks.STRIPPED_DARK_OAK_LOG);
            this.p.beamX(x, x, 33, 68, Blocks.STRIPPED_DARK_OAK_LOG);
        }
        this.p.beamZ(49, 67, 33, 61, Blocks.STRIPPED_DARK_OAK_LOG);
        this.p.beamZ(49, 67, 33, 99, Blocks.STRIPPED_DARK_OAK_LOG);
        this.p.flight(72, g + 1, 72, Pen.N, 2, 17, Blocks.POLISHED_ANDESITE_STAIRS, Blocks.STONE_BRICKS);
        this.p.flight(76, g + 3, 69, Pen.N, 1, 9, Blocks.DARK_OAK_STAIRS, Blocks.STONE_BRICKS);
        // railing of the veranda
        for (int x = 61; x <= 99; x++) {
            if (x < 76 || x > 84) {
                this.p.c.set(x, 34, 68, Blocks.DARK_OAK_FENCE);
            }
            this.p.c.set(x, 34, 48, Blocks.DARK_OAK_FENCE);
        }
        this.p.box(61, 34, 48, 61, 34, 68, Blocks.DARK_OAK_FENCE);
        this.p.box(99, 34, 48, 99, 34, 68, Blocks.DARK_OAK_FENCE);
        for (int x : new int[] {61, 69, 75, 85, 91, 99}) {
            this.p.box(x, 34, 68, x, 40, 68, Blocks.DARK_OAK_LOG);
            this.p.box(x, 34, 48, x, 40, 48, Blocks.DARK_OAK_LOG);
        }
        for (int z = 54; z <= 62; z += 8) {
            this.p.box(61, 34, z, 61, 40, z, Blocks.DARK_OAK_LOG);
            this.p.box(99, 34, z, 99, 40, z, Blocks.DARK_OAK_LOG);
        }
    }

    private void walls() {
        this.p.wall(64, 65, 96, 65, 34, 8, 4, Wall.SHOJI);
        this.p.wall(64, 51, 96, 51, 34, 8, 4, Wall.PLASTER);
        this.p.wall(64, 51, 64, 65, 34, 8, 7, Wall.SHOJI);
        this.p.wall(96, 51, 96, 65, 34, 8, 7, Wall.SHOJI);
        this.p.wall(64, 65, 96, 65, 42, 4, 4, Wall.SHOJI);
        this.p.wall(64, 51, 96, 51, 42, 4, 4, Wall.SHOJI);
        this.p.wall(64, 51, 64, 65, 42, 4, 7, Wall.SHOJI);
        this.p.wall(96, 51, 96, 65, 42, 4, 7, Wall.SHOJI);
        // the wide front opening
        this.p.box(77, 34, 65, 83, 38, 65, Blocks.AIR);
        this.p.beamX(77, 83, 38, 65, Blocks.STRIPPED_DARK_OAK_LOG);
        this.p.bracket(77, 37, 65, Blocks.DARK_OAK_STAIRS, Pen.W);
        this.p.bracket(83, 37, 65, Blocks.DARK_OAK_STAIRS, Pen.E);
        this.p.doubleDoor(64, 34, 60, Blocks.DARK_OAK_DOOR, Pen.W);
        this.p.doubleDoor(96, 34, 59, Blocks.DARK_OAK_DOOR, Pen.E);
    }

    private void inside() {
        this.p.box(65, 33, 52, 95, 33, 64, Blocks.SPRUCE_PLANKS);
        this.p.box(78, 33, 56, 82, 33, 65, Blocks.DARK_OAK_PLANKS);
        // pillars, beams and lanterns
        for (int x : new int[] {69, 75, 85, 91}) {
            for (int z : new int[] {55, 62}) {
                this.p.c.set(x, 34, z, Blocks.POLISHED_DEEPSLATE);
                this.p.box(x, 35, z, x, 45, z, Blocks.STRIPPED_DARK_OAK_LOG);
                this.p.bracket(x - 1, 43, z, Blocks.DARK_OAK_STAIRS, Pen.E);
                this.p.bracket(x + 1, 43, z, Blocks.DARK_OAK_STAIRS, Pen.W);
            }
            this.p.beamZ(52, 54, 42, x, Blocks.DARK_OAK_LOG);
            this.p.beamZ(56, 61, 42, x, Blocks.DARK_OAK_LOG);
            this.p.beamZ(63, 64, 42, x, Blocks.DARK_OAK_LOG);
            this.p.hang(x, 42, 58, 2);
            this.p.hang(x, 42, 64, 1);
        }
        for (int x : new int[] {72, 77, 83, 88}) {
            this.p.beamZ(56, 61, 44, x, Blocks.DARK_OAK_LOG);
            this.p.hang(x, 44, 59, 4);
        }
        for (int z : new int[] {55, 62}) {
            for (int x = 65; x <= 95; x++) {
                if (x != 69 && x != 75 && x != 85 && x != 91) {
                    this.p.beamX(x, x, 44, z, Blocks.DARK_OAK_LOG);
                }
            }
            this.p.hang(80, 44, z, 3);
            this.p.hang(66, 44, z, 3);
            this.p.hang(94, 44, z, 3);
        }
        // the speakers' floor: no seat of honour, everybody stands here
        this.p.box(72, 34, 52, 88, 34, 54, Blocks.DARK_OAK_PLANKS);
        this.p.flight(72, 34, 55, Pen.N, 1, 17, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_PLANKS);
        for (int x : new int[] {75, 85}) {
            this.p.c.set(x, 34, 55, Blocks.POLISHED_DEEPSLATE);
            this.p.box(x, 35, 55, x, 45, 55, Blocks.STRIPPED_DARK_OAK_LOG);
        }
        for (int row = 0; row < MURAL.length; row++) {
            for (int i = 0; i < MURAL[row].length(); i++) {
                this.p.c.set(74 + i, 45 - row, 52, colour(MURAL[row].charAt(i)));
            }
        }
        this.p.basket(67, 34, 53, 2);
        this.p.basket(93, 34, 53, 2);
        for (int z = 57; z <= 63; z += 2) {
            for (int x = 67; x <= 93; x += 2) {
                if ((x < 77 || x > 83) && this.p.c.get(x, 34, z).isAir()) {
                    this.p.c.set(x, 34, z, (x + z) % 4 == 0 ? Blocks.ORANGE_CARPET : Blocks.BROWN_CARPET);
                }
            }
        }
        for (int x : new int[] {71, 73, 87, 89}) {
            this.p.c.set(x, 34, 52, Blocks.POLISHED_DEEPSLATE);
            this.p.c.set(x, 35, 52, x == 71 || x == 89 ? Blocks.POTTED_BAMBOO : Blocks.POTTED_FERN);
        }
    }

    private static Block colour(char c) {
        return switch (c) {
            case 'k' -> Blocks.DARK_OAK_PLANKS;
            case 'r' -> Blocks.RED_TERRACOTTA;
            case 'o' -> Blocks.ORANGE_TERRACOTTA;
            case 'y' -> Blocks.YELLOW_TERRACOTTA;
            case 'w' -> Blocks.SHROOMLIGHT;
            case 'i' -> Blocks.POLISHED_BLACKSTONE;
            default -> Blocks.CALCITE;
        };
    }
}
