package com.jjkfruits.curse.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.Moldling;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Moldling: a feverish child-sized lump under a fungus cap too heavy for it. One swollen eye, a thermometer it will not
 * take out of its mouth, mushrooms on its back and mold in tufts.
 */
public class MoldlingModel extends EntityModel<CurseRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("moldling"), "main");

    private static final int SPROUTS = 3;
    private static final int TUFTS = 4;
    private static final int DRIPS = 3;

    private final ModelPart rig;
    private final ModelPart body;
    private final ModelPart trunk;
    private final ModelPart cap;
    private final ModelPart eye;
    private final ModelPart thermo;
    private final ModelPart[] sprouts;
    private final ModelPart[] tufts;
    private final ModelPart[] drips;
    private final ModelPart[] arms = new ModelPart[2];
    private final ModelPart[] legs = new ModelPart[2];

    public MoldlingModel(ModelPart root) {
        super(root);
        this.rig = root.getChild("rig");
        this.body = this.rig.getChild("body");
        this.trunk = this.body.getChild("rot_trunk");
        this.cap = this.body.getChild("cap");
        this.eye = this.body.getChild("eye_big");
        this.thermo = this.body.getChild("glass_tube");
        this.sprouts = Skin.all(this.body, "stem", SPROUTS);
        this.tufts = Skin.all(this.body, "fuzz", TUFTS);
        this.drips = Skin.all(this.cap, "drip", DRIPS);
        this.arms[0] = this.body.getChild("limb_right");
        this.arms[1] = this.body.getChild("limb_left");
        this.legs[0] = this.rig.getChild("leg_right");
        this.legs[1] = this.rig.getChild("leg_left");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        Skin skin = new Skin(128);
        PartDefinition rig = Skin.joint(mesh.getRoot(), "rig", PartPose.offset(0, 24, 0));
        PartDefinition body = Skin.joint(rig, "body", PartPose.offsetAndRotation(0, -4, 0, 0.12F, 0, 0));
        PartDefinition trunk = skin.part(body, "rot_trunk", -4.5F, -8, -3.5F, 9, 8, 7, PartPose.ZERO);
        skin.part(trunk, "rot_belly", -3.5F, -2.5F, -1.5F, 7, 5, 3, PartPose.offsetAndRotation(0.5F, -2, -3, 0.1F, 0, 0.06F));
        skin.part(trunk, "rot_hunch", -3, -3, -2, 6, 6, 4, PartPose.offsetAndRotation(-1.5F, -5.5F, 3.2F, -0.3F, -0.2F, 0.2F));

        // The face sits low, in the shade of the cap.
        skin.part(body, "eye_big", -2, -2, -1, 4, 4, 2, PartPose.offsetAndRotation(-1.6F, -6.2F, -3.8F, 0, 0, -0.1F));
        skin.part(body, "eye_small", -1, -1, -0.5F, 2, 2, 1, PartPose.offset(2.5F, -6.4F, -3.7F));
        skin.part(body, "lip_mouth", -2.5F, -1, -0.5F, 5, 2, 1, PartPose.offsetAndRotation(0.8F, -3.2F, -3.8F, 0, 0, 0.14F));
        PartDefinition tube = skin.part(body, "glass_tube", -0.5F, -0.5F, -5, 1, 1, 5, PartPose.offsetAndRotation(2, -3, -4, 0.25F, -0.55F, 0));
        skin.part(tube, "glass_tip", -1, -1, -2, 2, 2, 2, PartPose.offset(0, 0, -4.6F));

        PartDefinition cap = Skin.joint(body, "cap", PartPose.offsetAndRotation(0, -8.6F, 1.5F, -0.24F, 0, 0.12F));
        skin.part(cap, "gill_plate", -6, -0.6F, -5.5F, 12, 1, 11, PartPose.ZERO);
        skin.part(cap, "cap_brim", -6.5F, -2.5F, -6, 13, 2, 12, PartPose.ZERO);
        PartDefinition dome = skin.part(cap, "cap_dome", -5, -3, -4.5F, 10, 3, 9, PartPose.offsetAndRotation(-0.5F, -2.4F, 0, 0, 0.15F, 0));
        skin.part(dome, "cap_crown", -3.5F, -2, -3.5F, 7, 2, 7, PartPose.offsetAndRotation(-0.6F, -2.8F, 0.4F, 0.08F, 0.3F, -0.1F));
        skin.part(cap, "wart_0", -1.5F, -2, -1.5F, 3, 2, 3, PartPose.offsetAndRotation(5, -2.4F, -3.5F, 0, 0.4F, 0.2F));
        skin.part(cap, "wart_1", -1, -1, -1, 2, 1, 2, PartPose.offset(-5.5F, -2.5F, 2));
        skin.part(dome, "wart_2", -1, -2, -1, 2, 2, 2, PartPose.offsetAndRotation(3, -2.8F, 2, 0, 0.7F, 0.25F));
        float[][] hang = {{-5.5F, -5, 4}, {5, -4.8F, 3}, {5.5F, 2, 2}};
        for (int i = 0; i < DRIPS; i++) {
            skin.part(cap, "drip_" + i, -0.5F, 0, -0.5F, 1, (int) hang[i][2], 1, PartPose.offset(hang[i][0], 0.2F, hang[i][1]));
        }

        float[][] spots = {{3.2F, -6, 3.5F, -0.9F, 0, 0.5F}, {0.5F, -2.5F, 3.6F, -1.4F, 0, -0.2F}, {-4.5F, -3, 1.5F, -0.4F, 0, -1.1F}};
        for (int i = 0; i < SPROUTS; i++) {
            float[] p = spots[i];
            PartDefinition stem = skin.part(body, "stem_" + i, -0.5F, -3, -0.5F, 1, 3, 1, PartPose.offsetAndRotation(p[0], p[1], p[2], p[3], p[4], p[5]));
            skin.part(stem, "tip_cap", -1.5F, -1.5F, -1.5F, 3, 2, 3, PartPose.offsetAndRotation(0, -3, 0, 0, i, 0.15F));
        }
        float[][] fuzz = {{-4.6F, -5, 1, 0, Mth.HALF_PI, -0.2F}, {4.6F, -3.5F, -1, 0, -Mth.HALF_PI, 0.25F}, {1.5F, -5, 3.8F, -0.35F, 0, 0.3F}, {-2.5F, -1.5F, 3.7F, 0.4F, 0, -0.3F}};
        for (int i = 0; i < TUFTS; i++) {
            float[] p = fuzz[i];
            skin.part(body, "fuzz_" + i, -3.5F, -3.5F, -0.6F, 7, 7, 0, PartPose.offsetAndRotation(p[0], p[1], p[2], p[3], p[4], p[5]));
        }
        for (int side = -1; side <= 1; side += 2) {
            String n = side < 0 ? "right" : "left";
            PartDefinition arm = skin.part(body, "limb_" + n, -0.5F, 0, -0.5F, 1, 6, 1, PartPose.offsetAndRotation(side * 4.8F, -4.5F, -1, -0.25F, 0, side * -0.35F));
            PartDefinition hand = skin.part(arm, "limb_hand", -1.5F, 0, -1, 3, 2, 2, PartPose.offsetAndRotation(0, 5.6F, 0, -0.2F, 0, side * 0.25F));
            for (int k = 0; k < 3; k++) {
                skin.part(hand, "limb_toe" + k, -0.5F, 0, -0.5F, 1, 2, 1, PartPose.offsetAndRotation(k - 1, 1.6F, -0.3F, -0.3F, 0, (k - 1) * -0.3F));
            }
            PartDefinition leg = skin.part(rig, "leg_" + n, -1.5F, 0, -1.5F, 3, 4, 3, PartPose.offsetAndRotation(side * 2.4F, -4.5F, 0.3F, 0, side * -0.25F, 0));
            skin.part(leg, "leg_foot", -2, 0, -3.5F, 4, 1, 5, PartPose.offset(0, 3.6F, 0));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(CurseRenderState s) {
        super.setupAnim(s);
        float t = s.ageInTicks + s.seed;
        float walk = s.walkAnimationPos * 1.3F;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 2.2F);
        float dead = s.dying();
        float puff = s.in(Moldling.PUFF);
        float butt = s.in(Moldling.BUTT);

        // A shiver, and every few seconds a cough that shakes the whole thing.
        float cycle = t % 67.0F;
        float cough = Anim.hold(cycle, 0, 2, 3, 6) + Anim.hold(cycle, 7, 9, 10, 14);
        this.body.xRot += 0.28F * cough + Mth.sin(t * 0.08F) * 0.04F;
        this.body.x += Mth.sin(t * 2.3F) * 0.12F;
        this.trunk.yScale = 1.0F + 0.04F * Mth.sin(t * 0.14F);

        // Short shuffling steps; the cap is late for every one.
        for (int i = 0; i < 2; i++) {
            float phase = walk + i * Mth.PI;
            this.legs[i].xRot += Mth.cos(phase) * 0.55F * speed;
            this.legs[i].y -= Math.max(0.0F, Mth.sin(phase)) * 1.2F * speed;
            this.arms[i].xRot += -Mth.cos(phase) * 0.5F * speed + 0.06F * Mth.sin(t * 0.1F + i);
        }
        this.body.zRot += Mth.sin(walk) * 0.12F * speed;
        this.body.y -= Math.abs(Mth.cos(walk)) * 0.8F * speed;
        this.cap.zRot += Mth.sin(walk - 0.9F) * 0.14F * speed + Mth.sin(t * 0.05F) * 0.03F;
        this.cap.xRot += Mth.sin(walk * 2 - 1.2F) * 0.07F * speed - 0.16F * cough;
        this.eye.xScale = this.eye.yScale = 1.0F + 0.08F * Mth.sin(t * 0.19F) + 0.15F * cough;
        this.thermo.xRot += Mth.sin(t * 0.14F) * 0.05F + 0.3F * cough;

        float swell = 1.0F;
        if (puff >= 0) {
            float fill = Anim.hold(puff, 0, Moldling.PUFF_WINDUP - 2, Moldling.PUFF_WINDUP, Moldling.PUFF_WINDUP + 2);
            float let = Anim.hold(puff, Moldling.PUFF_WINDUP, Moldling.PUFF_WINDUP + 2, Moldling.PUFF_WINDUP + 4, 34);
            swell += 0.45F * fill - 0.2F * let + 0.15F * Anim.wobble(puff, Moldling.PUFF_WINDUP + 3, 1.0F, 0.2F);
            this.body.y += 1.6F * fill;
            this.body.xRot += -0.3F * fill + 0.45F * let;
            this.cap.zRot += Mth.sin(t * 2.8F) * 0.08F * fill;
            this.cap.y += 1.5F * let;
            for (int i = 0; i < 2; i++) {
                this.arms[i].zRot += (i == 0 ? 1.0F : -1.0F) * (fill + 0.3F * let);
            }
        }
        if (butt >= 0) {
            float back = Anim.hold(butt, 0, Moldling.BUTT_WINDUP - 3, Moldling.BUTT_WINDUP - 1, Moldling.BUTT_WINDUP);
            float hit = Anim.hold(butt, Moldling.BUTT_WINDUP - 1, Moldling.BUTT_WINDUP + 1, Moldling.BUTT_WINDUP + 4, 22);
            this.body.xRot += -0.55F * back + 0.9F * hit;
            this.body.z += 1.5F * back - 3.0F * hit;
            this.cap.xRot += -0.25F * back + 0.3F * hit + 0.2F * Anim.wobble(butt, Moldling.BUTT_WINDUP + 4, 1.1F, 0.25F);
            for (int i = 0; i < 2; i++) {
                this.arms[i].xRot += -1.2F * back + 1.1F * hit;
            }
        }
        for (int i = 0; i < SPROUTS; i++) {
            this.sprouts[i].zRot += Mth.sin(t * 0.11F + i * 2.0F) * 0.12F + Mth.sin(walk - 1.5F + i) * 0.25F * speed;
        }
        for (int i = 0; i < TUFTS; i++) {
            float grow = 1.0F + 0.08F * Mth.sin(t * 0.09F + i * 1.7F);
            this.tufts[i].xScale = grow;
            this.tufts[i].yScale = grow;
        }
        for (int i = 0; i < DRIPS; i++) {
            this.drips[i].yScale = 0.5F + ((t * 0.025F + i * 0.37F) % 1.0F) * 0.9F;
        }

        float lean = Anim.dodge(s);
        this.rig.zRot += 0.3F * lean;
        this.body.y -= 1.0F * lean;

        if (dead > 0) {
            // It swells until it cannot, then there is only the cap on the ground.
            float blow = Anim.hold(dead, 0.0F, 0.4F, 0.45F, 0.55F);
            float burst = Anim.ramp(dead, 0.45F, 0.9F);
            swell += 0.3F * blow;
            this.body.xScale = 1.0F + 0.35F * blow + 0.5F * burst;
            this.body.zScale = this.body.xScale;
            this.body.yScale = 1.0F + 0.25F * blow - 0.8F * burst;
            this.body.y += 3.0F * burst;
            this.body.x += Mth.sin(t * 3.0F) * 0.5F * blow;
            this.cap.y += 1.5F * burst;
            this.cap.zRot += 0.35F * burst;
            for (int i = 0; i < 2; i++) {
                this.legs[i].zRot += (i == 0 ? 1.4F : -1.4F) * burst;
                this.legs[i].y += 3.0F * burst;
                this.arms[i].zRot += (i == 0 ? 1.3F : -1.3F) * burst;
            }
        }
        this.cap.xScale = swell;
        this.cap.zScale = swell;
        this.cap.yScale = 1.0F + (swell - 1.0F) * 1.6F;
    }

    /** A sick light in the eye and the pores of the cap; flares before the spores come out. */
    public static double glow(CurseRenderState s) {
        float puff = s.in(Moldling.PUFF);
        return 0.55 + 0.12 * Mth.sin((s.ageInTicks + s.seed) * 0.17F) + (puff >= 0 ? 0.45 * Anim.hold(puff, 0, 18, 24, 34) : 0.0);
    }
}
