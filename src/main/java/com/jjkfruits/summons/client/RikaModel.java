package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.entity.Rika;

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
 * Rika, Queen of Curses (JJK 0 look): a hunched white upper body with bulging ribs and a bony spine that ends in a
 * black shadow tail instead of legs; a huge head whose upper half is covered by a smooth white shell, with two
 * bulging red eyes in deep sockets just under its edge and a distended grin full of big sharp teeth (the jaw is a
 * separate part that opens to roar); long white tendrils streaming from the back of the head; two long lanky arms
 * with long fingers and black nails. Model space is about 30 px tall (the entity's SCALE attribute makes her
 * 3.8 / 6 blocks tall). The arms use a two-bone IK aimed
 * at {@link Rika#holdOffset} while grabbing, throwing or smashing, so the hands meet exactly where the
 * held victim is placed.
 */
public class RikaModel extends EntityModel<RikaRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("summons_rika"), "main");

    private static final float CORE_Y = 12.0F;
    private static final float UPPER_LEN = 12.0F;
    private static final float LOWER_LEN = 14.5F;
    private static final float SHOULDER_X = 9.0F;
    private static final float SHOULDER_Y = -9.0F;
    private static final float SHOULDER_Z = -1.0F;
    private static final int TENDRILS = 10;
    private static final float[][] TENDRIL_POSE = {
        // xRot, zRot of each tendril (they stream backwards from the back of the head)
        {1.15F, -0.7F}, {1.15F, 0.7F}, {1.0F, -0.25F}, {1.0F, 0.25F}, {0.9F, 0.0F},
        {1.45F, -1.0F}, {1.45F, 1.0F}, {1.6F, -0.3F}, {1.6F, 0.3F}, {1.35F, 0.0F},
    };

    private final ModelPart core;
    private final ModelPart torso;
    private final ModelPart tail1;
    private final ModelPart tail2;
    private final ModelPart tail3;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart[] tendrils = new ModelPart[TENDRILS];
    private final ModelPart[] tendrilTips = new ModelPart[TENDRILS];
    private final Arm right;
    private final Arm left;

    /** One arm: upper arm, forearm, hand, four fingers with claws and a thumb. side = -1 right (model -x), +1 left. */
    private static final class Arm {
        final float side;
        final ModelPart upper;
        final ModelPart fore;
        final ModelPart hand;
        final ModelPart[] fingers = new ModelPart[4];
        final ModelPart[] claws = new ModelPart[4];
        final ModelPart thumb;

        Arm(ModelPart torso, String name, float side) {
            this.side = side;
            this.upper = torso.getChild(name);
            this.fore = this.upper.getChild("forearm");
            this.hand = this.fore.getChild("hand");
            for (int i = 0; i < 4; i++) {
                this.fingers[i] = this.hand.getChild("finger" + i);
                this.claws[i] = this.fingers[i].getChild("claw");
            }
            this.thumb = this.hand.getChild("thumb");
        }

        /** Curl the fingers towards the inside (positive) or splay them outwards (negative). */
        void curl(float amount, float age) {
            float in = this.side; // inward rotation sign around z
            for (int i = 0; i < 4; i++) {
                float twitch = Mth.sin(age * 0.15F + i * 1.3F) * 0.04F;
                this.fingers[i].zRot = in * (amount * 0.8F + twitch);
                this.claws[i].zRot = in * amount * 0.7F;
            }
            this.thumb.zRot = -in * (0.5F + amount * 0.4F);
            this.thumb.xRot = -0.3F;
        }
    }

    public RikaModel(ModelPart root) {
        super(root);
        this.core = root.getChild("core");
        this.torso = this.core.getChild("torso");
        this.tail1 = this.torso.getChild("tail1");
        this.tail2 = this.tail1.getChild("tail2");
        this.tail3 = this.tail2.getChild("tail3");
        this.head = this.torso.getChild("head");
        this.jaw = this.head.getChild("jaw");
        for (int i = 0; i < TENDRILS; i++) {
            this.tendrils[i] = this.head.getChild("tendril" + i);
            this.tendrilTips[i] = this.tendrils[i].getChild("tip");
        }
        this.right = new Arm(this.torso, "right_arm", -1.0F);
        this.left = new Arm(this.torso, "left_arm", 1.0F);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // generated geometry (see the class comment for the layout); UVs match summons_rika*.png
        PartDefinition p_core = root.addOrReplaceChild("core", CubeListBuilder.create(), PartPose.offset(0F, 12F, 0F));
        PartDefinition p_torso = p_core.addOrReplaceChild("torso", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-6.5F, -12F, -3.5F, 13F, 8F, 7F)
            .texOffs(40, 0).addBox(-8F, -12.6F, -2.5F, 16F, 3F, 5F)
            .texOffs(82, 0).addBox(-2.5F, -14.5F, -2.5F, 5F, 3F, 4F)
            .texOffs(0, 15).addBox(-4.5F, -4.2F, -2.6F, 9F, 5F, 5.2F)
            .texOffs(30, 15).addBox(-5F, 0.5F, -3F, 10F, 4.5F, 6F)
            .texOffs(62, 15).addBox(-6.2F, -10.2F, -3.9F, 5.2F, 0.8F, 0.6F)
            .texOffs(62, 15).addBox(1F, -10.2F, -3.9F, 5.2F, 0.8F, 0.6F)
            .texOffs(62, 15).addBox(-6.2F, -8.3F, -3.9F, 5.2F, 0.8F, 0.6F)
            .texOffs(62, 15).addBox(1F, -8.3F, -3.9F, 5.2F, 0.8F, 0.6F)
            .texOffs(62, 15).addBox(-6.2F, -6.4F, -3.9F, 5.2F, 0.8F, 0.6F)
            .texOffs(62, 15).addBox(1F, -6.4F, -3.9F, 5.2F, 0.8F, 0.6F)
            .texOffs(62, 15).addBox(-6.2F, -4.5F, -3.9F, 5.2F, 0.8F, 0.6F)
            .texOffs(62, 15).addBox(1F, -4.5F, -3.9F, 5.2F, 0.8F, 0.6F)
            .texOffs(76, 15).addBox(-0.6F, -11.5F, -4F, 1.2F, 7F, 0.6F)
            .texOffs(82, 15).addBox(-0.75F, -12F, 3.4F, 1.5F, 1.2F, 1F)
            .texOffs(82, 15).addBox(-0.75F, -9.7F, 3.4F, 1.5F, 1.2F, 1F)
            .texOffs(82, 15).addBox(-0.75F, -7.4F, 3.4F, 1.5F, 1.2F, 1F)
            .texOffs(82, 15).addBox(-0.75F, -5.1F, 3.4F, 1.5F, 1.2F, 1F)
            .texOffs(82, 15).addBox(-0.75F, -2.8F, 3.4F, 1.5F, 1.2F, 1F), PartPose.offsetAndRotation(0F, 0F, 0F, 0.15F, 0F, 0F));
        PartDefinition p_tail1 = p_torso.addOrReplaceChild("tail1", CubeListBuilder.create()
            .texOffs(88, 15).addBox(-4F, 0F, -3F, 8F, 5F, 6F), PartPose.offsetAndRotation(0F, 4.5F, 0F, 0.25F, 0F, 0F));
        PartDefinition p_tail2 = p_tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
            .texOffs(0, 26).addBox(-3F, 0F, -2F, 6F, 5F, 4F), PartPose.offsetAndRotation(0F, 4.6F, 0.5F, 0.3F, 0F, 0F));
        PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create()
            .texOffs(20, 26).addBox(-1.5F, 0F, -1.5F, 3F, 5F, 3F)
            .texOffs(32, 26).addBox(-0.75F, 4.8F, -0.75F, 1.5F, 3F, 1.5F), PartPose.offsetAndRotation(0F, 4.6F, 0F, 0.35F, 0F, 0F));
        PartDefinition p_head = p_torso.addOrReplaceChild("head", CubeListBuilder.create()
            .texOffs(40, 26).addBox(-6.5F, -13F, -9.5F, 13F, 8F, 11F)
            .texOffs(88, 26).addBox(-5.5F, -14F, -8.5F, 11F, 1F, 9F)
            .texOffs(0, 45).addBox(-7.2F, -11.5F, -8.5F, 0.7F, 6F, 9F)
            .texOffs(0, 45).addBox(6.5F, -11.5F, -8.5F, 0.7F, 6F, 9F)
            .texOffs(20, 45).addBox(-6F, -5.2F, -9.8F, 12F, 4.4F, 10F)
            .texOffs(64, 45).addBox(-5F, -4.7F, -10.5F, 3.2F, 2.8F, 1F)
            .texOffs(64, 45).addBox(1.8F, -4.7F, -10.5F, 3.2F, 2.8F, 1F)
            .texOffs(74, 45).addBox(-7F, -0.9F, -11F, 14F, 2F, 10F)
            .texOffs(0, 60).addBox(-6F, -0.9F, -9.6F, 12F, 4.2F, 8F)
            .texOffs(40, 60).addBox(-6.4F, 1F, -11F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(-4.75F, 1F, -11F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(-3.1F, 1F, -11F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(-1.45F, 1F, -11F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(0.2F, 1F, -11F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(1.85F, 1F, -11F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(3.5F, 1F, -11F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(5.15F, 1F, -11F, 1.2F, 2.2F, 1F)
            .texOffs(46, 60).addBox(-6.8F, 1F, -9.4F, 1F, 2F, 1.1F)
            .texOffs(46, 60).addBox(5.8F, 1F, -9.4F, 1F, 2F, 1.1F)
            .texOffs(46, 60).addBox(-6.8F, 1F, -7.6F, 1F, 2F, 1.1F)
            .texOffs(46, 60).addBox(5.8F, 1F, -7.6F, 1F, 2F, 1.1F), PartPose.offset(0F, -12F, -3F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create()
            .texOffs(52, 60).addBox(-6.5F, 0F, -10F, 13F, 3.5F, 10F)
            .texOffs(40, 60).addBox(-5.6F, -1.8F, -9.9F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(-3.95F, -1.8F, -9.9F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(-2.3F, -1.8F, -9.9F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(-0.65F, -1.8F, -9.9F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(1F, -1.8F, -9.9F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(2.65F, -1.8F, -9.9F, 1.2F, 2.2F, 1F)
            .texOffs(40, 60).addBox(4.3F, -1.8F, -9.9F, 1.2F, 2.2F, 1F)
            .texOffs(46, 60).addBox(-6.3F, -1.8F, -8.4F, 1F, 2F, 1.1F)
            .texOffs(46, 60).addBox(5.3F, -1.8F, -8.4F, 1F, 2F, 1.1F)
            .texOffs(46, 60).addBox(-6.3F, -1.8F, -6.6F, 1F, 2F, 1.1F)
            .texOffs(46, 60).addBox(5.3F, -1.8F, -6.6F, 1F, 2F, 1.1F), PartPose.offset(0F, 1F, -1F));
        PartDefinition p_tendril0 = p_head.addOrReplaceChild("tendril0", CubeListBuilder.create()
            .texOffs(98, 60).addBox(-1F, 0F, -1F, 2F, 10F, 2F), PartPose.offsetAndRotation(-5F, -9F, 0F, 1.15F, 0F, -0.7F));
        PartDefinition p_tip0 = p_tendril0.addOrReplaceChild("tip", CubeListBuilder.create()
            .texOffs(106, 60).addBox(-0.6F, 0F, -0.6F, 1.2F, 9F, 1.2F), PartPose.offsetAndRotation(0F, 9.6F, 0F, -0.35F, 0F, 0F));
        PartDefinition p_tendril1 = p_head.addOrReplaceChild("tendril1", CubeListBuilder.create()
            .texOffs(98, 60).addBox(-1F, 0F, -1F, 2F, 10F, 2F), PartPose.offsetAndRotation(5F, -9F, 0F, 1.15F, 0F, 0.7F));
        PartDefinition p_tip1 = p_tendril1.addOrReplaceChild("tip", CubeListBuilder.create()
            .texOffs(106, 60).addBox(-0.6F, 0F, -0.6F, 1.2F, 9F, 1.2F), PartPose.offsetAndRotation(0F, 9.6F, 0F, -0.35F, 0F, 0F));
        PartDefinition p_tendril2 = p_head.addOrReplaceChild("tendril2", CubeListBuilder.create()
            .texOffs(98, 60).addBox(-1F, 0F, -1F, 2F, 10F, 2F), PartPose.offsetAndRotation(-3F, -11F, 0.5F, 1F, 0F, -0.25F));
        PartDefinition p_tip2 = p_tendril2.addOrReplaceChild("tip", CubeListBuilder.create()
            .texOffs(106, 60).addBox(-0.6F, 0F, -0.6F, 1.2F, 9F, 1.2F), PartPose.offsetAndRotation(0F, 9.6F, 0F, -0.35F, 0F, 0F));
        PartDefinition p_tendril3 = p_head.addOrReplaceChild("tendril3", CubeListBuilder.create()
            .texOffs(98, 60).addBox(-1F, 0F, -1F, 2F, 10F, 2F), PartPose.offsetAndRotation(3F, -11F, 0.5F, 1F, 0F, 0.25F));
        PartDefinition p_tip3 = p_tendril3.addOrReplaceChild("tip", CubeListBuilder.create()
            .texOffs(106, 60).addBox(-0.6F, 0F, -0.6F, 1.2F, 9F, 1.2F), PartPose.offsetAndRotation(0F, 9.6F, 0F, -0.35F, 0F, 0F));
        PartDefinition p_tendril4 = p_head.addOrReplaceChild("tendril4", CubeListBuilder.create()
            .texOffs(98, 60).addBox(-1F, 0F, -1F, 2F, 10F, 2F), PartPose.offsetAndRotation(0F, -12F, 0.5F, 0.9F, 0F, 0F));
        PartDefinition p_tip4 = p_tendril4.addOrReplaceChild("tip", CubeListBuilder.create()
            .texOffs(106, 60).addBox(-0.6F, 0F, -0.6F, 1.2F, 9F, 1.2F), PartPose.offsetAndRotation(0F, 9.6F, 0F, -0.35F, 0F, 0F));
        PartDefinition p_tendril5 = p_head.addOrReplaceChild("tendril5", CubeListBuilder.create()
            .texOffs(98, 60).addBox(-1F, 0F, -1F, 2F, 10F, 2F), PartPose.offsetAndRotation(-5.5F, -5F, 0.5F, 1.45F, 0F, -1F));
        PartDefinition p_tip5 = p_tendril5.addOrReplaceChild("tip", CubeListBuilder.create()
            .texOffs(106, 60).addBox(-0.6F, 0F, -0.6F, 1.2F, 9F, 1.2F), PartPose.offsetAndRotation(0F, 9.6F, 0F, -0.35F, 0F, 0F));
        PartDefinition p_tendril6 = p_head.addOrReplaceChild("tendril6", CubeListBuilder.create()
            .texOffs(98, 60).addBox(-1F, 0F, -1F, 2F, 10F, 2F), PartPose.offsetAndRotation(5.5F, -5F, 0.5F, 1.45F, 0F, 1F));
        PartDefinition p_tip6 = p_tendril6.addOrReplaceChild("tip", CubeListBuilder.create()
            .texOffs(106, 60).addBox(-0.6F, 0F, -0.6F, 1.2F, 9F, 1.2F), PartPose.offsetAndRotation(0F, 9.6F, 0F, -0.35F, 0F, 0F));
        PartDefinition p_tendril7 = p_head.addOrReplaceChild("tendril7", CubeListBuilder.create()
            .texOffs(98, 60).addBox(-1F, 0F, -1F, 2F, 10F, 2F), PartPose.offsetAndRotation(-2.5F, -6.5F, 1.5F, 1.6F, 0F, -0.3F));
        PartDefinition p_tip7 = p_tendril7.addOrReplaceChild("tip", CubeListBuilder.create()
            .texOffs(106, 60).addBox(-0.6F, 0F, -0.6F, 1.2F, 9F, 1.2F), PartPose.offsetAndRotation(0F, 9.6F, 0F, -0.35F, 0F, 0F));
        PartDefinition p_tendril8 = p_head.addOrReplaceChild("tendril8", CubeListBuilder.create()
            .texOffs(98, 60).addBox(-1F, 0F, -1F, 2F, 10F, 2F), PartPose.offsetAndRotation(2.5F, -6.5F, 1.5F, 1.6F, 0F, 0.3F));
        PartDefinition p_tip8 = p_tendril8.addOrReplaceChild("tip", CubeListBuilder.create()
            .texOffs(106, 60).addBox(-0.6F, 0F, -0.6F, 1.2F, 9F, 1.2F), PartPose.offsetAndRotation(0F, 9.6F, 0F, -0.35F, 0F, 0F));
        PartDefinition p_tendril9 = p_head.addOrReplaceChild("tendril9", CubeListBuilder.create()
            .texOffs(98, 60).addBox(-1F, 0F, -1F, 2F, 10F, 2F), PartPose.offsetAndRotation(0F, -8.5F, 1.5F, 1.35F, 0F, 0F));
        PartDefinition p_tip9 = p_tendril9.addOrReplaceChild("tip", CubeListBuilder.create()
            .texOffs(106, 60).addBox(-0.6F, 0F, -0.6F, 1.2F, 9F, 1.2F), PartPose.offsetAndRotation(0F, 9.6F, 0F, -0.35F, 0F, 0F));
        PartDefinition p_right_arm = p_torso.addOrReplaceChild("right_arm", CubeListBuilder.create()
            .texOffs(0, 74).addBox(-2.6F, -2.6F, -2.6F, 5.2F, 5.2F, 5.2F)
            .texOffs(24, 74).addBox(-1.75F, 0F, -1.75F, 3.5F, 12.5F, 3.5F), PartPose.offsetAndRotation(-9F, -9F, -1F, -0.35F, 0F, 0.22F));
        PartDefinition p_right_arm_forearm = p_right_arm.addOrReplaceChild("forearm", CubeListBuilder.create()
            .texOffs(40, 74).addBox(-1.6F, 0F, -1.6F, 3.2F, 12F, 3.2F), PartPose.offsetAndRotation(0F, 12F, 0F, -0.55F, 0F, 0F));
        PartDefinition p_right_arm_hand = p_right_arm_forearm.addOrReplaceChild("hand", CubeListBuilder.create()
            .texOffs(56, 74).addBox(-1.5F, 0F, -2.5F, 3F, 4F, 5F), PartPose.offset(0F, 12F, 0F));
        PartDefinition p_right_arm_hand_finger0 = p_right_arm_hand.addOrReplaceChild("finger0", CubeListBuilder.create()
            .texOffs(72, 74).addBox(-0.6F, 0F, -0.6F, 1.2F, 5.5F, 1.2F), PartPose.offsetAndRotation(0F, 3.8F, -1.9F, 0F, 0F, -0.3F));
        PartDefinition p_right_arm_hand_finger0_claw = p_right_arm_hand_finger0.addOrReplaceChild("claw", CubeListBuilder.create()
            .texOffs(80, 74).addBox(-0.45F, 0F, -0.45F, 0.9F, 3.5F, 0.9F), PartPose.offsetAndRotation(0F, 5.3F, 0F, 0F, 0F, -0.25F));
        PartDefinition p_right_arm_hand_finger1 = p_right_arm_hand.addOrReplaceChild("finger1", CubeListBuilder.create()
            .texOffs(72, 74).addBox(-0.6F, 0F, -0.6F, 1.2F, 5.5F, 1.2F), PartPose.offsetAndRotation(0F, 3.8F, -0.65F, 0F, 0F, -0.3F));
        PartDefinition p_right_arm_hand_finger1_claw = p_right_arm_hand_finger1.addOrReplaceChild("claw", CubeListBuilder.create()
            .texOffs(80, 74).addBox(-0.45F, 0F, -0.45F, 0.9F, 3.5F, 0.9F), PartPose.offsetAndRotation(0F, 5.3F, 0F, 0F, 0F, -0.25F));
        PartDefinition p_right_arm_hand_finger2 = p_right_arm_hand.addOrReplaceChild("finger2", CubeListBuilder.create()
            .texOffs(72, 74).addBox(-0.6F, 0F, -0.6F, 1.2F, 5.5F, 1.2F), PartPose.offsetAndRotation(0F, 3.8F, 0.6F, 0F, 0F, -0.3F));
        PartDefinition p_right_arm_hand_finger2_claw = p_right_arm_hand_finger2.addOrReplaceChild("claw", CubeListBuilder.create()
            .texOffs(80, 74).addBox(-0.45F, 0F, -0.45F, 0.9F, 3.5F, 0.9F), PartPose.offsetAndRotation(0F, 5.3F, 0F, 0F, 0F, -0.25F));
        PartDefinition p_right_arm_hand_finger3 = p_right_arm_hand.addOrReplaceChild("finger3", CubeListBuilder.create()
            .texOffs(72, 74).addBox(-0.6F, 0F, -0.6F, 1.2F, 5.5F, 1.2F), PartPose.offsetAndRotation(0F, 3.8F, 1.85F, 0F, 0F, -0.3F));
        PartDefinition p_right_arm_hand_finger3_claw = p_right_arm_hand_finger3.addOrReplaceChild("claw", CubeListBuilder.create()
            .texOffs(80, 74).addBox(-0.45F, 0F, -0.45F, 0.9F, 3.5F, 0.9F), PartPose.offsetAndRotation(0F, 5.3F, 0F, 0F, 0F, -0.25F));
        PartDefinition p_right_arm_hand_thumb = p_right_arm_hand.addOrReplaceChild("thumb", CubeListBuilder.create()
            .texOffs(84, 74).addBox(-0.6F, 0F, -0.6F, 1.2F, 4F, 1.2F), PartPose.offsetAndRotation(1.4F, 1.5F, -2.6F, -0.3F, 0F, 0.6F));
        PartDefinition p_right_arm_hand_thumb_claw = p_right_arm_hand_thumb.addOrReplaceChild("claw", CubeListBuilder.create()
            .texOffs(92, 74).addBox(-0.45F, 0F, -0.45F, 0.9F, 3F, 0.9F), PartPose.offset(0F, 3.8F, 0F));
        PartDefinition p_left_arm = p_torso.addOrReplaceChild("left_arm", CubeListBuilder.create()
            .texOffs(0, 74).addBox(-2.6F, -2.6F, -2.6F, 5.2F, 5.2F, 5.2F)
            .texOffs(24, 74).addBox(-1.75F, 0F, -1.75F, 3.5F, 12.5F, 3.5F), PartPose.offsetAndRotation(9F, -9F, -1F, -0.35F, 0F, -0.22F));
        PartDefinition p_left_arm_forearm = p_left_arm.addOrReplaceChild("forearm", CubeListBuilder.create()
            .texOffs(40, 74).addBox(-1.6F, 0F, -1.6F, 3.2F, 12F, 3.2F), PartPose.offsetAndRotation(0F, 12F, 0F, -0.55F, 0F, 0F));
        PartDefinition p_left_arm_hand = p_left_arm_forearm.addOrReplaceChild("hand", CubeListBuilder.create()
            .texOffs(56, 74).addBox(-1.5F, 0F, -2.5F, 3F, 4F, 5F), PartPose.offset(0F, 12F, 0F));
        PartDefinition p_left_arm_hand_finger0 = p_left_arm_hand.addOrReplaceChild("finger0", CubeListBuilder.create()
            .texOffs(72, 74).addBox(-0.6F, 0F, -0.6F, 1.2F, 5.5F, 1.2F), PartPose.offsetAndRotation(0F, 3.8F, -1.9F, 0F, 0F, 0.3F));
        PartDefinition p_left_arm_hand_finger0_claw = p_left_arm_hand_finger0.addOrReplaceChild("claw", CubeListBuilder.create()
            .texOffs(80, 74).addBox(-0.45F, 0F, -0.45F, 0.9F, 3.5F, 0.9F), PartPose.offsetAndRotation(0F, 5.3F, 0F, 0F, 0F, 0.25F));
        PartDefinition p_left_arm_hand_finger1 = p_left_arm_hand.addOrReplaceChild("finger1", CubeListBuilder.create()
            .texOffs(72, 74).addBox(-0.6F, 0F, -0.6F, 1.2F, 5.5F, 1.2F), PartPose.offsetAndRotation(0F, 3.8F, -0.65F, 0F, 0F, 0.3F));
        PartDefinition p_left_arm_hand_finger1_claw = p_left_arm_hand_finger1.addOrReplaceChild("claw", CubeListBuilder.create()
            .texOffs(80, 74).addBox(-0.45F, 0F, -0.45F, 0.9F, 3.5F, 0.9F), PartPose.offsetAndRotation(0F, 5.3F, 0F, 0F, 0F, 0.25F));
        PartDefinition p_left_arm_hand_finger2 = p_left_arm_hand.addOrReplaceChild("finger2", CubeListBuilder.create()
            .texOffs(72, 74).addBox(-0.6F, 0F, -0.6F, 1.2F, 5.5F, 1.2F), PartPose.offsetAndRotation(0F, 3.8F, 0.6F, 0F, 0F, 0.3F));
        PartDefinition p_left_arm_hand_finger2_claw = p_left_arm_hand_finger2.addOrReplaceChild("claw", CubeListBuilder.create()
            .texOffs(80, 74).addBox(-0.45F, 0F, -0.45F, 0.9F, 3.5F, 0.9F), PartPose.offsetAndRotation(0F, 5.3F, 0F, 0F, 0F, 0.25F));
        PartDefinition p_left_arm_hand_finger3 = p_left_arm_hand.addOrReplaceChild("finger3", CubeListBuilder.create()
            .texOffs(72, 74).addBox(-0.6F, 0F, -0.6F, 1.2F, 5.5F, 1.2F), PartPose.offsetAndRotation(0F, 3.8F, 1.85F, 0F, 0F, 0.3F));
        PartDefinition p_left_arm_hand_finger3_claw = p_left_arm_hand_finger3.addOrReplaceChild("claw", CubeListBuilder.create()
            .texOffs(80, 74).addBox(-0.45F, 0F, -0.45F, 0.9F, 3.5F, 0.9F), PartPose.offsetAndRotation(0F, 5.3F, 0F, 0F, 0F, 0.25F));
        PartDefinition p_left_arm_hand_thumb = p_left_arm_hand.addOrReplaceChild("thumb", CubeListBuilder.create()
            .texOffs(84, 74).addBox(-0.6F, 0F, -0.6F, 1.2F, 4F, 1.2F), PartPose.offsetAndRotation(-1.4F, 1.5F, -2.6F, -0.3F, 0F, -0.6F));
        PartDefinition p_left_arm_hand_thumb_claw = p_left_arm_hand_thumb.addOrReplaceChild("claw", CubeListBuilder.create()
            .texOffs(92, 74).addBox(-0.45F, 0F, -0.45F, 0.9F, 3F, 0.9F), PartPose.offset(0F, 3.8F, 0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    // ---- animation ------------------------------------------------------------------------------------------------

    @Override
    public void setupAnim(RikaRenderState state) {
        super.setupAnim(state);
        float age = state.ageInTicks;
        float t = state.stateTime;
        float bob = Mth.sin(age * 0.08F);
        float breath = Mth.sin(age * 0.11F);

        // floating body
        this.core.y = CORE_Y + bob * 1.2F;
        this.torso.xRot = 0.15F + breath * 0.03F;
        this.torso.yRot = 0.0F;
        float headScale = state.full ? 1.2F : 1.1F;
        this.head.xScale = headScale;
        this.head.yScale = headScale;
        this.head.zScale = headScale;

        // tail swaying like a trailing ghost
        this.tail1.xRot = 0.25F + Mth.sin(age * 0.07F) * 0.1F;
        this.tail2.xRot = 0.3F + Mth.sin(age * 0.07F - 0.7F) * 0.15F;
        this.tail3.xRot = 0.35F + Mth.sin(age * 0.07F - 1.4F) * 0.22F;
        this.tail1.zRot = Mth.sin(age * 0.05F) * 0.06F;
        this.tail2.zRot = Mth.sin(age * 0.05F - 0.8F) * 0.1F;
        this.tail3.zRot = Mth.sin(age * 0.05F - 1.6F) * 0.16F;

        // head: follows the look direction, creepy idle tilt, jaw from the entity
        float headYaw = Mth.clamp(state.yRot, -60.0F, 60.0F) * Mth.DEG_TO_RAD;
        float headPitch = Mth.clamp(state.xRot, -40.0F, 40.0F) * Mth.DEG_TO_RAD;
        this.head.yRot = headYaw;
        this.head.xRot = headPitch * 0.7F - 0.1F;
        this.head.zRot = Mth.sin(age * 0.045F) * 0.09F;
        this.jaw.xRot = 0.05F + state.jaw * 1.05F;

        float tendrilScale = state.full ? 1.35F : 1.0F;
        for (int i = 0; i < TENDRILS; i++) {
            float phase = age * 0.1F + i * 0.9F;
            this.tendrils[i].xRot = TENDRIL_POSE[i][0] + Mth.sin(phase) * 0.12F;
            this.tendrils[i].zRot = TENDRIL_POSE[i][1] + Mth.cos(phase * 0.8F) * 0.08F;
            this.tendrilTips[i].xRot = -0.35F + Mth.sin(phase - 0.8F) * 0.3F;
            this.tendrils[i].xScale = tendrilScale;
            this.tendrils[i].yScale = tendrilScale;
            this.tendrils[i].zScale = tendrilScale;
        }

        switch (state.attackState) {
            case Rika.GRAB, Rika.THROW, Rika.SMASH -> {
                if (state.attackState == Rika.THROW) {
                    // lean back while lifting the victim overhead, lunge forward on the release
                    this.torso.xRot = t < Rika.THROW_RELEASE ? -0.2F : 0.4F;
                } else {
                    this.torso.xRot = state.attackState == Rika.SMASH && t < Rika.SMASH_HIT - 3 ? -0.15F : 0.25F;
                }
                double[] o = Rika.holdOffset(state.attackState, t);
                boolean holding = state.heldHalfWidth > 0.0F;
                float spread = holding ? state.heldHalfWidth + 2.3F : (state.attackState == Rika.SMASH ? 2.6F : 5.0F);
                float tx = spread;
                float ty = 24.0F - (float) o[1] * 16.0F;
                float tz = -(float) o[0] * 16.0F;
                aim(this.right, -tx, ty, tz);
                aim(this.left, tx, ty, tz);
                float grip = holding || state.attackState == Rika.SMASH ? 1.0F
                    : (state.attackState == Rika.GRAB ? -0.2F + Math.min(1.0F, t / Rika.GRAB_REACH) * 0.6F : 0.3F);
                this.right.curl(grip, age);
                this.left.curl(grip, age);
                if (state.attackState == Rika.SMASH || (state.attackState == Rika.THROW && holding)) {
                    this.head.xRot -= 0.25F; // looks up at her raised hands
                }
            }
            case Rika.ROAR -> {
                float k = Math.min(1.0F, t / Rika.ROAR_BLAST);
                float shake = t >= Rika.ROAR_BLAST && t < Rika.ROAR_END - 3 ? Mth.sin(age * 2.2F) * 0.06F : 0.0F;
                this.torso.xRot = Mth.lerp(k, 0.15F, -0.2F);
                this.head.xRot = Mth.lerp(k, -0.1F, -0.55F) + shake;
                this.head.yRot += shake;
                pose(this.right, Mth.lerp(k, -0.7F, -1.1F), 0.0F, Mth.lerp(k, 0.1F, 1.05F), -0.5F);
                pose(this.left, Mth.lerp(k, -0.7F, -1.1F), 0.0F, Mth.lerp(k, 0.1F, 1.05F), -0.5F);
                this.right.curl(-0.4F * k, age);
                this.left.curl(-0.4F * k, age);
                for (ModelPart tendril : this.tendrils) {
                    tendril.xRot -= 0.35F * k; // hair flies up
                }
            }
            case Rika.SWIPE_R, Rika.SWIPE_L -> {
                Arm swing = state.attackState == Rika.SWIPE_R ? this.right : this.left;
                Arm rest = swing == this.right ? this.left : this.right;
                float k = Mth.clamp((t - 1.0F) / (Rika.SWIPE_HIT + 1.0F - 1.0F), 0.0F, 1.0F);
                k = k * k;
                float s = swing.side;
                // raised and out -> sweeping across the front
                float x = Mth.lerp(k, -2.5F, -1.0F);
                float y = Mth.lerp(k, -0.6F, 0.9F);
                pose(swing, x, y, Mth.lerp(k, 0.5F, 0.0F), Mth.lerp(k, -0.3F, -0.5F));
                swing.curl(-0.5F, age);
                idleArm(rest, age, bob);
                this.torso.yRot = Mth.lerp(k, -s * 0.2F, s * 0.3F);
                this.head.yRot -= this.torso.yRot * 0.5F;
            }
            default -> {
                idleArm(this.right, age, bob);
                idleArm(this.left, age, bob);
            }
        }
    }

    /** Resting pose: the long arms hang forward and a little apart, claws near the ground, slowly swaying. */
    private void idleArm(Arm arm, float age, float bob) {
        float sway = Mth.sin(age * 0.06F + (arm.side > 0 ? 1.3F : 0.0F));
        pose(arm, -0.35F + sway * 0.07F + bob * 0.03F, 0.05F + sway * 0.04F, 0.22F + sway * 0.03F, -0.55F - sway * 0.06F);
        arm.curl(0.35F + sway * 0.1F, age);
    }

    /**
     * Pose an arm by hand: upper xRot / yRot (sign-corrected by side: positive y = inward) / zRot (positive = outward),
     * forearm bend.
     */
    private static void pose(Arm arm, float upperX, float upperYIn, float outward, float foreX) {
        arm.upper.xRot = upperX;
        arm.upper.yRot = arm.side * upperYIn;
        arm.upper.zRot = -arm.side * outward;
        arm.fore.xRot = foreX;
        arm.hand.xRot = 0.0F;
        arm.hand.zRot = 0.0F;
    }

    /**
     * Two-bone IK: aim the arm so that the palm centre ends up at the model-space point (tx, ty, tz); the elbow bends
     * downwards. The target is converted into the torso's frame (the torso only pitches).
     */
    private void aim(Arm arm, float tx, float ty, float tz) {
        // model space -> core -> torso frame (undo torso pitch)
        float cy = ty - this.core.y;
        float cz = tz - this.core.z;
        float a = -this.torso.xRot;
        float ly = cy * Mth.cos(a) - cz * Mth.sin(a);
        float lz = cy * Mth.sin(a) + cz * Mth.cos(a);
        float dx = tx - arm.side * SHOULDER_X;
        float dy = ly - SHOULDER_Y;
        float dz = lz - SHOULDER_Z;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-3F) {
            return;
        }
        float nx = dx / len;
        float ny = dy / len;
        float nz = dz / len;
        float horiz = Mth.sqrt(nx * nx + nz * nz);
        float theta = -(float) Mth.atan2(horiz, ny);
        float phi = horiz < 1.0E-4F ? 0.0F : (float) Mth.atan2(-nx, -nz);
        float d = Mth.clamp(len, Math.abs(UPPER_LEN - LOWER_LEN) + 0.5F, UPPER_LEN + LOWER_LEN - 0.05F);
        float cosA = (UPPER_LEN * UPPER_LEN + d * d - LOWER_LEN * LOWER_LEN) / (2.0F * UPPER_LEN * d);
        float cosC = (UPPER_LEN * UPPER_LEN + LOWER_LEN * LOWER_LEN - d * d) / (2.0F * UPPER_LEN * LOWER_LEN);
        float angA = (float) Math.acos(Mth.clamp(cosA, -1.0F, 1.0F));
        float angC = (float) Math.acos(Mth.clamp(cosC, -1.0F, 1.0F));
        arm.upper.xRot = theta + angA;
        arm.upper.yRot = phi;
        arm.upper.zRot = 0.0F;
        arm.fore.xRot = -((float) Math.PI - angC);
        arm.hand.xRot = 0.0F;
        arm.hand.zRot = 0.0F;
    }
}
