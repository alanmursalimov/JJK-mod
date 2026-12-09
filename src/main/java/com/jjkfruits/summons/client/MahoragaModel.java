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
    private static final float TAIL_LIFT = 0.55F;
    private static final float TAIL_BEND = -0.2F;
    private static final float[] WING_Z = {0.22F, -0.25F, -0.22F, 0.25F};

    private final ModelPart wheel;
    private final ModelPart wingRu;
    private final ModelPart wingRl;
    private final ModelPart wingLu;
    private final ModelPart wingLl;
    private final ModelPart[] tail = new ModelPart[4];

    public MahoragaModel(ModelPart root) {
        super(root);
        this.wheel = this.head.getChild("wheel");
        this.wingRu = this.head.getChild("wing_ru");
        this.wingRl = this.head.getChild("wing_rl");
        this.wingLu = this.head.getChild("wing_lu");
        this.wingLl = this.head.getChild("wing_ll");
        this.tail[0] = this.head.getChild("tail0");
        this.tail[1] = this.tail[0].getChild("tail1");
        this.tail[2] = this.tail[1].getChild("tail2");
        this.tail[3] = this.tail[2].getChild("tail3");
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
            .texOffs(118, 15).addBox(-9F, -1F, -0.25F, 3F, 2F, 0.5F), PartPose.offsetAndRotation(-0.4F, -6.2F, -4.35F, 0F, 0.12F, 0.22F));
        head.addOrReplaceChild("wing_rl", CubeListBuilder.create()
            .texOffs(0, 31).addBox(-5F, -1F, -0.25F, 5F, 2F, 0.5F)
            .texOffs(12, 31).addBox(-7.5F, -0.6F, -0.25F, 2.5F, 1.2F, 0.5F), PartPose.offsetAndRotation(-0.4F, -4.6F, -4.5F, 0F, 0.12F, -0.25F));
        head.addOrReplaceChild("wing_lu", CubeListBuilder.create()
            .texOffs(20, 31).addBox(0F, -1.5F, -0.25F, 6F, 3F, 0.5F)
            .texOffs(34, 31).addBox(6F, -1F, -0.25F, 3F, 2F, 0.5F), PartPose.offsetAndRotation(0.4F, -6.2F, -4.35F, 0F, -0.12F, -0.22F));
        head.addOrReplaceChild("wing_ll", CubeListBuilder.create()
            .texOffs(42, 31).addBox(0F, -1F, -0.25F, 5F, 2F, 0.5F)
            .texOffs(54, 31).addBox(5F, -0.6F, -0.25F, 2.5F, 1.2F, 0.5F), PartPose.offsetAndRotation(0.4F, -4.6F, -4.5F, 0F, -0.12F, 0.25F));

        // Tail from the back of the head, hanging down the back in four segments.
        PartDefinition tail0 = head.addOrReplaceChild("tail0", CubeListBuilder.create()
            .texOffs(62, 31).addBox(-1.4F, 0F, -1.4F, 2.8F, 5F, 2.8F), PartPose.offsetAndRotation(0F, -6F, 3.6F, TAIL_LIFT, 0F, 0F));
        PartDefinition tail1 = tail0.addOrReplaceChild("tail1", CubeListBuilder.create()
            .texOffs(74, 31).addBox(-1.2F, 0F, -1.2F, 2.4F, 5F, 2.4F), PartPose.offsetAndRotation(0F, 4.6F, 0F, TAIL_BEND, 0F, 0F));
        PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
            .texOffs(86, 31).addBox(-1F, 0F, -1F, 2F, 4.5F, 2F), PartPose.offsetAndRotation(0F, 4.6F, 0F, TAIL_BEND, 0F, 0F));
        tail2.addOrReplaceChild("tail3", CubeListBuilder.create()
            .texOffs(94, 31).addBox(-0.8F, 0F, -0.8F, 1.6F, 4F, 1.6F)
            .texOffs(102, 31).addBox(-0.5F, 4F, -0.5F, 1F, 1.5F, 1F), PartPose.offsetAndRotation(0F, 4.2F, 0F, TAIL_BEND * 0.75F, 0F, 0F));

        // The dharma wheel lies flat (horizontal) above the head and spins around the vertical axis.
        PartDefinition wheel = head.addOrReplaceChild("wheel", CubeListBuilder.create()
            .texOffs(106, 31).addBox(-1.5F, -1F, -1.5F, 3F, 2F, 3F), PartPose.offset(0F, -14F, 0F));
        for (int k = 0; k < 8; k++) {
            wheel.addOrReplaceChild("spoke" + k, CubeListBuilder.create()
            .texOffs(0, 39).addBox(-0.5F, -0.5F, 1.5F, 1F, 1F, 5.5F)
            .texOffs(14, 39).addBox(-3F, -0.75F, 6.5F, 6F, 1.5F, 1F)
            .texOffs(28, 39).addBox(-0.5F, -0.5F, 7.5F, 1F, 1F, 2.5F)
            .texOffs(36, 39).addBox(-1F, -1F, 10F, 2F, 2F, 1.5F), PartPose.rotation(0F, k * Mth.PI / 4F, 0F));
        }

        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
            .texOffs(44, 39).addBox(-3.5F, -2.5F, -3F, 6F, 5F, 6F)
            .texOffs(68, 39).addBox(-3F, 2F, -2.5F, 5F, 5F, 5F)
            .texOffs(88, 39).addBox(-3.2F, 7F, -2.7F, 5.4F, 5.5F, 5.4F)
            .texOffs(0, 51).addBox(-3F, 12.5F, -2.5F, 5F, 3F, 5F)
            .texOffs(20, 51).addBox(-3.6F, 8F, -3.1F, 6.2F, 2.5F, 6.2F)
            .texOffs(48, 51).addBox(-4.4F, 6F, -1.2F, 0.8F, 13F, 2.4F)
            .texOffs(56, 51).addBox(-4.4F, 19F, -0.7F, 0.8F, 1.5F, 1.4F), PartPose.offsetAndRotation(-ARM_X, 1F, 0F, 0F, 0F, IDLE_SPREAD));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
            .texOffs(62, 51).addBox(-2.5F, -2.5F, -3F, 6F, 5F, 6F)
            .texOffs(86, 51).addBox(-2F, 2F, -2.5F, 5F, 5F, 5F)
            .texOffs(0, 67).addBox(-2.2F, 7F, -2.7F, 5.4F, 5.5F, 5.4F)
            .texOffs(24, 67).addBox(-2F, 12.5F, -2.5F, 5F, 3F, 5F), PartPose.offsetAndRotation(ARM_X, 1F, 0F, 0F, 0F, -IDLE_SPREAD));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
            .texOffs(44, 67).addBox(-2.6F, 0F, -2.6F, 5.2F, 6.5F, 5.2F)
            .texOffs(68, 67).addBox(-2.4F, 6.5F, -2.4F, 4.8F, 4F, 4.8F)
            .texOffs(88, 67).addBox(-2.4F, 10.5F, -3.4F, 4.8F, 1.5F, 5.8F), PartPose.offset(-2.7F, 12F, 0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
            .texOffs(0, 80).addBox(-2.6F, 0F, -2.6F, 5.2F, 6.5F, 5.2F)
            .texOffs(24, 80).addBox(-2.4F, 6.5F, -2.4F, 4.8F, 4F, 4.8F)
            .texOffs(44, 80).addBox(-2.4F, 10.5F, -3.4F, 4.8F, 1.5F, 5.8F), PartPose.offset(2.7F, 12F, 0F));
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

        // The four small wings over the eyes flutter slightly.
        float flap = Mth.sin(age * 0.18F) * 0.06F;
        this.wingRu.zRot = WING_Z[0] + flap;
        this.wingRl.zRot = WING_Z[1] - flap;
        this.wingLu.zRot = WING_Z[2] - flap;
        this.wingLl.zRot = WING_Z[3] + flap;

        // Head tail: sways gently when standing, swings from side to side and streams back when moving.
        float walkPos = state.walkAnimationPos;
        float walkSpeed = Math.min(1F, state.walkAnimationSpeed);
        for (int k = 0; k < this.tail.length; k++) {
            float lag = k * 0.7F;
            float swing = Mth.sin(walkPos * 0.6662F - lag) * 0.32F * walkSpeed + Mth.sin(age * 0.09F - lag) * 0.06F;
            float bounce = Mth.cos(walkPos * 1.3324F - lag) * 0.12F * walkSpeed;
            this.tail[k].zRot = swing;
            this.tail[k].yRot = swing * 0.5F;
            this.tail[k].xRot = (k == 0 ? TAIL_LIFT + walkSpeed * 0.45F : TAIL_BEND * (k == 3 ? 0.75F : 1F) + walkSpeed * 0.12F) + bounce
                + Mth.sin(age * 0.07F - lag) * 0.03F;
        }
        if (state.attackState == Mahoraga.LEAP) {
            this.tail[0].xRot += 0.6F;
        }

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
