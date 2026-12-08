package com.jjkfruits.sukuna.client;

import com.jjkfruits.JJKFruits;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Sukuna's look on a player: black markings (face lines, arm bands, chest lines) drawn over the skin, and the
 * second pair of arms holding the items from the two lower-arm slots.
 */
public class SukunaPlayerLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public static final Identifier MARKINGS = JJKFruits.id("textures/entity/sukuna_markings.png");
    /** New form (both fruits): white hair over the head and hat layer. */
    public static final Identifier HYBRID_HAIR = JJKFruits.id("textures/entity/hybrid_hair.png");

    private final LowerArmsModel arms;

    public SukunaPlayerLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, boolean slim) {
        super(parent);
        this.arms = new LowerArmsModel(LowerArmsModel.create(slim).bakeRoot());
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        SukunaRenderData data = state.getRenderData(SukunaRenderData.KEY);
        if (data == null || state.isInvisible || state.isSpectator) {
            return;
        }
        PlayerModel parent = getParentModel();
        data.bodyPose = parent.body.storePose();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        Identifier skin = state.skin.body().texturePath();

        // markings on the normal body (same geometry, drawn after it)
        collector.order(1).submitModel(parent, state, poseStack, RenderTypes.entityTranslucent(MARKINGS), light, overlay, -1, null, state.outlineColor, null);
        if (data.hybrid) {
            collector.order(2).submitModel(parent, state, poseStack, RenderTypes.entityTranslucent(HYBRID_HAIR), light, overlay, -1, null, state.outlineColor, null);
        }
        // the lower arms: skin, then markings
        collector.submitModel(this.arms, state, poseStack, RenderTypes.entityTranslucent(skin), light, overlay, -1, null, state.outlineColor, null);
        collector.order(1).submitModel(this.arms, state, poseStack, RenderTypes.entityTranslucent(MARKINGS), light, overlay, -1, null, state.outlineColor, null);

        // items in the lower hands (the pose is captured now, so set the arms up first)
        this.arms.setupAnim(state);
        for (int i = 0; i < 2; i++) {
            ItemStackRenderState item = data.items[i];
            if (item.isEmpty()) {
                continue;
            }
            poseStack.pushPose();
            this.arms.root().translateAndRotate(poseStack);
            this.arms.body().translateAndRotate(poseStack);
            this.arms.arm(i).translateAndRotate(poseStack);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.translate((i == 1 ? -1 : 1) / 16.0F, 2.0F / 16.0F, -10.0F / 16.0F);
            item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }
}
