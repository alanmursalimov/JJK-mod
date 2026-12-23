package com.jjkfruits.boss.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.boss.Ember;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** A lump of burning coal, tumbling. */
public class EmberRenderer extends EntityRenderer<Ember, EntityRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("suzugama_ember"), "main");

    private final ModelPart coal;

    public EmberRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.coal = context.bakeLayer(LAYER);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("big", CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -3, -3, 7, 6, 6), PartPose.rotation(0.2F, 0.3F, 0));
        root.addOrReplaceChild("side", CubeListBuilder.create().texOffs(0, 12).addBox(-2, -2, -2, 4, 4, 4), PartPose.offsetAndRotation(2.6F, 2.0F, -1.4F, 0.7F, 0.2F, 0.5F));
        root.addOrReplaceChild("chip", CubeListBuilder.create().texOffs(16, 12).addBox(-1.5F, -1.5F, -1.5F, 3, 3, 3), PartPose.offsetAndRotation(-2.8F, -2.2F, 1.6F, 0.4F, 0.9F, 0.3F));
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }

    @Override
    public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.25F, 0.0F);
        poseStack.mulPose(Axis.XP.rotation(state.ageInTicks * 0.31F));
        poseStack.mulPose(Axis.ZP.rotation(state.ageInTicks * 0.23F));
        collector.submitModelPart(this.coal, poseStack, RenderTypes.entityCutout(BossRenderer.file("ember")), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        collector.order(1).submitModelPart(this.coal, poseStack, RenderTypes.eyes(BossRenderer.file("ember_glow")), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
