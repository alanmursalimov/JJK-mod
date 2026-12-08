package com.jjkfruits.gojo.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Glowing blue Six Eyes on a Gojo player who is not wearing the blindfold (like spider eyes: always lit). */
public class SixEyesLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public SixEyesLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
        super(renderer);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
        if (state.getRenderData(GojoClient.SIX_EYES_GLOW) == null) {
            return;
        }
        collector.order(1).submitModel(this.getParentModel(), state, poseStack, RenderTypes.eyes(GojoClient.EYES_TEXTURE),
            lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
    }
}
