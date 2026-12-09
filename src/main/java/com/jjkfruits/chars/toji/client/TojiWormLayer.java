package com.jjkfruits.chars.toji.client;

import com.jjkfruits.JJKFruits;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Draws the Weapon Worm on a Toji player (always worn, like the inventory curse it stores weapons in). */
public class TojiWormLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public static final Identifier TEXTURE = JJKFruits.id("textures/entity/toji_worm.png");

    private final TojiWormModel worm = new TojiWormModel(TojiWormModel.create().bakeRoot());

    public TojiWormLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        TojiRenderData data = state.getRenderData(TojiRenderData.KEY);
        if (data == null || state.isInvisible || state.isSpectator) {
            return;
        }
        data.bodyPose = getParentModel().body.storePose();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        collector.submitModel(this.worm, state, poseStack, RenderTypes.entityTranslucent(TEXTURE), light, overlay, -1, null, state.outlineColor, null);
    }
}
