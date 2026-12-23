package com.jjkfruits.curse.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.Clockwretch;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Clockwretch: a broken case clock that got up. A cracked dial hangs crooked for a head under two alarm bells, one arm
 * is the minute hand and the other the hour hand, one leg is a pendulum and the other a spring.
 */
public class ClockwretchModel extends EntityModel<CurseRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("clockwretch"), "main");

    private static final int GEARS = 3;

    private final ModelPart rig;
    private final ModelPart torso;
    private final ModelPart bob;
    private final ModelPart head;
    private final ModelPart hammer;
    private final ModelPart key;
    private final ModelPart[] needles;
    private final ModelPart[] bells;
    private final ModelPart[] gears;
    private final ModelPart[] springs;
    private final ModelPart[] arms = new ModelPart[2];
    private final ModelPart[] blades = new ModelPart[2];
    private final ModelPart[] legs = new ModelPart[2];

    public ClockwretchModel(ModelPart root) {
        super(root);
        this.rig = root.getChild("rig");
        this.torso = this.rig.getChild("torso");
        this.bob = this.torso.getChild("rod_pendulum");
        this.head = this.torso.getChild("neck");
        this.hammer = this.head.getChild("rod_hammer");
        this.key = this.torso.getChild("key_stem");
        this.needles = Skin.all(this.head, "needle", 2);
        this.bells = Skin.all(this.head, "bell", 2);
        this.gears = Skin.all(this.torso, "gear", GEARS);
        this.springs = Skin.all(this.torso, "spring", 2);
        for (int i = 0; i < 2; i++) {
            this.arms[i] = this.torso.getChild(i == 0 ? "brass_right" : "brass_left");
            this.blades[i] = this.arms[i].getChild("blade");
            this.legs[i] = this.rig.getChild(i == 0 ? "brass_thigh" : "coil_leg");
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        Skin skin = new Skin(128);
        PartDefinition rig = Skin.joint(mesh.getRoot(), "rig", PartPose.offset(0, 24, 0));
        PartDefinition torso = Skin.joint(rig, "torso", PartPose.offsetAndRotation(0, -15, 0, 0.1F, 0, -0.07F));
        skin.part(torso, "wood_case", -5, -12, -3, 10, 12, 6, PartPose.ZERO);
        skin.part(torso, "trim_top", -6, -1, -3.5F, 12, 2, 7, PartPose.offsetAndRotation(0, -12, 0, 0, 0, 0.05F));
        skin.part(torso, "trim_base", -5.5F, 0, -3.5F, 11, 2, 7, PartPose.ZERO);
        PartDefinition rod = skin.part(torso, "rod_pendulum", -0.5F, 0, -0.5F, 1, 9, 1, PartPose.offset(0, -10, -3.8F));
        skin.part(rod, "disc_bob", -2.5F, -2.5F, -0.5F, 5, 5, 1, PartPose.offset(0, 10, -0.2F));

        // The dial: an octagon of three boxes on a sprung neck.
        PartDefinition head = Skin.joint(torso, "neck", PartPose.offsetAndRotation(0.5F, -13, -0.5F, -0.08F, 0.12F, 0.2F));
        skin.part(head, "coil_neck", -2, -2, -2, 4, 1, 4, PartPose.offset(0, 1.4F, 0));
        skin.part(head, "coil_neck", -2, -2, -2, 4, 1, 4, PartPose.offsetAndRotation(0.4F, -0.2F, 0, 0, 0.6F, 0.15F));
        skin.part(head, "dial_mid", -5, -16, -2, 10, 15, 4, PartPose.ZERO);
        skin.part(head, "dial_side", -7.5F, -13.5F, -1.9F, 3, 10, 4, PartPose.ZERO);
        skin.part(head, "dial_side", 4.5F, -13.5F, -1.9F, 3, 10, 4, PartPose.ZERO);
        skin.part(head, "needle_0", -0.5F, -6, -0.5F, 1, 7, 1, PartPose.offset(0, -8.5F, -2.6F));
        skin.part(head, "needle_1", -0.5F, -4, -0.5F, 1, 5, 1, PartPose.offset(0, -8.5F, -3.0F));
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? -1 : 1;
            PartDefinition bell = skin.part(head, "bell_" + i, -2.5F, -3, -2.5F, 5, 3, 5,
                PartPose.offsetAndRotation(side * 4.6F, -16, 0, 0, 0, side * 0.45F));
            skin.part(bell, "brass_knob", -1, -1, -1, 2, 1, 2, PartPose.offset(0, -3, 0));
        }
        PartDefinition hammer = skin.part(head, "rod_hammer", -0.5F, -4, -0.5F, 1, 4, 1, PartPose.offset(0, -16, 0));
        skin.part(hammer, "brass_head", -1.5F, -2, -1, 3, 2, 2, PartPose.offset(0, -3.6F, 0));

        PartDefinition key = skin.part(torso, "key_stem", -0.5F, -0.5F, 0, 1, 1, 5, PartPose.offset(0.5F, -6, 3));
        skin.part(key, "keybow_wing", -4, -3, 0, 8, 6, 1, PartPose.offset(0, 0, 4.6F));
        float[][] wheels = {{-6.4F, -10, 0.5F, 0.3F, 1.15F, 9}, {5.8F, -2.5F, -1, -0.2F, -0.9F, 7}, {3, -12, 3.6F, -0.35F, 0.2F, 8}};
        for (int i = 0; i < GEARS; i++) {
            float[] g = wheels[i];
            int w = (int) g[5];
            PartDefinition gear = Skin.joint(torso, "gear_" + i, PartPose.offsetAndRotation(g[0], g[1], g[2], g[3], g[4], 0));
            skin.part(gear, "cog_" + w, -w / 2.0F, -w / 2.0F, 0, w, w, 0, PartPose.ZERO);
        }
        skin.part(torso, "spring_0", -1.5F, -7, 0, 3, 7, 0, PartPose.offsetAndRotation(4.5F, -12, 1, -0.2F, 0.3F, 0.7F));
        skin.part(torso, "spring_1", -1.5F, -6, 0, 3, 6, 0, PartPose.offsetAndRotation(-5, -1, 1.5F, 0.3F, -0.4F, -2.1F));

        // Right: the minute hand. Left: the hour hand.
        PartDefinition right = skin.part(torso, "brass_right", -1, -1, -1, 2, 9, 2, PartPose.offsetAndRotation(-6.4F, -9, 0, -0.35F, 0, 0.42F));
        PartDefinition minute = skin.part(right, "blade", -1.5F, 0, -0.5F, 3, 14, 1, PartPose.offsetAndRotation(0, 7.6F, 0, -0.45F, 0, -0.25F));
        skin.part(minute, "blade_barb", -2.5F, 0, -0.5F, 5, 6, 1, PartPose.offset(0, 13.5F, 0));
        skin.part(minute, "brass_pin", -1.5F, -1.5F, -1.5F, 3, 3, 3, PartPose.ZERO);
        PartDefinition left = skin.part(torso, "brass_left", -1, -1, -1, 2, 8, 2, PartPose.offsetAndRotation(6.4F, -9.5F, 0, 0.1F, 0, -0.6F));
        PartDefinition hour = skin.part(left, "blade", -1.5F, 0, -0.5F, 3, 7, 1, PartPose.offsetAndRotation(0, 6.8F, 0, -0.7F, 0, 0.45F));
        skin.part(hour, "loop_hour", -3.5F, 0, -0.5F, 7, 7, 1, PartPose.offset(0, 6.6F, 0));
        skin.part(hour, "blade_point", -1.5F, 0, -0.5F, 3, 4, 1, PartPose.offset(0, 13.2F, 0));
        skin.part(hour, "brass_pin", -1.5F, -1.5F, -1.5F, 3, 3, 3, PartPose.ZERO);

        // One leg is a pendulum rod, the other a coiled spring.
        PartDefinition thigh = skin.part(rig, "brass_thigh", -1, 0, -1, 2, 8, 2, PartPose.offsetAndRotation(-3, -14, 0, -0.45F, 0, 0.12F));
        PartDefinition shin = skin.part(thigh, "rod_shin", -0.5F, 0, -0.5F, 1, 8, 1, PartPose.offsetAndRotation(0, 7.6F, 0, 0.8F, 0, -0.06F));
        skin.part(shin, "disc_foot", -2.5F, -2, -1, 5, 3, 2, PartPose.offsetAndRotation(0, 7.4F, -0.6F, -0.35F, 0, 0));
        skin.part(thigh, "brass_pin", -1.5F, -1.5F, -1.5F, 3, 3, 3, PartPose.offset(0, 7.8F, 0));
        PartDefinition coil = Skin.joint(rig, "coil_leg", PartPose.offsetAndRotation(3, -14, 0.5F, 0, 0, -0.08F));
        for (int i = 0; i < 5; i++) {
            skin.part(coil, "coil_" + i, -2, 0, -2, 4, 1, 4,
                PartPose.offsetAndRotation((i % 2) * 0.6F - 0.3F, 1 + i * 2.5F, 0, 0, i * 0.5F, i % 2 == 0 ? 0.2F : -0.2F));
        }
        skin.part(coil, "rod_core", -0.5F, 0, -0.5F, 1, 13, 1, PartPose.ZERO);
        skin.part(coil, "trim_foot", -2, 0, -4, 4, 2, 6, PartPose.offset(0, 12, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(CurseRenderState s) {
        super.setupAnim(s);
        float t = s.ageInTicks + s.seed;
        float dead = s.dying();
        float rush = s.in(Clockwretch.RUSH);
        float sweep = s.in(Clockwretch.SWEEP);
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.4F);

        // Everything moves in ticks: it snaps from one place to the next and overshoots a little.
        float beat = t / 10.0F;
        float snap = Mth.floor(beat) + Anim.ramp(beat % 1.0F, 0.0F, 0.18F) + Anim.wobble(beat % 1.0F, 0.18F, 18.0F, 7.0F) * 0.12F;
        float walk = s.walkAnimationPos * 0.9F;
        float stiff = walk - 0.35F * Mth.sin(walk * 2);

        this.bob.zRot += Mth.sin(t * Mth.PI / 10.0F) * 0.45F;
        this.needles[0].zRot += snap * Mth.TWO_PI / 12.0F;
        this.needles[1].zRot += snap * Mth.TWO_PI / 60.0F + 2.2F;
        this.key.zRot += snap * 0.5F;
        for (int i = 0; i < GEARS; i++) {
            this.gears[i].getChild("cog_" + (i == 0 ? 9 : i == 1 ? 7 : 8)).zRot += snap * (i == 1 ? -0.5F : 0.33F);
        }
        this.head.zRot += (Mth.floor(beat) % 2 == 0 ? 0.07F : -0.05F) * Anim.ramp(beat % 1.0F, 0.0F, 0.2F);
        this.head.yRot += Mth.clamp(s.yRot, -60.0F, 60.0F) * Mth.DEG_TO_RAD * 0.8F;
        this.head.xRot += Mth.clamp(s.xRot, -30.0F, 30.0F) * Mth.DEG_TO_RAD * 0.5F;
        for (int i = 0; i < 2; i++) {
            this.springs[i].yScale = 1.0F + 0.15F * Anim.wobble(beat % 1.0F, 0.0F, 14.0F, 4.0F);
        }

        // A lurch: the two legs do not agree.
        this.legs[0].xRot += Mth.cos(stiff) * 0.6F * speed;
        this.legs[0].getChild("rod_shin").xRot += Math.max(0.0F, Mth.sin(stiff)) * 0.7F * speed;
        this.legs[1].xRot += -Mth.cos(stiff) * 0.45F * speed;
        this.legs[1].yScale = 1.0F - 0.16F * Math.max(0.0F, Mth.sin(stiff + Mth.PI)) * speed;
        this.rig.y += -Math.abs(Mth.sin(walk)) * 1.6F * speed;
        this.torso.zRot += Mth.cos(walk) * 0.14F * speed;
        this.torso.xRot += 0.12F * speed;
        for (int i = 0; i < 2; i++) {
            this.arms[i].xRot += (i == 0 ? -1 : 1) * Mth.cos(stiff) * 0.35F * speed;
            this.arms[i].zRot += (i == 0 ? 1.0F : -1.0F) * 0.04F * Mth.sin(snap * 2.1F);
        }

        float ring = 0.0F;
        if (rush >= 0) {
            float wind = Anim.ramp(rush, 0, Clockwretch.RUSH_WINDUP);
            float end = Clockwretch.RUSH_WINDUP + Clockwretch.RUSH_TICKS;
            float crouch = Anim.hold(rush, 2, Clockwretch.RUSH_WINDUP - 4, Clockwretch.RUSH_WINDUP - 1, Clockwretch.RUSH_WINDUP + 2);
            float go = Anim.hold(rush, Clockwretch.RUSH_WINDUP - 1, Clockwretch.RUSH_WINDUP + 2, end - 1, end + 4);
            ring = Anim.hold(rush, Clockwretch.RUSH_WINDUP - 8, Clockwretch.RUSH_WINDUP - 6, Clockwretch.RUSH_WINDUP + 4, Clockwretch.RUSH_WINDUP + 8);
            // The hands race, faster and faster.
            float race = Math.min(rush, end);
            this.needles[0].zRot += race * race * 0.012F;
            this.needles[1].zRot += race * race * 0.002F;
            this.key.zRot += race * race * 0.01F;
            this.bob.zRot *= 1.0F - wind;
            this.bob.zRot += Mth.sin(race * race * 0.03F) * 0.5F * wind;
            this.torso.xRot += 0.5F * crouch + 0.75F * go - 0.4F * Anim.wobble(rush, end + 2, 0.6F, 0.16F);
            this.head.xRot -= 0.4F * crouch + 0.55F * go;
            this.rig.y += 2.5F * crouch;
            this.head.x += Mth.sin(t * 3.0F) * 0.5F * wind * (1.0F - go);
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].xRot += 0.9F * crouch + 1.5F * go;
                this.arms[i].zRot += dir * (0.5F * crouch + 0.2F * go);
                this.blades[i].xRot += 0.3F * go;
            }
            this.legs[0].xRot += -0.5F * crouch + Mth.cos(rush * 1.5F) * 1.0F * go;
            this.legs[1].xRot += 0.2F * crouch - Mth.cos(rush * 1.5F) * 1.0F * go;
            this.legs[1].yScale -= 0.2F * crouch;
        }
        if (sweep >= 0) {
            float back = Anim.hold(sweep, 0, Clockwretch.SWEEP_WINDUP - 3, Clockwretch.SWEEP_WINDUP - 1, Clockwretch.SWEEP_WINDUP);
            float round = Anim.ramp(sweep, Clockwretch.SWEEP_WINDUP - 2, Clockwretch.SWEEP_WINDUP + 6);
            float spread = Anim.hold(sweep, 4, Clockwretch.SWEEP_WINDUP - 2, Clockwretch.SWEEP_WINDUP + 8, 30);
            this.torso.yRot += 1.1F * back + Mth.TWO_PI * -round + 0.25F * Anim.wobble(sweep, Clockwretch.SWEEP_WINDUP + 6, 0.8F, 0.18F);
            this.needles[0].zRot -= 2.0F * Mth.TWO_PI * round + back * 2.0F;
            this.head.zRot += 0.3F * back - 0.2F * spread;
            this.rig.y += 2.0F * back;
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].zRot += dir * (0.9F * spread);
                this.arms[i].xRot += -0.2F * spread;
                this.blades[i].zRot += -dir * 0.1F * spread;
                this.blades[i].xRot += 0.45F * spread;
            }
        }
        this.hammer.zRot += Mth.sin(t * 4.0F) * 0.75F * ring;
        for (int i = 0; i < 2; i++) {
            this.bells[i].zRot += Mth.sin(t * 4.0F + i * Mth.PI) * 0.12F * ring;
        }

        float lean = Anim.dodge(s);
        this.torso.zRot += 0.4F * lean;
        this.head.zRot -= 0.3F * lean;

        if (dead > 0) {
            // It springs apart.
            float pop = Anim.ramp(dead, 0.0F, 0.5F);
            float fall = Anim.ramp(dead, 0.2F, 0.9F);
            this.needles[0].zRot += 14.0F * pop;
            this.head.y += 9.0F * fall * fall - 4.0F * Anim.hold(dead, 0.0F, 0.15F, 0.2F, 0.4F);
            this.head.x += 8.0F * fall;
            this.head.z -= 3.0F * fall;
            this.head.zRot += 1.5F * fall;
            this.torso.y += 6.0F * fall;
            this.torso.xRot += 0.35F * fall;
            this.torso.zRot -= 0.25F * fall;
            for (int i = 0; i < GEARS; i++) {
                this.gears[i].x += (i == 1 ? 9.0F : -7.0F) * pop;
                this.gears[i].y += -6.0F * pop + 11.0F * fall * fall;
                this.gears[i].xRot += 1.2F * fall;
            }
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.springs[i].yScale += 1.2F * pop;
                this.arms[i].zRot += dir * 0.9F * fall;
                this.arms[i].x -= dir * 2.0F * fall;
                this.bells[i].x -= dir * 3.0F * pop;
                this.legs[i].zRot += dir * 0.9F * fall;
                this.legs[i].y += 4.0F * fall;
            }
        }
    }

    /** The dial glows like a clock at night; brighter the faster it runs. */
    public static double glow(CurseRenderState s) {
        float rush = s.in(Clockwretch.RUSH);
        double g = 0.5 + 0.06 * Mth.sin(s.ageInTicks * Mth.PI / 5.0F);
        if (rush >= 0) {
            g += 0.5 * Anim.hold(rush, 0, Clockwretch.RUSH_WINDUP, Clockwretch.RUSH_WINDUP + Clockwretch.RUSH_TICKS, 60)
                * (0.7 + 0.3 * Mth.sin(rush * rush * 0.03F));
        }
        return g;
    }
}
