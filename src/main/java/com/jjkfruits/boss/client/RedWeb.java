package com.jjkfruits.boss.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * The part of Nui's domain that can be seen under a roof: red threads from wall to wall. They hang over everybody's
 * head and touch nothing; the threads that hurt lie on the floor ({@link ThreadRenderer}).
 */
public final class RedWeb {
    private static final int STRANDS = 18;
    private static final int TRIES = 200;
    private static final double REACH = 44.0;
    /** Room there must be above the middle of a strand, or it would only run along the ceiling. */
    private static final double AIR = 0.5;
    /** Lowest end of a strand over the floor. */
    private static final double HEADROOM = 2.9;
    private static final double STITCH = 0.9;
    private static final int PIECES = 10;

    private static final int DULL = 0x8E1626;
    private static final int BRIGHT = 0xFF5A6C;

    private record Strand(Vec3 from, Vec3 to) {
    }

    private final List<Strand> strands = new ArrayList<>();

    /** Looks for walls around a place on the floor. */
    public RedWeb(Level level, Vec3 floor, long seed) {
        RandomSource random = RandomSource.create(seed);
        for (int i = 0; i < TRIES && this.strands.size() < STRANDS; i++) {
            float around = random.nextFloat() * Mth.TWO_PI;
            Vec3 a = wall(level, floor, around, random);
            Vec3 b = wall(level, floor, around + 1.0F + random.nextFloat() * (Mth.TWO_PI - 2.0F), random);
            if (a == null || b == null || a.distanceToSqr(b) < 36.0 || !clear(level, a, b)) {
                continue;
            }
            Vec3 middle = a.lerp(b, 0.5);
            if (clear(level, middle, middle.add(0, AIR, 0))) {
                this.strands.add(new Strand(a, b));
            }
        }
    }

    private static @Nullable Vec3 wall(Level level, Vec3 floor, float around, RandomSource random) {
        // half of them nearly level, for halls with a low ceiling
        float up = random.nextBoolean() ? random.nextFloat() * 0.03F : random.nextFloat() * 0.6F;
        Vec3 dir = new Vec3(0, 0, 1).xRot(up).yRot(around);
        Vec3 from = floor.add(0, HEADROOM + 0.1 + random.nextFloat() * 1.4, 0);
        BlockHitResult hit = clip(level, from, from.add(dir.scale(REACH)));
        Vec3 at = hit.getLocation().subtract(dir.scale(0.05));
        return hit.getType() == HitResult.Type.MISS || at.y < floor.y + HEADROOM ? null : at;
    }

    private static boolean clear(Level level, Vec3 from, Vec3 to) {
        return clip(level, from, to).getType() == HitResult.Type.MISS;
    }

    private static BlockHitResult clip(Level level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
    }

    /**
     * @param shown 0 to 1: how far the threads are sewn
     * @param pull 0 to 1: how tight they are
     */
    public void draw(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, float shown, float pull, float time) {
        Quads quads = new Quads(pose, buffer);
        int color = Quads.argb(0.9F, ARGB.srgbLerp(pull, DULL, BRIGHT));
        for (int i = 0; i < this.strands.size(); i++) {
            float sewn = Mth.clamp(shown * 2.0F - (float) i / this.strands.size(), 0.0F, 1.0F); // one after the other
            if (sewn <= 0.0F) {
                continue;
            }
            Vec3 from = this.strands.get(i).from.subtract(camera);
            Vec3 way = this.strands.get(i).to.subtract(this.strands.get(i).from);
            double length = way.length();
            double sag = Math.min(0.45, length * 0.03) * (1.0F - pull) * (1.0 + 0.15 * Mth.sin(time * 0.05F + i));
            Vec3 last = from;
            for (int k = 1; k <= PIECES; k++) {
                Vec3 next = along(from, way, sag, sewn * k / PIECES);
                quads.line(last, next, 0.045, color, color);
                last = next;
            }
            // small stitches across it, so that it reads as a seam in the air
            Vec3 dir = way.scale(1.0 / length);
            Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize().scale(0.13);
            for (double s = STITCH; s < length * sewn; s += STITCH) {
                Vec3 at = along(from, way, sag, s / length);
                quads.line(at.add(side).add(dir.scale(0.12)), at.subtract(side).subtract(dir.scale(0.12)), 0.03, color, color);
            }
        }
    }

    private static Vec3 along(Vec3 from, Vec3 way, double sag, double t) {
        return from.add(way.scale(t)).add(0, -sag * 4.0 * t * (1.0 - t), 0);
    }
}
