package com.jjkfruits.summons.goal;

import java.util.EnumSet;

import com.jjkfruits.summons.entity.SummonBase;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;

/** Walk (or fly) back to the owner whenever idle and further than {@code start} blocks away. */
public class FollowOwnerGoal extends Goal {
    private final SummonBase mob;
    private final double speed;
    private final double start;
    private final double stop;
    private int recalc;

    public FollowOwnerGoal(SummonBase mob, double speed, double start, double stop) {
        this.mob = mob;
        this.speed = speed;
        this.start = start;
        this.stop = stop;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        ServerPlayer owner = this.mob.getOwner();
        return owner != null && !this.mob.hasControllingPassenger() && this.mob.getTarget() == null
            && this.mob.distanceToSqr(owner) > this.start * this.start;
    }

    @Override
    public boolean canContinueToUse() {
        ServerPlayer owner = this.mob.getOwner();
        return owner != null && !this.mob.hasControllingPassenger() && this.mob.getTarget() == null
            && this.mob.distanceToSqr(owner) > this.stop * this.stop;
    }

    @Override
    public void start() {
        this.recalc = 0;
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        ServerPlayer owner = this.mob.getOwner();
        if (owner == null) {
            return;
        }
        this.mob.getLookControl().setLookAt(owner, 10.0F, this.mob.getMaxHeadXRot());
        if (--this.recalc <= 0) {
            this.recalc = adjustedTickDelay(8);
            this.mob.getNavigation().moveTo(owner, this.speed);
        }
    }
}
