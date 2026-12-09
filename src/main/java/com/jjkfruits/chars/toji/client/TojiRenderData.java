package com.jjkfruits.chars.toji.client;

import com.jjkfruits.JJKFruits;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.context.ContextKey;

/** Per-frame render data of a Toji player (stored on the AvatarRenderState): he wears the Weapon Worm. */
public final class TojiRenderData {
    public static final ContextKey<TojiRenderData> KEY = new ContextKey<>(JJKFruits.id("toji"));

    /** Body pose of the player model, captured when the layer is submitted (rendering happens later). */
    public PartPose bodyPose = PartPose.ZERO;
}
