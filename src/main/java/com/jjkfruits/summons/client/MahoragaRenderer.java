package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.entity.Mahoraga;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Mahoraga: white and grey, golden wheel (glows), whole body flashes gold when it has just adapted. */
public class MahoragaRenderer extends HumanoidMobRenderer<Mahoraga, MahoragaRenderState, MahoragaModel> {
    private static final Identifier TEXTURE = JJKFruits.id("textures/entity/summons_mahoraga.png");
    private static final Identifier TEXTURE_ADAPTED = JJKFruits.id("textures/entity/summons_mahoraga_adapted.png");
    private static final RenderType GLOW = RenderTypes.eyes(JJKFruits.id("textures/entity/summons_mahoraga_glow.png"));

    public MahoragaRenderer(EntityRendererProvider.Context context) {
        super(context, new MahoragaModel(context.bakeLayer(MahoragaModel.LAYER)), 0.7F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public MahoragaRenderState createRenderState() {
        return new MahoragaRenderState();
    }

    @Override
    public void extractRenderState(Mahoraga entity, MahoragaRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attackState = entity.getAttackState();
        state.wheelAngle = entity.getWheelAngle(partialTicks);
        state.flash = entity.getFlash();
    }

    @Override
    public Identifier getTextureLocation(MahoragaRenderState state) {
        return state.flash > 0 && (state.flash / 3) % 2 == 0 ? TEXTURE_ADAPTED : TEXTURE;
    }
}
