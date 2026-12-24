package com.jjkfruits.chars.mahito.client;

import org.joml.Vector3fc;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.mahito.FleshHands;
import com.jjkfruits.chars.mahito.SoulHands;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;

/** The giant hands of Self-Embodiment of Perfection: smooth skin instead of boxes, see {@link HandMesh}. */
public class SoulHandsRenderer extends EntityRenderer<SoulHands, SoulHandsRenderer.State> {
    private static final Identifier TEXTURE = JJKFruits.id("textures/entity/mahito_hand.png");
    /** They can be read everywhere in the dim hall. */
    private static final int LIGHT = LightCoordsUtil.pack(11, 12);

    public SoulHandsRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    public static class State extends EntityRenderState {
        float time;
        float turn;
        float size;
        float ring;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SoulHands entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        Vector3fc shape = entity.shape();
        state.time = entity.time(partialTicks);
        state.turn = shape.x();
        state.size = shape.y();
        state.ring = shape.z();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(TEXTURE), (pose, buffer) -> {
            HandMesh mesh = new HandMesh(pose, buffer, LIGHT);
            for (int k = 0; k < FleshHands.HANDS; k++) {
                mesh.hand(k, state.time, SoulHands.angle(state.turn, k), state.size, state.ring);
            }
        });
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    protected AABB getBoundingBoxForCulling(SoulHands entity) {
        Vector3fc shape = entity.shape();
        return super.getBoundingBoxForCulling(entity).inflate(shape.z() + 7.0F * shape.y());
    }
}
