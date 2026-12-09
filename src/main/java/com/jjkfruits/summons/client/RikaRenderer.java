package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.entity.Rika;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Rika: pale giant curse with a toothy grin and glowing red eyes. The full manifestation has darker, cracked skin. */
public class RikaRenderer extends MobRenderer<Rika, RikaRenderState, RikaModel> {
    private static final Identifier TEXTURE = JJKFruits.id("textures/entity/summons_rika.png");
    private static final Identifier TEXTURE_FULL = JJKFruits.id("textures/entity/summons_rika_full.png");
    private static final RenderType GLOW = RenderTypes.eyes(JJKFruits.id("textures/entity/summons_rika_glow.png"));

    public RikaRenderer(EntityRendererProvider.Context context) {
        super(context, new RikaModel(context.bakeLayer(RikaModel.LAYER)), 0.7F);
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
        state.stateTime = entity.stateTime(partialTicks);
        state.full = entity.isFull();
        state.jaw = Mth.lerp(partialTicks, entity.jawO, entity.jaw);
        LivingEntity held = entity.getHeld();
        state.heldHalfWidth = held == null ? 0.0F : held.getBbWidth() * 0.5F * 16.0F / Math.max(0.1F, entity.getScale());
    }

    @Override
    public Identifier getTextureLocation(RikaRenderState state) {
        return state.full ? TEXTURE_FULL : TEXTURE;
    }
}
