package com.jjkfruits.curse.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.Toothsack;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Toothsack: a wet bag of gum on four tooth roots. A great crooked mouth in front, two small ones that grew where they
 * liked, loose teeth on threads and a dentist's mirror nobody pulled out.
 */
public class ToothsackModel extends EntityModel<CurseRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("toothsack"), "main");

    private static final int TOP = 7;
    private static final int LOW = 6;
    private static final int DANGLES = 3;
    private static final int LEGS = 4;

    private final ModelPart rig;
    private final ModelPart body;
    private final ModelPart sack;
    private final ModelPart upper;
    private final ModelPart lower;
    private final ModelPart mirror;
    private final ModelPart[] top;
    private final ModelPart[] low;
    private final ModelPart[] buds;
    private final ModelPart[] dangles;
    private final ModelPart[] legs;

    public ToothsackModel(ModelPart root) {
        super(root);
        this.rig = root.getChild("rig");
        this.body = this.rig.getChild("body");
        this.sack = this.body.getChild("sack_main");
        this.upper = this.body.getChild("upper");
        this.lower = this.body.getChild("lower");
        this.mirror = this.body.getChild("rod_mirror");
        this.top = Skin.all(this.upper, "tooth", TOP);
        this.low = Skin.all(this.lower, "tooth", LOW);
        this.buds = Skin.all(this.body, "bud", 2);
        this.dangles = Skin.all(this.body, "nerve", DANGLES);
        this.legs = Skin.all(this.rig, "root", LEGS);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        Skin skin = new Skin(128);
        PartDefinition rig = Skin.joint(mesh.getRoot(), "rig", PartPose.offset(0, 22, 0));
        // The body turns about its own middle so that it can roll.
        PartDefinition body = Skin.joint(rig, "body", PartPose.offset(0, -9, 0));
        PartDefinition sack = skin.part(body, "sack_main", -6, -5, -3, 12, 10, 10, PartPose.ZERO);
        skin.part(sack, "sack_back", -4.5F, -4, 0, 9, 8, 4, PartPose.offsetAndRotation(0.8F, 0.5F, 6, -0.12F, 0.1F, 0.08F));
        skin.part(sack, "sack_top", -3.5F, -2, -3.5F, 7, 3, 7, PartPose.offsetAndRotation(-1.2F, -5.2F, 2, 0.1F, 0.3F, -0.18F));
        skin.part(sack, "sack_sag", -5.5F, -1.5F, -4, 11, 3, 8, PartPose.offset(0, 4.6F, 2));
        skin.part(sack, "sack_boil", -2, -2, -2, 4, 4, 4, PartPose.offsetAndRotation(5.6F, -2, 3, 0.4F, 0.6F, 0.3F));
        skin.part(body, "maw_back", -5, -3.5F, 0, 10, 7, 1, PartPose.offset(0, 0.5F, -3.9F));

        PartDefinition upper = Skin.joint(body, "upper", PartPose.offsetAndRotation(0, -0.6F, -3, 0, 0, 0.05F));
        skin.part(upper, "gum_upper", -6, -3, -5, 12, 3, 5, PartPose.ZERO);
        skin.part(upper, "gum_lip", -5, -1.5F, -1, 10, 2, 3, PartPose.offsetAndRotation(0.3F, -3, -3, -0.2F, 0, -0.04F));
        // x, width, length: teeth of different people.
        float[][] teeth = {{-5.6F, 2, 3}, {-3.4F, 1, 2}, {-2.2F, 2, 4}, {0.2F, 1, 2}, {1.4F, 2, 3}, {3.6F, 1, 5}, {4.8F, 1, 2}};
        for (int i = 0; i < TOP; i++) {
            float[] t = teeth[i];
            skin.part(upper, "tooth_" + i, 0, 0, -0.5F, (int) t[1], (int) t[2], 1,
                PartPose.offsetAndRotation(t[0], -0.2F, -4.4F - (i % 3) * 0.25F, (i % 2) * 0.12F - 0.04F, 0, (i - 3) * -0.04F));
        }
        for (int side = -1; side <= 1; side += 2) {
            skin.part(upper, "tooth_side" + (side + 1), -0.5F, 0, -0.5F, 1, 2, 1, PartPose.offsetAndRotation(side * 5.3F, -0.2F, -2.2F, 0, 0, side * -0.1F));
        }

        PartDefinition lower = Skin.joint(body, "lower", PartPose.offsetAndRotation(0, 1.8F, -3, 0.06F, 0, -0.03F));
        skin.part(lower, "gum_lower", -5.5F, 0, -5.5F, 11, 3, 5, PartPose.ZERO);
        float[][] under = {{-5, 1, 3}, {-3.4F, 2, 2}, {-0.9F, 1, 4}, {0.6F, 2, 2}, {2.9F, 1, 3}, {4.1F, 1, 2}};
        for (int i = 0; i < LOW; i++) {
            float[] t = under[i];
            skin.part(lower, "tooth_" + i, 0, -t[2], -0.5F, (int) t[1], (int) t[2], 1,
                PartPose.offsetAndRotation(t[0], 0.2F, -4.9F + (i % 2) * 0.3F, -0.06F, 0, (i - 2.5F) * 0.05F));
        }
        // A brace wire that holds nothing together.
        skin.part(lower, "wire_brace", -4, -1.5F, 0, 9, 1, 0, PartPose.offsetAndRotation(0, 0, -5.55F, 0, 0, 0.08F));

        // Small mouths that grew where they liked.
        float[][] places = {{-6.2F, -0.5F, 2.5F, 0, Mth.HALF_PI, 0.35F}, {2.0F, -5.4F, 3.5F, -Mth.HALF_PI, 0.3F, 0}};
        for (int i = 0; i < 2; i++) {
            float[] p = places[i];
            PartDefinition bud = Skin.joint(body, "bud_" + i, PartPose.offsetAndRotation(p[0], p[1], p[2], p[3], p[4], p[5]));
            PartDefinition a = Skin.joint(bud, "a", PartPose.offset(0, -0.4F, 0));
            PartDefinition b = Skin.joint(bud, "b", PartPose.offset(0, 0.4F, 0));
            skin.part(a, "gum_bud", -2.5F, -1.5F, -1.5F, 5, 2, 2, PartPose.ZERO);
            skin.part(b, "gum_bud", -2.5F, -0.5F, -1.5F, 5, 2, 2, PartPose.ZERO);
            for (int k = 0; k < 3; k++) {
                skin.part(a, "tooth_b" + k, -2.1F + k * 1.6F, 0.2F, -1.4F, 1, 1 + k % 2, 1, PartPose.ZERO);
                skin.part(b, "tooth_b" + k, -1.6F + k * 1.4F, -1.2F - (k + i) % 2, -1.4F, 1, 1 + (k + i) % 2, 1, PartPose.ZERO);
            }
        }
        // Teeth that fell out and still hang by the nerve.
        float[][] hang = {{-5, 4, -1}, {5.6F, 2.5F, 0.5F}, {3.4F, 4.5F, -2.6F}};
        for (int i = 0; i < DANGLES; i++) {
            PartDefinition nerve = skin.part(body, "nerve_" + i, -0.5F, 0, -0.5F, 1, 3 + i % 2, 1, PartPose.offset(hang[i][0], hang[i][1], hang[i][2]));
            PartDefinition crown = skin.part(nerve, "tooth_loose", -1.5F, 0, -1.5F, 3, 2, 3, PartPose.offsetAndRotation(0, 3 + i % 2, 0, 0, i, 0.15F));
            skin.part(crown, "tooth_pin", -0.5F, 0, -0.5F, 1, 2, 1, PartPose.offsetAndRotation(-0.8F, 1.6F, 0, 0, 0, 0.2F));
            skin.part(crown, "tooth_pin", -0.5F, 0, -0.5F, 1, 2, 1, PartPose.offsetAndRotation(0.8F, 1.6F, 0, 0, 0, -0.2F));
        }
        PartDefinition rod = skin.part(body, "rod_mirror", -0.5F, -9, -0.5F, 1, 10, 1, PartPose.offsetAndRotation(3, -4, 3, -0.45F, 0, 0.55F));
        PartDefinition ring = skin.part(rod, "rod_neck", -0.5F, -3, -0.5F, 1, 3, 1, PartPose.offsetAndRotation(0, -8.8F, 0, 0.7F, 0, 0));
        skin.part(ring, "mirror_disc", -2.5F, -5, -0.5F, 5, 5, 1, PartPose.offset(0, -2.6F, 0));

        // Teeth that came through the hide.
        float[][] grown = {{-3, -5, 3, -0.3F, -0.4F}, {0.5F, -6.5F, 1, 0.2F, 0.25F}, {-1.5F, -3, 9, -1.4F, -0.2F}, {2.5F, 0.5F, 9.5F, -1.7F, 0.3F}};
        for (int i = 0; i < grown.length; i++) {
            float[] g = grown[i];
            PartDefinition molar = skin.part(body, "tooth_grown" + i, -1.5F, -2, -1, 3, 2, 2, PartPose.offsetAndRotation(g[0], g[1], g[2], g[3], 0, g[4]));
            skin.part(molar, "tooth_pin", -0.5F, -2, -0.5F, 1, 2, 1, PartPose.offsetAndRotation(-0.9F, -1.6F, 0, 0, 0, -0.2F));
            skin.part(molar, "tooth_pin", -0.5F, -1, -0.5F, 1, 2, 1, PartPose.offsetAndRotation(0.9F, -1.8F, 0, 0, 0, 0.2F));
        }
        float[][] feet = {{-4, -0.5F}, {4.5F, 0}, {-3.5F, 6}, {4, 6.5F}};
        for (int i = 0; i < LEGS; i++) {
            float side = Math.signum(feet[i][0]);
            PartDefinition leg = skin.part(rig, "root_" + i, -1.5F, 0, -1.5F, 3, 3, 3,
                PartPose.offsetAndRotation(feet[i][0], -5, feet[i][1], i < 2 ? -0.15F : 0.2F, 0, side * -0.18F));
            skin.part(leg, "root_tip", -1, 0, -1, 2, 3, 2, PartPose.offsetAndRotation(0, 2.6F, 0, i < 2 ? -0.2F : 0.2F, 0, side * 0.3F));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(CurseRenderState s) {
        super.setupAnim(s);
        float t = s.ageInTicks + s.seed;
        float walk = s.walkAnimationPos * 1.1F;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.5F);
        float dead = s.dying();
        float bite = s.in(Toothsack.BITE);
        float roll = s.in(Toothsack.ROLL);

        // Breathing, and now and then a fit of chattering.
        float breath = Mth.sin(t * 0.12F);
        this.sack.yScale = 1.0F + 0.04F * breath;
        this.sack.xScale = 1.0F - 0.025F * breath;
        float chatter = Math.max(0.0F, Mth.sin(t * 0.07F)) * Math.abs(Mth.sin(t * 1.9F));
        float open = 0.1F + 0.04F * breath + 0.22F * chatter + (s.hasRedOverlay ? 0.4F : 0.0F);

        // It waddles on its roots.
        this.body.zRot += Mth.sin(walk) * 0.16F * speed;
        this.body.yRot += Mth.cos(walk) * 0.12F * speed;
        this.body.y -= Math.abs(Mth.cos(walk)) * 1.6F * speed;
        for (int i = 0; i < LEGS; i++) {
            float phase = walk + (i == 0 || i == 3 ? 0 : Mth.PI);
            this.legs[i].xRot += Mth.cos(phase) * 0.7F * speed;
            this.legs[i].y -= Math.max(0.0F, Mth.sin(phase)) * 2.0F * speed;
        }

        float tuck = 0.0F;
        if (bite >= 0) {
            float gape = Anim.hold(bite, 0, Toothsack.BITE_WINDUP - 3, Toothsack.BITE_WINDUP - 1, Toothsack.BITE_WINDUP + 1);
            float snap = Anim.hold(bite, Toothsack.BITE_WINDUP - 1, Toothsack.BITE_WINDUP + 1, Toothsack.BITE_WINDUP + 4, 24);
            open = open * (1.0F - gape) * (1.0F - snap) + 1.15F * gape - 0.05F * snap;
            this.body.xRot += -0.42F * gape + 0.3F * snap + 0.18F * Anim.wobble(bite, Toothsack.BITE_WINDUP + 4, 0.9F, 0.2F);
            this.body.z += 2.0F * gape - 3.0F * snap;
            this.body.y += 1.5F * gape - 1.0F * snap;
            this.sack.zScale += 0.14F * snap - 0.08F * gape;
        }
        if (roll >= 0) {
            float wind = Anim.hold(roll, 0, 12, Toothsack.ROLL_WINDUP - 1, Toothsack.ROLL_WINDUP + 1);
            float spun = Mth.clamp((roll - Toothsack.ROLL_WINDUP) / Toothsack.ROLL_TICKS, 0.0F, 1.0F);
            float end = Toothsack.ROLL_WINDUP + Toothsack.ROLL_TICKS;
            tuck = Anim.hold(roll, 6, Toothsack.ROLL_WINDUP, end - 1, end + 5);
            // Two whole turns, then it rocks to a stop.
            this.body.xRot += spun * Mth.TWO_PI * 2.0F - 0.5F * wind + 0.5F * Anim.wobble(roll, end, 0.75F, 0.2F);
            this.body.y += 2.5F * tuck + Math.abs(Mth.sin(spun * Mth.TWO_PI * 2.0F)) * -1.5F * tuck;
            this.body.zRot += Mth.sin(t * 2.9F) * 0.09F * wind;
            open = open * (1.0F - tuck) + wind * 0.3F * Math.abs(Mth.sin(t * 2.6F));
        }
        this.upper.xRot -= open * 0.75F;
        this.lower.xRot += open * 0.55F;
        for (int i = 0; i < 2; i++) {
            float own = 0.2F + 0.3F * Math.max(0.0F, Mth.sin(t * (0.9F + i * 0.4F) + i * 2)) * Math.max(0.0F, Mth.sin(t * 0.05F + i * 3))
                + (bite >= 0 || roll >= 0 ? 0.3F : 0.0F);
            this.buds[i].getChild("a").xRot -= own;
            this.buds[i].getChild("b").xRot += own;
        }
        for (int i = 0; i < DANGLES; i++) {
            this.dangles[i].xRot += Mth.sin(t * 0.14F + i * 2.0F) * 0.14F + Mth.cos(walk + i) * 0.5F * speed - this.body.xRot * (1.0F - tuck);
            this.dangles[i].zRot += Mth.cos(t * 0.11F + i) * 0.12F + Mth.sin(walk) * 0.3F * speed - this.body.zRot;
        }
        this.mirror.zRot += Mth.sin(t * 0.09F) * 0.05F + Mth.sin(walk * 2) * 0.1F * speed;
        for (ModelPart leg : this.legs) {
            leg.yScale = 1.0F - 0.6F * tuck;
            leg.y += 1.0F * tuck;
        }

        float lean = Anim.dodge(s);
        this.rig.zRot += 0.3F * lean;
        this.body.y -= 2.0F * lean;

        if (dead > 0) {
            // The jaws drop, every tooth falls out, the sack empties.
            float fall = Anim.ramp(dead, 0.1F, 0.8F);
            float sink = Anim.ramp(dead, 0.25F, 1.0F);
            this.upper.xRot -= 0.3F * fall;
            this.lower.xRot += 0.5F * fall;
            for (int i = 0; i < TOP + LOW; i++) {
                ModelPart tooth = i < TOP ? this.top[i] : this.low[i - TOP];
                float mine = Anim.ramp(dead, 0.05F + (i * 7 % 13) * 0.035F, 0.5F + (i * 7 % 13) * 0.035F);
                tooth.y += (i < TOP ? 7.0F : 1.5F) * mine * mine;
                tooth.z -= (1.0F + i % 3) * mine;
                tooth.zRot += (i % 2 == 0 ? 1.8F : -1.5F) * mine;
                tooth.xRot += 1.2F * mine;
            }
            for (ModelPart nerve : this.dangles) {
                nerve.y += 2.0F * fall;
            }
            this.sack.yScale -= 0.45F * sink;
            this.sack.xScale += 0.25F * sink;
            this.body.y += 3.5F * sink;
            this.body.zRot += 0.2F * sink;
            this.mirror.zRot += 1.1F * fall;
            for (int i = 0; i < LEGS; i++) {
                this.legs[i].zRot += (i % 2 == 0 ? 1.2F : -1.2F) * sink;
                this.legs[i].y += 1.0F * sink;
            }
        }
    }

    /** The throat behind the teeth, brighter when the mouth opens to strike. */
    public static double glow(CurseRenderState s) {
        float bite = s.in(Toothsack.BITE);
        float roll = s.in(Toothsack.ROLL);
        double g = 0.45 + 0.1 * Mth.sin(s.ageInTicks * 0.12F);
        if (bite >= 0) {
            g += 0.55 * Anim.hold(bite, 0, 8, 14, 22);
        }
        if (roll >= 0) {
            g += 0.55 * Anim.hold(roll, 0, 16, 36, 46);
        }
        return g;
    }
}
