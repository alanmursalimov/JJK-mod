package com.jjkfruits.summons.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class RikaRenderState extends LivingEntityRenderState {
    public int attackState;
    /** Ticks since the attack state started (with partial tick). */
    public float stateTime;
    public boolean full;
    /** Mouth opening 0..1 (smoothed on the entity). */
    public float jaw;
    /** Half the width of the held victim, in model pixels (0 = holding nothing). */
    public float heldHalfWidth;
}
