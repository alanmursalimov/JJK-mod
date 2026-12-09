package com.jjkfruits.chars.yuta.client;

import com.jjkfruits.chars.yuta.DomainSword;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

/**
 * Draws a domain sword as a real 3D sword: the vanilla sword item model, scaled up, with its blade laid along the
 * direction the entity points to and its tip on the entity position (so a stuck sword's tip sits in the ground).
 */
public class DomainSwordRenderer extends EntityRenderer<DomainSword, DomainSwordRenderState> {
    /** Size of the sword: the item sprite's diagonal (about 1.33 blocks) times this. */
    private static final float SCALE = 1.6F;
    /** Distance from the sprite centre to the blade tip, in item units (the tip is the top-right pixel). */
    private static final float TIP = 0.64F;

    private final ItemModelResolver itemModelResolver;

    public DomainSwordRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
        this.shadowRadius = 0.0F;
    }

    @Override
    public DomainSwordRenderState createRenderState() {
        return new DomainSwordRenderState();
    }

    @Override
    public void extractRenderState(DomainSword entity, DomainSwordRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yRot = entity.getYRot(partialTicks);
        state.xRot = entity.getXRot(partialTicks);
        // a fixed random turn around the blade per sword, so the field does not look copy-pasted
        state.roll = (entity.getId() * 67) % 360;
        state.flying = entity.isBusy();
        this.itemModelResolver.updateForNonLiving(state.item, entity.displayStack(), ItemDisplayContext.NONE, entity);
    }

    @Override
    protected int getBlockLightLevel(DomainSword entity, BlockPos pos) {
        // the tip sits inside the floor block (light 0 there): keep the blades bright and readable
        return entity.isBusy() ? 15 : 12;
    }

    @Override
    protected AABB getBoundingBoxForCulling(DomainSword entity) {
        return entity.getBoundingBox().inflate(2.4);
    }

    @Override
    public void submit(DomainSwordRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        // local +z = where the tip points (same convention as an entity's look vector)
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yRot));
        poseStack.mulPose(Axis.XP.rotationDegrees(state.xRot));
        // the tip is the entity position: the sword's middle is behind it
        poseStack.translate(0.0F, 0.0F, -TIP * SCALE);
        poseStack.mulPose(Axis.ZP.rotationDegrees(state.roll));
        // the item sprite's blade runs from bottom-left (grip) to top-right (tip): turn that diagonal onto +z
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-45.0F));
        poseStack.scale(SCALE, SCALE, SCALE);
        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
