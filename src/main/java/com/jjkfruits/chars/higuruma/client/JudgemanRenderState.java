package com.jjkfruits.chars.higuruma.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Judgeman render state: smoothed scale tilt, head turn and pointing arm. */
public class JudgemanRenderState extends LivingEntityRenderState {
    /** Beam angle of the scales (radians, positive = right pan down). */
    public float scaleTilt;
    /** Head yaw/pitch relative to the body (degrees). */
    public float headYaw;
    public float headPitch;
    /** 0..1: left arm pointing at the accused (guilty verdict). */
    public float point;
}
