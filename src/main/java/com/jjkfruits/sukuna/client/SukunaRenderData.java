package com.jjkfruits.sukuna.client;

import com.jjkfruits.JJKFruits;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.item.ItemStack;

/** Per-frame render data for a Sukuna player (stored on the AvatarRenderState). */
public final class SukunaRenderData {
    public static final ContextKey<SukunaRenderData> KEY = new ContextKey<>(JJKFruits.id("sukuna"));

    public final ItemStackRenderState[] items = {new ItemStackRenderState(), new ItemStackRenderState()};
    public final ItemStack[] stacks = {ItemStack.EMPTY, ItemStack.EMPTY};
    /** Body pose of the player model, captured when the layer is submitted (rendering happens later). */
    public PartPose bodyPose = PartPose.ZERO;
    /** Ate both fruits: the new form (Sukuna's body with white hair and blue eyes). */
    public boolean hybrid;
}
