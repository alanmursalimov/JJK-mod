package com.jjkfruits.curse;

import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Where curses' blows land and where they can appear. Server side. */
final class Moves {
    private Moves() {
    }

    /** Prey within {@code radius} (flat distance) of a point that the curse's blows can reach. */
    static List<LivingEntity> prey(CurseBase curse, Vec3 at, double radius) {
        return curse.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, radius * 2 + 2, 6, radius * 2 + 2),
            e -> curse.isPrey(e) && e.position().subtract(at).horizontalDistance() <= radius + e.getBbWidth() / 2 && Math.abs(e.getY() - at.y) < 3.0);
    }

    /** Hits all prey in front; {@code minDot} is how narrow the cone is (1 = a line, 0 = the whole front half). */
    static void cone(CurseBase curse, double reach, double minDot, float bonus, double push) {
        Vec3 forward = Vec3.directionFromRotation(0, curse.getYRot());
        for (LivingEntity e : prey(curse, curse.position(), reach)) {
            Vec3 to = e.position().subtract(curse.position()).horizontal();
            if ((to.length() < curse.getBbWidth() / 2 + 0.5 || to.normalize().dot(forward) > minDot) && curse.hasLineOfSight(e)) {
                curse.strike(e, bonus, push);
            }
        }
    }

    /** Hits all prey around the curse. */
    static void around(CurseBase curse, double radius, float bonus, double push) {
        for (LivingEntity e : prey(curse, curse.position(), radius)) {
            if (curse.hasLineOfSight(e)) {
                curse.strike(e, bonus, push);
            }
        }
    }

    /** A free spot a few steps behind the target's back, or null. */
    static @Nullable Vec3 spotBehind(CurseBase curse, LivingEntity target) {
        Vec3 back = Vec3.directionFromRotation(0, target.getYHeadRot()).reverse();
        for (double dist : new double[] {3.5, 2.8, 4.5}) {
            for (float turn : new float[] {0.0F, 0.45F, -0.45F, 0.9F, -0.9F}) {
                Vec3 at = target.position().add(back.yRot(turn).scale(dist));
                for (int dy : new int[] {0, 1, -1, -2}) {
                    Vec3 spot = new Vec3(at.x, Mth.floor(target.getY() + 0.01) + dy, at.z);
                    AABB box = curse.getDimensions(curse.getPose()).makeBoundingBox(spot);
                    if (curse.level().noCollision(curse, box) && !curse.level().containsAnyLiquid(box)
                        && !curse.level().noCollision(curse, box.move(0, -0.6, 0).setMaxY(spot.y))) {
                        return spot;
                    }
                }
            }
        }
        return null;
    }
}
