package com.jjkfruits.curse.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.Graveveil;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Graveveil: a mourner three and a half blocks tall that never touches the ground. Its face is a headstone with the name
 * scratched off, unlit candles stand on it, one hand is a long chisel and the other holds a photograph of nobody.
 */
public class GraveveilModel extends EntityModel<CurseRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("graveveil"), "main");

    private static final int STRIPS = 9;
    private static final int TRAILS = 5;
    private static final int CANDLES = 5;
    private static final int STONES = 3;

    private final ModelPart rig;
    private final ModelPart waist;
    private final ModelPart torso;
    private final ModelPart head;
    private final ModelPart lace;
    private final ModelPart crack;
    private final ModelPart[] strips;
    private final ModelPart[] trails;
    private final ModelPart[] flames;
    private final ModelPart[] stones;
    /** Right (chisel), left (photograph). */
    private final ModelPart[] arms = new ModelPart[2];
    private final ModelPart[] fores = new ModelPart[2];
    private final ModelPart[] hands = new ModelPart[2];

    public GraveveilModel(ModelPart root) {
        super(root);
        this.rig = root.getChild("rig");
        this.waist = this.rig.getChild("waist");
        this.torso = this.rig.getChild("torso");
        this.head = this.torso.getChild("neck");
        this.lace = this.head.getChild("lace_front");
        this.crack = this.head.getChild("crack_light");
        this.strips = Skin.all(this.waist, "shroud", STRIPS);
        this.trails = Skin.all(this.head, "veil", TRAILS);
        this.flames = new ModelPart[CANDLES];
        for (int i = 0; i < CANDLES; i++) {
            this.flames[i] = this.head.getChild("wax_" + i).getChild("flame");
        }
        this.stones = Skin.all(this.torso, "rope", STONES);
        for (int i = 0; i < 2; i++) {
            this.arms[i] = this.torso.getChild(i == 0 ? "limb_right" : "limb_left");
            this.fores[i] = this.arms[i].getChild("limb_fore");
            this.hands[i] = this.fores[i].getChild("bone_palm");
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        Skin skin = new Skin(128);
        PartDefinition rig = Skin.joint(mesh.getRoot(), "rig", PartPose.offset(0, 24, 0));
        PartDefinition waist = Skin.joint(rig, "waist", PartPose.offset(0, -31, 0));
        skin.part(waist, "robe_hips", -4.5F, -1, -3, 9, 10, 6, PartPose.ZERO);
        // The skirt is all torn strips, front ones shorter.
        float[][] around = {
            {-3, -3.4F, 0, -0.1F}, {2.6F, -3.6F, 0, -0.14F}, {-5, -1, 1.45F, -0.14F}, {5, -0.5F, -1.45F, -0.16F},
            {-3.4F, 3, 3.14F, -0.16F}, {1.5F, 3.6F, 3.14F, -0.22F}, {4, 2.2F, -2.4F, -0.18F}, {-4.6F, 2, 2.3F, -0.14F}, {0, -2.8F, 0.1F, -0.04F},
        };
        for (int i = 0; i < STRIPS; i++) {
            float[] a = around[i];
            PartDefinition strip = Skin.joint(waist, "shroud_" + i, PartPose.offsetAndRotation(a[0], 1, a[1], 0, a[2], 0));
            PartDefinition up = skin.part(strip, "cloth_up", -3, 0, 0, 6, 14, 0, PartPose.rotation(a[3], 0, 0));
            skin.part(up, "tatter_low" + i % 3, -3, 0, 0, 6, 13 + i % 3 * 2, 0, PartPose.offsetAndRotation(0, 13.5F, 0, -a[3] * 0.4F, 0, 0));
        }

        PartDefinition torso = Skin.joint(rig, "torso", PartPose.offsetAndRotation(0, -31, 0, 0.08F, 0, 0));
        skin.part(torso, "bone_spine", -1.5F, -8, -1, 3, 9, 3, PartPose.ZERO);
        skin.part(torso, "robe_chest", -6, -17, -3, 12, 10, 6, PartPose.ZERO);
        for (int i = 0; i < 3; i++) {
            skin.part(torso, "bone_rib" + i, -4 + i * 0.5F, 0, -0.5F, 8 - i, 1, 1, PartPose.offsetAndRotation(0, -8 + i * 2.1F, -2.2F + i * 0.3F, 0, 0, (i - 1) * 0.06F));
        }
        skin.part(torso, "cloth_yoke", -10, -2, -3.5F, 20, 4, 7, PartPose.offsetAndRotation(0, -16.5F, 0.3F, 0, 0, -0.03F));
        float[][] hung = {{-11.5F, 0.5F, 8}, {-7, 5.5F, 17}, {11.5F, 2, 13}};
        for (int i = 0; i < STONES; i++) {
            float[] h = hung[i];
            PartDefinition rope = skin.part(torso, "rope_" + i, -0.5F, 0, -0.5F, 1, (int) h[2], 1,
                PartPose.offsetAndRotation(h[0], -15.5F, h[1], 0.12F, 0, h[0] * -0.015F));
            PartDefinition slab = skin.part(rope, "stone_tomb" + i, -2.5F, 0, -1, 5, 7, 2, PartPose.offsetAndRotation(0, h[2] - 0.5F, 0, 0, i * 0.5F - 0.4F, i * 0.14F - 0.12F));
            skin.part(slab, "stone_top", -1.5F, -1, -1, 3, 1, 2, PartPose.ZERO);
        }

        PartDefinition head = Skin.joint(torso, "neck", PartPose.offsetAndRotation(0, -18, -0.5F, 0.1F, 0, 0.1F));
        skin.part(head, "bone_neck", -1, -2, -1, 2, 3, 2, PartPose.ZERO);
        skin.part(head, "tomb_face", -4.5F, -12, -3.5F, 9, 11, 5, PartPose.ZERO);
        skin.part(head, "tomb_cap", -3.5F, -14, -3.5F, 7, 2, 5, PartPose.ZERO);
        skin.part(head, "tomb_peak", -2, -15, -3.5F, 4, 1, 5, PartPose.ZERO);
        skin.part(head, "slit_eye", -3, -0.5F, -0.5F, 6, 1, 1, PartPose.offsetAndRotation(0, -8.6F, -3.4F, 0, 0, -0.06F));
        skin.part(head, "crack_light", -4.5F, -7, 0, 9, 14, 0, PartPose.offset(0, -7.5F, -4.1F));
        float[][] wax = {{-3.2F, -13.6F, -1, 3}, {-1, -14.8F, 0.6F, 5}, {1.4F, -14.8F, -1.5F, 2}, {3, -13.5F, 0.3F, 4}, {0.2F, -14.8F, -2.6F, 3}};
        for (int i = 0; i < CANDLES; i++) {
            float[] c = wax[i];
            int h = (int) c[3];
            PartDefinition candle = skin.part(head, "wax_" + i, -0.5F, -h, -0.5F, 1, h, 1, PartPose.offsetAndRotation(c[0], c[1], c[2], 0, 0, c[0] * 0.05F));
            skin.part(candle, "flame", -1.5F, -4, 0, 3, 4, 0, PartPose.offset(0, -h, 0));
        }
        skin.part(head, "cloth_hood", -6, -1, -3, 12, 2, 7, PartPose.offset(0, -13, 0.5F));
        for (int side = -1; side <= 1; side += 2) {
            skin.part(head, "cloth_cheek", -1, 0, -2.5F, 2, 14, 6, PartPose.offsetAndRotation(side * 5.4F, -12.5F, 0, 0, 0, side * -0.1F));
        }
        skin.part(head, "cloth_back", -5.5F, 0, -0.5F, 11, 16, 1, PartPose.offsetAndRotation(0, -12.5F, 2.6F, 0.1F, 0, 0));
        // Black lace over the stone face.
        skin.part(head, "lace_front", -5.5F, 0, 0, 11, 13, 0, PartPose.offsetAndRotation(0, -12.5F, -4.3F, -0.05F, 0, 0));
        float[][] tails = {{-4.5F, 0.35F}, {-2, 0.5F}, {0.5F, 0.3F}, {3, 0.55F}, {5, 0.4F}};
        for (int i = 0; i < TRAILS; i++) {
            PartDefinition a = skin.part(head, "veil_" + i, -2.5F, 0, 0, 5, 12, 0,
                PartPose.offsetAndRotation(tails[i][0], -12, 3.2F + (i % 2) * 0.3F, tails[i][1], tails[i][0] * 0.05F, tails[i][0] * -0.04F));
            PartDefinition b = skin.part(a, "veil_mid", -2.5F, 0, 0, 5, 12, 0, PartPose.offsetAndRotation(0, 11.5F, 0, -0.12F, 0, 0));
            skin.part(b, "tatter_end" + i % 3, -2.5F, 0, 0, 5, 10 + i % 3 * 3, 0, PartPose.offsetAndRotation(0, 11.5F, 0, -0.1F, 0, 0));
        }

        for (int side = -1; side <= 1; side += 2) {
            String n = side < 0 ? "right" : "left";
            PartDefinition arm = skin.part(torso, "limb_" + n, -1.5F, -1, -1.5F, 3, 14, 3,
                PartPose.offsetAndRotation(side * 9.5F, -16, 0, -0.25F, 0, side * -0.18F));
            skin.part(arm, "cloth_sleeve", -2.5F, 0, -2.5F, 5, 9, 5, PartPose.offset(0, -1.5F, 0));
            PartDefinition fore = skin.part(arm, "limb_fore", -1, 0, -1, 2, 14, 2, PartPose.offsetAndRotation(0, 12.5F, 0, -0.55F, 0, side * 0.05F));
            skin.part(fore, "tatter_cuff", -3, 0, 0, 6, 12, 0, PartPose.offsetAndRotation(0, 4, 1.2F, 0.4F, 0, 0));
            PartDefinition palm = skin.part(fore, "bone_palm", -1.5F, 0, -1, 3, 4, 2, PartPose.offset(0, 13.6F, 0));
            for (int k = 0; k < 3; k++) {
                skin.part(palm, "bone_finger" + k, -0.5F, 0, -0.5F, 1, 5 + k % 2, 1, PartPose.offsetAndRotation((k - 1) * 1.1F, 3.6F, -0.3F, -0.35F, 0, (k - 1) * -0.25F));
            }
            if (side < 0) {
                PartDefinition grip = skin.part(palm, "wrap_grip", -1.5F, -2.5F, -1.5F, 3, 5, 3, PartPose.offsetAndRotation(0, 3, -1.6F, -0.45F, 0, 0));
                PartDefinition shaft = skin.part(grip, "iron_shaft", -0.5F, 0, -0.5F, 1, 12, 1, PartPose.offset(0, 2.4F, 0));
                skin.part(shaft, "iron_edge", -1.5F, 0, -0.5F, 3, 5, 1, PartPose.offset(0, 11.6F, 0));
                skin.part(grip, "iron_butt", -2, -2, -2, 4, 2, 4, PartPose.offset(0, -2.4F, 0));
            } else {
                PartDefinition frame = skin.part(palm, "frame_wood", -4, 0, -1, 8, 10, 1, PartPose.offsetAndRotation(0, 2.6F, -1.4F, 0.75F, -0.25F, 0.1F));
                skin.part(frame, "photo_blank", -3, 1, -0.5F, 6, 8, 1, PartPose.offset(0, 0, -0.9F));
            }
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(CurseRenderState s) {
        super.setupAnim(s);
        float t = s.ageInTicks + s.seed;
        float walk = s.walkAnimationPos * 0.3F;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.5F);
        float dead = s.dying();
        float scrape = s.in(Graveveil.SCRAPE);
        float hush = s.in(Graveveil.HUSH);
        float epitaph = s.in(Graveveil.EPITAPH);
        float unveil = s.in(Graveveil.UNVEIL);
        float drift = s.in(Graveveil.DRIFT);
        boolean bare = s.health <= 0.5F;
        // 0 veiled, 1 unveiled. During the transition the veil is thrown back at the end of the wind-up.
        float open = unveil >= 0 ? Anim.ramp(unveil, Graveveil.UNVEIL_WINDUP - 4, Graveveil.UNVEIL_WINDUP + 2) : bare ? 1.0F : 0.0F;

        // It hangs in the air and drifts; cloth moves as if under water.
        float bob = Mth.sin(t * 0.055F);
        this.rig.y += -2.0F - 1.6F * bob;
        float flow = 0.0F;
        float spread = 0.0F;
        this.head.zRot += Mth.sin(t * 0.021F) * 0.16F;
        this.head.yRot += Mth.clamp(s.yRot, -60.0F, 60.0F) * Mth.DEG_TO_RAD * 0.8F;
        this.head.xRot += Mth.clamp(s.xRot, -30.0F, 50.0F) * Mth.DEG_TO_RAD * 0.7F;
        this.torso.xRot += 0.2F * speed;
        flow += speed * 0.55F;
        for (int i = 0; i < 2; i++) {
            float dir = i == 0 ? 1.0F : -1.0F;
            this.arms[i].xRot += 0.25F * speed + Mth.sin(t * 0.05F + i * 2.4F) * 0.07F + Mth.cos(walk + i * Mth.PI) * 0.12F * speed;
            this.arms[i].zRot += dir * (0.06F + 0.05F * bob);
            for (int k = 0; k < 3; k++) {
                this.hands[i].getChild("bone_finger" + k).xRot += Math.max(0.0F, Mth.sin(t * 0.14F - k * 0.8F + i)) * -0.3F;
            }
        }

        if (scrape >= 0) {
            float back = Anim.hold(scrape, 0, Graveveil.SCRAPE_WINDUP - 5, Graveveil.SCRAPE_WINDUP - 1, Graveveil.SCRAPE_WINDUP);
            float cut = Anim.hold(scrape, Graveveil.SCRAPE_WINDUP - 1, Graveveil.SCRAPE_WINDUP + 3, Graveveil.SCRAPE_WINDUP + 9, 40);
            this.torso.yRot += -0.8F * back + 0.9F * cut;
            this.torso.xRot += -0.2F * back + 0.45F * cut;
            this.arms[0].xRot += -1.3F * back - 1.15F * cut;
            this.arms[0].zRot += 1.5F * back - 0.75F * cut;
            this.fores[0].xRot += -0.6F * back + 0.55F * cut;
            this.hands[0].xRot += -0.3F * back - 0.3F * cut;
            this.arms[1].zRot -= 0.5F * cut;
            flow += 0.3F * cut;
            spread += 0.3F * cut;
        }
        if (hush >= 0) {
            float raise = Anim.hold(hush, 0, Graveveil.HUSH_WINDUP - 6, Graveveil.HUSH_WINDUP - 1, Graveveil.HUSH_WINDUP + 1);
            float drop = Anim.hold(hush, Graveveil.HUSH_WINDUP - 1, Graveveil.HUSH_WINDUP + 2, Graveveil.HUSH_WINDUP + 12, 54);
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].zRot += dir * (2.0F * raise + 0.65F * drop);
                this.arms[i].xRot += -0.4F * raise + 0.2F * drop;
                this.fores[i].xRot += 0.4F * raise + 0.45F * drop;
                this.fores[i].zRot += dir * 0.35F * raise;
            }
            this.rig.y += -5.0F * raise + 4.0F * drop;
            this.head.xRot += -0.45F * raise + 0.55F * drop;
            this.torso.xRot += -0.18F * raise + 0.3F * drop;
            spread += 0.5F * raise + 1.0F * drop + 0.25F * Anim.wobble(hush, Graveveil.HUSH_WINDUP + 3, 0.5F, 0.1F);
            this.head.x += Mth.sin(t * 3.1F) * 0.35F * Anim.ramp(hush, 12, Graveveil.HUSH_WINDUP) * (1.0F - drop);
        }
        if (epitaph >= 0) {
            float second = bare ? Graveveil.EPITAPH_WINDUP + 4 + Graveveil.SECOND_WAVE : -100;
            float write = Anim.hold(epitaph, 0, 8, Graveveil.EPITAPH_WINDUP - 7, Graveveil.EPITAPH_WINDUP - 3);
            float lift = Anim.hold(epitaph, Graveveil.EPITAPH_WINDUP - 5, Graveveil.EPITAPH_WINDUP, Graveveil.EPITAPH_WINDUP + 5, Graveveil.EPITAPH_WINDUP + 14);
            if (bare) {
                write += Anim.hold(epitaph, Graveveil.EPITAPH_WINDUP + 6, Graveveil.EPITAPH_WINDUP + 10, second - 6, second - 3);
                lift += Anim.hold(epitaph, second - 5, second, second + 4, second + 10);
            }
            // It bends to the ground and scratches, stroke after stroke.
            this.torso.xRot += 0.55F * write - 0.25F * lift;
            this.head.xRot += 0.2F * write - 0.35F * lift;
            this.arms[0].xRot += (-0.75F + Mth.sin(epitaph * 1.5F) * 0.22F) * write - 2.4F * lift;
            this.arms[0].zRot += -0.2F * write + Mth.cos(epitaph * 1.5F) * 0.14F * write + 0.4F * lift;
            this.fores[0].xRot += -0.2F * write + 0.3F * lift;
            this.arms[1].xRot += -0.5F * write - 2.2F * lift;
            this.arms[1].zRot += -0.45F * lift;
            this.rig.y += 3.5F * write - 3.5F * lift;
            spread += 0.35F * lift;
        }
        if (unveil >= 0) {
            float curl = Anim.hold(unveil, 0, 10, Graveveil.UNVEIL_WINDUP - 6, Graveveil.UNVEIL_WINDUP);
            float burst = Anim.hold(unveil, Graveveil.UNVEIL_WINDUP - 3, Graveveil.UNVEIL_WINDUP + 1, Graveveil.UNVEIL_WINDUP + 10, 52);
            this.torso.xRot += 0.65F * curl - 0.35F * burst;
            this.head.xRot += 0.5F * curl - 0.6F * burst;
            this.head.x += Mth.sin(t * 3.4F) * 0.7F * curl;
            this.torso.zRot += Mth.sin(t * 2.6F) * 0.06F * curl;
            this.rig.y += 5.0F * curl - 6.0F * burst;
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].xRot += -1.9F * curl - 0.3F * burst;
                this.arms[i].zRot += dir * (-0.35F * curl + 1.25F * burst);
                this.fores[i].xRot += -1.0F * curl + 0.45F * burst;
            }
            spread += -0.25F * curl + 1.1F * burst;
        }
        if (drift >= 0) {
            float draw = Anim.hold(drift, 0, Graveveil.DRIFT_WINDUP - 5, Graveveil.DRIFT_WINDUP - 2, Graveveil.DRIFT_WINDUP);
            float glide = Anim.hold(drift, Graveveil.DRIFT_WINDUP - 1, Graveveil.DRIFT_WINDUP + 3, Graveveil.DRIFT_WINDUP + Graveveil.DRIFT_TICKS,
                Graveveil.DRIFT_WINDUP + Graveveil.DRIFT_TICKS + 8);
            this.torso.xRot += -0.35F * draw + 0.85F * glide;
            this.head.xRot += 0.2F * draw - 0.7F * glide;
            this.rig.y += -3.0F * draw + 2.0F * glide;
            this.rig.z += 3.0F * draw;
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].xRot += -0.9F * draw + 1.0F * glide;
                this.arms[i].zRot += dir * (-0.4F * draw + 0.55F * glide);
                this.fores[i].xRot += -1.1F * draw + 0.4F * glide;
            }
            flow += 1.0F * glide;
        }

        // Unveiled: the lace flies up and back, the candles burn, light breaks through the stone.
        this.lace.xRot += -2.55F * open + Mth.sin(t * 0.07F) * 0.035F - flow * 0.3F;
        this.lace.z += 0.5F * open;
        this.crack.visible = open > 0.05F;
        this.crack.yScale = Math.max(0.05F, open);
        for (int i = 0; i < CANDLES; i++) {
            this.flames[i].visible = open > 0.5F;
            this.flames[i].yScale = 1.0F + 0.3F * Mth.sin(t * 0.9F + i * 1.9F);
            this.flames[i].xScale = 1.0F + 0.15F * Mth.sin(t * 1.3F + i);
            this.flames[i].yRot += i * 0.7F;
        }

        for (int i = 0; i < STRIPS; i++) {
            ModelPart up = this.strips[i].getChild("cloth_up");
            float facing = Mth.cos(this.strips[i].yRot);
            float wave = Mth.sin(t * 0.08F - i * 1.3F);
            // Front strips trail into the legs, back strips stream behind.
            up.xRot += 0.07F * wave - 0.75F * spread + flow * facing * 0.65F;
            up.getChild("tatter_low" + i % 3).xRot += 0.12F * Mth.sin(t * 0.08F - i * 1.3F - 1.2F) - 0.25F * spread + flow * facing * 0.4F;
        }
        for (int i = 0; i < TRAILS; i++) {
            ModelPart a = this.trails[i];
            ModelPart b = a.getChild("veil_mid");
            a.xRot += 0.08F * Mth.sin(t * 0.06F - i) + 0.8F * flow + 0.7F * spread + 0.3F * open;
            a.zRot += (i - 2) * -0.14F * (spread + 0.5F * open);
            b.xRot += 0.13F * Mth.sin(t * 0.06F - i - 1.1F) + 0.2F * flow;
            b.getChild("tatter_end" + i % 3).xRot += 0.18F * Mth.sin(t * 0.06F - i - 2.2F) + 0.2F * flow;
        }
        for (int i = 0; i < STONES; i++) {
            this.stones[i].xRot += Mth.sin(t * 0.045F + i * 2.0F) * 0.09F + flow * 0.5F - this.torso.xRot * 0.8F + spread * 0.4F;
            this.stones[i].zRot += Mth.cos(t * 0.04F + i * 1.3F) * 0.08F + (i - 1) * -0.35F * spread;
        }

        float lean = Anim.dodge(s);
        this.rig.zRot += 0.2F * lean;
        this.rig.x += 3.0F * lean;

        if (dead > 0) {
            // The stone tips forward and everything it wore comes down around it.
            float give = Anim.ramp(dead, 0.0F, 0.5F);
            float fall = Anim.ramp(dead, 0.2F, 1.0F);
            this.rig.y += 2.0F * give;
            this.torso.y += 19.0F * fall * fall;
            this.torso.xRot += 0.6F * give + 0.5F * fall;
            this.waist.y += 19.0F * fall * fall;
            this.waist.yScale = 1.0F - 0.72F * fall;
            this.head.xRot += 0.5F * fall;
            this.head.zRot += 0.7F * fall;
            this.head.y += 2.0F * fall;
            this.head.z -= 5.0F * fall;
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].zRot += dir * 1.45F * give;
                this.arms[i].xRot -= 1.3F * fall;
                this.fores[i].xRot -= 0.5F * fall;
            }
            for (ModelPart strip : this.strips) {
                strip.getChild("cloth_up").xRot -= 1.35F * fall;
            }
            for (ModelPart trail : this.trails) {
                trail.xRot += 1.0F * fall;
            }
        }
    }

    /** A thin line where the eyes should be; unveiled it burns. */
    public static double glow(CurseRenderState s) {
        float t = s.ageInTicks + s.seed;
        float unveil = s.in(Graveveil.UNVEIL);
        float hush = s.in(Graveveil.HUSH);
        double g = s.health <= 0.5F ? 0.85 + 0.15 * Mth.sin(t * 0.4F) : 0.4 + 0.12 * Mth.sin(t * 0.06F);
        if (unveil >= 0) {
            g = Math.max(g * Anim.ramp(unveil, 20, Graveveil.UNVEIL_WINDUP), 0.4);
        }
        // Everything goes dark as it takes the light.
        return hush >= 0 ? g * (1.0 - Anim.hold(hush, 0, Graveveil.HUSH_WINDUP, Graveveil.HUSH_WINDUP + 16, 52)) : g;
    }
}
