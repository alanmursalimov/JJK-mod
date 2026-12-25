package com.jjkfruits.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A box of blocks in memory: what a building site looks like when it is whole. Local coordinates start at 0.
 * Writing outside the box is ignored, so shapes may hang over the edge.
 */
public final class Canvas {
    public final int sx;
    public final int sy;
    public final int sz;
    private final short[] cells;
    private final List<BlockState> palette = new ArrayList<>();
    private final Map<BlockState, Short> index = new HashMap<>();

    public Canvas(int sx, int sy, int sz) {
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
        this.cells = new short[sx * sy * sz];
        this.palette.add(Blocks.AIR.defaultBlockState());
        this.index.put(Blocks.AIR.defaultBlockState(), (short) 0);
    }

    public boolean inside(int x, int y, int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < this.sx && y < this.sy && z < this.sz;
    }

    /** Air outside the box. */
    public BlockState get(int x, int y, int z) {
        return inside(x, y, z) ? this.palette.get(this.cells[(y * this.sz + z) * this.sx + x]) : this.palette.get(0);
    }

    public void set(int x, int y, int z, BlockState state) {
        if (!inside(x, y, z)) {
            return;
        }
        Short i = this.index.get(state);
        if (i == null) {
            if (state.getBlock() instanceof EntityBlock) {
                // chests, signs, banners... would need saved contents, which a rebuild could destroy or duplicate
                throw new IllegalArgumentException("No block entities in a blueprint: " + state);
            }
            i = (short) this.palette.size();
            this.palette.add(state);
            this.index.put(state, i);
        }
        this.cells[(y * this.sz + z) * this.sx + x] = i;
    }

    public void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    /** Fill a box, both corners included, in any order. */
    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
                    set(x, y, z, state);
                }
            }
        }
    }

    /** Light without a lamp over a fighting ground, so that everybody sees their enemies. y is the level of the feet. */
    public void glow(int cx, int y, int cz, int radius, int level) {
        BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, level);
        for (int z = cz - radius / 5 * 5; z <= cz + radius; z += 5) {
            for (int x = cx - radius / 5 * 5; x <= cx + radius; x += 5) {
                if (get(x, y + 3, z).isAir()) {
                    set(x, y + 3, z, light);
                }
            }
        }
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        fill(x0, y0, z0, x1, y1, z1, block.defaultBlockState());
    }
}
