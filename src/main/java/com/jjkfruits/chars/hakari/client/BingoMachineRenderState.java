package com.jjkfruits.chars.hakari.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;

/** Pachinko machine render state: facing, reels, lamps phase and the lever. */
public class BingoMachineRenderState extends EntityRenderState {
    public float yRot;
    /** Reel values 1..7. */
    public final int[] reels = {7, 7, 7};
    /** Bit i set: reel i is spinning. */
    public int spinBits;
    public int phase;
    /** 0 lever up .. 1 pulled down. */
    public float lever;
    /** Per machine, so the lamps and reels do not all blink in step. */
    public int seed;
}
