package com.jjkfruits.chars.higuruma.client;

import com.jjkfruits.JJKFruits;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Judgeman: a tall hooded figure in a black judge's robe with a pale grotesque face (big round eyes, stitched mouth),
 * holding the scales of justice out in its right hand. The robe ends in tatters above the floor (it floats).
 */
public class JudgemanModel extends EntityModel<JudgemanRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("higuruma_judgeman"), "main");

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart robe;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart scales;
    private final ModelPart beam;
    private final ModelPart leftPan;
    private final ModelPart rightPan;

    public JudgemanModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.robe = this.body.getChild("robe");
        this.rightArm = this.body.getChild("right_arm");
        this.leftArm = this.body.getChild("left_arm");
        this.scales = this.rightArm.getChild("scales");
        this.beam = this.scales.getChild("beam");
        this.leftPan = this.beam.getChild("left_pan");
        this.rightPan = this.beam.getChild("right_pan");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
            .texOffs(0, 20).addBox(-5.0F, -12.0F, -3.0F, 10.0F, 12.0F, 6.0F)
            .texOffs(32, 20).addBox(-6.5F, -12.5F, -3.5F, 13.0F, 3.0F, 7.0F), PartPose.offset(0.0F, 4.0F, 0.0F));

        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.5F, -10.0F, -4.5F, 9.0F, 10.0F, 9.0F)
            .texOffs(36, 0).addBox(-3.5F, -8.5F, -5.2F, 7.0F, 8.0F, 1.0F)
            .texOffs(52, 0).addBox(-5.0F, -11.0F, -6.0F, 10.0F, 2.0F, 3.0F), PartPose.offset(0.0F, -12.0F, 0.0F));
        head.addOrReplaceChild("peak", CubeListBuilder.create().texOffs(78, 0).addBox(-1.5F, -3.0F, 0.0F, 3.0F, 3.0F, 4.0F),
            PartPose.offsetAndRotation(0.0F, -9.0F, 2.0F, 0.6F, 0.0F, 0.0F));

        PartDefinition robe = body.addOrReplaceChild("robe", CubeListBuilder.create().texOffs(0, 40).addBox(-6.0F, 0.0F, -4.0F, 12.0F, 14.0F, 8.0F),
            PartPose.ZERO);
        robe.addOrReplaceChild("hem", CubeListBuilder.create().texOffs(40, 40).addBox(-7.0F, 0.0F, -5.0F, 14.0F, 4.0F, 10.0F),
            PartPose.offset(0.0F, 12.0F, 0.0F));

        PartDefinition rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
            .texOffs(72, 20).addBox(-3.0F, -1.0F, -2.5F, 4.0F, 14.0F, 5.0F)
            .texOffs(90, 20).addBox(-2.5F, 13.0F, -1.5F, 3.0F, 3.0F, 3.0F), PartPose.offset(-6.5F, -10.0F, 0.0F));
        body.addOrReplaceChild("left_arm", CubeListBuilder.create()
            .texOffs(72, 20).mirror().addBox(-1.0F, -1.0F, -2.5F, 4.0F, 14.0F, 5.0F)
            .texOffs(90, 20).mirror().addBox(-0.5F, 13.0F, -1.5F, 3.0F, 3.0F, 3.0F), PartPose.offset(6.5F, -10.0F, 0.0F));

        // scales of justice, hanging from the right hand: stem, beam with a gold knob, two pans on chains
        PartDefinition scales = rightArm.addOrReplaceChild("scales", CubeListBuilder.create().texOffs(26, 64).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F),
            PartPose.offset(-1.0F, 15.0F, 0.0F));
        PartDefinition beam = scales.addOrReplaceChild("beam", CubeListBuilder.create()
            .texOffs(0, 64).addBox(-6.0F, 0.0F, -0.5F, 12.0F, 1.0F, 1.0F)
            .texOffs(54, 64).addBox(-1.0F, -0.5F, -1.0F, 2.0F, 2.0F, 2.0F), PartPose.offset(0.0F, 4.0F, 0.0F));
        beam.addOrReplaceChild("left_pan", CubeListBuilder.create()
            .texOffs(30, 64).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 5.0F, 1.0F)
            .texOffs(34, 64).addBox(-2.5F, 5.0F, -2.5F, 5.0F, 1.0F, 5.0F), PartPose.offset(5.5F, 0.5F, 0.0F));
        beam.addOrReplaceChild("right_pan", CubeListBuilder.create()
            .texOffs(30, 64).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 5.0F, 1.0F)
            .texOffs(34, 64).addBox(-2.5F, 5.0F, -2.5F, 5.0F, 1.0F, 5.0F), PartPose.offset(-5.5F, 0.5F, 0.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(JudgemanRenderState state) {
        super.setupAnim(state);
        float age = state.ageInTicks;

        // head turned to the accused, with an unsettling slow tilt
        this.head.yRot = state.headYaw * Mth.DEG_TO_RAD;
        this.head.xRot = state.headPitch * Mth.DEG_TO_RAD;
        this.head.zRot = Mth.sin(age * 0.03F) * 0.12F;

        // robe drifts as it floats
        this.robe.xRot = Mth.sin(age * 0.06F) * 0.05F;
        this.robe.zRot = Mth.sin(age * 0.045F) * 0.03F;

        // right arm holds the scales out to the side; the scales hang straight down
        this.rightArm.xRot = -0.55F + Mth.sin(age * 0.05F) * 0.03F;
        this.rightArm.yRot = 0.0F;
        this.rightArm.zRot = 0.45F;
        this.scales.xRot = -this.rightArm.xRot;
        this.scales.zRot = -this.rightArm.zRot;
        this.beam.zRot = state.scaleTilt;
        this.leftPan.zRot = -state.scaleTilt;
        this.rightPan.zRot = -state.scaleTilt;

        // left arm hangs, or points at the accused on a guilty verdict
        float p = Mth.clamp(state.point, 0.0F, 1.0F);
        this.leftArm.xRot = Mth.lerp(p, 0.05F + Mth.sin(age * 0.05F + 1.0F) * 0.03F, -1.45F + state.headPitch * Mth.DEG_TO_RAD);
        this.leftArm.yRot = Mth.lerp(p, 0.0F, Mth.clamp(state.headYaw, -60.0F, 60.0F) * Mth.DEG_TO_RAD * 0.8F);
        this.leftArm.zRot = Mth.lerp(p, -0.1F, 0.0F);
    }
}
