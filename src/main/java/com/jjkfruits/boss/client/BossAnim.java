package com.jjkfruits.boss.client;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Easing for the boss models. */
final class BossAnim {
    private BossAnim() {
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

    /** Slow start, sudden end: a blow that lands exactly at b. */
    static float snap(float t, float a, float b) {
        float x = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F);
        return x * x * x;
    }

    /** Ringing out after a blow at {@code from}: 1, then back and forth, dying away. */
    static float ring(float t, float from, float speed, float fade) {
        float x = t - from;
        return x < 0 ? 0.0F : Mth.cos(x * speed) * (float) Math.exp(-x / fade);
    }

    static void turn(ModelPart part, float x, float y, float z) {
        part.xRot += x;
        part.yRot += y;
        part.zRot += z;
    }
}
