package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.entity.Rika;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Rika: long-armed floating curse with a ragged skirt instead of legs and a mane of black hair. */
public class RikaModel extends HumanoidModel<RikaRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("summons_rika"), "main");

    private final ModelPart hair;
    private final ModelPart skirt;

    public RikaModel(ModelPart root) {
        super(root);
        this.hair = this.head.getChild("hair");
        this.skirt = this.body.getChild("skirt");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.1F), 0.0F);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.getChild("head");
        head.addOrReplaceChild("hair", CubeListBuilder.create().texOffs(64, 0).addBox(-4.5F, -8.5F, 4.2F, 9.0F, 24.0F, 2.0F)
            .texOffs(96, 0).addBox(-4.5F, -9.0F, -4.8F, 9.0F, 3.0F, 1.0F)
            .texOffs(64, 28).addBox(-5.6F, -8.0F, -3.5F, 1.5F, 16.0F, 8.0F)
            .texOffs(64, 28).mirror().addBox(4.1F, -8.0F, -3.5F, 1.5F, 16.0F, 8.0F), PartPose.ZERO);
        PartDefinition body = root.getChild("body");
        PartDefinition skirt = body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(0, 64).addBox(-6.0F, 12.0F, -3.5F, 12.0F, 10.0F, 7.0F), PartPose.ZERO);
        skirt.addOrReplaceChild("skirt_tail", CubeListBuilder.create().texOffs(0, 84).addBox(-4.5F, 22.0F, -3.0F, 9.0F, 9.0F, 6.0F), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 20.0F, 4.0F, new CubeDeformation(0.1F)),
            PartPose.offset(-5.5F, 2.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(80, 16).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 20.0F, 4.0F, new CubeDeformation(0.1F)),
            PartPose.offset(5.5F, 2.0F, 0.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(RikaRenderState state) {
        super.setupAnim(state);
        float age = state.ageInTicks;
        this.rightLeg.visible = false;
        this.leftLeg.visible = false;
        float bob = Mth.sin(age * 0.07F);
        this.rightArm.xRot = -0.25F + bob * 0.08F;
        this.leftArm.xRot = -0.25F - bob * 0.08F;
        this.rightArm.zRot = 0.18F + bob * 0.04F;
        this.leftArm.zRot = -0.18F - bob * 0.04F;
        this.hair.xRot = 0.08F + bob * 0.05F;
        this.skirt.xRot = bob * 0.04F;
        switch (state.attackState) {
            case Rika.GRAB -> {
                this.rightArm.xRot = -1.45F;
                this.leftArm.xRot = -1.45F;
                this.rightArm.yRot = -0.35F;
                this.leftArm.yRot = 0.35F;
                this.rightArm.zRot = 0.0F;
                this.leftArm.zRot = 0.0F;
            }
            case Rika.SMASH -> {
                this.rightArm.xRot = -2.9F;
                this.leftArm.xRot = -2.9F;
                this.rightArm.zRot = 0.2F;
                this.leftArm.zRot = -0.2F;
                this.head.xRot = -0.3F;
            }
            case Rika.ROAR -> {
                this.rightArm.xRot = -0.4F;
                this.leftArm.xRot = -0.4F;
                this.rightArm.zRot = 1.3F;
                this.leftArm.zRot = -1.3F;
                this.head.xRot = -0.6F;
            }
            default -> {
                if (state.attackTime > 0.0F) {
                    float punch = Mth.sin(Mth.sqrt(state.attackTime) * (float) Math.PI);
                    this.rightArm.xRot -= punch * 1.8F;
                }
            }
        }
    }
}
