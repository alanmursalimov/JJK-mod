package com.jjkfruits.guardian.client;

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
 * Yuta's guardian curse (original design): a hunched, hovering giant about 3.6 blocks tall. A wisp tail instead of
 * legs, a round, eyeless bone skull with a jaw that opens, a crown of bent horns, bone shoulder plates,
 * arms that reach almost to the ground with three claws each, chains around the left forearm and a ragged shroud
 * around the waist. Texture 128x128 (cursed_guardian.png, glow parts in cursed_guardian_glow.png).
 */
public class CursedGuardianModel extends EntityModel<CursedGuardianRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("cursed_guardian"), "main");

    private static final float HUNCH = 0.35F;
    private static final float TAIL_SWEEP = 0.14F;
    private static final int STRIPS = 6;
    private static final int CLAWS = 3;

    private final ModelPart core;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightForearm;
    private final ModelPart leftForearm;
    private final ModelPart[] rightClaws = new ModelPart[CLAWS];
    private final ModelPart[] leftClaws = new ModelPart[CLAWS];
    private final ModelPart[] tail = new ModelPart[4];
    private final ModelPart[] strips = new ModelPart[STRIPS];

    public CursedGuardianModel(ModelPart root) {
        super(root);
        this.core = root.getChild("core");
        this.body = this.core.getChild("body");
        this.head = this.body.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.rightArm = this.body.getChild("right_arm");
        this.leftArm = this.body.getChild("left_arm");
        this.rightForearm = this.rightArm.getChild("forearm");
        this.leftForearm = this.leftArm.getChild("forearm");
        ModelPart rightHand = this.rightForearm.getChild("hand");
        ModelPart leftHand = this.leftForearm.getChild("hand");
        for (int i = 0; i < CLAWS; i++) {
            this.rightClaws[i] = rightHand.getChild("claw" + i);
            this.leftClaws[i] = leftHand.getChild("claw" + i);
        }
        ModelPart t = this.core.getChild("tail0");
        for (int i = 0; i < this.tail.length; i++) {
            this.tail[i] = t;
            if (i + 1 < this.tail.length) {
                t = t.getChild("tail" + (i + 1));
            }
        }
        for (int i = 0; i < STRIPS; i++) {
            this.strips[i] = this.body.getChild("strip" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // Waist floats 24 px (1.5 blocks) above the ground; everything hangs off it.
        PartDefinition core = root.addOrReplaceChild("core", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));

        // Torso, bent forward, with a hump of curse flesh on the upper back.
        PartDefinition body = core.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8.0F, -14.0F, -4.5F, 16.0F, 14.0F, 9.0F)
                .texOffs(52, 0).addBox(-6.0F, -16.0F, -1.0F, 12.0F, 4.0F, 6.0F),
            PartPose.rotation(HUNCH, 0.0F, 0.0F));

        // Head: round, eyeless bone skull (three crossed boxes) with a row of upper teeth; tilted back up so it looks ahead.
        CubeListBuilder skull = CubeListBuilder.create()
            .texOffs(0, 74).addBox(-5.0F, -10.0F, -6.0F, 10.0F, 10.0F, 10.0F)
            .texOffs(40, 74).addBox(-4.0F, -11.0F, -5.0F, 8.0F, 12.0F, 8.0F)
            .texOffs(72, 74).addBox(-6.0F, -9.0F, -5.0F, 12.0F, 8.0F, 8.0F);
        for (int i = 0; i < 4; i++) {
            skull.texOffs(100, 12).addBox(-4.0F + i * 2.0F, 0.0F, -6.0F, 1.0F, 2.0F, 1.0F);
        }
        PartDefinition head = body.addOrReplaceChild("head", skull, PartPose.offsetAndRotation(0.0F, -14.0F, -2.0F, -HUNCH, 0.0F, 0.0F));

        CubeListBuilder jaw = CubeListBuilder.create().texOffs(90, 0).addBox(-4.5F, 0.0F, -5.0F, 9.0F, 4.0F, 8.0F);
        for (int i = 0; i < 4; i++) {
            jaw.texOffs(100, 12).addBox(-3.0F + i * 2.0F, -2.0F, -5.0F, 1.0F, 2.0F, 1.0F);
        }
        head.addOrReplaceChild("jaw", jaw, PartPose.offsetAndRotation(0.0F, 0.0F, -1.0F, 0.1F, 0.0F, 0.0F));

        // Crown of bent horns: two big two-part horns, two small front spikes, two swept-back spikes.
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "right" : "left";
            PartDefinition horn = head.addOrReplaceChild(s + "_horn", CubeListBuilder.create()
                    .texOffs(108, 12).addBox(-1.0F, -6.0F, -1.0F, 2.0F, 6.0F, 2.0F),
                PartPose.offsetAndRotation(side * 3.8F, -10.5F, -1.0F, -0.25F, 0.0F, side * 0.5F));
            horn.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(104, 12).addBox(-0.5F, -6.0F, -0.5F, 1.0F, 6.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, -5.5F, 0.0F, -0.45F, 0.0F, -side * 0.45F));
            head.addOrReplaceChild(s + "_spike", CubeListBuilder.create().texOffs(104, 12).addBox(-0.5F, -5.0F, -0.5F, 1.0F, 5.0F, 1.0F),
                PartPose.offsetAndRotation(side * 1.5F, -10.5F, -3.0F, -0.15F, 0.0F, side * 0.15F));
            head.addOrReplaceChild(s + "_back_spike", CubeListBuilder.create().texOffs(104, 12).addBox(-0.5F, -6.0F, -0.5F, 1.0F, 6.0F, 1.0F),
                PartPose.offsetAndRotation(side * 2.5F, -10.0F, 2.0F, 0.6F, 0.0F, side * 0.3F));

            // Bone shoulder plates.
            body.addOrReplaceChild(s + "_plate", CubeListBuilder.create().texOffs(0, 23).mirror(side < 0)
                    .addBox(-3.5F, -2.0F, -4.0F, 7.0F, 4.0F, 8.0F),
                PartPose.offsetAndRotation(side * 8.5F, -13.0F, 0.0F, 0.0F, 0.0F, side * 0.3F));

            // Long arms: upper arm, forearm, palm, three claws curling forward.
            PartDefinition arm = body.addOrReplaceChild(s + "_arm", CubeListBuilder.create().texOffs(0, 35).mirror(side < 0)
                    .addBox(-2.5F, -1.0F, -2.5F, 5.0F, 14.0F, 5.0F),
                PartPose.offsetAndRotation(side * 9.5F, -11.0F, 0.0F, -HUNCH - 0.15F, 0.0F, side * -0.12F));
            CubeListBuilder forearmCubes = CubeListBuilder.create().texOffs(20, 35).mirror(side < 0)
                .addBox(-2.5F, 0.0F, -2.5F, 5.0F, 13.0F, 5.0F);
            if (side > 0) {
                // The binding chains around the left forearm, one loose end hanging down.
                for (int i = 0; i < 3; i++) {
                    forearmCubes.texOffs(64, 35).addBox(-3.5F, 2.0F + i * 4.0F, -3.5F, 7.0F, 1.0F, 7.0F);
                }
                forearmCubes.texOffs(60, 35).addBox(2.5F, 11.0F, -0.5F, 1.0F, 6.0F, 1.0F);
            }
            PartDefinition forearm = arm.addOrReplaceChild("forearm", forearmCubes,
                PartPose.offsetAndRotation(0.0F, 12.5F, 0.0F, -0.15F, 0.0F, 0.0F));
            PartDefinition hand = forearm.addOrReplaceChild("hand", CubeListBuilder.create().texOffs(40, 35)
                    .addBox(-3.0F, 0.0F, -2.0F, 6.0F, 3.0F, 4.0F),
                PartPose.offset(0.0F, 13.0F, 0.0F));
            for (int i = 0; i < CLAWS; i++) {
                hand.addOrReplaceChild("claw" + i, CubeListBuilder.create().texOffs(60, 35).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 6.0F, 1.0F),
                    PartPose.offsetAndRotation(-2.0F + i * 2.0F, 2.5F, -1.2F, -0.45F, 0.0F, (i - 1) * 0.18F));
            }
        }

        // Ragged shroud: strips hanging from the waist, front and back.
        for (int i = 0; i < STRIPS; i++) {
            float x = -5.0F + (i % 3) * 5.0F;
            float z = i < 3 ? -4.8F : 4.8F;
            body.addOrReplaceChild("strip" + i, CubeListBuilder.create().texOffs(92, 30).addBox(-2.0F, 0.0F, -0.5F, 4.0F, 10.0F, 1.0F),
                PartPose.offsetAndRotation(x, -1.0F, z, -HUNCH, 0.0F, 0.0F));
        }

        // Wisp tail instead of legs, thinning out and sweeping backwards.
        PartDefinition t0 = core.addOrReplaceChild("tail0", CubeListBuilder.create().texOffs(0, 56).addBox(-6.0F, 0.0F, -4.0F, 12.0F, 9.0F, 8.0F),
            PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, TAIL_SWEEP, 0.0F, 0.0F));
        PartDefinition t1 = t0.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(40, 56).addBox(-4.5F, 0.0F, -3.0F, 9.0F, 8.0F, 6.0F),
            PartPose.offsetAndRotation(0.0F, 8.5F, 0.5F, TAIL_SWEEP, 0.0F, 0.0F));
        PartDefinition t2 = t1.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(70, 56).addBox(-3.0F, 0.0F, -2.0F, 6.0F, 7.0F, 4.0F),
            PartPose.offsetAndRotation(0.0F, 7.5F, 0.5F, TAIL_SWEEP, 0.0F, 0.0F));
        t2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(90, 56).addBox(-1.5F, 0.0F, -1.0F, 3.0F, 5.0F, 2.0F),
            PartPose.offsetAndRotation(0.0F, 6.5F, 0.5F, TAIL_SWEEP, 0.0F, 0.0F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(CursedGuardianRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;

        // Slow hover and breathing.
        this.core.y += Mth.sin(t * 0.08F) * 1.2F;
        this.body.xRot += Mth.sin(t * 0.08F + 1.0F) * 0.03F;

        this.head.yRot += state.yRot * Mth.DEG_TO_RAD;
        this.head.xRot += state.xRot * Mth.DEG_TO_RAD;
        // The jaw hangs a little open and slowly works; it gapes when the curse is hurt.
        this.jaw.xRot += Math.max(0.0F, Mth.sin(t * 0.05F)) * 0.25F + (state.hasRedOverlay ? 0.6F : 0.0F);

        float armSway = Mth.sin(t * 0.06F) * 0.08F;
        this.rightArm.xRot += armSway;
        this.leftArm.xRot -= armSway;
        this.rightArm.zRot += Mth.sin(t * 0.045F) * 0.04F;
        this.leftArm.zRot -= Mth.sin(t * 0.045F + 0.8F) * 0.04F;
        this.rightForearm.xRot += Mth.sin(t * 0.06F + 0.5F) * 0.06F;
        this.leftForearm.xRot -= Mth.sin(t * 0.06F + 0.5F) * 0.06F;
        float flex = Mth.sin(t * 0.09F) * 0.12F;
        for (int i = 0; i < CLAWS; i++) {
            this.rightClaws[i].xRot += flex;
            this.leftClaws[i].xRot -= flex;
        }

        for (int i = 0; i < this.tail.length; i++) {
            this.tail[i].xRot += Mth.sin(t * 0.1F - i * 0.7F) * 0.08F;
            this.tail[i].zRot += Mth.sin(t * 0.07F - i * 0.9F) * 0.12F;
        }
        for (int i = 0; i < STRIPS; i++) {
            this.strips[i].xRot += Mth.sin(t * 0.12F + i * 1.3F) * 0.1F;
            this.strips[i].zRot += Mth.sin(t * 0.09F + i * 0.7F) * 0.06F;
        }
    }
}
