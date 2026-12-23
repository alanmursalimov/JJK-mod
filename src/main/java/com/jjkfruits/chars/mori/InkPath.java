package com.jjkfruits.chars.mori;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** How ink runs over the ground. The server decides hits with it and the client draws along the same line. */
public final class InkPath {
    /** Distance between two points. */
    public static final double STEP = 0.5;
    private static final double CLIMB = 1.6;
    private static final int DROP = 5;

    private InkPath() {
    }

    /** Points on the ground every half block. Shorter than asked when a wall or an abyss stops the ink; may be empty. */
    public static List<Vec3> trace(Level level, Vec3 from, Vec3 dir, double length) {
        List<Vec3> out = new ArrayList<>();
        double y = from.y;
        for (int i = 0; i <= length / STEP; i++) {
            Vec3 at = from.add(dir.scale(i * STEP));
            double ground = ground(level, at.x, y, at.z);
            if (Double.isNaN(ground)) {
                break;
            }
            y = ground;
            out.add(new Vec3(at.x, y, at.z));
        }
        return out;
    }

    /** Height of the floor (or water) near {@code y}; NaN for a wall or an abyss. */
    private static double ground(Level level, double x, double y, double z) {
        for (int by = Mth.floor(y + CLIMB); by >= Mth.floor(y) - DROP; by--) {
            BlockPos pos = BlockPos.containing(x, by, z);
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            double top = shape.isEmpty() ? state.getFluidState().getHeight(level, pos) : shape.max(Direction.Axis.Y);
            if (top > 0) {
                return by + top > y + CLIMB ? Double.NaN : by + top;
            }
        }
        return Double.NaN;
    }
}
