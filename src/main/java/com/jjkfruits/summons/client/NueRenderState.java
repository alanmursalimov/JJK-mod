package com.jjkfruits.summons.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Nue render state: smoothed flight animation values (see {@link com.jjkfruits.summons.entity.Nue}). */
public class NueRenderState extends LivingEntityRenderState {
    /** 0 = calm glide, 1 = big fast wing beats (climbing). */
    public float flap;
    /** 0 = flying, 1 = diving (wings swept back, talons forward). */
    public float dive;
    /** Wing beat phase. */
    public float flapPhase;
    /** 1 right after a discharge, fading to 0. */
    public float zap;
}
