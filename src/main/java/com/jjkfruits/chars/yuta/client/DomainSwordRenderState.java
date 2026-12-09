package com.jjkfruits.chars.yuta.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;

/** A domain sword: the sword item to draw, where its tip points (yaw/pitch, degrees) and its roll around the blade. */
public class DomainSwordRenderState extends EntityRenderState {
    public final ItemStackRenderState item = new ItemStackRenderState();
    public float yRot;
    public float xRot;
    public float roll;
    public boolean flying;
}
