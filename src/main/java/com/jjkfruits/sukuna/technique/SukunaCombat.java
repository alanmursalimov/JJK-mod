package com.jjkfruits.sukuna.technique;

import java.util.List;

import com.jjkfruits.core.CursedPowers;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/** Hit tests and the soft-block rule shared by Sukuna's slashes. */
public final class SukunaCombat {
    private SukunaCombat() {
    }

    /** Leaves, plants, glass and cobwebs: the only blocks slashes cut (and only where techniques may break blocks). */
    public static boolean isSoft(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.REPLACEABLE_BY_TREES) || state.is(BlockTags.FLOWERS)
            || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CAVE_VINES) || state.is(Tags.Blocks.GLASS_BLOCKS)
            || state.is(Tags.Blocks.GLASS_PANES) || state.is(Blocks.COBWEB) || state.is(Blocks.VINE);
    }

    /** Cut a soft block if allowed. Returns true if the block is soft (cut or not). */
    public static boolean cutIfSoft(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!isSoft(state)) {
            return false;
        }
        if (CursedPowers.canTechniqueBreak(level, pos, state, true)) {
            level.destroyBlock(pos, false);
        }
        return true;
    }

    /**
     * Walk a slash from {@code from} along {@code dir} for up to {@code range} blocks, cutting soft blocks.
     * Stops at the first solid block that is not soft. Returns the end point.
     */
    public static Vec3 travel(ServerLevel level, Vec3 from, Vec3 dir, double range, boolean cut) {
        Vec3 d = dir.normalize();
        BlockPos last = null;
        for (double t = 0; t <= range; t += 0.4) {
            Vec3 p = from.add(d.scale(t));
            BlockPos bp = BlockPos.containing(p);
            if (bp.equals(last)) {
                continue;
            }
            last = bp;
            BlockState state = level.getBlockState(bp);
            if (state.isAir()) {
                continue;
            }
            if (isSoft(state)) {
                if (cut) {
                    cutIfSoft(level, bp);
                }
                continue;
            }
            if (!state.getCollisionShape(level, bp).isEmpty()) {
                return p;
            }
        }
        return from.add(d.scale(range));
    }

    /** Living entities whose body is within {@code radius} of the segment (excluding {@code except}). */
    public static List<LivingEntity> alongSegment(ServerLevel level, Vec3 from, Vec3 to, double radius, Entity except) {
        AABB box = new AABB(from, to).inflate(radius + 1.0);
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> e != except && e.isAlive() && !e.isSpectator()
            && distanceToSegment(e.getBoundingBox().getCenter(), from, to) <= radius + e.getBbWidth() * 0.5 + e.getBbHeight() * 0.25);
    }

    public static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double len2 = ab.lengthSqr();
        if (len2 < 1.0E-6) {
            return p.distanceTo(a);
        }
        double t = Math.max(0.0, Math.min(1.0, p.subtract(a).dot(ab) / len2));
        return p.distanceTo(a.add(ab.scale(t)));
    }

    /** Living entities within a sphere (excluding {@code except}). */
    public static List<LivingEntity> inRadius(ServerLevel level, Vec3 c, double radius, Entity except) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius),
            e -> e != except && e.isAlive() && !e.isSpectator() && e.getBoundingBox().getCenter().distanceTo(c) <= radius + e.getBbWidth() * 0.5);
    }

    /** Horizontal push away from a point plus some lift. */
    public static void knockFrom(LivingEntity e, Vec3 from, double strength, double lift) {
        Vec3 d = new Vec3(e.getX() - from.x, 0, e.getZ() - from.z);
        d = d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 0) : d.normalize();
        e.push(d.x * strength, lift, d.z * strength);
        e.hurtMarked = true;
    }
}
