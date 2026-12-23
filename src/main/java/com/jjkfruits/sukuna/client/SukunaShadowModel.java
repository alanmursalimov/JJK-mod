package com.jjkfruits.sukuna.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.sukuna.boss.SukunaShadow;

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

/** Humanoid with a second pair of arms; poses follow the boss's current attack. */
public class SukunaShadowModel extends HumanoidModel<SukunaShadowRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("sukuna_shadow"), "main");

    private final ModelPart lowerRightArm;
    private final ModelPart lowerLeftArm;

    public SukunaShadowModel(ModelPart root) {
        super(root);
        this.lowerRightArm = root.getChild("lower_right_arm");
        this.lowerLeftArm = root.getChild("lower_left_arm");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("lower_right_arm", CubeListBuilder.create().texOffs(40, 32).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset(-4.6F, 7.0F, 0.6F));
        root.addOrReplaceChild("lower_left_arm", CubeListBuilder.create().texOffs(32, 48).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset(4.6F, 7.0F, 0.6F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(SukunaShadowRenderState state) {
        super.setupAnim(state);
        float age = state.ageInTicks;
        float sway = Mth.sin(age * 0.08F) * 0.07F;
        float walk = Mth.cos(state.walkAnimationPos * 0.6662F) * state.walkAnimationSpeed * 0.7F;
        this.lowerRightArm.xRot = -0.3F + sway + walk;
        this.lowerLeftArm.xRot = -0.3F - sway - walk;
        this.lowerRightArm.zRot = 0.25F;
        this.lowerLeftArm.zRot = -0.25F;
        this.lowerRightArm.yRot = 0.0F;
        this.lowerLeftArm.yRot = 0.0F;
        if (state.attackTime > 0.0F) {
            float punch = Mth.sin(Mth.sqrt(state.attackTime) * (float) Math.PI);
            this.lowerLeftArm.xRot -= punch * 1.4F;
            this.lowerRightArm.xRot -= Mth.sin(state.attackTime * (float) Math.PI) * 0.8F;
        }
        float pulse = Mth.sin(age * 0.6F) * 0.05F;
        switch (state.attackState) {
            case SukunaShadow.DISMANTLE, SukunaShadow.WORLD_SLASH -> {
                this.rightArm.xRot = -1.5F + pulse;
                this.leftArm.xRot = -1.5F - pulse;
                this.rightArm.yRot = -0.15F;
                this.leftArm.yRot = 0.15F;
                this.lowerRightArm.xRot = -1.2F;
                this.lowerLeftArm.xRot = -1.2F;
                this.lowerRightArm.zRot = 0.45F;
                this.lowerLeftArm.zRot = -0.45F;
            }
            case SukunaShadow.CLEAVE -> {
                this.rightArm.xRot = -2.7F;
                this.leftArm.xRot = -2.7F;
                this.lowerRightArm.xRot = -1.0F;
                this.lowerLeftArm.xRot = -1.0F;
            }
            case SukunaShadow.WEB -> {
                this.rightArm.xRot = -2.9F;
                this.leftArm.xRot = -2.9F;
                this.lowerRightArm.xRot = -2.4F;
                this.lowerLeftArm.xRot = -2.4F;
            }
            case SukunaShadow.FUGA -> {
                this.rightArm.xRot = -1.6F;
                this.rightArm.yRot = 0.1F;
                this.leftArm.xRot = 0.6F;
                this.lowerRightArm.xRot = -0.9F;
                this.lowerLeftArm.xRot = -0.9F;
                this.lowerRightArm.yRot = 0.6F;
                this.lowerLeftArm.yRot = -0.6F;
            }
            case SukunaShadow.DASH -> {
                this.rightArm.xRot = 0.9F;
                this.leftArm.xRot = 0.9F;
                this.lowerRightArm.xRot = 0.6F;
                this.lowerLeftArm.xRot = 0.6F;
            }
            case SukunaShadow.DOMAIN -> {
                // hand sign in front of the chest
                this.rightArm.xRot = -1.25F;
                this.leftArm.xRot = -1.25F;
                this.rightArm.yRot = -0.55F;
                this.leftArm.yRot = 0.55F;
                this.lowerRightArm.xRot = -0.8F;
                this.lowerLeftArm.xRot = -0.8F;
                this.lowerRightArm.yRot = 0.7F;
                this.lowerLeftArm.yRot = -0.7F;
                this.lowerRightArm.zRot = 0.0F;
                this.lowerLeftArm.zRot = 0.0F;
            }
            case SukunaShadow.INTRO -> {
                this.head.xRot = 0.6F;
                this.rightArm.xRot = 0.0F;
                this.leftArm.xRot = 0.0F;
            }
            default -> {
            }
        }
    }
}
