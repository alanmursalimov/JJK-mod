package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.entity.Nue;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Nue: custom owl-like shikigami model with glowing eyes and electric streaks. */
public class NueRenderer extends MobRenderer<Nue, NueRenderState, NueModel> {
    private static final Identifier TEXTURE = JJKFruits.id("textures/entity/summons_nue.png");
    private static final RenderType GLOW = RenderTypes.eyes(JJKFruits.id("textures/entity/summons_nue_glow.png"));

    public NueRenderer(EntityRendererProvider.Context context) {
        super(context, new NueModel(context.bakeLayer(NueModel.LAYER)), 1.2F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public NueRenderState createRenderState() {
        return new NueRenderState();
    }

    @Override
    public void extractRenderState(Nue entity, NueRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.flap = Mth.lerp(partialTicks, entity.flapAmountO, entity.flapAmount);
        state.dive = Mth.lerp(partialTicks, entity.diveAmountO, entity.diveAmount);
        state.flapPhase = Mth.lerp(partialTicks, entity.flapPhaseO, entity.flapPhase);
        state.zap = Mth.lerp(partialTicks, entity.zapAmountO, entity.zapAmount);
    }

    @Override
    protected void setupRotations(NueRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
        super.setupRotations(state, poseStack, bodyRot, entityScale);
        // pitch the whole bird with its flight direction (nose down when diving), around the body centre
        float pitch = state.xRot + state.dive * 20.0F;
        poseStack.translate(0.0F, 0.5F * entityScale, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.translate(0.0F, -0.5F * entityScale, 0.0F);
    }

    @Override
    public Identifier getTextureLocation(NueRenderState state) {
        return TEXTURE;
    }
}
