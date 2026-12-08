package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.entity.Mahoraga;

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

/** Heavy humanoid with the Sword of Extermination in its right hand and the eight-spoked dharma wheel above its head. */
public class MahoragaModel extends HumanoidModel<MahoragaRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("summons_mahoraga"), "main");

    private final ModelPart wheel;

    public MahoragaModel(ModelPart root) {
        super(root);
        this.wheel = this.head.getChild("wheel");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.35F), 0.0F);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.getChild("head");
        PartDefinition wheel = head.addOrReplaceChild("wheel", CubeListBuilder.create().texOffs(64, 0).addBox(-2.0F, -2.0F, -1.0F, 4.0F, 4.0F, 2.0F),
            PartPose.offset(0.0F, -17.0F, 3.5F));
        for (int k = 0; k < 8; k++) {
            PartDefinition spoke = wheel.addOrReplaceChild("spoke" + k, CubeListBuilder.create().texOffs(64, 8).addBox(-1.0F, -6.0F, -1.0F, 2.0F, 5.0F, 2.0F),
                PartPose.rotation(0.0F, 0.0F, k * (float) Math.PI / 4.0F));
            spoke.addOrReplaceChild("knob", CubeListBuilder.create().texOffs(64, 20).addBox(-1.5F, -8.5F, -1.5F, 3.0F, 3.0F, 3.0F), PartPose.ZERO);
        }
        PartDefinition rightArm = root.getChild("right_arm");
        rightArm.addOrReplaceChild("blade", CubeListBuilder.create().texOffs(80, 0).addBox(-1.5F, 10.0F, -0.5F, 3.0F, 20.0F, 1.0F), PartPose.ZERO);
        rightArm.addOrReplaceChild("guard", CubeListBuilder.create().texOffs(80, 24).addBox(-4.0F, 9.5F, -1.5F, 8.0F, 1.0F, 3.0F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(MahoragaRenderState state) {
        super.setupAnim(state);
        float age = state.ageInTicks;
        this.wheel.zRot = state.wheelAngle * (float) (Math.PI / 180.0);
        float sway = Mth.sin(age * 0.08F) * 0.05F;
        this.rightArm.xRot = -0.8F + sway;
        this.rightArm.yRot = -0.1F;
        this.rightArm.zRot = 0.08F;
        switch (state.attackState) {
            case Mahoraga.WINDUP -> {
                float shake = Mth.sin(age * 2.4F) * 0.04F;
                this.rightArm.xRot = -2.9F + shake;
                this.rightArm.zRot = 0.15F;
                this.leftArm.xRot = -2.3F;
                this.leftArm.zRot = -0.3F;
                this.head.xRot = -0.2F;
            }
            case Mahoraga.SLASH -> {
                this.rightArm.xRot = -0.15F;
                this.rightArm.yRot = 0.5F;
                this.leftArm.xRot = -0.5F;
                this.body.yRot = 0.35F;
                this.head.yRot += 0.2F;
            }
            case Mahoraga.LEAP -> {
                this.rightArm.xRot = -2.4F;
                this.leftArm.xRot = -2.2F;
                this.rightLeg.xRot = -0.6F;
                this.leftLeg.xRot = 0.5F;
            }
            case Mahoraga.RETREAT -> {
                this.rightArm.xRot = -0.3F;
                this.head.xRot = 0.5F;
                this.leftArm.xRot = 0.2F;
            }
            case Mahoraga.INTRO -> {
                this.head.xRot = 0.7F;
                this.rightArm.xRot = 0.1F;
                this.leftArm.xRot = 0.1F;
            }
            default -> {
            }
        }
    }
}
