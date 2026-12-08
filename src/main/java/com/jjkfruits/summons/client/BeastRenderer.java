package com.jjkfruits.summons.client;

import java.util.function.ToIntFunction;

import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;

/** Renderer for the custom four-legged summons: one texture, one pose function. */
public class BeastRenderer<T extends Mob, M extends QuadrupedModel<BeastRenderState>> extends MobRenderer<T, BeastRenderState, M> {
    private final Identifier texture;
    private final ToIntFunction<T> pose;

    public BeastRenderer(EntityRendererProvider.Context context, M model, float shadow, Identifier texture, ToIntFunction<T> pose) {
        super(context, model, shadow);
        this.texture = texture;
        this.pose = pose;
    }

    @Override
    public BeastRenderState createRenderState() {
        return new BeastRenderState();
    }

    @Override
    public void extractRenderState(T entity, BeastRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.pose = this.pose.applyAsInt(entity);
    }

    @Override
    public Identifier getTextureLocation(BeastRenderState state) {
        return this.texture;
    }
}
