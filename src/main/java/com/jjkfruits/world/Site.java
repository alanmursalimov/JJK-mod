package com.jjkfruits.world;

import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.world.campus.CampusBlueprint;
import com.jjkfruits.world.school.SchoolBlueprint;
import com.jjkfruits.world.shibuya.ShibuyaBlueprint;
import com.jjkfruits.world.shinjuku.ShinjukuBlueprint;
import com.jjkfruits.world.shrine.ShrineBlueprint;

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
    SHIBUYA(new ShibuyaBlueprint(), 2048, 208, 208, false, 3 * 24000),
    /** A high school at night, its cellars and the riverbank beside it. These three are whole again after one day. */
    SCHOOL(new SchoolBlueprint(), 4096, 192, 176, false, 24000),
    /** An old temple on a mountain, the cedar wood below it and the tomb inside. */
    SHRINE(new ShrineBlueprint(), 6144, 208, 208, false, 24000),
    /** Shinjuku after the fighting. New sites go to the end: the saved damage knows them by name, but x0 must not move. */
    SHINJUKU(new ShinjukuBlueprint(), 8192, 224, 224, false, 24000);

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

    /** Blocks from the edge, 0 inside. */
    double distance(double x, double z) {
        return Math.hypot(Math.max(0, Math.max(this.x0 - x, x - this.x0 - this.sizeX)), Math.max(0, Math.max(-z, z - this.sizeZ)));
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

    /** World position (feet) of a named place on this site: see {@link Blueprint#spots()}. */
    public Vec3 spot(String name) {
        Vec3 at = this.blueprint.spots().get(name);
        if (at == null) {
            throw new IllegalArgumentException("No spot " + name + " in " + this);
        }
        return at.add(this.x0, BASE_Y, 0);
    }

    public Set<String> spotNames() {
        return this.blueprint.spots().keySet();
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
