package com.jjkfruits.curse.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.CurseSpit;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.EntityModel;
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
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** The mumbler's clot: one tumbling lump with drops trailing around it. */
public class CurseSpitRenderer extends EntityRenderer<CurseSpit, EntityRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("curse_spit"), "main");
    private static final Identifier TEXTURE = JJKFruits.id("textures/entity/curse_spit.png");

    private final SpitModel model;

    public CurseSpitRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new SpitModel(context.bakeLayer(LAYER));
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition clot = mesh.getRoot().addOrReplaceChild("clot", CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -2.5F, -2.5F, 5, 5, 5), PartPose.ZERO);
        for (int i = 0; i < 3; i++) {
            clot.addOrReplaceChild("drop" + i, CubeListBuilder.create().texOffs(20, 0).addBox(-1.5F, -1.5F, -1.5F, 3, 3, 3),
                PartPose.offsetAndRotation(i == 0 ? 2.6F : -1.8F, i == 1 ? 2.4F : -1.6F, i == 2 ? 2.8F : -1.5F, 0.5F, i, 0.3F));
        }
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public EntityRenderState createRenderState() {
        return new EntityRenderState();
    }

    @Override
    public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.17F, 0.0F);
        collector.submitModel(this.model, state, poseStack, TEXTURE, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static final class SpitModel extends EntityModel<EntityRenderState> {
        private final ModelPart clot;

        SpitModel(ModelPart root) {
            super(root);
            this.clot = root.getChild("clot");
        }

        @Override
        public void setupAnim(EntityRenderState s) {
            super.setupAnim(s);
            this.clot.xRot = s.ageInTicks * 0.35F;
            this.clot.zRot = s.ageInTicks * 0.22F;
            this.clot.yScale = 1.0F + 0.15F * Mth.sin(s.ageInTicks * 0.9F);
        }
    }
}
