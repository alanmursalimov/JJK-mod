package com.jjkfruits.curse.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.Doorman;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Doorman: a warped front door in its frame, walking on short legs. Arms far too long come over the top and drag their
 * knuckles; something looks through the peephole, and behind the door it grins.
 */
public class DoormanModel extends EntityModel<CurseRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("doorman"), "main");

    private static final int FINGERS = 4;
    private static final int LINKS = 3;

    private final ModelPart rig;
    private final ModelPart torso;
    private final ModelPart door;
    private final ModelPart peep;
    private final ModelPart flap;
    private final ModelPart knocker;
    private final ModelPart grin;
    private final ModelPart[] chain = new ModelPart[LINKS];
    /** Right, left: shoulder, elbow, hand. */
    private final ModelPart[] arms = new ModelPart[2];
    private final ModelPart[] fores = new ModelPart[2];
    private final ModelPart[] hands = new ModelPart[2];
    private final ModelPart[] legs = new ModelPart[2];

    public DoormanModel(ModelPart root) {
        super(root);
        this.rig = root.getChild("rig");
        this.torso = this.rig.getChild("torso");
        this.door = this.torso.getChild("door");
        this.peep = this.door.getChild("eye_peep");
        this.flap = this.door.getChild("brass_flap");
        this.knocker = this.door.getChild("ring_knocker");
        this.grin = this.torso.getChild("grin_teeth");
        ModelPart link = this.door;
        for (int i = 0; i < LINKS; i++) {
            link = link.getChild("chain_" + i);
            this.chain[i] = link;
        }
        for (int i = 0; i < 2; i++) {
            this.arms[i] = this.torso.getChild(i == 0 ? "arm_right" : "arm_left");
            this.fores[i] = this.arms[i].getChild("arm_fore");
            this.hands[i] = this.fores[i].getChild("hand_palm");
            this.legs[i] = this.rig.getChild(i == 0 ? "leg_right" : "leg_left");
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        Skin skin = new Skin(128);
        PartDefinition rig = Skin.joint(mesh.getRoot(), "rig", PartPose.offset(0, 22, 0));
        PartDefinition torso = Skin.joint(rig, "torso", PartPose.offset(0, -10, 0));
        // The frame, pulled out of its wall with some of the wall still on it.
        skin.part(torso, "jamb_left", -1.5F, -35, -2, 3, 35, 5, PartPose.offsetAndRotation(-9, 0, 0, 0, 0, -0.012F));
        skin.part(torso, "jamb_right", -1.5F, -35, -2, 3, 35, 5, PartPose.offsetAndRotation(9, 0, 0, 0, 0, 0.022F));
        skin.part(torso, "lintel_top", -12, -3, -2.5F, 23, 4, 6, PartPose.offsetAndRotation(0.6F, -34, 0, 0, 0, 0.055F));
        skin.part(torso, "brick_lump", -3, -3, -2, 6, 4, 4, PartPose.offsetAndRotation(8, -37, 0.5F, 0.1F, 0.3F, 0.35F));
        skin.part(torso, "brick_lump", -3, -3, -2, 6, 4, 4, PartPose.offsetAndRotation(-9.5F, -2, 2, -0.2F, -0.2F, -0.3F));
        skin.part(torso, "lintel_sill", -10, -1, -3, 20, 2, 6, PartPose.ZERO);
        skin.part(torso, "void_back", -8, -34, 1, 16, 33, 1, PartPose.ZERO);
        skin.part(torso, "grin_teeth", -5, -3, 0, 10, 6, 0, PartPose.offsetAndRotation(0.5F, -21, 0.9F, 0, 0, -0.08F));
        skin.part(torso, "grin_eyes", -5, -1.5F, 0, 10, 3, 0, PartPose.offsetAndRotation(0, -28, 0.9F, 0, 0, 0.1F));

        // The door, hinged on the left jamb, in three boards that no longer line up.
        PartDefinition door = Skin.joint(torso, "door", PartPose.offset(-7.6F, 0, -1.5F));
        skin.part(door, "wood_low", 0, -12, -1, 15, 11, 2, PartPose.ZERO);
        skin.part(door, "wood_mid", 0, -11, -1, 15, 11, 2, PartPose.offsetAndRotation(0.3F, -12, 0.15F, 0, 0.02F, 0.018F));
        skin.part(door, "wood_top", 0, -11, -1, 15, 11, 2, PartPose.offsetAndRotation(-0.1F, -22.6F, -0.25F, -0.035F, -0.02F, -0.028F));
        skin.part(door, "brass_ring", -2, -2, -0.5F, 4, 4, 1, PartPose.offset(7.5F, -28, -1.7F));
        skin.part(door, "eye_peep", -1, -1, -0.5F, 2, 2, 1, PartPose.offset(7.5F, -28, -2.3F));
        skin.part(door, "brass_plate", -1, -3, -0.5F, 2, 6, 1, PartPose.offset(12.4F, -16.5F, -1.2F));
        skin.part(door, "brass_knob", -1.5F, -1.5F, -2, 3, 3, 2, PartPose.offset(12.4F, -17.5F, -1.4F));
        skin.part(door, "slot_mouth", -4.5F, -1.5F, -0.5F, 9, 3, 1, PartPose.offsetAndRotation(6.8F, -13.8F, -1.05F, 0, 0, -0.03F));
        skin.part(door, "brass_flap", -4, 0, -0.5F, 8, 2, 1, PartPose.offset(6.8F, -15.2F, -1.8F));
        skin.part(door, "number_plate", -3, -2, -0.5F, 6, 4, 1, PartPose.offsetAndRotation(7, -21.5F, -1.5F, 0, 0, 0.28F));
        skin.part(door, "ring_knocker", -2, 0, -0.5F, 4, 5, 1, PartPose.offset(3, -25, -2));
        PartDefinition link = door;
        for (int i = 0; i < LINKS; i++) {
            link = skin.part(link, "chain_" + i, -0.5F, 0, -0.5F, 1, 3, 1,
                i == 0 ? PartPose.offsetAndRotation(13.5F, -23, -1.8F, 0, 0, 0.6F) : PartPose.offsetAndRotation(0, 2.7F, 0, 0, Mth.HALF_PI, -0.25F));
        }

        for (int side = -1; side <= 1; side += 2) {
            String n = side < 0 ? "right" : "left";
            // Up and over like a spider's leg, then all the way down.
            PartDefinition arm = skin.part(torso, "arm_" + n, -1.5F, -1, -1.5F, 3, 16, 3,
                PartPose.offsetAndRotation(side * 10.5F, -27 - side, 1, -0.1F, 0, side * -2.05F));
            skin.part(arm, "arm_elbow", -2, -2, -2, 4, 4, 4, PartPose.offset(0, 15, 0));
            PartDefinition fore = skin.part(arm, "arm_fore", -1, 0, -1, 2, 23, 2, PartPose.offsetAndRotation(0, 15, 0, -0.18F, 0, side * 1.93F));
            PartDefinition palm = skin.part(fore, "hand_palm", -2.5F, 0, -1.5F, 5, 4, 3, PartPose.offsetAndRotation(0, 22.5F, 0, -0.15F, 0, side * 0.08F));
            for (int k = 0; k < FINGERS; k++) {
                float x = (k - 1.5F) * 1.4F;
                PartDefinition finger = skin.part(palm, "hand_finger" + k, -0.5F, 0, -0.5F, 1, 6 + (k % 3 == 1 ? 1 : 0), 1,
                    PartPose.offsetAndRotation(x, 3.6F, -0.6F, -0.3F, 0, x * -0.16F));
                skin.part(finger, "nail_tip", -0.5F, 0, -0.5F, 1, 4, 1, PartPose.offsetAndRotation(0, 5.8F + (k % 3 == 1 ? 1 : 0), 0, -0.55F, 0, 0));
            }
            PartDefinition leg = skin.part(rig, "leg_" + n, -1, 0, -1, 2, 7, 2, PartPose.offsetAndRotation(side * 5.5F, -10, 0.5F, -0.35F, 0, side * -0.14F));
            PartDefinition shin = skin.part(leg, "leg_shin", -1, 0, -1, 2, 5, 2, PartPose.offsetAndRotation(0, 6.5F, 0, 0.7F, 0, 0));
            skin.part(shin, "shoe_foot", -2, 0, -5, 4, 2, 7, PartPose.offsetAndRotation(0, 3.6F, 0, -0.35F, side * -0.2F, 0));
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
        float knock = s.in(Doorman.KNOCK);
        float emerge = s.in(Doorman.EMERGE);
        float lash = s.in(Doorman.LASH);
        float slam = s.in(Doorman.SLAM);

        // The door breathes on its hinge; a finger taps.
        float ajar = 0.14F * Math.max(0.0F, Mth.sin(t * 0.045F)) + (s.hasRedOverlay ? 0.45F : 0.0F);
        this.torso.zRot += Mth.sin(t * 0.05F) * 0.025F;
        for (int i = 0; i < 2; i++) {
            this.arms[i].zRot += (i == 0 ? 1.0F : -1.0F) * 0.05F * Mth.sin(t * 0.06F + i);
            for (int k = 0; k < FINGERS; k++) {
                float tap = Math.max(0.0F, Mth.sin(t * 0.35F - k * 0.9F + i * 2)) * Math.max(0.0F, Mth.sin(t * 0.06F + i * 3));
                this.hands[i].getChild("hand_finger" + k).xRot -= 0.45F * tap;
            }
        }
        float blink = t % 83.0F < 4.0F ? 0.15F : 1.0F;
        this.peep.yScale = blink;

        // It walks on its knuckles: each long arm swings forward like a crutch.
        for (int i = 0; i < 2; i++) {
            float phase = walk + i * Mth.PI;
            this.arms[i].xRot += -Mth.cos(phase) * 0.45F * speed;
            this.arms[i].zRot += (i == 0 ? 1.0F : -1.0F) * Math.max(0.0F, Mth.sin(phase)) * 0.28F * speed;
            this.fores[i].xRot -= Math.max(0.0F, Mth.sin(phase)) * 0.4F * speed;
            this.legs[i].xRot += Mth.cos(phase) * 0.6F * speed;
            this.legs[i].getChild("leg_shin").xRot += Math.max(0.0F, Mth.sin(phase)) * 0.6F * speed;
        }
        this.torso.zRot += Mth.sin(walk) * 0.11F * speed;
        this.torso.yRot += Mth.cos(walk) * 0.14F * speed;
        this.torso.y -= Math.abs(Mth.sin(walk)) * 2.0F * speed;

        float swing = 0.0F;
        for (int i = 0; i < 2; i++) {
            this.chain[i].zRot += Mth.sin(t * 0.08F + i) * 0.08F + Mth.sin(walk - i) * 0.2F * speed;
        }
        float rattle = 0.0F;
        if (knock >= 0) {
            // Its own fist, three times, on its own door.
            float raise = Anim.hold(knock, 0, 2, 23, 27);
            float hit = Anim.hold(knock, 0.5F, 2, 3, 6) + Anim.hold(knock, 8, 11, 12, 15) + Anim.hold(knock, 17, 20, 21, 24);
            this.arms[1].zRot += 0.55F * raise;
            this.arms[1].xRot += -0.75F * raise - 0.2F * hit;
            this.fores[1].zRot += 0.5F * raise + 0.45F * hit;
            this.fores[1].xRot += -0.5F * raise + 0.55F * hit;
            rattle = Anim.hold(knock, 2, 2.5F, 3, 6) + Anim.hold(knock, 11, 11.5F, 12, 15) + Anim.hold(knock, 20, 20.5F, 21, 24);
            this.knocker.xRot -= 1.3F * rattle;
            // Then it folds away into the floor.
            float sink = Anim.ramp(knock, 25, Doorman.KNOCK_WINDUP);
            this.rig.zScale = 1.0F - 0.95F * sink;
            this.rig.xScale = 1.0F - 0.75F * sink;
            this.rig.yScale = knock >= Doorman.KNOCK_WINDUP ? 0.001F : 1.0F - 0.92F * sink;
        }
        if (emerge >= 0) {
            float rise = Anim.ramp(emerge, 0, 7);
            float open = Anim.hold(emerge, 3, Doorman.EMERGE_WINDUP - 3, Doorman.EMERGE_WINDUP + 4, 24);
            float back = Anim.hold(emerge, 2, Doorman.EMERGE_WINDUP - 3, Doorman.EMERGE_WINDUP - 1, Doorman.EMERGE_WINDUP);
            float rake = Anim.hold(emerge, Doorman.EMERGE_WINDUP - 1, Doorman.EMERGE_WINDUP + 2, Doorman.EMERGE_WINDUP + 6, 30);
            this.rig.yScale = 0.1F + 0.9F * rise + 0.12F * Anim.wobble(emerge, 7, 0.9F, 0.2F);
            this.rig.xScale = 0.25F + 0.75F * rise;
            this.rig.zScale = 0.05F + 0.95F * rise;
            ajar += 1.7F * open;
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].xRot += 0.5F * back - 1.2F * rake;
                this.arms[i].zRot += dir * (0.25F * back - 0.55F * rake);
                this.fores[i].zRot += dir * (-0.3F * back + 0.45F * rake);
            }
            this.torso.xRot += -0.2F * back + 0.35F * rake;
        }
        if (lash >= 0) {
            float wind = Anim.hold(lash, 0, Doorman.LASH_WINDUP - 4, Doorman.LASH_WINDUP - 1, Doorman.LASH_WINDUP);
            float whip = Anim.hold(lash, Doorman.LASH_WINDUP - 1, Doorman.LASH_WINDUP + 1, Doorman.LASH_WINDUP + 7, 36);
            // Back and up, then straight out, longer than any arm should be.
            this.torso.yRot += -0.55F * wind + 0.65F * whip;
            this.torso.xRot += -0.15F * wind + 0.25F * whip;
            this.arms[0].xRot += 1.1F * wind - 1.55F * whip;
            this.arms[0].zRot += -0.1F * wind - 0.4F * whip;
            this.fores[0].zRot += -0.4F * wind + 1.6F * whip;
            this.fores[0].yScale = 1.0F + 0.75F * whip;
            this.fores[0].xRot += -0.4F * whip - 0.2F * Anim.wobble(lash, Doorman.LASH_WINDUP + 2, 0.9F, 0.18F);
            for (int k = 0; k < FINGERS; k++) {
                this.hands[0].getChild("hand_finger" + k).zRot += (k - 1.5F) * -0.3F * (wind + whip);
            }
        }
        if (slam >= 0) {
            float open = Anim.hold(slam, 0, Doorman.SLAM_WINDUP - 3, Doorman.SLAM_WINDUP - 1, Doorman.SLAM_WINDUP);
            float shut = Anim.hold(slam, Doorman.SLAM_WINDUP - 1, Doorman.SLAM_WINDUP + 1, Doorman.SLAM_WINDUP + 4, 26);
            ajar += 2.0F * open;
            this.torso.xRot += -0.22F * open + 0.42F * shut - 0.15F * Anim.wobble(slam, Doorman.SLAM_WINDUP + 4, 0.8F, 0.2F);
            this.torso.z += 2.0F * open - 4.0F * shut;
            rattle = Anim.hold(slam, Doorman.SLAM_WINDUP, Doorman.SLAM_WINDUP + 0.5F, Doorman.SLAM_WINDUP + 2, Doorman.SLAM_WINDUP + 8);
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].zRot += dir * (0.35F * open - 0.3F * shut);
                this.arms[i].xRot -= 0.5F * shut;
            }
        }
        this.door.yRot += ajar + Mth.sin(t * 3.3F) * 0.06F * rattle;
        this.flap.xRot -= 0.5F * Math.max(0.0F, Mth.sin(t * 0.21F)) * Math.max(0.0F, Mth.sin(t * 0.033F)) + 1.0F * rattle;
        swing = ajar + rattle;
        this.grin.yScale = 0.7F + 0.3F * Math.min(1.0F, swing);

        float lean = Anim.dodge(s);
        this.torso.zRot += 0.25F * lean;
        this.torso.x += 2.0F * lean;

        if (dead > 0) {
            // The door comes off its hinges and the arms let go; it lands flat.
            float loose = Anim.ramp(dead, 0.0F, 0.35F);
            float fall = Anim.ramp(dead, 0.25F, 0.85F);
            this.door.yRot += 0.6F * loose;
            this.door.z -= 4.0F * loose;
            this.door.xRot += 1.5F * fall * fall;
            this.door.y -= 1.5F * fall;
            float topple = Anim.ramp(dead, 0.4F, 1.0F);
            this.torso.xRot += -1.35F * topple * topple;
            this.torso.y += 7.0F * fall;
            this.door.xRot += 1.35F * topple * topple; // it does not follow the frame
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].zRot += dir * -1.0F * fall;
                this.arms[i].xRot += 0.3F * fall;
                this.fores[i].zRot += dir * -0.5F * fall;
                this.legs[i].xRot -= 1.3F * fall;
                this.legs[i].getChild("leg_shin").xRot += 0.9F * fall;
                this.legs[i].y += 5.0F * fall;
            }
        }
    }

    /** The eye at the peephole; the grin shows when the door opens. */
    public static double glow(CurseRenderState s) {
        float knock = s.in(Doorman.KNOCK);
        double g = 0.7 + 0.1 * Mth.sin((s.ageInTicks + s.seed) * 0.11F);
        return knock >= 0 ? g + 0.3 * Anim.hold(knock, 0, 4, 28, 32) : g;
    }
}
