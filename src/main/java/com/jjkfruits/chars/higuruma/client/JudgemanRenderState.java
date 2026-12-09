package com.jjkfruits.chars.higuruma.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Judgeman render state: smoothed scale tilt, head turn, pointing arm and gavel strike. */
public class JudgemanRenderState extends LivingEntityRenderState {
    /** Beam angle of the scales (radians, positive = right pan down). */
    public float scaleTilt;
    /** Head yaw/pitch relative to the body (degrees). */
    public float headYaw;
    public float headPitch;
    /** 0..1: left arm pointing at the accused (guilty verdict). */
    public float point;
    /** Ticks into the verdict gavel strike (with partial tick), or -1 when not striking. */
    public float strike = -1.0F;
}
