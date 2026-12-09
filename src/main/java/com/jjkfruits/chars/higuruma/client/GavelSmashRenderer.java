package com.jjkfruits.chars.higuruma.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.higuruma.GavelSmash;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Giant gavel (3.5x the Judgeman's): it appears upright behind the target, rears back, slams forward and down so the
 * head lands flat on the target's spot, bounces a little and shrinks away. Always fully lit so it reads in the dark.
 */
public class GavelSmashRenderer extends EntityRenderer<GavelSmash, GavelSmashRenderState> {
    private static final Identifier TEXTURE = JJKFruits.id("textures/entity/higuruma_judgeman.png");
    private static final float SCALE = 3.5F;
    /** Model pixels from the grip to the head centre, and half the head's length (it lands on its end). */
    private static final float HEAD_DIST = 15.0F;
    private static final float HEAD_HALF = 5.0F;

    private final GavelSmashModel model;

    public GavelSmashRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new GavelSmashModel(context.bakeLayer(GavelSmashModel.LAYER));
        this.shadowRadius = 0.0F;
    }

    @Override
    public GavelSmashRenderState createRenderState() {
        return new GavelSmashRenderState();
    }

    @Override
    public void extractRenderState(GavelSmash entity, GavelSmashRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yRot = entity.getYRot();
    }

    @Override
    protected int getBlockLightLevel(GavelSmash entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected boolean affectedByCulling(GavelSmash entity) {
        return false;
    }

    @Override
    public void submit(GavelSmashRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float a = state.ageInTicks;
        // swing angle: -90 = handle straight up, 0 = handle forward with the head down on the target
        float swing;
        float shrink = 1.0F;
        if (a < GavelSmash.WINDUP_TICK) {
            float k = a / GavelSmash.WINDUP_TICK;
            swing = Mth.lerp(1.0F - (1.0F - k) * (1.0F - k), -95.0F, -140.0F);
        } else if (a < GavelSmash.IMPACT_TICK) {
            float k = (a - GavelSmash.WINDUP_TICK) / (GavelSmash.IMPACT_TICK - GavelSmash.WINDUP_TICK);
            swing = Mth.lerp(k * k, -140.0F, 0.0F);
        } else {
            float t = a - GavelSmash.IMPACT_TICK;
            swing = -Math.abs(Mth.sin(t * 0.6F)) * 10.0F * Math.max(0.0F, 1.0F - t / 6.0F);
            float fadeStart = GavelSmash.LIFE - 6.0F;
            if (a > fadeStart) {
                shrink = Math.max(0.0F, 1.0F - (a - fadeStart) / 6.0F);
            }
        }
        if (shrink <= 0.01F) {
            return;
        }
        float s = SCALE * shrink;
        float blocks = s / 16.0F;
        poseStack.pushPose();
        // local +z = the slam direction (away from the caster)
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yRot));
        // pivot at the grip, behind the target, high enough that the head's end touches the ground on impact
        poseStack.translate(0.0F, HEAD_HALF * blocks, -HEAD_DIST * blocks);
        poseStack.mulPose(Axis.XP.rotationDegrees(swing));
        poseStack.scale(s, s, s);
        // the model's handle runs along -z: turn it to +z
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        collector.submitModel(this.model, state, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
