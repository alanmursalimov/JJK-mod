package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.entity.Mahoraga;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Eight-Handled Sword Divergent Sila Divine General Mahoraga, modelled after the anime: towering pale muscular body,
 * dark hakama with cloth flaps and a rope belt, four small white wings at the sides of the head, the golden
 * eight-handled dharma wheel lying flat above the head, and the Sword of Extermination as a short blade
 * fixed along the outside of the right forearm.
 */
public class MahoragaModel extends HumanoidModel<MahoragaRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("summons_mahoraga"), "main");

    private static final float ARM_X = 7.5F;
    private static final float IDLE_SPREAD = 0.12F;

    private final ModelPart wheel;
    private final ModelPart wingRu;
    private final ModelPart wingRl;
    private final ModelPart wingLu;
    private final ModelPart wingLl;

    public MahoragaModel(ModelPart root) {
        super(root);
        this.wheel = this.head.getChild("wheel");
        this.wingRu = this.head.getChild("wing_ru");
        this.wingRl = this.head.getChild("wing_rl");
        this.wingLu = this.head.getChild("wing_lu");
        this.wingLl = this.head.getChild("wing_ll");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("body", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-6F, -1F, -3.5F, 12F, 8F, 7F)
            .texOffs(38, 0).addBox(-4.5F, -3F, -2F, 9F, 2F, 4F)
            .texOffs(64, 0).addBox(-4.5F, 7F, -2.6F, 9F, 4F, 5.2F)
            .texOffs(94, 0).addBox(-5F, 10.5F, -3F, 10F, 2F, 6F)
            .texOffs(0, 15).addBox(-5F, 12F, -2.8F, 10F, 1.5F, 5.6F)
            .texOffs(32, 15).addBox(-3F, 12.5F, -3.4F, 6F, 8F, 0.6F)
            .texOffs(46, 15).addBox(-3F, 12.5F, 2.8F, 6F, 7F, 0.6F), PartPose.ZERO);

        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
            .texOffs(60, 15).addBox(-4F, -9F, -4F, 8F, 8F, 8F)
            .texOffs(92, 15).addBox(-2.5F, -3.6F, -4.8F, 5F, 3F, 1F), PartPose.offset(0F, -1F, 0F));
        head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);

        head.addOrReplaceChild("wing_ru", CubeListBuilder.create()
            .texOffs(104, 15).addBox(-6F, -1.5F, -0.25F, 6F, 3F, 0.5F)
            .texOffs(118, 15).addBox(-9F, -1F, -0.25F, 3F, 2F, 0.5F), PartPose.offsetAndRotation(-4F, -5.5F, -1.5F, 0F, 0.45F, -0.2F));
        head.addOrReplaceChild("wing_rl", CubeListBuilder.create()
            .texOffs(0, 31).addBox(-5F, -1F, -0.25F, 5F, 2F, 0.5F)
            .texOffs(12, 31).addBox(-7.5F, -0.6F, -0.25F, 2.5F, 1.2F, 0.5F), PartPose.offsetAndRotation(-4F, -3.8F, -1.5F, 0F, 0.45F, 0.25F));
        head.addOrReplaceChild("wing_lu", CubeListBuilder.create()
            .texOffs(20, 31).addBox(0F, -1.5F, -0.25F, 6F, 3F, 0.5F)
            .texOffs(34, 31).addBox(6F, -1F, -0.25F, 3F, 2F, 0.5F), PartPose.offsetAndRotation(4F, -5.5F, -1.5F, 0F, -0.45F, 0.2F));
        head.addOrReplaceChild("wing_ll", CubeListBuilder.create()
            .texOffs(42, 31).addBox(0F, -1F, -0.25F, 5F, 2F, 0.5F)
            .texOffs(54, 31).addBox(5F, -0.6F, -0.25F, 2.5F, 1.2F, 0.5F), PartPose.offsetAndRotation(4F, -3.8F, -1.5F, 0F, -0.45F, -0.25F));

        // The dharma wheel lies flat (horizontal) above the head and spins around the vertical axis.
        PartDefinition wheel = head.addOrReplaceChild("wheel", CubeListBuilder.create()
            .texOffs(62, 31).addBox(-1.5F, -1F, -1.5F, 3F, 2F, 3F), PartPose.offset(0F, -14F, 0F));
        for (int k = 0; k < 8; k++) {
            wheel.addOrReplaceChild("spoke" + k, CubeListBuilder.create()
                .texOffs(74, 31).addBox(-0.5F, -0.5F, 1.5F, 1F, 1F, 5.5F)
                .texOffs(88, 31).addBox(-3F, -0.75F, 6.5F, 6F, 1.5F, 1F)
                .texOffs(102, 31).addBox(-0.5F, -0.5F, 7.5F, 1F, 1F, 2.5F)
                .texOffs(110, 31).addBox(-1F, -1F, 10F, 2F, 2F, 1.5F), PartPose.rotation(0F, k * Mth.PI / 4F, 0F));
        }

        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
            .texOffs(0, 38).addBox(-3.5F, -2.5F, -3F, 6F, 5F, 6F)
            .texOffs(24, 38).addBox(-3F, 2F, -2.5F, 5F, 5F, 5F)
            .texOffs(44, 38).addBox(-3.2F, 7F, -2.7F, 5.4F, 5.5F, 5.4F)
            .texOffs(68, 38).addBox(-3F, 12.5F, -2.5F, 5F, 3F, 5F)
            .texOffs(88, 38).addBox(-3.6F, 8F, -3.1F, 6.2F, 2.5F, 6.2F)
            .texOffs(116, 38).addBox(-4.4F, 6F, -1.2F, 0.8F, 13F, 2.4F)
            .texOffs(0, 54).addBox(-4.4F, 19F, -0.7F, 0.8F, 1.5F, 1.4F), PartPose.offsetAndRotation(-ARM_X, 1F, 0F, 0F, 0F, IDLE_SPREAD));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
            .texOffs(6, 54).addBox(-2.5F, -2.5F, -3F, 6F, 5F, 6F)
            .texOffs(30, 54).addBox(-2F, 2F, -2.5F, 5F, 5F, 5F)
            .texOffs(50, 54).addBox(-2.2F, 7F, -2.7F, 5.4F, 5.5F, 5.4F)
            .texOffs(74, 54).addBox(-2F, 12.5F, -2.5F, 5F, 3F, 5F), PartPose.offsetAndRotation(ARM_X, 1F, 0F, 0F, 0F, -IDLE_SPREAD));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
            .texOffs(94, 54).addBox(-2.6F, 0F, -2.6F, 5.2F, 6.5F, 5.2F)
            .texOffs(0, 67).addBox(-2.4F, 6.5F, -2.4F, 4.8F, 4F, 4.8F)
            .texOffs(20, 67).addBox(-2.4F, 10.5F, -3.4F, 4.8F, 1.5F, 5.8F), PartPose.offset(-2.7F, 12F, 0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
            .texOffs(42, 67).addBox(-2.6F, 0F, -2.6F, 5.2F, 6.5F, 5.2F)
            .texOffs(66, 67).addBox(-2.4F, 6.5F, -2.4F, 4.8F, 4F, 4.8F)
            .texOffs(86, 67).addBox(-2.4F, 10.5F, -3.4F, 4.8F, 1.5F, 5.8F), PartPose.offset(2.7F, 12F, 0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    protected void setupAttackAnimation(MahoragaRenderState state) {
        // Mahoraga uses its own attack poses below.
    }

    @Override
    public void setupAnim(MahoragaRenderState state) {
        super.setupAnim(state);
        float age = state.ageInTicks;
        float breath = Mth.sin(age * 0.07F);

        // Horizontal wheel: turns around the vertical axis, hovers with a slow bob.
        this.wheel.yRot = state.wheelAngle * Mth.DEG_TO_RAD;
        this.wheel.y = -14F + breath * 0.4F;

        // Wings flutter slightly.
        float flap = Mth.sin(age * 0.18F) * 0.08F;
        this.wingRu.zRot = -0.2F - flap;
        this.wingRl.zRot = 0.25F + flap;
        this.wingLu.zRot = 0.2F + flap;
        this.wingLl.zRot = -0.25F - flap;

        // Heavy, relaxed stance: arms hang slightly away from the bulky torso.
        this.rightArm.zRot = IDLE_SPREAD + breath * 0.02F;
        this.leftArm.zRot = -IDLE_SPREAD - breath * 0.02F;
        this.rightArm.xRot *= 0.6F;
        this.leftArm.xRot *= 0.6F;
        this.rightLeg.xRot *= 0.8F;
        this.leftLeg.xRot *= 0.8F;

        switch (state.attackState) {
            case Mahoraga.WINDUP -> {
                // Draws the forearm blade back across the body, ready to cut.
                float shake = Mth.sin(age * 2.4F) * 0.04F;
                this.rightArm.xRot = -1.9F + shake;
                this.rightArm.yRot = 0.6F;
                this.rightArm.zRot = 0.9F;
                this.leftArm.xRot = -0.4F;
                this.leftArm.zRot = -0.35F;
                this.body.yRot = -0.3F;
                this.head.xRot = -0.1F;
                this.rightLeg.xRot = 0.25F;
                this.leftLeg.xRot = -0.25F;
            }
            case Mahoraga.SLASH -> {
                // Wide backhand sweep with the blade on the outer forearm.
                this.rightArm.xRot = -1.45F;
                this.rightArm.yRot = -0.9F;
                this.rightArm.zRot = 0.1F;
                this.leftArm.xRot = -0.3F;
                this.leftArm.zRot = -0.3F;
                this.body.yRot = 0.45F;
                this.head.yRot += 0.2F;
                this.rightLeg.xRot = -0.3F;
                this.leftLeg.xRot = 0.3F;
            }
            case Mahoraga.LEAP -> {
                this.rightArm.xRot = -2.5F;
                this.rightArm.zRot = 0.3F;
                this.leftArm.xRot = -2.3F;
                this.leftArm.zRot = -0.3F;
                this.rightLeg.xRot = -0.7F;
                this.leftLeg.xRot = 0.5F;
            }
            case Mahoraga.RETREAT -> {
                this.rightArm.xRot = -0.5F;
                this.rightArm.zRot = 0.35F;
                this.leftArm.xRot = -0.5F;
                this.leftArm.zRot = -0.35F;
                this.head.xRot = 0.4F;
            }
            case Mahoraga.INTRO -> {
                // Arrives head bowed, arms hanging; the wheel turns once as it rises.
                this.head.xRot = 0.6F;
                this.rightArm.xRot = 0.1F;
                this.leftArm.xRot = 0.1F;
                this.rightArm.zRot = 0.25F;
                this.leftArm.zRot = -0.25F;
            }
            default -> {
            }
        }

        // Keep the shoulders on the torso when it twists.
        if (this.body.yRot != 0F) {
            float c = Mth.cos(this.body.yRot);
            float s = Mth.sin(this.body.yRot);
            this.rightArm.x = -c * ARM_X;
            this.rightArm.z = s * ARM_X;
            this.leftArm.x = c * ARM_X;
            this.leftArm.z = -s * ARM_X;
        }
    }
}
