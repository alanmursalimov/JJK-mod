package com.jjkfruits.curse.goal;

import java.util.HashSet;
import java.util.Set;

import com.jjkfruits.curse.CurseBase;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * A charge in a straight line. The way is chosen when the wind-up ends, so a step to the side dodges it; everyone in
 * the way is hit once, and a wall ends it early.
 */
public class RushGoal<T extends CurseBase> extends CurseMoveGoal<T> {
    private final int windup;
    private final int rush;
    private final double minRange;
    private final double maxRange;
    private final double speed;
    private final Set<LivingEntity> hit = new HashSet<>();
    private Vec3 way = Vec3.ZERO;
    private boolean over;

    public RushGoal(T curse, byte action, int windup, int rush, int rest, int cooldown, double minRange, double maxRange, double speed) {
        super(curse, action, windup, windup + rush + rest, cooldown);
        this.windup = windup;
        this.rush = rush;
        this.minRange = minRange;
        this.maxRange = maxRange;
        this.speed = speed;
    }

    @Override
    protected boolean inRange(LivingEntity target) {
        double d = this.curse.distanceTo(target);
        return d > this.minRange && d < this.maxRange && Math.abs(target.getY() - this.curse.getY()) < 2.0;
    }

    @Override
    protected void warn() {
        this.hit.clear();
        this.over = false;
    }

    @Override
    protected void strike(LivingEntity target) {
        this.way = Vec3.directionFromRotation(0, this.curse.getYRot());
        this.go();
        this.drive();
    }

    @Override
    protected void follow(LivingEntity target) {
        if (this.over || this.t > this.windup + this.rush) {
            return;
        }
        if (this.curse.horizontalCollision && this.t > this.windup + 2) {
            this.over = true;
            this.crash();
            return;
        }
        this.drive();
    }

    private void drive() {
        this.curse.setDeltaMovement(this.way.x * this.speed, this.curse.getDeltaMovement().y, this.way.z * this.speed);
        this.curse.setYRot((float) Math.toDegrees(Math.atan2(-this.way.x, this.way.z)));
        this.curse.setYBodyRot(this.curse.getYRot());
        for (LivingEntity e : this.curse.level().getEntitiesOfClass(LivingEntity.class, this.curse.getBoundingBox().inflate(0.35), this.curse::isPrey)) {
            if (this.hit.add(e)) {
                this.hit(e);
            }
        }
    }

    /** The charge starts. */
    protected void go() {
    }

    /** It ran into someone. */
    protected void hit(LivingEntity e) {
        this.curse.strike(e, 0.0F, 0.9);
    }

    /** It ran into a wall. */
    protected void crash() {
    }
}
