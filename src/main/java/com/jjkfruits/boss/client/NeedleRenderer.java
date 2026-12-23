package com.jjkfruits.boss.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.boss.NuiNeedle;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A sewing needle as long as an arm, with a bit of red thread behind it. */
public class NeedleRenderer extends EntityRenderer<NuiNeedle, NeedleRenderer.State> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("nui_needle"), "main");
    private static final int THREAD = 0xE02840;

    private final ModelPart needle;

    public NeedleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.needle = context.bakeLayer(LAYER);
    }

    public static class State extends EntityRenderState {
        float yaw;
        float pitch;
    }

    /** Lies along +z, point first, 18 pixels long. */
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("needle", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-0.5F, -0.5F, -5, 1, 1, 10, new CubeDeformation(0.1F))
            .texOffs(0, 12).addBox(-0.5F, -0.5F, 5, 1, 1, 6, new CubeDeformation(-0.18F, -0.18F, 0))
            .texOffs(16, 12).addBox(-1, -0.5F, -8, 2, 1, 3), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32);
    }

    static void submitNeedle(ModelPart needle, PoseStack poseStack, SubmitNodeCollector collector, int light) {
        collector.submitModelPart(needle, poseStack, RenderTypes.entityCutout(BossRenderer.file("needle")), light, OverlayTexture.NO_OVERLAY, null);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(NuiNeedle entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yaw = entity.getYRot(partialTicks);
        state.pitch = entity.getXRot(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-state.pitch));
        submitNeedle(this.needle, poseStack, collector, state.lightCoords);
        float age = state.ageInTicks;
        collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
            Quads quads = new Quads(pose, buffer);
            Vec3 last = new Vec3(0, 0, -0.45);
            for (int i = 1; i <= 8; i++) {
                float wave = 0.05F * i;
                Vec3 next = new Vec3(Mth.sin(age * 0.6F + i) * wave * 0.5F, Mth.cos(age * 0.45F + i * 0.8F) * wave * 0.5F, -0.45 - i * 0.22);
                quads.line(last, next, 0.03, Quads.argb(1.0F - (i - 1) / 8.0F, THREAD), Quads.argb(1.0F - i / 8.0F, THREAD));
                last = next;
            }
        });
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
