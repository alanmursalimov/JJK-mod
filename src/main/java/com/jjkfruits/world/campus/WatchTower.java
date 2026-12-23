package com.jjkfruits.world.campus;

import com.jjkfruits.world.campus.Pen.Wall;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;

/** The watch fire on the summit: a slim tower like a shrine, its fire above every roof of the school. */
final class WatchTower {
    private static final int CX = 80;
    private static final int CZ = 12;
    private static final int G = Terrain.SUMMIT;

    private final Pen p;

    WatchTower(Pen p) {
        this.p = p;
    }

    private void square(int half, int y0, int y1, Block b) {
        this.p.box(CX - half, y0, CZ - half, CX + half, y1, CZ + half, b);
    }

    private void walls(int y, int h, Wall kind) {
        this.p.wall(CX - 3, CZ - 3, CX + 3, CZ - 3, y, h, 3, kind);
        this.p.wall(CX - 3, CZ + 3, CX + 3, CZ + 3, y, h, 3, kind);
        this.p.wall(CX - 3, CZ - 3, CX - 3, CZ + 3, y, h, 3, kind);
        this.p.wall(CX + 3, CZ - 3, CX + 3, CZ + 3, y, h, 3, kind);
    }

    void draw() {
        for (int x = CX - 8; x <= CX + 8; x++) {
            for (int z = CZ - 5; z <= CZ + 7; z++) {
                this.p.c.set(x, G, z, Approach.paving(x, z));
            }
        }
        for (int y = G + 1; y <= G + 6; y++) {
            for (int x = CX - 4; x <= CX + 4; x++) {
                for (int z = CZ - 4; z <= CZ + 4; z++) {
                    this.p.c.set(x, y, z, Terrain.masonry(x, y, z));
                }
            }
        }
        square(2, G + 1, G + 5, Blocks.AIR);
        square(2, G, G, Blocks.DEEPSLATE_TILES);
        square(3, G + 6, G + 6, Blocks.DARK_OAK_PLANKS);
        this.p.box(CX, G + 1, CZ + 3, CX, G + 3, CZ + 4, Blocks.AIR);
        this.p.bracket(CX, G + 3, CZ + 4, Blocks.STONE_BRICK_STAIRS, Pen.N);
        this.p.door(CX, G + 1, CZ + 3, Blocks.DARK_OAK_DOOR, Pen.N, false);
        this.p.c.set(CX, G + 3, CZ + 3, Blocks.STONE_BRICKS);
        walls(G + 7, 6, Wall.SHOJI);
        square(3, G + 13, G + 13, Blocks.DARK_OAK_PLANKS);
        walls(G + 14, 6, Wall.SHOJI);
        new Roof(this.p, CX - 6, CZ - 6, CX + 6, CZ + 6, G + 5, 3).skirt(3);
        new Roof(this.p, CX - 6, CZ - 6, CX + 6, CZ + 6, G + 12, 3).skirt(3);
        fireRoom(G + 20);
        ladder();
        for (int y : new int[] {G + 1, G + 7, G + 14}) {
            this.p.c.set(CX + 2, y, CZ - 2, Blocks.POLISHED_DEEPSLATE);
            this.p.c.set(CX + 2, y + 1, CZ - 2, Blocks.LANTERN);
            this.p.c.set(CX - 2, y, CZ + 2, Blocks.BOOKSHELF);
            this.p.c.set(CX - 2, y + 1, CZ + 2, Blocks.POTTED_FERN);
        }
        for (int side : new int[] {-1, 1}) {
            this.p.basket(CX + side * 7, G + 1, CZ + 5, 3);
            this.p.stoneLantern(CX + side * 7, G + 1, CZ - 2);
        }
    }

    private void fireRoom(int y) {
        square(5, y, y, Blocks.DARK_OAK_PLANKS);
        square(2, y, y, Blocks.POLISHED_DEEPSLATE);
        for (int i = -4; i <= 4; i++) {
            for (Direction d : Pen.SIDES) {
                int x = CX + d.getStepX() * 4 + d.getStepZ() * i;
                int z = CZ + d.getStepZ() * 4 + d.getStepX() * i;
                if (i % 2 == 0) {
                    this.p.bracket(x, y - 1, z, Blocks.DARK_OAK_STAIRS, d.getOpposite());
                }
            }
        }
        for (int i = -5; i <= 5; i++) {
            for (int side : new int[] {-5, 5}) {
                this.p.c.set(CX + i, y + 1, CZ + side, Blocks.DARK_OAK_FENCE);
                this.p.c.set(CX + side, y + 1, CZ + i, Blocks.DARK_OAK_FENCE);
            }
        }
        for (int sx : new int[] {-1, 1}) {
            for (int sz : new int[] {-1, 1}) {
                this.p.box(CX + 5 * sx, y + 1, CZ + 5 * sz, CX + 5 * sx, y + 11, CZ + 5 * sz, Blocks.DARK_OAK_LOG);
                this.p.bracket(CX + 4 * sx, y + 10, CZ + 5 * sz, Blocks.DARK_OAK_STAIRS, sx < 0 ? Pen.W : Pen.E);
                this.p.bracket(CX + 5 * sx, y + 10, CZ + 4 * sz, Blocks.DARK_OAK_STAIRS, sz < 0 ? Pen.N : Pen.S);
            }
        }
        for (int side : new int[] {-5, 5}) {
            this.p.beamX(CX - 4, CX + 4, y + 11, CZ + side, Blocks.STRIPPED_DARK_OAK_LOG);
            this.p.beamZ(CZ - 4, CZ + 4, y + 11, CX + side, Blocks.STRIPPED_DARK_OAK_LOG);
        }
        Grounds.bigBasket(this.p, CX, y + 1, CZ);
        new Roof(this.p, CX - 7, CZ - 7, CX + 7, CZ + 7, y + 11, 2).full(true, 7);
        int top = y + 20;
        this.p.c.set(CX, top - 2, CZ, Blocks.POLISHED_DEEPSLATE);
        this.p.c.set(CX, top - 1, CZ, Blocks.SHROOMLIGHT);
        this.p.c.set(CX, top, CZ, Blocks.POLISHED_DEEPSLATE_SLAB);
    }

    /** One ladder from the ground to the fire, in the north-west corner. */
    private void ladder() {
        int x = CX - 2;
        int z = CZ - 2;
        this.p.box(x, G + 1, z - 1, x, G + 20, z - 1, Blocks.DARK_OAK_PLANKS);
        for (int y = G + 1; y <= G + 20; y++) {
            this.p.c.set(x, y, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
    }
}
