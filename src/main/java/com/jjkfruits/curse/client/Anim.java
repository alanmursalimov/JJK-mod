package com.jjkfruits.curse.client;

import net.minecraft.util.Mth;

/** Small easing helpers for the curse models. */
final class Anim {
    private Anim() {
    }

    /** 0 before a, 1 after b, smooth in between. */
    static float ramp(float t, float a, float b) {
        float x = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    /** Rises from a to b and falls again from c to d. */
    static float hold(float t, float a, float b, float c, float d) {
        return ramp(t, a, b) * (1.0F - ramp(t, c, d));
    }

    /** Lean to one side and back during a dodge. */
    static float dodge(CurseRenderState s) {
        float t = s.in(com.jjkfruits.curse.CurseBase.DODGE);
        return t < 0 ? 0.0F : hold(t, 0, 2.5F, 4, 9);
    }
}
