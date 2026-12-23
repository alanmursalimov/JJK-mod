package com.jjkfruits.boss.client;

import java.util.function.Function;
import java.util.function.ToDoubleFunction;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.boss.TalkingBoss;
import com.jjkfruits.curse.CurseBase;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** Renderer of the big ones: textures boss_NAME.png and boss_NAME_glow.png, the name may change with the state. */
public class BossRenderer<T extends CurseBase> extends MobRenderer<T, BossRenderState, EntityModel<BossRenderState>> {
    private final Function<BossRenderState, String> texture;
    private final float size;

    /** @param glow strength of the glowing parts, 0 to 1 */
    public BossRenderer(EntityRendererProvider.Context context, EntityModel<BossRenderState> model, float shadow, float size,
            Function<BossRenderState, String> texture, ToDoubleFunction<BossRenderState> glow) {
        super(context, model, shadow);
        this.texture = texture;
        this.size = size;
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, BossRenderState state, float yRot, float xRot) {
                float a = Mth.clamp((float) glow.applyAsDouble(state), 0.0F, 1.0F);
                if (a > 0.01F && !state.isInvisible) {
                    collector.order(1).submitModel(this.getParentModel(), state, poseStack, RenderTypes.eyes(file(texture.apply(state) + "_glow")),
                        lightCoords, OverlayTexture.NO_OVERLAY, ARGB.white(a), null, state.outlineColor, null);
                }
            }
        });
    }

    static Identifier file(String name) {
        return JJKFruits.id("textures/entity/boss_" + name + ".png");
    }

    @Override
    public BossRenderState createRenderState() {
        return new BossRenderState();
    }

    @Override
    public Identifier getTextureLocation(BossRenderState state) {
        return file(this.texture.apply(state));
    }

    @Override
    public void extractRenderState(T entity, BossRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.action = entity.action();
        state.actionTicks = entity.actionTicks(partialTicks);
        state.seed = entity.getId() % 64 * 1.7F;
        state.facing = entity.getYRot(partialTicks);
        state.hasRedOverlay = entity.hurtTime > 0; // not all through its long death
        if (entity instanceof TalkingBoss boss) {
            state.previous = boss.previousAction();
            state.previousTicks = boss.previousTicks();
            state.phase2 = boss.isPhase2();
            float health = boss.getHealth() / boss.getMaxHealth();
            state.cracks = boss.isPhase2() || boss.deathTime > 0 ? 3 : health > 0.8F ? 0 : health > 0.6F ? 1 : 2;
        }
    }

    @Override
    protected void scale(BossRenderState state, PoseStack poseStack) {
        poseStack.scale(this.size, this.size, this.size);
    }

    /** Long arms and long blows reach out of the hit box. */
    @Override
    protected AABB getBoundingBoxForCulling(T entity) {
        return super.getBoundingBoxForCulling(entity).inflate(2.5);
    }

    /** The models die in their own way instead of tipping over. */
    @Override
    protected float getFlipDegrees() {
        return 0.0F;
    }
}
