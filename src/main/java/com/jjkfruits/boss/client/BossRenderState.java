package com.jjkfruits.boss.client;

import com.jjkfruits.boss.TalkingBoss;
import com.jjkfruits.curse.client.CurseRenderState;

/** Everything the boss models animate from. */
public class BossRenderState extends CurseRenderState {
    /** The action before this one and how far it had come: the model blends out of it. */
    public int previous;
    public float previousTicks;
    /** Where the attacks go; the body turns after it. */
    public float facing;
    public boolean phase2;
    /** Suzugama: 0 whole to 3 bursting. */
    public int cracks;

    @Override
    public float dying() {
        return Math.min(1.0F, this.deathTime / TalkingBoss.DEATH_TICKS);
    }
}
