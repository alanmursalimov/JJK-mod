package com.jjkfruits.summons.client;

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
 * Nue: a big owl-like shikigami. Round feathered body, a white owl mask with dark eye holes and ear tufts, three-part
 * wings on each side (huge span, black shadow tips), a fanned tail and black legs with talons.
 *
 * Animation: slow glide with a gentle dihedral, big fast beats when climbing, wings swept back and talons thrown
 * forward when diving or discharging, head turning with the look direction.
 */
public class NueModel extends EntityModel<NueRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("summons_nue"), "main");

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart leftWing;
    private final ModelPart leftWingMid;
    private final ModelPart leftWingTip;
    private final ModelPart rightWing;
    private final ModelPart rightWingMid;
    private final ModelPart rightWingTip;
    private final ModelPart tail;
    private final ModelPart tailLeft;
    private final ModelPart tailRight;
    private final ModelPart leftLeg;
    private final ModelPart leftFoot;
    private final ModelPart leftTalons;
    private final ModelPart rightLeg;
    private final ModelPart rightFoot;
    private final ModelPart rightTalons;

    public NueModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.leftWing = this.body.getChild("left_wing");
        this.leftWingMid = this.leftWing.getChild("left_wing_mid");
        this.leftWingTip = this.leftWingMid.getChild("left_wing_tip");
        this.rightWing = this.body.getChild("right_wing");
        this.rightWingMid = this.rightWing.getChild("right_wing_mid");
        this.rightWingTip = this.rightWingMid.getChild("right_wing_tip");
        this.tail = this.body.getChild("tail");
        this.tailLeft = this.tail.getChild("tail_left");
        this.tailRight = this.tail.getChild("tail_right");
        this.leftLeg = this.body.getChild("left_leg");
        this.leftFoot = this.leftLeg.getChild("left_foot");
        this.leftTalons = this.leftFoot.getChild("left_talons");
        this.rightLeg = this.body.getChild("right_leg");
        this.rightFoot = this.rightLeg.getChild("right_foot");
        this.rightTalons = this.rightFoot.getChild("right_talons");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -5.0F, -7.0F, 10.0F, 9.0F, 14.0F),
            PartPose.offset(0.0F, 17.0F, 0.0F));
        // feather collar around the neck
        body.addOrReplaceChild("ruff", CubeListBuilder.create().texOffs(80, 10).addBox(-5.5F, -5.5F, -8.0F, 11.0F, 8.0F, 3.0F), PartPose.ZERO);

        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(48, 0).addBox(-4.5F, -7.0F, -6.0F, 9.0F, 8.0F, 7.0F),
            PartPose.offset(0.0F, -3.0F, -6.0F));
        head.addOrReplaceChild("mask", CubeListBuilder.create().texOffs(80, 0).addBox(-5.0F, -6.5F, -7.0F, 10.0F, 8.0F, 1.0F), PartPose.ZERO);
        head.addOrReplaceChild("beak", CubeListBuilder.create().texOffs(112, 0).addBox(-1.0F, -2.5F, -8.0F, 2.0F, 2.0F, 1.0F), PartPose.ZERO);
        head.addOrReplaceChild("left_tuft", CubeListBuilder.create().texOffs(104, 0).addBox(-1.5F, -3.0F, -0.5F, 3.0F, 3.0F, 1.0F),
            PartPose.offsetAndRotation(3.2F, -6.5F, -4.5F, -0.2F, 0.0F, 0.45F));
        head.addOrReplaceChild("right_tuft", CubeListBuilder.create().texOffs(104, 0).mirror().addBox(-1.5F, -3.0F, -0.5F, 3.0F, 3.0F, 1.0F),
            PartPose.offsetAndRotation(-3.2F, -6.5F, -4.5F, -0.2F, 0.0F, -0.45F));

        // wings: inner (coverts), middle (secondaries), tip (primaries); left = +x, right = -x (mirrored UVs)
        PartDefinition lw = body.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(0, 24).addBox(0.0F, -1.0F, -2.0F, 10.0F, 2.0F, 12.0F),
            PartPose.offset(4.5F, -3.0F, -3.0F));
        PartDefinition lwm = lw.addOrReplaceChild("left_wing_mid", CubeListBuilder.create().texOffs(0, 40).addBox(0.0F, -0.5F, -2.0F, 9.0F, 1.0F, 13.0F),
            PartPose.offset(10.0F, 0.0F, 0.0F));
        lwm.addOrReplaceChild("left_wing_tip", CubeListBuilder.create().texOffs(0, 56).addBox(0.0F, -0.5F, -2.0F, 11.0F, 1.0F, 12.0F),
            PartPose.offset(9.0F, 0.0F, 0.0F));
        PartDefinition rw = body.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(0, 24).mirror().addBox(-10.0F, -1.0F, -2.0F, 10.0F, 2.0F, 12.0F),
            PartPose.offset(-4.5F, -3.0F, -3.0F));
        PartDefinition rwm = rw.addOrReplaceChild("right_wing_mid", CubeListBuilder.create().texOffs(0, 40).mirror().addBox(-9.0F, -0.5F, -2.0F, 9.0F, 1.0F, 13.0F),
            PartPose.offset(-10.0F, 0.0F, 0.0F));
        rwm.addOrReplaceChild("right_wing_tip", CubeListBuilder.create().texOffs(0, 56).mirror().addBox(-11.0F, -0.5F, -2.0F, 11.0F, 1.0F, 12.0F),
            PartPose.offset(-9.0F, 0.0F, 0.0F));

        // fanned tail: a centre feather group and two angled side groups
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(48, 24).addBox(-3.0F, -0.5F, 0.0F, 6.0F, 1.0F, 10.0F),
            PartPose.offsetAndRotation(0.0F, -2.5F, 6.5F, -0.1F, 0.0F, 0.0F));
        tail.addOrReplaceChild("tail_left", CubeListBuilder.create().texOffs(48, 24).addBox(-3.0F, -0.4F, 0.0F, 6.0F, 1.0F, 10.0F),
            PartPose.offsetAndRotation(2.0F, 0.1F, -0.5F, 0.0F, 0.4F, 0.0F));
        tail.addOrReplaceChild("tail_right", CubeListBuilder.create().texOffs(48, 24).mirror().addBox(-3.0F, -0.4F, 0.0F, 6.0F, 1.0F, 10.0F),
            PartPose.offsetAndRotation(-2.0F, 0.1F, -0.5F, 0.0F, -0.4F, 0.0F));

        // black legs with talons
        PartDefinition ll = body.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(88, 24).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F),
            PartPose.offset(2.5F, 3.0F, 1.0F));
        PartDefinition lf = ll.addOrReplaceChild("left_foot", CubeListBuilder.create().texOffs(96, 24).addBox(-2.5F, 0.0F, -4.0F, 5.0F, 1.0F, 5.0F),
            PartPose.offset(0.0F, 5.0F, 0.0F));
        lf.addOrReplaceChild("left_talons", CubeListBuilder.create().texOffs(88, 32).addBox(-2.5F, 0.0F, -1.0F, 5.0F, 2.0F, 1.0F),
            PartPose.offset(0.0F, 0.0F, -3.5F));
        PartDefinition rl = body.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(88, 24).mirror().addBox(-1.0F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F),
            PartPose.offset(-2.5F, 3.0F, 1.0F));
        PartDefinition rf = rl.addOrReplaceChild("right_foot", CubeListBuilder.create().texOffs(96, 24).mirror().addBox(-2.5F, 0.0F, -4.0F, 5.0F, 1.0F, 5.0F),
            PartPose.offset(0.0F, 5.0F, 0.0F));
        rf.addOrReplaceChild("right_talons", CubeListBuilder.create().texOffs(88, 32).mirror().addBox(-2.5F, 0.0F, -1.0F, 5.0F, 2.0F, 1.0F),
            PartPose.offset(0.0F, 0.0F, -3.5F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(NueRenderState state) {
        super.setupAnim(state);
        float age = state.ageInTicks;
        float flap = Mth.clamp(state.flap, 0.0F, 1.0F);
        float dive = Mth.clamp(state.dive, 0.0F, 1.0F);
        float zap = Mth.clamp(state.zap, 0.0F, 1.0F);
        float ph = state.flapPhase;

        // body bob: rises on the down-stroke
        this.body.y += Mth.sin(ph + 1.2F) * (0.4F + flap * 1.2F) * (1.0F - dive);

        // head follows the look direction, with a slow owl tilt
        this.head.yRot = Mth.clamp(state.yRot, -50.0F, 50.0F) * Mth.DEG_TO_RAD;
        this.head.xRot = Mth.clamp(state.xRot * 0.3F, -20.0F, 20.0F) * Mth.DEG_TO_RAD - dive * 0.25F;
        this.head.zRot = Mth.sin(age * 0.045F) * 0.1F * (1.0F - flap);

        // wings: up-angle a (positive = up), sweep s (positive = swept back)
        float glide = 0.12F + Mth.sin(age * 0.08F) * 0.05F;
        float beat = Mth.sin(ph);
        float aIn = Mth.lerp(flap, glide, 0.1F + beat * 0.8F);
        float aMid = Mth.lerp(flap, 0.05F + Mth.sin(age * 0.08F - 0.5F) * 0.04F, Mth.sin(ph - 0.6F) * 0.5F);
        float aTip = Mth.lerp(flap, 0.06F + Mth.sin(age * 0.08F - 1.0F) * 0.05F, Mth.sin(ph - 1.1F) * 0.45F);
        float sIn = 0.0F;
        float sMid = flap * Mth.cos(ph) * 0.15F;
        float sTip = flap * Mth.cos(ph - 0.5F) * 0.2F;
        // discharge: wings flung wide and flat
        aIn = Mth.lerp(zap * 0.6F, aIn, -0.05F);
        aMid = Mth.lerp(zap * 0.6F, aMid, 0.0F);
        aTip = Mth.lerp(zap * 0.6F, aTip, 0.1F);
        // dive: wings raised and swept back, the tips folded
        aIn = Mth.lerp(dive, aIn, 0.55F);
        aMid = Mth.lerp(dive, aMid, -0.35F);
        aTip = Mth.lerp(dive, aTip, -0.2F);
        sIn = Mth.lerp(dive, sIn, 0.75F);
        sMid = Mth.lerp(dive, sMid, 0.55F);
        sTip = Mth.lerp(dive, sTip, 0.45F);

        this.leftWing.zRot = -aIn;
        this.leftWing.yRot = -sIn;
        this.leftWingMid.zRot = -aMid;
        this.leftWingMid.yRot = -sMid;
        this.leftWingTip.zRot = -aTip;
        this.leftWingTip.yRot = -sTip;
        this.rightWing.zRot = aIn;
        this.rightWing.yRot = sIn;
        this.rightWingMid.zRot = aMid;
        this.rightWingMid.yRot = sMid;
        this.rightWingTip.zRot = aTip;
        this.rightWingTip.yRot = sTip;

        // tail: steady with a slight sway, fanned wide when braking/diving
        this.tail.xRot = -0.1F + Mth.sin(age * 0.09F) * 0.05F - flap * Mth.sin(ph + 0.4F) * 0.12F + dive * 0.15F;
        this.tail.yRot = Mth.sin(age * 0.05F) * 0.05F;
        float spread = 0.4F + dive * 0.25F + flap * 0.1F;
        this.tailLeft.yRot = spread;
        this.tailRight.yRot = -spread;

        // legs: tucked back while flying, thrown forward with talons open when diving or discharging
        float strike = Math.max(dive, zap * 0.8F);
        float legX = Mth.lerp(strike, 1.25F, -0.55F);
        this.leftLeg.xRot = legX + Mth.sin(age * 0.07F) * 0.04F;
        this.rightLeg.xRot = legX + Mth.sin(age * 0.07F + 1.0F) * 0.04F;
        float footX = Mth.lerp(strike, 0.5F, -0.35F);
        this.leftFoot.xRot = footX;
        this.rightFoot.xRot = footX;
        float talonX = Mth.lerp(strike, 1.0F, -0.4F);
        this.leftTalons.xRot = talonX;
        this.rightTalons.xRot = talonX;
        this.leftLeg.zRot = -0.08F - strike * 0.12F;
        this.rightLeg.zRot = 0.08F + strike * 0.12F;
    }
}
