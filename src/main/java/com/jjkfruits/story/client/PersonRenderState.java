package com.jjkfruits.story.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Everything a person is animated from. */
public class PersonRenderState extends LivingEntityRenderState {
    /** Index into {@link PersonMesh#NAMES}. */
    public int variant;
    /** A different number for each body, so that a group does not move in step. */
    public float seed;
    /** Civilians: 0 cowering, 1 on their feet. */
    public float calm = 1.0F;
    /** 1 while somebody stands right by them. */
    public float notice;
    /** 1 while their words are appearing in the conversation window. */
    public float talking;
    /** Drawn in the conversation window: faces the reader and looks up from their work. */
    public boolean portrait;
}
