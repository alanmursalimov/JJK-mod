package com.jjkfruits.sukuna.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.sukuna.boss.SukunaShadow;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Renderer for the King of Curses' shadow: 15% bigger than a player, glowing red eyes. */
public class SukunaShadowRenderer extends HumanoidMobRenderer<SukunaShadow, SukunaShadowRenderState, SukunaShadowModel> {
    public static final Identifier TEXTURE = JJKFruits.id("textures/entity/sukuna_shadow.png");
    public static final Identifier EYES = JJKFruits.id("textures/entity/sukuna_shadow_eyes.png");
    private static final RenderType EYES_TYPE = RenderTypes.eyes(EYES);

    public SukunaShadowRenderer(EntityRendererProvider.Context context) {
        super(context, new SukunaShadowModel(context.bakeLayer(SukunaShadowModel.LAYER)), 0.6F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES_TYPE;
            }
        });
    }

    @Override
    public SukunaShadowRenderState createRenderState() {
        return new SukunaShadowRenderState();
    }

    @Override
    public void extractRenderState(SukunaShadow entity, SukunaShadowRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attackState = entity.getAttackState();
    }

    @Override
    protected void scale(SukunaShadowRenderState state, PoseStack poseStack) {
        poseStack.scale(1.15F, 1.15F, 1.15F);
    }

    @Override
    public Identifier getTextureLocation(SukunaShadowRenderState state) {
        return TEXTURE;
    }
}
