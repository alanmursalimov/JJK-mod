package com.jjkfruits.boss.client;

import com.jjkfruits.boss.Role;

/** Everything a {@link DuelistModel} moves from. */
public class DuelistRenderState extends BossRenderState {
    public Role role = Role.HARU;
    /** 0 while it only stands there, 1 in a fight. */
    public float fighting;
    /** 0 to 1 while it says something. */
    public float talking;
}
