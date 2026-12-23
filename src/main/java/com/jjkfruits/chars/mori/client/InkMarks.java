package com.jjkfruits.chars.mori.client;

import com.google.common.reflect.TypeToken;
import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.mori.client.InkFx.OnBody;
import com.jjkfruits.curse.client.CurseRenderState;
import com.jjkfruits.curse.client.CurseRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/** Ink on a curse's own body: writing all over it and a paper tag on a thread while it is bound, flat while it goes into the paper. */
final class InkMarks {
    private static final ContextKey<OnBody> KEY = new ContextKey<>(JJKFruits.id("ink_on_body"));
    private static final RenderType MARKS = RenderTypes.entityTranslucent(JJKFruits.id("textures/effect/mori/marks.png"));

    private InkMarks() {
    }

    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>>() { }, (entity, state) -> {
            OnBody ink = InkFx.on(entity, state.partialTick);
            if (ink != null) {
                state.setRenderData(KEY, ink);
            }
        });
    }

    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (EntityType<?> type : event.getEntityTypes()) {
            if ((Object) event.getRenderer(type) instanceof CurseRenderer<?> renderer) {
                renderer.addLayer(new Layer(renderer));
            }
        }
    }

    /** Presses the whole body flat against the paper, or lets it grow out of it. */
    static void beforeBody(RenderLivingEvent.Pre<?, ?, ?> event) {
        OnBody ink = event.getRenderState().getRenderData(KEY);
        if (ink == null || ink.press() == 0 && ink.size() == 1) {
            return;
        }
        PoseStack pose = event.getPoseStack();
        float yaw = (float) Mth.atan2(ink.dir().x, ink.dir().z);
        float into = ink.press() * (event.getRenderState().boundingBoxWidth * 0.5F + 0.25F);
        pose.translate(ink.dir().x * into, 0, ink.dir().z * into);
        pose.mulPose(Axis.YP.rotation(yaw));
        pose.scale(ink.size(), ink.size(), ink.size() * (1 - 0.95F * ink.press()));
        pose.mulPose(Axis.YP.rotation(-yaw));
    }

    private static final class Layer extends RenderLayer<CurseRenderState, EntityModel<CurseRenderState>> {
        Layer(RenderLayerParent<CurseRenderState, EntityModel<CurseRenderState>> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CurseRenderState state, float yRot, float xRot) {
            OnBody ink = state.getRenderData(KEY);
            float alpha = ink == null ? 0 : ink.marks() * (1 - state.dying());
            if (alpha < 0.05F || state.isInvisible) {
                return;
            }
            collector.order(1).submitModel(getParentModel(), state, poseStack, MARKS, light, LivingEntityRenderer.getOverlayCoords(state, 0), ARGB.white(alpha), null, state.outlineColor, null);
            if (ink.dir().lengthSqr() == 0) { // bound for good, not in the middle of an effect
                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(InkMesh.TAG), (pose, buffer) -> tag(pose, buffer, state, light, ink(alpha)));
                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(InkMesh.STROKE), (pose, buffer) -> thread(pose, buffer, state, light, ink(alpha)));
            }
        }

        private static int ink(float alpha) {
            return ARGB.white(alpha);
        }

        // The tag drifts round the body on a thread of ink. Model space: y points down, the ground is at 1.5.

        private static float angle(CurseRenderState s) {
            return s.ageInTicks * 0.045F + s.seed;
        }

        private static float radius(CurseRenderState s) {
            return s.boundingBoxWidth * 0.5F + 0.42F;
        }

        private static float top(CurseRenderState s) {
            return 1.5F - s.boundingBoxHeight * 0.92F + 0.05F * Mth.sin(s.ageInTicks * 0.11F + s.seed);
        }

        private static void tag(PoseStack.Pose pose, VertexConsumer buffer, CurseRenderState s, int light, int color) {
            float a = angle(s);
            float r = radius(s);
            float cos = Mth.cos(a);
            float sin = Mth.sin(a);
            float swing = 0.10F * Mth.sin(s.ageInTicks * 0.16F + s.seed) - 0.12F * s.walkAnimationSpeed;
            float half = 0.13F;
            for (int i = 0; i < 3; i++) { // three folds, each lagging behind the one above
                float y0 = top(s) + i * 0.2F;
                float bend0 = swing * i * i * 0.5F;
                float bend1 = swing * (i + 1) * (i + 1) * 0.5F;
                float[] v = {
                    (r + bend0) * cos + half * sin, y0, (r + bend0) * sin - half * cos, 0, i / 3.0F,
                    (r + bend1) * cos + half * sin, y0 + 0.2F, (r + bend1) * sin - half * cos, 0, (i + 1) / 3.0F,
                    (r + bend1) * cos - half * sin, y0 + 0.2F, (r + bend1) * sin + half * cos, 1, (i + 1) / 3.0F,
                    (r + bend0) * cos - half * sin, y0, (r + bend0) * sin + half * cos, 1, i / 3.0F};
                for (int k = 0; k < 4; k++) {
                    InkMesh.vertex(buffer, pose, v, k * InkMesh.STRIDE, color, light);
                }
            }
        }

        private static void thread(PoseStack.Pose pose, VertexConsumer buffer, CurseRenderState s, int light, int color) {
            int n = 10;
            float[] v = new float[InkMesh.STRIDE];
            for (int i = 0; i < n; i++) {
                for (int k = 0; k < 4; k++) {
                    float at = (float) (k < 2 ? i : i + 1) / n;
                    float a = angle(s) - at * 4.2F;
                    float r = radius(s) * (1 - 0.25F * at);
                    v[0] = r * Mth.cos(a);
                    v[1] = top(s) + 0.02F + at * 0.35F + 0.05F * Mth.sin(at * 9 + s.ageInTicks * 0.1F) + (k == 0 || k == 3 ? -1 : 1) * 0.028F * (1 - 0.6F * at);
                    v[2] = r * Mth.sin(a);
                    v[3] = 0.1F + at * 0.85F;
                    v[4] = k == 0 || k == 3 ? 0.25F : 0.75F;
                    InkMesh.vertex(buffer, pose, v, 0, color, light);
                }
            }
        }
    }
}
