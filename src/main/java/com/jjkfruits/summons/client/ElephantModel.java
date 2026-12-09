package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.entity.MaxElephant;

import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Max Elephant: barrel body, four pillar legs, big ears and a trunk that points forward when it sprays water. */
public class ElephantModel extends QuadrupedModel<BeastRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("summons_elephant"), "main");

    private final ModelPart trunk;
    private final ModelPart leftEar;
    private final ModelPart rightEar;
    private final ModelPart tail;

    public ElephantModel(ModelPart root) {
        super(root);
        this.trunk = this.head.getChild("trunk");
        this.leftEar = this.head.getChild("left_ear");
        this.rightEar = this.head.getChild("right_ear");
        this.tail = this.body.getChild("tail");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0F, -7.0F, -12.0F, 14.0F, 14.0F, 24.0F),
            PartPose.offset(0.0F, 8.0F, 0.0F));
        body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(84, 40).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 9.0F, 2.0F), PartPose.offsetAndRotation(0.0F, -5.0F, 12.0F, 0.3F, 0.0F, 0.0F));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 40).addBox(-5.0F, -6.0F, -8.0F, 10.0F, 12.0F, 9.0F),
            PartPose.offset(0.0F, 6.0F, -11.0F));
        head.addOrReplaceChild("trunk", CubeListBuilder.create().texOffs(40, 40).addBox(-2.5F, 0.0F, -2.5F, 5.0F, 15.0F, 5.0F), PartPose.offsetAndRotation(0.0F, 1.0F, -7.5F, -0.25F, 0.0F, 0.0F));
        head.addOrReplaceChild("left_ear", CubeListBuilder.create().texOffs(62, 40).mirror().addBox(0.0F, -5.0F, -0.5F, 9.0F, 12.0F, 1.0F), PartPose.offsetAndRotation(5.0F, -3.0F, -1.0F, 0.0F, 0.35F, 0.0F));
        head.addOrReplaceChild("right_ear", CubeListBuilder.create().texOffs(62, 40).addBox(-9.0F, -5.0F, -0.5F, 9.0F, 12.0F, 1.0F), PartPose.offsetAndRotation(-5.0F, -3.0F, -1.0F, 0.0F, -0.35F, 0.0F));
        head.addOrReplaceChild("tusks", CubeListBuilder.create().texOffs(84, 56).addBox(-4.5F, 3.0F, -12.0F, 2.0F, 2.0F, 6.0F).texOffs(84, 56).addBox(2.5F, 3.0F, -12.0F, 2.0F, 2.0F, 6.0F), PartPose.ZERO);
        CubeListBuilder leg = CubeListBuilder.create().texOffs(0, 64).addBox(-2.5F, 0.0F, -2.5F, 5.0F, 9.0F, 5.0F);
        root.addOrReplaceChild("right_hind_leg", leg, PartPose.offset(-4.5F, 15.0F, 8.0F));
        root.addOrReplaceChild("left_hind_leg", leg, PartPose.offset(4.5F, 15.0F, 8.0F));
        root.addOrReplaceChild("right_front_leg", leg, PartPose.offset(-4.5F, 15.0F, -8.0F));
        root.addOrReplaceChild("left_front_leg", leg, PartPose.offset(4.5F, 15.0F, -8.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(BeastRenderState state) {
        super.setupAnim(state);
        float age = state.ageInTicks;
        float walk = state.walkAnimationSpeed;
        this.trunk.xRot = -0.3F + Mth.sin(age * 0.07F) * 0.08F + Mth.cos(state.walkAnimationPos * 0.6662F) * 0.25F * walk;
        float flap = Mth.sin(age * 0.12F) * 0.08F;
        this.leftEar.yRot = 0.35F + flap;
        this.rightEar.yRot = -0.35F - flap;
        this.tail.xRot = 0.3F + Mth.sin(age * 0.1F) * 0.15F;
        switch (state.pose) {
            case MaxElephant.WATER -> {
                this.trunk.xRot = -1.4F + Mth.sin(age * 0.9F) * 0.05F;
                this.head.xRot -= 0.2F;
                this.leftEar.yRot = 0.9F;
                this.rightEar.yRot = -0.9F;
            }
            case MaxElephant.REAR -> {
                this.body.xRot = -0.45F;
                this.head.xRot -= 0.5F;
                this.trunk.xRot = -1.0F + Mth.sin(age * 0.5F) * 0.15F;
                this.rightFrontLeg.xRot = -1.5F;
                this.leftFrontLeg.xRot = -1.5F;
                this.leftEar.yRot = 1.0F;
                this.rightEar.yRot = -1.0F;
            }
            case MaxElephant.LEAP -> {
                this.rightFrontLeg.xRot = -0.9F;
                this.leftFrontLeg.xRot = -0.9F;
                this.rightHindLeg.xRot = 0.9F;
                this.leftHindLeg.xRot = 0.9F;
                this.trunk.xRot = -0.9F;
            }
            default -> {
            }
        }
    }
}
