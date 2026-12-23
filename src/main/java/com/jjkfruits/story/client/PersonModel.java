package com.jjkfruits.story.client;

import static com.jjkfruits.story.client.PersonMesh.COAT;
import static com.jjkfruits.story.client.PersonMesh.DAIGO;
import static com.jjkfruits.story.client.PersonMesh.ELDER;
import static com.jjkfruits.story.client.PersonMesh.HOODIE;
import static com.jjkfruits.story.client.PersonMesh.ITSUKI;
import static com.jjkfruits.story.client.PersonMesh.MIO;
import static com.jjkfruits.story.client.PersonMesh.OFFICE;
import static com.jjkfruits.story.client.PersonMesh.SETSU;

import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Idle life: Setsu does not move but to bow, Daigo shifts his weight behind folded arms, Mio reads and glances up,
 * Itsuki writes, civilians huddle and only stand up to walk. Arms are {forward, outward, turned in, elbow, elbow in}.
 */
public class PersonModel extends EntityModel<PersonRenderState> {
    private static final float DEG = Mth.PI / 180.0F;

    private final int who;
    private final ModelPart hips;
    private final ModelPart torso;
    private final ModelPart head;
    private final ModelPart[] arms = new ModelPart[2];
    private final ModelPart[] fores = new ModelPart[2];
    private final ModelPart[] legs = new ModelPart[2];
    private final ModelPart[] shins = new ModelPart[2];
    private final ModelPart[] shoes = new ModelPart[2];
    private final Function<String, @Nullable ModelPart> find;

    public PersonModel(ModelPart root, int who) {
        super(root);
        this.who = who;
        this.find = root.createPartLookup();
        this.hips = root.getChild("hips");
        this.torso = this.hips.getChild("torso");
        this.head = this.torso.getChild("head");
        for (int i = 0; i < 2; i++) {
            String side = i == 0 ? "right" : "left";
            this.arms[i] = this.torso.getChild(side + "_arm");
            this.fores[i] = this.arms[i].getChild(side + "_fore");
            this.legs[i] = this.hips.getChild(side + "_leg");
            this.shins[i] = this.legs[i].getChild(side + "_shin");
            this.shoes[i] = this.shins[i].getChild(side + "_shoe");
        }
    }

    private @Nullable ModelPart get(String name) {
        return this.find.apply(name);
    }

    private static float[] arm(float forward, float out, float in, float elbow, float elbowIn) {
        return new float[] {forward, out, in, elbow, elbowIn};
    }

    private static float[] mix(float[] a, float[] b, float t) {
        float[] m = new float[a.length];
        for (int i = 0; i < a.length; i++) {
            m[i] = Mth.lerp(t, a[i], b[i]);
        }
        return m;
    }

    /** 0 outside, 1 between b and c, eased at both ends. */
    private static float hold(float t, float a, float b, float c, float d) {
        return ramp(t, a, b) * (1.0F - ramp(t, c, d));
    }

