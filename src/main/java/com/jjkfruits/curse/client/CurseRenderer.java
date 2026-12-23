package com.jjkfruits.curse.client;

import java.util.function.ToDoubleFunction;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.curse.Stairling;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Renderer of every curse: textures curse_NAME.png and curse_NAME_glow.png, the glow with a changing strength. */
public class CurseRenderer<T extends CurseBase> extends MobRenderer<T, CurseRenderState, EntityModel<CurseRenderState>> {
    private final Identifier texture;

    /** @param glow strength of the glowing parts, 0 to 1 */
    public CurseRenderer(EntityRendererProvider.Context context, String name, EntityModel<CurseRenderState> model, float shadow, ToDoubleFunction<CurseRenderState> glow) {
        super(context, model, shadow);
        this.texture = JJKFruits.id("textures/entity/curse_" + name + ".png");
        this.addLayer(new GlowLayer(this, JJKFruits.id("textures/entity/curse_" + name + "_glow.png"), glow));
    }

    @Override
    public CurseRenderState createRenderState() {
        return new CurseRenderState();
    }

    @Override
    public Identifier getTextureLocation(CurseRenderState state) {
        return this.texture;
    }

    @Override
    public void extractRenderState(T entity, CurseRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.action = entity.action();
        state.actionTicks = entity.actionTicks(partialTicks);
        state.seed = entity.getId() % 64 * 1.7F;
        state.health = entity.getHealth() / entity.getMaxHealth();
        state.climb = entity instanceof Stairling s ? s.climbAmount(partialTicks) : 0.0F;
    }

    /** The models die in their own way instead of tipping over. */
    @Override
    protected float getFlipDegrees() {
        return 0.0F;
    }

    private static final class GlowLayer extends RenderLayer<CurseRenderState, EntityModel<CurseRenderState>> {
        private final RenderType type;
        private final ToDoubleFunction<CurseRenderState> strength;

        GlowLayer(RenderLayerParent<CurseRenderState, EntityModel<CurseRenderState>> parent, Identifier glow, ToDoubleFunction<CurseRenderState> strength) {
            super(parent);
            this.type = RenderTypes.eyes(glow);
            this.strength = strength;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, CurseRenderState state, float yRot, float xRot) {
            float a = Mth.clamp((float) this.strength.applyAsDouble(state) * (1.0F - state.dying()), 0.0F, 1.0F);
            if (a > 0.01F && !state.isInvisible) {
                collector.order(1).submitModel(this.getParentModel(), state, poseStack, this.type, lightCoords, OverlayTexture.NO_OVERLAY,
                    ARGB.white(a), null, state.outlineColor, null);
            }
        }
    }
}
