package com.jjkfruits.chars.higuruma.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.higuruma.Judgeman;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Renderer of the Judgeman: 1.4x scale, slow floating bob, glowing pupils. */
public class JudgemanRenderer extends MobRenderer<Judgeman, JudgemanRenderState, JudgemanModel> {
    private static final Identifier TEXTURE = JJKFruits.id("textures/entity/higuruma_judgeman.png");
    private static final RenderType GLOW = RenderTypes.eyes(JJKFruits.id("textures/entity/higuruma_judgeman_glow.png"));
    private static final float SCALE = 1.4F;

    public JudgemanRenderer(EntityRendererProvider.Context context) {
        super(context, new JudgemanModel(context.bakeLayer(JudgemanModel.LAYER)), 0.0F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public JudgemanRenderState createRenderState() {
        return new JudgemanRenderState();
    }

    @Override
    public void extractRenderState(Judgeman entity, JudgemanRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.scaleTilt = Mth.lerp(partialTicks, entity.scaleTiltO, entity.scaleTilt);
        state.headYaw = Mth.lerp(partialTicks, entity.headYawO, entity.headYaw);
        state.headPitch = Mth.lerp(partialTicks, entity.headPitchO, entity.headPitch);
        state.point = Mth.lerp(partialTicks, entity.pointO, entity.point);
        state.strike = entity.strikeTicks < 0 ? -1.0F : Math.min(entity.strikeTicks + partialTicks, (float) Judgeman.STRIKE_TICKS);
    }

    @Override
    protected void scale(JudgemanRenderState state, PoseStack poseStack) {
        poseStack.scale(SCALE, SCALE, SCALE);
        poseStack.translate(0.0F, Mth.sin(state.ageInTicks * 0.07F) * 0.06F, 0.0F);
    }

    @Override
    protected boolean shouldShowName(Judgeman entity, double distanceToCameraSq) {
        return false;
    }

    @Override
    public Identifier getTextureLocation(JudgemanRenderState state) {
        return TEXTURE;
    }
}
