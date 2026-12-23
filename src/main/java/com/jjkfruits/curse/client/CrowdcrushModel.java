package com.jjkfruits.curse.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.Crowdcrush;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Crowdcrush: a rush hour pressed into one ball. Coats, pale faces, arms still reaching for a strap, a briefcase, an
 * umbrella, a phone that is still lit, and six pairs of legs that never walk in step.
 */
public class CrowdcrushModel extends EntityModel<CurseRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("crowdcrush"), "main");

    private static final int LUMPS = 6;
    private static final int FACES = 6;
    private static final int ARMS = 7;
    private static final int LEGS = 6;

    /** x, y, z of each face, then its turn. */
    private static final float[][] HEADS = {
        {-4.5F, -4, -9.5F, 0.05F, 0.22F, -0.2F},
        {5.5F, 2.5F, -9, -0.15F, -0.35F, 0.3F},
        {3, -10, -6.5F, -0.55F, -0.2F, -0.1F},
        {-10.5F, 3, -3, 0, 1.15F, 0.45F},
        {11, -5, 0, -0.1F, -1.45F, -0.35F},
        {-2, -3, 10, 0.1F, 3.05F, 0.2F},
    };
    /** Shoulder x, y, z, then rest rotation. */
    private static final float[][] SHOULDERS = {
        {-9, -3, -3, -0.9F, 0, 0.9F},
        {9, 1, -4, -1.25F, 0, -0.6F},
        {-7, -9, 0, -2.6F, 0, 0.55F},
        {8, -8, 1, -2.2F, 0, -0.95F},
        {-9, 4, 3, -0.3F, 0, 0.75F},
        {9, 3, 4, 0.55F, 0, -1.1F},
        {0, -9, 5, -3.6F, 0, -0.15F},
    };

    private final ModelPart rig;
    private final ModelPart ball;
    private final ModelPart under;
    private final ModelPart[] lumps;
    private final ModelPart[] faces;
    private final ModelPart[] arms;
    private final ModelPart[] legs;
    private final ModelPart tie;

    public CrowdcrushModel(ModelPart root) {
        super(root);
        this.rig = root.getChild("rig");
        this.ball = this.rig.getChild("ball");
        this.under = this.rig.getChild("under");
        this.lumps = Skin.all(this.ball, "coat", LUMPS);
        this.faces = Skin.all(this.ball, "head", FACES);
        this.arms = Skin.all(this.ball, "sleeve", ARMS);
        this.legs = Skin.all(this.under, "trouser", LEGS);
        this.tie = this.ball.getChild("tie_silk");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        Skin skin = new Skin(128);
        PartDefinition rig = Skin.joint(mesh.getRoot(), "rig", PartPose.offset(0, 24, 0));
        PartDefinition ball = Skin.joint(rig, "ball", PartPose.offset(0, -19, 0));
        skin.part(ball, "core_mass", -8, -8, -8, 16, 16, 16, PartPose.rotation(0.12F, 0.2F, -0.1F));
        float[][] lumps = {
            {-6.5F, -3, 0.5F, 0.2F, 0.4F, 0.5F}, {6.5F, 3, -1, -0.3F, -0.2F, -0.4F}, {0, -7, 1, 0.4F, -0.5F, 0.15F},
            {1, 5.5F, 0, -0.15F, 0.6F, -0.1F}, {6, -4.5F, 3, 0.5F, 0.8F, 0.35F}, {-3, 1, 7, -0.4F, -0.3F, 0.7F},
        };
        for (int i = 0; i < LUMPS; i++) {
            float[] l = lumps[i];
            skin.part(ball, "coat_" + i, -5.5F, -4.5F, -4.5F, 11, 9, 9, PartPose.offsetAndRotation(l[0], l[1], l[2], l[3], l[4], l[5]));
        }
        for (int i = 0; i < FACES; i++) {
            float[] f = HEADS[i];
            PartDefinition head = skin.part(ball, "head_" + i, -3.5F, -4, -1, 7, 7, 3, PartPose.offsetAndRotation(f[0], f[1], f[2], f[3], f[4], f[5]));
            skin.part(head, "hair_cap", -4, -1.5F, -1.5F, 8, 2, 4, PartPose.offsetAndRotation(0, -3.6F, 0.2F, 0, 0, (i % 3 - 1) * 0.12F));
            // Every other mouth is still shouting.
            if (i % 2 == 0) {
                skin.part(head, "chin_jaw", -2.5F, 0, -1.2F, 5, 3, 2, PartPose.offsetAndRotation(0, 2.4F, 0, 0.2F, 0, 0));
            }
        }
        for (int i = 0; i < ARMS; i++) {
            float[] a = SHOULDERS[i];
            PartDefinition arm = skin.part(ball, "sleeve_" + i, -1.5F, 0, -1.5F, 3, 9, 3, PartPose.offsetAndRotation(a[0], a[1], a[2], a[3], a[4], a[5]));
            PartDefinition fore = skin.part(arm, "cuff_fore", -1, 0, -1, 2, 7, 2, PartPose.offsetAndRotation(0, 8.5F, 0, -0.7F, 0, (i % 2 == 0 ? 0.3F : -0.3F)));
            PartDefinition palm = skin.part(fore, "hand_palm", -1.5F, 0, -1, 3, 3, 2, PartPose.offset(0, 6.6F, 0));
            for (int k = 0; k < 3; k++) {
                skin.part(palm, "hand_finger" + k, -0.5F, 0, -0.5F, 1, 3, 1, PartPose.offsetAndRotation(k - 1, 2.7F, 0, -0.35F, 0, (k - 1) * -0.3F));
            }
            // What they were holding when it happened.
            if (i == 0) {
                PartDefinition bag = skin.part(palm, "leather_case", -4, 0, -1.5F, 8, 6, 3, PartPose.offset(0, 2.6F, -0.5F));
                skin.part(bag, "steel_clasp", -1, -1, -0.5F, 2, 2, 1, PartPose.offset(0, 0.6F, -1.6F));
            } else if (i == 1) {
                skin.part(palm, "phone_slab", -2, -1, -0.5F, 4, 7, 1, PartPose.offsetAndRotation(0, 2.2F, -1.2F, 0.7F, 0.2F, 0));
            } else if (i == 3) {
                PartDefinition stick = skin.part(palm, "steel_stick", -0.5F, -4, -0.5F, 1, 16, 1, PartPose.offsetAndRotation(0, 2, 0, 0.3F, 0, 0.1F));
                skin.part(stick, "canopy_folds", -2.5F, 0, -2.5F, 5, 8, 5, PartPose.offset(0, 3.5F, 0));
            } else if (i == 2) {
                PartDefinition strap = skin.part(palm, "leather_strap", -0.5F, 0, -0.5F, 1, 5, 1, PartPose.offset(0, 2, 0));
                skin.part(strap, "loop_ring", -3, 0, -0.5F, 6, 6, 1, PartPose.offset(0, 4.6F, 0));
            }
        }
        skin.part(ball, "tie_silk", -1.5F, 0, 0, 3, 11, 0, PartPose.offsetAndRotation(1, -0.5F, -10.4F, -0.1F, 0, 0.18F));
        PartDefinition brim = skin.part(ball, "felt_brim", -5, -1, -5, 10, 1, 10, PartPose.offsetAndRotation(-4, -12, -2, -0.15F, 0.2F, -0.45F));
        skin.part(brim, "felt_crown", -3, -4, -3, 6, 3, 6, PartPose.ZERO);
        // Two who went in head first.
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? -1 : 1;
            PartDefinition leg = skin.part(ball, "trouser_up" + i, -2, -9, -2, 4, 9, 4,
                PartPose.offsetAndRotation(3 + i * 3, -6, 3 + i * 2, -0.4F - i * 0.3F, 0, 0.35F + side * 0.2F));
            skin.part(leg, "shoe_up", -2, -2, -4.5F, 4, 2, 6, PartPose.offsetAndRotation(0, -8.5F, 0, 0.2F * side, 0.5F * side, 0));
        }

        PartDefinition under = Skin.joint(rig, "under", PartPose.offset(0, -11, 0));
        float[][] hips = {{-6.5F, -5}, {6, -5.5F}, {-8, 1}, {7.5F, 1.5F}, {-5, 6}, {4.5F, 6.5F}};
        for (int i = 0; i < LEGS; i++) {
            float x = hips[i][0];
            float z = hips[i][1];
            PartDefinition leg = skin.part(under, "trouser_" + i, -2, 0, -2, 4, 9, 4,
                PartPose.offsetAndRotation(x, 0, z, z * 0.04F, 0, x * -0.035F));
            skin.part(leg, "shoe_" + i % 2, -2, 0, -4, 4, 2, 6, PartPose.offsetAndRotation(0, 9, 0, 0, (i % 3 - 1) * 0.35F, 0));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(CurseRenderState s) {
        super.setupAnim(s);
        float t = s.ageInTicks + s.seed;
        float walk = s.walkAnimationPos * 1.0F;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.3F);
        float dead = s.dying();
        float charge = s.in(Crowdcrush.CHARGE);
        float flail = s.in(Crowdcrush.FLAIL);
        float anger = 1.0F - s.health;

        // Everyone fidgets on their own; the hurt ones more.
        float fidget = 1.0F + 2.0F * anger;
        for (int i = 0; i < LUMPS; i++) {
            float breath = 1.0F + 0.05F * Mth.sin(t * 0.09F * fidget + i * 1.3F);
            this.lumps[i].xScale = breath;
            this.lumps[i].yScale = 2.0F - breath;
        }
        for (int i = 0; i < FACES; i++) {
            this.faces[i].yRot += Mth.sin(t * (0.05F + i * 0.011F) * fidget + i * 2) * 0.22F;
            this.faces[i].zRot += Mth.sin(t * 0.07F * fidget + i) * 0.1F;
            if (i % 2 == 0) {
                this.faces[i].getChild("chin_jaw").xRot += 0.5F * Math.max(0.0F, Mth.sin(t * (0.4F + i * 0.05F))) * (0.3F + anger)
                    + (s.hasRedOverlay ? 0.4F : 0.0F);
            }
        }
        for (int i = 0; i < ARMS; i++) {
            this.arms[i].xRot += Mth.sin(t * 0.08F * fidget + i * 1.9F) * 0.16F + Mth.sin(walk - i) * 0.25F * speed;
            this.arms[i].zRot += Mth.cos(t * 0.06F * fidget + i * 1.1F) * 0.12F;
            this.arms[i].getChild("cuff_fore").xRot += Mth.sin(t * 0.11F * fidget + i * 2.7F) * 0.22F;
        }
        this.tie.xRot += Mth.sin(t * 0.1F) * 0.08F - 0.5F * speed;

        // The legs go in a ripple, never two the same.
        for (int i = 0; i < LEGS; i++) {
            float phase = walk + i * 2.1F;
            this.legs[i].xRot += Mth.cos(phase) * 0.6F * speed;
            this.legs[i].y -= Math.max(0.0F, Mth.sin(phase)) * 2.5F * speed;
        }
        this.ball.y += Mth.sin(t * 0.09F) * 0.5F - Math.abs(Mth.sin(walk)) * 1.5F * speed;
        this.ball.zRot += Mth.sin(walk * 0.5F) * 0.12F * speed;
        this.ball.xRot += 0.1F * speed;

        float tuck = 0.0F;
        if (charge >= 0) {
            float back = Anim.hold(charge, 0, Crowdcrush.CHARGE_WINDUP - 6, Crowdcrush.CHARGE_WINDUP - 2, Crowdcrush.CHARGE_WINDUP + 1);
            float end = Crowdcrush.CHARGE_WINDUP + Crowdcrush.CHARGE_TICKS;
            float spun = Mth.clamp((charge - Crowdcrush.CHARGE_WINDUP) / Crowdcrush.CHARGE_TICKS, 0.0F, 1.0F);
            tuck = Anim.hold(charge, Crowdcrush.CHARGE_WINDUP - 4, Crowdcrush.CHARGE_WINDUP + 2, end - 2, end + 8);
            // Leans back, then tumbles forward: two whole turns.
            this.ball.xRot += -0.5F * back + spun * Mth.TWO_PI * 2.0F + 0.35F * Anim.wobble(charge, end, 0.55F, 0.12F);
            this.ball.y += 3.0F * back + 1.0F * tuck - Math.abs(Mth.sin(spun * Mth.PI * 5)) * 2.5F * tuck;
            this.ball.z += 3.0F * back;
            this.ball.x += Mth.sin(t * 2.7F) * 0.6F * back;
            for (int i = 0; i < ARMS; i++) {
                this.arms[i].xRot += 0.5F * back;
                this.arms[i].yScale = 1.0F - 0.3F * tuck;
            }
            for (int i = 0; i < LEGS; i++) {
                this.legs[i].xRot += -0.4F * back + Mth.sin(charge * 1.3F + i) * 0.4F * tuck;
            }
        }
        if (flail >= 0) {
            float up = Anim.hold(flail, 0, Crowdcrush.FLAIL_WINDUP - 3, Crowdcrush.FLAIL_WINDUP - 1, Crowdcrush.FLAIL_WINDUP + 1);
            float down = Anim.hold(flail, Crowdcrush.FLAIL_WINDUP - 1, Crowdcrush.FLAIL_WINDUP + 2, Crowdcrush.FLAIL_WINDUP + 6, 36);
            for (int i = 0; i < ARMS; i++) {
                float side = Math.signum(SHOULDERS[i][0] + 0.1F);
                // All to the sky, then all the way out.
                this.arms[i].xRot = Mth.lerp(up, this.arms[i].xRot, -2.9F);
                this.arms[i].zRot = Mth.lerp(up, this.arms[i].zRot, -side * 0.25F);
                this.arms[i].xRot = Mth.lerp(down, this.arms[i].xRot, -0.5F - (i % 3) * 0.3F);
                this.arms[i].zRot = Mth.lerp(down, this.arms[i].zRot, -side * 1.65F);
                this.arms[i].yScale = 1.0F + 0.55F * down;
                this.arms[i].getChild("cuff_fore").xRot += 0.6F * down;
            }
            this.ball.y += 1.5F * up + 2.5F * down;
            this.ball.yRot += -0.5F * up + 1.4F * down;
        }
        for (int i = 0; i < LEGS; i++) {
            this.legs[i].yScale = 1.0F - 0.75F * tuck;
        }
        this.under.y += -3.0F * tuck;

        float lean = Anim.dodge(s);
        this.ball.zRot += 0.3F * lean;
        this.ball.x += 2.0F * lean;

        if (dead > 0) {
            // The press lets go: everyone falls out of it.
            float give = Anim.ramp(dead, 0.1F, 0.9F);
            this.ball.y += 9.0F * give;
            for (int i = 0; i < LUMPS; i++) {
                this.lumps[i].x *= 1.0F + 0.7F * give;
                this.lumps[i].z *= 1.0F + 0.7F * give;
                this.lumps[i].y += (8.0F - this.lumps[i].y) * give * give;
                this.lumps[i].yScale -= 0.45F * give;
            }
            for (int i = 0; i < FACES; i++) {
                this.faces[i].x *= 1.0F + 0.6F * give;
                this.faces[i].z *= 1.0F + 0.5F * give;
                this.faces[i].y += (7.0F - this.faces[i].y) * give * give;
                this.faces[i].zRot += (i % 2 == 0 ? 1.3F : -1.1F) * give;
            }
            for (int i = 0; i < ARMS; i++) {
                float side = Math.signum(SHOULDERS[i][0] + 0.1F);
                this.arms[i].xRot = Mth.lerp(give, this.arms[i].xRot, -1.57F);
                this.arms[i].zRot = Mth.lerp(give, this.arms[i].zRot, -side * (0.7F + i * 0.2F));
                this.arms[i].y += (7.0F - this.arms[i].y) * give;
                this.arms[i].getChild("cuff_fore").xRot += 0.7F * give;
            }
            for (int i = 0; i < LEGS; i++) {
                this.legs[i].zRot += (i % 2 == 0 ? 1.45F : -1.45F) * give;
                this.legs[i].y += 8.0F * give;
            }
        }
    }

    /** The lit phone and the eyes in the faces; they burn as it is hurt. */
    public static double glow(CurseRenderState s) {
        return 0.4 + 0.6 * (1.0F - s.health) + 0.06 * Mth.sin((s.ageInTicks + s.seed) * 0.2F);
    }
}
