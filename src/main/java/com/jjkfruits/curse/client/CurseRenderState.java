package com.jjkfruits.curse.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Everything the curse models animate from. */
public class CurseRenderState extends LivingEntityRenderState {
    public int action;
    /** Ticks since the action began. */
    public float actionTicks;
    /** Health left, 0 to 1: some change as they are hurt. */
    public float health = 1.0F;
    /** Stairling: 0 on the ground, 1 flat against a wall. */
    public float climb;
    /** A different number for each body, so that a group does not move in step. */
    public float seed;

    /** Time into the given action, or -1 when it is doing something else. */
    public float in(int which) {
        return this.action == which && this.deathTime <= 0 ? this.actionTicks : -1.0F;
    }

    /** Death from 0 to 1. */
    public float dying() {
        return Math.min(1.0F, this.deathTime / 18.0F);
    }
}
