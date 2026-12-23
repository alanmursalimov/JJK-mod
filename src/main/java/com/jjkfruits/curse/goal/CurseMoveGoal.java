package com.jjkfruits.curse.goal;

import java.util.EnumSet;

import com.jjkfruits.curse.CurseBase;

import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/** One telegraphed attack: wind-up (synced as an action, so the client shows it), strike, recovery, cooldown. */
public abstract class CurseMoveGoal<T extends CurseBase> extends Goal {
    protected final T curse;
    protected int t;
    private final byte action;
    private final int windup;
    private final int total;
    private final int cooldown;
    private long readyAt;

    protected CurseMoveGoal(T curse, byte action, int windup, int total, int cooldown) {
        this.curse = curse;
        this.action = action;
        this.windup = windup;
        this.total = total;
        this.cooldown = cooldown;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    /** Ticks before it may use this again. */
    protected int cooldown() {
        return this.cooldown;
    }

    protected abstract boolean inRange(LivingEntity target);

    /** The wind-up starts: sound and other warnings. */
    protected abstract void warn();

    protected abstract void strike(LivingEntity target);

    /** Every tick after the strike. */
    protected void follow(LivingEntity target) {
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.curse.getTarget();
        return target != null && target.isAlive() && this.curse.action() == CurseBase.IDLE && (this.curse.onGround() || this.curse.isInWater())
            && this.curse.level().getGameTime() >= this.readyAt && this.inRange(target) && this.curse.getSensing().hasLineOfSight(target);
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = this.curse.getTarget();
        return this.t < this.total && target != null && target.isAlive();
    }

    @Override
    public boolean isInterruptable() {
        return false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.t = 0;
        this.curse.getNavigation().stop();
        this.curse.setAction(this.action);
        this.warn();
    }

    @Override
    public void tick() {
        LivingEntity target = this.curse.getTarget();
        if (target == null) {
            return;
        }
        if (this.curse.isInWater() && this.curse.getFluidHeight(FluidTags.WATER) > this.curse.getFluidJumpThreshold()) {
            this.curse.getJumpControl().jump(); // keep afloat: swimming rests while an attack runs
        }
        this.t++;
        if (this.t < this.windup) {
            // It follows you during the wind-up but turns slowly near the end: that is the moment to step aside.
            this.curse.lookAt(target, this.t < this.windup - 4 ? 30.0F : 4.0F, 30.0F);
            this.curse.getLookControl().setLookAt(target, 30.0F, 30.0F);
        } else if (this.t == this.windup) {
            this.strike(target);
        } else {
            this.follow(target);
        }
    }

    @Override
    public void stop() {
        this.curse.setAction(CurseBase.IDLE);
        this.readyAt = this.curse.level().getGameTime() + this.cooldown();
    }
}
