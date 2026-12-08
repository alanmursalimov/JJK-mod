package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.entity.Rika;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public class RikaRenderer extends HumanoidMobRenderer<Rika, RikaRenderState, RikaModel> {
    private static final Identifier TEXTURE = JJKFruits.id("textures/entity/summons_rika.png");
    private static final Identifier TEXTURE_FULL = JJKFruits.id("textures/entity/summons_rika_full.png");
    private static final RenderType GLOW = RenderTypes.eyes(JJKFruits.id("textures/entity/summons_rika_glow.png"));

    public RikaRenderer(EntityRendererProvider.Context context) {
        super(context, new RikaModel(context.bakeLayer(RikaModel.LAYER)), 0.6F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public RikaRenderState createRenderState() {
        return new RikaRenderState();
    }

    @Override
    public void extractRenderState(Rika entity, RikaRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attackState = entity.getState();
        state.full = entity.isFull();
    }

    @Override
    public Identifier getTextureLocation(RikaRenderState state) {
        return state.full ? TEXTURE_FULL : TEXTURE;
    }
}
