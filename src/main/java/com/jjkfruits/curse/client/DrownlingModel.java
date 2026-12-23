package com.jjkfruits.curse.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.Drownling;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Drownling: swollen with water, a small head sunk between the shoulders with two unequal pale eyes and a jaw that never
 * closes. Someone's swim ring is stuck around its middle; a chain drags a weight behind one arm.
 */
public class DrownlingModel extends EntityModel<CurseRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("drownling"), "main");

    private static final int HAIRS = 5;
    private static final int LINKS = 4;

    private final ModelPart rig;
    private final ModelPart hips;
    private final ModelPart belly;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart ring;
    private final ModelPart[] hair;
    private final ModelPart[] chain = new ModelPart[LINKS];
    private final ModelPart[] arms = new ModelPart[2];
    private final ModelPart[] fores = new ModelPart[2];
    private final ModelPart[] hands = new ModelPart[2];
    private final ModelPart[] legs = new ModelPart[2];

    public DrownlingModel(ModelPart root) {
        super(root);
        this.rig = root.getChild("rig");
        this.hips = this.rig.getChild("hips");
        this.belly = this.hips.getChild("skin_belly");
        this.chest = this.hips.getChild("skin_chest");
        this.head = this.chest.getChild("head_skull");
        this.jaw = this.head.getChild("jaw_lower");
        this.ring = this.hips.getChild("ring");
        this.hair = Skin.all(this.head, "hair", HAIRS);
        for (int i = 0; i < 2; i++) {
            this.arms[i] = this.chest.getChild(i == 0 ? "arm_right" : "arm_left");
            this.fores[i] = this.arms[i].getChild("arm_fore");
            this.hands[i] = this.fores[i].getChild("hand_palm");
            this.legs[i] = this.rig.getChild(i == 0 ? "leg_right" : "leg_left");
        }
        ModelPart link = this.fores[1];
        for (int i = 0; i < LINKS; i++) {
            link = link.getChild("chain_" + i);
            this.chain[i] = link;
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        Skin skin = new Skin(128);
        PartDefinition rig = Skin.joint(mesh.getRoot(), "rig", PartPose.offset(0, 24, 0));
        PartDefinition hips = Skin.joint(rig, "hips", PartPose.offset(0, -8, 0));
        PartDefinition belly = skin.part(hips, "skin_belly", -7, -11, -6, 14, 12, 12, PartPose.ZERO);
        skin.part(belly, "skin_gut", -5.5F, -4, -2, 11, 8, 3, PartPose.offsetAndRotation(0.4F, -4.5F, -5, 0.06F, 0, 0.05F));
        skin.part(belly, "skin_flank", -2, -4, -4, 3, 8, 8, PartPose.offsetAndRotation(7.2F, -4.5F, 0.5F, 0, 0, -0.14F));

        // The ring sits crooked and pinches the belly.
        PartDefinition ring = Skin.joint(hips, "ring", PartPose.offsetAndRotation(0, -3.5F, 0, -0.14F, 0, 0.12F));
        skin.part(ring, "float_front", -9, -1.5F, -8.5F, 18, 3, 3, PartPose.ZERO);
        skin.part(ring, "float_back", -9, -1.5F, 5.5F, 18, 3, 3, PartPose.ZERO);
        skin.part(ring, "float_side", -9, -1.5F, -5.5F, 3, 3, 11, PartPose.ZERO);
        skin.part(ring, "float_side", 6, -1.5F, -5.5F, 3, 3, 11, PartPose.ZERO);
        skin.part(ring, "float_valve", -0.5F, -2, -0.5F, 1, 2, 1, PartPose.offsetAndRotation(5, -1.2F, -7, 0.3F, 0, 0.3F));

        PartDefinition chest = skin.part(hips, "skin_chest", -6.5F, -7, -4.5F, 13, 7, 9, PartPose.offsetAndRotation(0, -10, 0.5F, 0.32F, 0, -0.04F));
        skin.part(chest, "skin_hump", -5, -3, -3, 9, 4, 6, PartPose.offsetAndRotation(-1, -6, 2, -0.25F, 0, -0.14F));
        float[][] shells = {{4.5F, -7.4F, 0, 3}, {2.8F, -7.2F, 2.8F, 2}, {5.8F, -6.8F, -2.2F, 2}, {-6.6F, -4, 2.5F, 2}};
        for (int i = 0; i < shells.length; i++) {
            float[] b = shells[i];
            int w = (int) b[3];
            skin.part(chest, "shell_" + i, -w / 2.0F, -w / 2.0F, -w / 2.0F, w, w, w, PartPose.offsetAndRotation(b[0], b[1], b[2], 0.4F * i, 0.7F * i, 0.3F));
        }

        PartDefinition head = skin.part(chest, "head_skull", -4, -6, -6, 8, 6, 7, PartPose.offsetAndRotation(0.8F, -5.5F, -2.5F, -0.2F, 0.06F, 0.14F));
        skin.part(head, "head_brow", -4.5F, -1, -1, 9, 2, 3, PartPose.offsetAndRotation(0, -5, -5.6F, 0.18F, 0, -0.05F));
        skin.part(head, "eye_big", -1.5F, -1.5F, -1, 3, 3, 2, PartPose.offset(-2, -2.6F, -5.8F));
        skin.part(head, "eye_small", -1, -1, -0.5F, 2, 2, 1, PartPose.offset(2.2F, -3, -6.1F));
        PartDefinition jaw = skin.part(head, "jaw_lower", -3.5F, 0, -5.5F, 7, 2, 6, PartPose.offsetAndRotation(0, -0.2F, -0.3F, 0.35F, 0, 0.06F));
        for (int i = 0; i < 5; i++) {
            skin.part(jaw, "tooth_" + i, -0.5F, -2 + i % 2, -0.5F, 1, 2, 1, PartPose.offsetAndRotation(-2.8F + i * 1.4F, 0.1F, -5.2F, 0, 0, (i - 2) * 0.1F));
        }
        float[][] locks = {{-4.6F, -5.5F, -3.5F, 0.35F}, {-4.4F, -6, -1, Mth.HALF_PI}, {4.5F, -6, -2.5F, -1.1F}, {-1.5F, -6, 1.2F, 0}, {2.5F, -6, 1.3F, -0.3F}};
        for (int i = 0; i < HAIRS; i++) {
            float[] h = locks[i];
            skin.part(head, "hair_" + i, -2, 0, 0, 4, 10 + i % 3 * 2, 0, PartPose.offsetAndRotation(h[0], h[1], h[2], 0.06F, h[3], 0));
        }

        for (int side = -1; side <= 1; side += 2) {
            String n = side < 0 ? "right" : "left";
            PartDefinition arm = skin.part(chest, "arm_" + n, -1.5F, -1, -1.5F, 3, 9, 3,
                PartPose.offsetAndRotation(side * 7.6F, -5, -0.5F, -0.42F, 0, side * -0.22F));
            PartDefinition fore = skin.part(arm, "arm_fore", -2, 0, -2, 4, 8, 4, PartPose.offsetAndRotation(0, 7.6F, 0, -0.55F, 0, side * 0.1F));
            PartDefinition palm = skin.part(fore, "hand_palm", -2.5F, 0, -1.5F, 5, 3, 3, PartPose.offsetAndRotation(0, 7.6F, 0, 0.3F, 0, 0));
            for (int k = 0; k < 3; k++) {
                skin.part(palm, "hand_finger" + k, -0.5F, 0, -0.5F, 1, 4 + k % 2, 1,
                    PartPose.offsetAndRotation((k - 1) * 2.0F, 2.6F, -0.6F, -0.2F, 0, (k - 1) * -0.28F));
            }
            skin.part(palm, "web_skin", -3.5F, 0, 0, 7, 4, 0, PartPose.offsetAndRotation(0, 2.6F, -0.6F, -0.2F, 0, 0));
            if (side > 0) {
                PartDefinition link = fore;
                for (int i = 0; i < LINKS; i++) {
                    link = skin.part(link, "chain_" + i, -1, 0, -0.5F, 2, 3, 1,
                        i == 0 ? PartPose.offsetAndRotation(1.6F, 6, 0.5F, 1.9F, 0, -0.2F) : PartPose.offsetAndRotation(0, 2.4F, 0, 0.18F, Mth.HALF_PI, 0));
                }
                skin.part(link, "weight_iron", -2.5F, 0, -2.5F, 5, 4, 5, PartPose.offset(0, 2.4F, 0));
            }
            PartDefinition leg = skin.part(rig, "leg_" + n, -2.5F, 0, -2.5F, 5, 7, 5, PartPose.offsetAndRotation(side * 4.2F, -8.4F, 1, 0, side * -0.2F, 0));
            PartDefinition foot = skin.part(leg, "leg_foot", -2.5F, 0, -5, 5, 2, 7, PartPose.offset(0, 6.4F, 0));
            skin.part(foot, "web_toes", -4, 0, -4, 8, 0, 4, PartPose.offset(0, 1.8F, -4));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(CurseRenderState s) {
        super.setupAnim(s);
        float t = s.ageInTicks + s.seed;
        float walk = s.walkAnimationPos * 0.6F;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.6F);
        float dead = s.dying();
        float pull = s.in(Drownling.PULL);
        float splash = s.in(Drownling.SPLASH);

        // Breathing water: slow, and the jaw works.
        float breath = Mth.sin(t * 0.07F);
        this.belly.xScale = 1.0F + 0.03F * breath;
        this.belly.zScale = 1.0F + 0.045F * breath;
        this.jaw.xRot += 0.14F * Mth.sin(t * 0.11F) + (s.hasRedOverlay ? 0.4F : 0.0F);
        this.head.zRot += Mth.sin(t * 0.045F) * 0.1F;
        this.head.yRot += Mth.clamp(s.yRot, -50.0F, 50.0F) * Mth.DEG_TO_RAD * 0.7F;
        this.head.xRot += Mth.clamp(s.xRot, -30.0F, 40.0F) * Mth.DEG_TO_RAD * 0.5F;

        // A heavy waddle with the arms swinging late; in water it lies into the stroke.
        float wet = s.isInWater ? 1.0F : 0.0F;
        for (int i = 0; i < 2; i++) {
            float dir = i == 0 ? 1.0F : -1.0F;
            float phase = walk + i * Mth.PI;
            this.legs[i].xRot += Mth.cos(phase) * 0.6F * speed;
            this.legs[i].y -= Math.max(0.0F, Mth.sin(phase)) * 1.6F * speed;
            this.arms[i].xRot += -Mth.cos(phase - 0.7F) * 0.35F * speed + Mth.sin(t * 0.06F + i * 2) * 0.06F;
            this.arms[i].zRot += dir * 0.05F * breath;
            this.fores[i].xRot += -Math.max(0.0F, Mth.cos(phase - 1.3F)) * 0.3F * speed;
            this.arms[i].xRot -= wet * (1.0F + 0.7F * Mth.sin(t * 0.3F + i * Mth.PI));
        }
        this.hips.zRot += Mth.sin(walk) * 0.13F * speed;
        this.hips.y -= Math.abs(Mth.cos(walk)) * 1.3F * speed;
        this.hips.xRot += 0.25F * wet * speed;
        this.ring.zRot += Mth.sin(walk - 1.0F) * 0.1F * speed + Mth.sin(t * 0.05F) * 0.02F;
        this.ring.y += Mth.cos(walk * 2 - 1.0F) * 0.7F * speed;

        if (pull >= 0) {
            float reach = Anim.hold(pull, 0, Drownling.PULL_WINDUP - 6, Drownling.PULL_WINDUP - 2, Drownling.PULL_WINDUP + 2);
            float yank = Anim.hold(pull, Drownling.PULL_WINDUP - 2, Drownling.PULL_WINDUP + 2, Drownling.PULL_WINDUP + 8, 42);
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].xRot += -1.85F * reach + 0.5F * yank;
                this.arms[i].zRot += dir * (0.35F * reach + 0.45F * yank);
                this.fores[i].xRot += 0.45F * reach - 1.5F * yank;
                this.hands[i].xRot += -0.6F * reach + 0.8F * yank;
                for (int k = 0; k < 3; k++) {
                    this.hands[i].getChild("hand_finger" + k).zRot += (k - 1) * -0.4F * reach;
                }
            }
            this.hips.xRot += 0.2F * reach - 0.35F * yank + 0.1F * Anim.wobble(pull, Drownling.PULL_WINDUP + 8, 0.6F, 0.15F);
            this.head.xRot += -0.35F * reach + 0.25F * yank;
            this.jaw.xRot += 0.75F * reach;
            float tremble = Anim.hold(pull, 10, Drownling.PULL_WINDUP - 3, Drownling.PULL_WINDUP - 2, Drownling.PULL_WINDUP);
            this.hips.x += Mth.sin(t * 2.9F) * 0.4F * tremble;
            this.belly.xScale += 0.12F * tremble;
        }
        if (splash >= 0) {
            float crouch = Anim.hold(splash, 0, Drownling.SPLASH_WINDUP - 4, Drownling.SPLASH_WINDUP - 2, Drownling.SPLASH_WINDUP + 1);
            float air = Anim.hold(splash, Drownling.SPLASH_WINDUP - 1, Drownling.SPLASH_WINDUP + 3, Drownling.SPLASH_WINDUP + 9, Drownling.SPLASH_WINDUP + 12);
            float land = Anim.hold(splash, Drownling.SPLASH_WINDUP + 11, Drownling.SPLASH_WINDUP + 13, Drownling.SPLASH_WINDUP + 16, 39);
            this.hips.y += 3.0F * crouch + 2.5F * land;
            this.hips.xRot += -0.2F * crouch - 0.25F * air + 0.35F * land;
            this.belly.xScale += 0.08F * crouch + 0.25F * land + 0.08F * Anim.wobble(splash, Drownling.SPLASH_WINDUP + 16, 1.2F, 0.2F);
            this.belly.yScale -= 0.12F * crouch - 0.1F * air + 0.22F * land;
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].xRot += 0.6F * crouch - 2.3F * air - 0.3F * land;
                this.arms[i].zRot += dir * (0.3F * air + 1.0F * land);
                this.legs[i].xRot += -0.6F * air;
                this.legs[i].zRot += dir * 0.25F * crouch;
            }
            this.ring.y -= 3.0F * air - 2.0F * land;
            this.jaw.xRot += 0.5F * air;
        }

        for (int i = 0; i < HAIRS; i++) {
            this.hair[i].xRot += Mth.sin(t * 0.08F + i * 1.4F) * 0.07F + 0.18F * speed + 0.1F * Mth.sin(walk * 2 + i) * speed - this.head.xRot * 0.5F;
        }
        // The weight stays behind and drags.
        for (int i = 0; i < LINKS; i++) {
            this.chain[i].xRot += Mth.sin(t * 0.07F - i * 0.7F) * 0.06F + Mth.sin(walk - i * 0.8F) * 0.22F * speed;
        }

        float lean = Anim.dodge(s);
        this.rig.zRot += 0.22F * lean;
        this.hips.zRot += 0.2F * lean;

        if (dead > 0) {
            // It goes flat like a burst water skin.
            float drain = Anim.ramp(dead, 0.15F, 1.0F);
            float slump = Anim.ramp(dead, 0.0F, 0.6F);
            this.hips.y += 3.0F * drain;
            this.belly.yScale -= 0.55F * drain;
            this.belly.xScale += 0.3F * drain;
            this.chest.y += 4.0F * drain;
            this.chest.xRot += 0.75F * slump;
            this.head.xRot += 0.5F * slump;
            this.jaw.xRot += 0.8F * slump;
            this.ring.y += 2.0F * drain;
            this.ring.zRot += 0.2F * drain;
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].zRot += dir * 1.35F * slump;
                this.arms[i].xRot -= 0.6F * slump;
                this.legs[i].zRot += dir * 1.0F * drain;
                this.legs[i].y += 3.0F * drain;
            }
        }
    }

    /** Only the eyes, wide when it takes hold of you. */
    public static double glow(CurseRenderState s) {
        float pull = s.in(Drownling.PULL);
        return 0.65 + 0.1 * Mth.sin((s.ageInTicks + s.seed) * 0.09F) + (pull >= 0 ? 0.35 * Anim.hold(pull, 0, 20, 32, 42) : 0.0);
    }
}
