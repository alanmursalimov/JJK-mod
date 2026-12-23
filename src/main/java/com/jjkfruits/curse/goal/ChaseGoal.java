package com.jjkfruits.curse.goal;

import java.util.EnumSet;

import com.jjkfruits.curse.CurseBase;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/** Walks up to the target; the attack goals do the hitting. */
public class ChaseGoal extends Goal {
    private final CurseBase curse;
    private final double speed;
    private final double near;
    private int repath;

    public ChaseGoal(CurseBase curse, double speed, double near) {
        this.curse = curse;
        this.speed = speed;
        this.near = near;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.curse.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public void start() {
        this.repath = 0;
        this.curse.setAggressive(true);
    }

    @Override
    public void tick() {
        LivingEntity target = this.curse.getTarget();
        if (target == null) {
            return;
        }
        this.curse.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double dist = this.curse.distanceTo(target);
        if (dist < this.near && this.curse.getSensing().hasLineOfSight(target)) {
            this.curse.getNavigation().stop();
        } else if (--this.repath <= 0) {
            // Long paths are expensive: look for a new one less often from far away.
            this.repath = this.adjustedTickDelay(dist > 24 ? 30 : 10) + this.curse.getRandom().nextInt(4);
            this.curse.getNavigation().moveTo(target, this.speed);
        }
    }

    @Override
    public void stop() {
        this.curse.setAggressive(false);
        this.curse.getNavigation().stop();
    }
}