    private static float ramp(float t, float a, float b) {
        float x = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    @Override
    public void setupAnim(PersonRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks + s.seed * 23.0F;
        float talk = s.talking;
        float walk = Math.min(1.0F, s.walkAnimationSpeed * 1.3F);
        float step = s.walkAnimationPos * 0.6662F;
        float breath = Mth.sin(age * 0.065F);
        float lookY = s.yRot * DEG;
        float lookX = s.xRot * DEG;

        float[] right = arm(0.02F * breath, 0.06F + 0.015F * breath, 0, -0.14F, 0.04F);
        float[] left = arm(-0.02F * breath, 0.06F + 0.015F * breath, 0, -0.14F, 0.04F);
        float huddle = 0.0F;
        float lean = 0.0F;
        float shift = 0.0F;
        float headDown = 0.0F;
        float headTurn = lookY;
        float headTilt = 0.0F;

        switch (this.who) {
            case SETSU -> {
                // hands inside her sleeves; she moves only to bow and to show one hand while speaking
                right = arm(-0.25F, 0, 0.08F, -1.08F, 1.38F);
                left = arm(-0.29F, 0, 0.08F, -0.98F, 1.42F);
                float speak = talk * (0.6F + 0.4F * Mth.sin(age * 0.11F));
                right = mix(right, arm(-0.5F, 0.22F, 0, -1.65F, 0.25F), speak);
                headDown = 0.24F * Mth.sin(Mth.PI * s.notice) * (s.portrait ? 0 : 1);
                lean = 0.05F * Mth.sin(Mth.PI * s.notice) * (s.portrait ? 0 : 1);
                headTilt = 0.05F * Mth.sin(age * 0.021F);
            }
            case DAIGO -> {
                right = arm(-0.5F, -0.02F, 0.16F, -1.3F, 1.52F);
                left = arm(-0.26F, -0.02F, 0.16F, -1.22F, 1.5F);
                shift = Mth.sin(age * 0.028F) * 0.9F;
                // every so often he works at the old burn
                float t = age % 340.0F;
                float rub = hold(t, 230, 250, 310, 330) * (1.0F - talk) * (1.0F - walk);
                right = mix(right, arm(-0.5F, 0.05F, 0.25F, -1.35F, 0.55F), rub);
                left = mix(left, arm(-0.62F, 0, 0.4F, -1.4F, 1.05F + 0.22F * Mth.sin(age * 0.42F)), rub);
                right = mix(right, arm(-0.55F + 0.12F * Mth.sin(age * 0.19F), 0.2F, 0, -1.35F, 0.05F), talk);
                left = mix(left, arm(0.05F, 0.14F, 0, -0.35F, 0.1F), talk);
                headDown = 0.3F * rub - 0.1F * s.notice;
                headTurn = lookY * (1.0F - rub * 0.7F);
            }
            case MIO -> {
                float t = age % 130.0F;
                float glance = Math.max(hold(t, 84, 90, 112, 122), 0.0F);
                float reading = s.portrait ? 0.0F : (1.0F - walk) * (1.0F - talk);
                float flick = hold(age % 71.0F, 58, 62, 63, 68) * reading;
                // the book in the left hand, the right one turning pages
                left = mix(arm(0.04F, 0.1F, 0, -0.2F, 0.05F), arm(-0.22F, 0.03F, 0.1F, -1.05F, 0.55F), reading);
                right = mix(arm(0.12F, 0.5F, 0, -1.3F, 0.75F), arm(-0.18F, 0.06F, 0.18F, -0.95F - 0.2F * flick, 0.7F + 0.45F * flick), reading);
                right = mix(right, arm(-0.6F + 0.18F * Mth.sin(age * 0.23F), 0.25F, 0, -1.4F, -0.1F), talk);
                shift = Mth.sin(age * 0.022F) * 0.6F + 0.5F;
                float down = reading * (1.0F - glance);
                headDown = 0.36F * down;
                headTurn = lookY * (1.0F - down);
                lookX *= 1.0F - down;
                headTilt = 0.09F * (1.0F - down) + 0.02F * breath;
            }
            case ITSUKI -> {
                float t = age % 160.0F;
                float think = hold(t, 108, 118, 146, 158);
                float writing = s.portrait ? 0.0F : (1.0F - walk) * (1.0F - talk);
                float stroke = writing * (1.0F - think) * ramp(Mth.sin(age * 0.13F), -0.7F, -0.2F);
                left = arm(-0.36F, 0.04F, 0.1F, -1.42F, 0.72F);
                right = arm(-0.52F + 0.05F * stroke * Mth.cos(age * 1.3F), 0.06F, 0.15F, -1.3F + 0.07F * stroke * Mth.cos(age * 1.9F),
                    0.78F + 0.16F * stroke * Mth.sin(age * 0.95F));
                // the brush to the chin while the next line is found
                right = mix(right, arm(-0.7F, 0.02F, 0.3F, -2.15F, 0.55F), think * writing);
                if (s.portrait) {
                    left = arm(-0.22F, 0.05F, 0.05F, -1.0F, 0.45F);
                    right = arm(-0.1F, 0.1F, 0, -0.45F, 0.1F);
                }
                right = mix(right, arm(-0.7F + 0.1F * Mth.sin(age * 0.21F), 0.16F, 0, -1.55F, 0.15F), talk);
                float down = writing * (1.0F - think) * (1.0F - 0.75F * s.notice);
                headDown = 0.34F * down - 0.1F * think * writing;
                headTurn = lookY * (1.0F - down * 0.8F) + 0.35F * think * writing;
                lookX *= 1.0F - down;
                lean = 0.05F * writing;
                headTilt = 0.1F * think * writing;
            }
            default -> {
                huddle = s.portrait ? 0.0F : 1.0F - s.calm;
                // on their feet but still wary: hunched, hands close
                switch (this.who) {
                    case OFFICE -> {
                        right = arm(-0.25F, 0.02F, 0.15F, -1.35F, 0.85F);
                        left = arm(0.02F, 0.06F, 0, -0.18F, 0);
                    }
                    case HOODIE -> {
                        right = arm(-0.15F, 0, 0.1F, -0.55F, 0.25F);
                        left = arm(-0.15F, 0, 0.1F, -0.55F, 0.25F);
                    }
                    case COAT -> {
                        right = arm(-0.35F, 0, 0.2F, -1.55F, 0.85F);
                        left = arm(0, 0.16F, 0, -0.3F, 0.1F);
                    }
                    default -> {
                        right = arm(0.12F, 0.08F, 0, -0.35F, 0.1F);
                        left = arm(-0.3F, 0.02F, 0.2F, -1.45F, 0.8F);
                    }
                }
                lean = 0.1F + (this.who == ELDER ? 0.1F : 0);
                float[][] cower = switch (this.who) {
                    case OFFICE -> new float[][] {arm(-0.75F, 0.05F, 0.35F, -1.9F, 0.75F), arm(-1.0F, 0, 0.3F, -1.6F, 0.6F)};
                    case HOODIE -> new float[][] {arm(-2.35F, 0.45F, 0, -1.7F, 0.35F), arm(-2.2F, 0.45F, 0, -1.85F, 0.35F)};
                    case COAT -> new float[][] {arm(-1.05F, 0, 0.45F, -2.2F, 0.35F), arm(-0.55F, 0, 0.35F, -1.5F, 1.35F)};
                    default -> new float[][] {arm(-1.55F, 0.35F, 0, -1.6F, 0.4F), arm(-0.55F, 0.05F, 0.2F, -1.2F, 0.9F)};
                };
                right = mix(right, cower[0], huddle);
                left = mix(left, cower[1], huddle);
                // scanning the street, then over the shoulder
                float scan = Mth.clamp(Mth.sin(age * 0.047F) * 2.2F, -1.0F, 1.0F);
                headTurn = lookY + scan * 0.55F * (s.portrait ? 0.15F : huddle + 0.35F * walk);
                headTilt = 0.14F * huddle * Mth.sin(age * 0.031F);
                headDown = 0.06F;
                shift = Mth.sin(age * 0.05F) * 0.5F * (1.0F - huddle);
            }
        }

        // legs, knees and the drop of the hips
        float bend = huddle * (this.who == ELDER ? 0.75F : 1.05F);
        float knee = bend * 1.8F;
        float drop = 12.0F - 6.0F * Mth.cos(bend) - 6.0F * Mth.cos(knee - bend);
        shift *= 1.0F - walk;
        // (the lift keeps the bent shins out of the ground)
        this.hips.y += drop - 1.2F * huddle - 0.7F * walk * Math.abs(Mth.sin(step));
        this.hips.x += shift;
        this.hips.zRot = -0.035F * shift;
        for (int i = 0; i < 2; i++) {
            float phase = step + i * Mth.PI;
            float thigh = Mth.cos(phase) * 0.85F * walk;
            float flex = Math.max(0.0F, Mth.sin(phase)) * 1.25F * walk;
            // one foot a little ahead in the crouch
            float uneven = huddle * (i == 0 ? 0.12F : -0.08F);
            this.legs[i].xRot = thigh - bend - uneven;
            this.shins[i].xRot = flex + knee + uneven * 1.6F;
            this.shoes[i].xRot = -(this.legs[i].xRot + this.shins[i].xRot) * (1.0F - 0.6F * walk);
            this.legs[i].zRot = -this.hips.zRot + shift / 12.0F + (i == 0 ? 0.03F : -0.03F) + (this.who == DAIGO ? (i == 0 ? 0.06F : -0.06F) : 0.0F);
        }

        float shiver = huddle * Mth.sin(age * 2.7F) * 0.018F;
        this.torso.xRot = lean + 0.42F * huddle + 0.012F * breath + 0.07F * walk;
        this.torso.yRot = 0.09F * walk * Mth.cos(step);
        this.torso.zRot = 0.045F * shift + shiver;

        // arms swing against the legs, less when the hands are busy
        float free = this.who >= OFFICE ? 0.45F : this.who == SETSU || this.who == DAIGO || this.who == ITSUKI ? 0.15F : 0.8F;
        float loose = walk * free;
        right = mix(right, arm(-Mth.cos(step) * 0.8F * walk, 0.08F, 0, -0.45F, 0.05F), loose);
        left = mix(left, arm(Mth.cos(step) * 0.8F * walk, 0.08F, 0, -0.45F, 0.05F), loose);
        for (int i = 0; i < 2; i++) {
            float[] a = i == 0 ? right : left;
            float side = i == 0 ? 1.0F : -1.0F;
            this.arms[i].xRot = a[0] - this.torso.xRot * 0.3F + shiver * side;
            this.arms[i].zRot = a[1] * side;
            this.arms[i].yRot = -a[2] * side;
            this.fores[i].xRot = a[3] + shiver;
            this.fores[i].yRot = -a[4] * side;
            this.arms[i].y -= 0.18F * breath;
        }

        float nod = talk * (Mth.sin(age * 0.47F) * 0.05F + Mth.sin(age * 0.19F) * 0.035F);
        this.head.yRot = headTurn - this.torso.yRot;
        this.head.xRot = lookX + headDown + nod - this.torso.xRot * 0.75F + (huddle * 0.2F);
        this.head.zRot = headTilt - this.torso.zRot - this.hips.zRot;

        this.clothes(age, walk, step, bend, huddle, talk);
    }

    /** Everything that hangs: it lags behind the body and keeps moving a little when the body is still. */
    private void clothes(float age, float walk, float step, float bend, float huddle, float talk) {
        float wind = Mth.sin(age * 0.09F) * 0.025F;
        for (int i = 0; i < 2; i++) {
            String side = i == 0 ? "right" : "left";
            float out = i == 0 ? 1.0F : -1.0F;
            ModelPart tail = get("tail_" + side);
            if (tail != null) {
                tail.xRot = 0.07F + wind * out + walk * (0.42F + 0.16F * Mth.sin(step * 2.0F - 1.0F + i)) + bend * 0.55F;
                tail.zRot = out * (0.03F + 0.05F * walk);
            }
            ModelPart front = get("front_" + side);
            if (front != null) {
                front.xRot = Math.min(this.legs[i].xRot, 0.0F) - 0.04F + wind;
            }
            ModelPart flank = get("side_" + side);
            if (flank != null) {
                flank.xRot = this.legs[i].xRot * 0.55F;
                flank.zRot = out * (0.07F + 0.04F * walk + wind);
            }
        }
        ModelPart skirt = get("skirt");
        if (skirt != null) {
            skirt.xRot = -bend * 0.8F + walk * 0.04F * Mth.sin(step * 2.0F);
            skirt.zRot = walk * 0.06F * Mth.cos(step) - this.hips.zRot;
        }
        ModelPart hem = get("skirt_hem");
        if (hem != null) {
            hem.zRot = walk * 0.07F * Mth.cos(step - 0.8F);
            hem.xRot = walk * 0.09F * Mth.sin(step * 2.0F - 1.0F);
        }
        float swing = wind * 1.6F + walk * 0.2F * Mth.sin(step * 2.0F - 0.7F) + talk * 0.04F * Mth.sin(age * 0.3F);
        for (String name : new String[] {"sash_tail", "scarf_tail", "stole", "ponytail", "tassel", "string_left", "string_right", "tie", "towel"}) {
            ModelPart p = get(name);
            if (p != null) {
                // hanging things stay upright while the torso leans
                p.xRot += swing - (name.equals("ponytail") || name.equals("tassel") ? -0.2F * walk : this.torso.xRot * 0.8F);
                p.zRot += wind + walk * 0.1F * Mth.cos(step - 0.5F);
            }
        }
        for (String name : new String[] {"tuft_left", "tuft_right", "cowlick", "back_tuft", "hair_back", "lock_left", "lock_right"}) {
            ModelPart p = get(name);
            if (p != null) {
                p.zRot += wind * 0.8F;
                p.xRot += walk * 0.12F * Mth.sin(step * 2.0F - 1.2F) + (name.equals("hair_back") ? -this.head.xRot * 0.6F : 0);
            }
        }
        ModelPart scroll = get("scroll_1");
        if (scroll != null) {
            scroll.xRot += walk * 0.35F * Mth.sin(step * 2.0F - 0.5F) + wind;
        }
        ModelPart bag = get("handbag");
        if (bag != null) {
            bag.xRot += walk * 0.2F * Mth.sin(step - 0.6F) - this.torso.xRot * 0.5F;
        }
        ModelPart left = get("page_left");
        ModelPart right = get("page_right");
        if (left != null && right != null) {
            // open while reading, shut when the hand drops
            float open = ramp(-this.fores[1].xRot, 0.6F, 1.35F);
            left.yRot = Mth.lerp(open, 1.5F, 0.32F);
            right.yRot = -left.yRot;
        }
    }
}
