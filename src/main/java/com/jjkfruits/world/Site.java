package com.jjkfruits.world;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.world.campus.CampusBlueprint;
import com.jjkfruits.world.shibuya.ShibuyaBlueprint;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The places in the story dimension. Each is one {@link Blueprint}, set down far from the others in an empty world. */
public enum Site {
    /** Kagaribi Academy: nothing here can be broken, and what breaks anyway mends at once. */
    CAMPUS(new CampusBlueprint(), 0, 160, 176, true, 20 * 60),
    /** Shibuya: everything can be broken, and is rebuilt three days (72000 ticks) after the first damage. */
    SHIBUYA(new ShibuyaBlueprint(), 2048, 208, 208, false, 3 * 24000);

    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, JJKFruits.id("kagaribi"));
    /** World height of the canvas' bottom layer. */
    public static final int BASE_Y = 32;

    private final Blueprint blueprint;
    public final int x0;
    public final int sizeX;
    public final int sizeZ;
    public final boolean safe;
    public final int rebuildAfter;
    private @Nullable Canvas canvas;

    Site(Blueprint blueprint, int x0, int sizeX, int sizeZ, boolean safe, int rebuildAfter) {
        this.blueprint = blueprint;
        this.x0 = x0;
        this.sizeX = sizeX;
        this.sizeZ = sizeZ;
        this.safe = safe;
        this.rebuildAfter = rebuildAfter;
    }

    /** The whole site as it should be. Drawn once, on first use (also from chunk generation threads). */
    synchronized Canvas canvas() {
        if (this.canvas == null) {
            Canvas c = this.blueprint.draw();
            if (c.sx != this.sizeX || c.sz != this.sizeZ) {
                throw new IllegalStateException(this + " is drawn " + c.sx + "x" + c.sz);
            }
            this.canvas = c;
        }
        return this.canvas;
    }

    public boolean contains(double x, double z) {
        return x >= this.x0 && x < this.x0 + this.sizeX && z >= 0 && z < this.sizeZ;
    }

    public BlockState original(BlockPos pos) {
        return canvas().get(pos.getX() - this.x0, pos.getY() - BASE_Y, pos.getZ());
    }

    public Vec3 arrival() {
        return this.blueprint.arrival().add(this.x0, BASE_Y, 0);
    }

    public float arrivalYaw() {
        return this.blueprint.arrivalYaw();
    }

    public static @Nullable Site at(Level level, double x, double z) {
        if (level.dimension() == LEVEL) {
            for (Site s : values()) {
                if (s.contains(x, z)) {
                    return s;
                }
            }
        }
        return null;
    }

    public static @Nullable Site at(Level level, BlockPos pos) {
        return at(level, pos.getX(), pos.getZ());
    }
}
