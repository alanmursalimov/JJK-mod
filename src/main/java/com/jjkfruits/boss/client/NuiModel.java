package com.jjkfruits.boss.client;

import static com.jjkfruits.boss.client.BossAnim.hold;
import static com.jjkfruits.boss.client.BossAnim.ramp;
import static com.jjkfruits.boss.client.BossAnim.ring;
import static com.jjkfruits.boss.client.BossAnim.snap;
import static com.jjkfruits.boss.client.BossAnim.turn;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.boss.Nui;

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
 * Nui: a dressmaker's dummy that got up. A porcelain face in three pieces, sewn together a little wrong; a neck like a
 * thread spool, a pin cushion for a shoulder, needles for fingers and scissor blades for legs under a skirt of many
 * cloths. Two more pairs of arms are folded on her back until the face comes off. Texture layout 128x128, drawn at
 * double size; the cloth decoy uses the same model with its own picture.
 */
public class NuiModel extends EntityModel<BossRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("nui"), "main");

    private static final Boxes BOX = new Boxes()
        .box("corset", 4, 0, 6, 10, 4)
        .box("bust", 50, 16, 8, 5, 5)
        .box("ruff", 34, 36, 7, 2, 6)
        .box("disc", 0, 45, 4, 1, 4)
        .box("reel", 72, 36, 2, 5, 2)
        .box("skull", 42, 0, 6, 7, 6)
        .box("shard0", 96, 36, 4, 5, 1)
        .box("shard1", 106, 36, 4, 5, 1)
        .box("shard2", 30, 45, 7, 4, 1)
        .box("pin", 26, 45, 1, 4, 1)
        .box("hair", 100, 0, 7, 4, 7)
        .box("backhair", 0, 27, 7, 7, 2)
        .box("bun", 30, 16, 5, 5, 5)
        .box("knit", 0, 0, 1, 15, 1)
        .box("lock", 24, 0, 2, 11, 3)
        .box("strand", 74, 0, 3, 12, 0)
        .box("cushion", 76, 16, 6, 4, 6)
        .box("puff", 0, 16, 5, 5, 6)
        .box("upper", 80, 0, 2, 10, 2)
        .box("sleeve", 100, 16, 3, 7, 3)
        .box("fore", 34, 0, 2, 11, 2)
        .box("hand", 16, 45, 3, 3, 2)
        .box("needle0", 92, 36, 1, 5, 1)
        .box("needle1", 68, 36, 1, 6, 1)
        .box("thin", 22, 16, 2, 9, 2)
        .box("skirt0", 82, 27, 6, 8, 1)
        .box("skirt1", 96, 27, 6, 8, 1)
        .box("skirt2", 110, 27, 6, 8, 1)
        .box("skirt3", 0, 36, 6, 8, 1)
        .box("hem0", 18, 27, 7, 8, 1)
        .box("hem1", 34, 27, 7, 8, 1)
        .box("hem2", 50, 27, 7, 8, 1)
        .box("hem3", 66, 27, 7, 8, 1)
        .box("apron", 88, 0, 6, 11, 0)
        .box("tape", 14, 36, 2, 9, 0)
        .box("blade", 66, 0, 3, 11, 1)
        .box("tip", 112, 16, 2, 9, 1)
        .box("spool", 80, 36, 3, 4, 3)
        .box("dollhead", 18, 36, 4, 4, 4)
        .box("dollarm", 60, 36, 2, 5, 2)
        .box("string", 116, 36, 1, 6, 0);

    private static final int PANELS = 8;

    private final ModelPart rig;
    private final ModelPart torso;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart mask;
    private final ModelPart eyes;
    private final ModelPart lock;
    private final ModelPart bun;
    private final ModelPart[] strands = new ModelPart[3];
    private final ModelPart[] panels = new ModelPart[PANELS];
    private final ModelPart apron;
    private final ModelPart[] tapes = new ModelPart[2];
    private final ModelPart[] toys = new ModelPart[3];
    private final ModelPart[] legs = new ModelPart[2];
    /** Pairs from the front pair down: right, left, right, left ... */
    private final ModelPart[] arms = new ModelPart[6];
    private final ModelPart[] fores = new ModelPart[6];
    private final ModelPart[] hands = new ModelPart[6];
    private final ModelPart[][] fingers = new ModelPart[6][4];
    private final boolean real;

    /** @param real false for the cloth copies */
    public NuiModel(ModelPart root, boolean real) {
        super(root);
        this.real = real;
        this.rig = root.getChild("rig");
        this.torso = this.rig.getChild("torso");
        this.neck = this.torso.getChild("neck");
        this.head = this.neck.getChild("head");
        this.mask = this.head.getChild("mask");
        this.eyes = this.head.getChild("eyes");
        this.apron = this.rig.getChild("apron");
        this.lock = this.head.getChild("lock");
        this.bun = this.head.getChild("bun");
        for (int i = 0; i < 3; i++) {
            this.strands[i] = this.head.getChild("strand" + i);
            this.toys[i] = this.rig.getChild("toy" + i);
        }
        for (int i = 0; i < PANELS; i++) {
            this.panels[i] = this.rig.getChild("panel" + i);
        }
        for (int i = 0; i < 2; i++) {
            this.tapes[i] = this.torso.getChild("tape" + i);
            this.legs[i] = this.rig.getChild("leg" + i);
        }
        for (int i = 0; i < 6; i++) {
            this.arms[i] = this.torso.getChild("arm" + i);
            this.fores[i] = this.arms[i].getChild("fore");
            this.hands[i] = this.fores[i].getChild("hand");
            for (int k = 0; k < 4; k++) {
                this.fingers[i][k] = this.hands[i].getChild("finger" + k);
            }
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rig = mesh.getRoot().addOrReplaceChild("rig", CubeListBuilder.create(), PartPose.offset(0, 4, 0));
        PartDefinition torso = rig.addOrReplaceChild("torso",
            BOX.add(BOX.add(BOX.one("corset", -3, -10, -2), "bust", -4, -13.5F, -2.8F), "ruff", -3.5F, -15, -3), PartPose.rotation(0.1F, 0, 0));

        // A neck like a reel of red thread, and a head that is always a little to one side.
        PartDefinition neck = torso.addOrReplaceChild("neck",
            BOX.add(BOX.add(BOX.one("disc", -2, -1.5F, -2), "reel", -1, -6, -1, 0.3F, false), "disc", -2, -6.8F, -2), PartPose.offsetAndRotation(0, -14.4F, 0, 0.12F, 0, -0.06F));
        PartDefinition head = neck.addOrReplaceChild("head",
            BOX.add(BOX.one("skull", -3, -7, -3), "hair", -3.5F, -8.4F, -2.6F), PartPose.offsetAndRotation(0, -6.6F, 0, -0.1F, 0, 0.17F));
        head.addOrReplaceChild("backhair", BOX.one("backhair", -3.5F, 0, 0), PartPose.offsetAndRotation(0, -5.4F, 2.4F, 0.1F, 0, 0));
        PartDefinition mask = head.addOrReplaceChild("mask", CubeListBuilder.create(), PartPose.offset(0, -3.6F, -3.1F));
        // Three pieces of the same face. Whoever put them back together had seen it only once.
        mask.addOrReplaceChild("shard0", BOX.one("shard0", -4, -5, -1), PartPose.offsetAndRotation(0.1F, 0.6F, -0.1F, 0.03F, 0.09F, 0.05F));
        mask.addOrReplaceChild("shard1", BOX.one("shard1", 0, -5, -1), PartPose.offsetAndRotation(0.2F, 1.3F, -0.25F, -0.05F, -0.12F, -0.1F));
        mask.addOrReplaceChild("shard2", BOX.one("shard2", -3.5F, 0, -1), PartPose.offsetAndRotation(-0.2F, 0.7F, 0, 0.12F, 0.05F, 0.06F));
        // What looks out when the face is off: pins, pushed in from behind.
        PartDefinition eyes = head.addOrReplaceChild("eyes", CubeListBuilder.create(), PartPose.offset(0, -3.6F, -3.0F));
        float[][] pins = {{-1.6F, -1.4F, 0.15F, 0.1F}, {1.5F, -1.9F, -0.12F, 0.2F}, {0.2F, -0.4F, 0, -0.1F}, {2.2F, 0.2F, -0.3F, 0}, {-2.1F, 0.7F, 0.3F, -0.05F}};
        for (int i = 0; i < pins.length; i++) {
            eyes.addOrReplaceChild("pin" + i, BOX.one("pin", -0.5F, -4, -0.5F), PartPose.offsetAndRotation(pins[i][0], pins[i][1], 1.0F, Mth.HALF_PI + pins[i][3], 0, pins[i][2]));
        }
        PartDefinition bun = head.addOrReplaceChild("bun", BOX.one("bun", -2.5F, -4.5F, -2.0F), PartPose.offsetAndRotation(1.0F, -7.4F, 2.2F, -0.3F, 0, 0.2F));
        bun.addOrReplaceChild("knit0", BOX.add(CubeListBuilder.create(), "knit", -0.5F, -8, -0.5F, -0.12F, false), PartPose.offsetAndRotation(0, -2, 0.4F, 0.25F, 0, 1.05F));
        bun.addOrReplaceChild("knit1", BOX.add(CubeListBuilder.create(), "knit", -0.5F, -9, -0.5F, -0.12F, true), PartPose.offsetAndRotation(0, -2.4F, 0.2F, -0.1F, 0, -0.75F));
        head.addOrReplaceChild("lock", BOX.one("lock", 0, 0, -1.5F), PartPose.offsetAndRotation(2.4F, -7.0F, -1.9F, -0.05F, 0, -0.06F));
        float[][] hair = {{-3.2F, 1.0F, 0.9F}, {-1.2F, 3.9F, 0.1F}, {2.2F, 3.8F, -0.2F}};
        for (int i = 0; i < 3; i++) {
            head.addOrReplaceChild("strand" + i, BOX.hang("strand", i == 1), PartPose.offsetAndRotation(hair[i][0], -2.0F, hair[i][1], 0.05F, hair[i][2], 0));
        }

        // Left shoulder: a pin cushion. Right shoulder: a sleeve from a child's dress.
        PartDefinition cushion = torso.addOrReplaceChild("cushion", BOX.one("cushion", -3, -2.4F, -3), PartPose.offsetAndRotation(5.2F, -13.2F, 0, 0, 0.2F, 0.22F));
        float[][] stuck = {{-1.4F, -1.2F, -0.3F, -0.25F}, {1.2F, -1.6F, 0.35F, 0.3F}, {0.4F, 1.4F, 0.1F, -0.3F}, {2.0F, 1.0F, 0.6F, 0.15F}, {-1.8F, 1.6F, -0.5F, -0.4F}};
        for (int i = 0; i < stuck.length; i++) {
            cushion.addOrReplaceChild("pin" + i, BOX.add(CubeListBuilder.create(), "pin", -0.5F, -4, -0.5F, -0.1F, false), PartPose.offsetAndRotation(stuck[i][0], -1.6F, stuck[i][1], stuck[i][3], 0, stuck[i][2]));
        }
        torso.addOrReplaceChild("puff", BOX.one("puff", -2.5F, -2.5F, -3), PartPose.offsetAndRotation(-5.0F, -12.4F, 0, 0, 0, -0.18F));

        float[][] shoulder = {{4.9F, -11.8F, 0}, {3.6F, -8.6F, 1.6F}, {3.0F, -5.0F, 1.8F}};
        for (int i = 0; i < 6; i++) {
            float s = i % 2 == 0 ? -1.0F : 1.0F;
            int pair = i / 2;
            PartDefinition arm = torso.addOrReplaceChild("arm" + i,
                pair == 0 ? BOX.add(BOX.hang("upper", i == 1), "sleeve", -1.5F, 1.5F, -1.5F, i == 0 ? 0.35F : 0.1F, i == 1) : BOX.hang("thin", i % 2 == 1),
                PartPose.offsetAndRotation(s * shoulder[pair][0], shoulder[pair][1], shoulder[pair][2], 0, 0, s * -0.1F));
            PartDefinition fore = arm.addOrReplaceChild("fore", pair == 0 ? BOX.hang("fore", i == 1) : BOX.hang("thin", -0.15F, i % 2 == 0), PartPose.offset(0, pair == 0 ? 9.4F : 8.5F, 0));
            PartDefinition hand = fore.addOrReplaceChild("hand", BOX.add(CubeListBuilder.create(), "hand", -1.5F, 0, -1, pair == 0 ? 0.0F : -0.3F, i % 2 == 1),
                PartPose.offset(0, pair == 0 ? 10.6F : 8.4F, 0));
            for (int k = 0; k < 4; k++) {
                float size = pair == 0 ? -0.2F : -0.27F;
                PartDefinition finger = hand.addOrReplaceChild("finger" + k, BOX.hang("needle0", size, k % 2 == 0),
                    k < 3 ? PartPose.offsetAndRotation((k - 1) * 1.15F, 2.5F, -0.2F, -0.18F, 0, (k - 1) * -0.14F) : PartPose.offsetAndRotation(s * -1.2F, 1.0F, 0, -0.5F, 0, s * 0.7F));
                finger.addOrReplaceChild("tip", BOX.hang("needle1", size - 0.08F, k % 2 == 1), PartPose.offsetAndRotation(0, 4.5F, 0, 0.25F, 0, 0));
            }
        }

        // Eight panels out of four cloths; each falls in two folds.
        for (int i = 0; i < PANELS; i++) {
            float a = i * Mth.TWO_PI / PANELS;
            PartDefinition panel = rig.addOrReplaceChild("panel" + i, BOX.one("skirt" + i % 4, -3, 0, -0.5F),
                PartPose.offsetAndRotation(-Mth.sin(a) * 1.9F, -0.8F, -Mth.cos(a) * 1.7F, 0, a, 0));
            // Turned first around the waist, then lifted outwards.
            panel.addOrReplaceChild("hem", BOX.one("hem" + (i * 3 + 1) % 4, -3.5F, 0, -0.5F), PartPose.offset(0, 7.6F, 0));
        }
        rig.addOrReplaceChild("apron", BOX.one("apron", -3, 0, 0), PartPose.offsetAndRotation(0.6F, -0.6F, -3.0F, -0.3F, 0, 0.05F));
        for (int i = 0; i < 2; i++) {
            PartDefinition tape = torso.addOrReplaceChild("tape" + i, BOX.hang("tape", i == 1), PartPose.offsetAndRotation(i == 0 ? -2.2F : 2.4F, -14.0F, -3.3F, -0.05F, 0, i == 0 ? 0.08F : -0.05F));
            if (i == 0) {
                tape.addOrReplaceChild("end", BOX.hang("tape", true), PartPose.offsetAndRotation(0, 9, 0, 0, 0, -0.1F));
            }
            PartDefinition leg = rig.addOrReplaceChild("leg" + i, BOX.hang("blade", i == 1), PartPose.offsetAndRotation(i == 0 ? -1.3F : 1.3F, 0.5F, i == 0 ? -0.3F : 0.7F, 0, 0, i == 0 ? 0.05F : -0.05F));
            leg.addOrReplaceChild("shin", BOX.hang("tip", i == 1), PartPose.offset(0, 10.6F, 0));
        }
        // Things she kept: a doll's head upside down, a doll's arm, a reel of thread.
        PartDefinition toy0 = rig.addOrReplaceChild("toy0", BOX.hang("string", false), PartPose.offset(4.4F, 0.5F, -1.6F));
        toy0.addOrReplaceChild("end", BOX.one("dollhead", -2, 0, -2), PartPose.offsetAndRotation(0, 5.8F, 0, 0.1F, 0.5F, 0));
        PartDefinition toy1 = rig.addOrReplaceChild("toy1", BOX.hang("string", true), PartPose.offset(3.2F, 0.5F, 3.0F));
        toy1.addOrReplaceChild("end", BOX.hang("dollarm", false), PartPose.offsetAndRotation(0, 3.8F, 0, 0, 0.4F, 0.2F));
        PartDefinition toy2 = rig.addOrReplaceChild("toy2", CubeListBuilder.create(), PartPose.offset(-4.4F, 0.2F, -1.0F));
        toy2.addOrReplaceChild("end", BOX.one("spool", -1.5F, 0, -1.5F), PartPose.offsetAndRotation(0, 0.5F, 0, 0, 0, 0.3F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(BossRenderState s) {
        super.setupAnim(s);
        float t = s.ageInTicks + s.seed;
        float walk = s.walkAnimationPos * 0.6F;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.6F);
        float changing = this.real && s.action == Nui.PHASE && s.deathTime <= 0 ? s.actionTicks : -1.0F;
        // How far the four hidden arms are out.
        float many = !this.real || !s.phase2 ? 0.0F : changing >= 0 ? ramp(changing, Nui.UNMASK, Nui.UNMASK + 18) : 1.0F;
        boolean faceOff = this.real && s.phase2 && (changing < 0 || changing > Nui.UNMASK + 10);
        this.mask.visible = !faceOff;
        this.eyes.visible = this.real && s.phase2 && (changing < 0 || changing > Nui.UNMASK);
        for (int i = 2; i < 6; i++) {
            this.arms[i].visible = many > 0;
        }

        // Scissor legs: open, close, open. The rest of her glides above them.
        for (int i = 0; i < 2; i++) {
            float phase = walk + (i == 0 ? 0 : Mth.PI);
            this.legs[i].xRot += Mth.cos(phase) * 0.62F * speed + (i == 0 ? -0.07F : 0.07F);
            this.legs[i].getChild("shin").xRot += Math.max(0.0F, Mth.sin(phase)) * 0.35F * speed;
        }
        float breath = Mth.sin(t * 0.07F);
        this.rig.y += breath * 0.3F - Math.abs(Mth.sin(walk)) * 0.8F * speed;
        this.rig.xRot += 0.1F * speed;
        this.torso.zRot += 0.03F * Mth.sin(t * 0.045F) + 0.03F * Mth.cos(walk) * speed;
        this.torso.xRot += 0.015F * breath + 0.18F * many * (1 + 0.15F * Mth.sin(t * 0.2F));

        // The head looks, tilts, and now and then turns a little further than a head should.
        float yaw = Mth.clamp(s.yRot, -75.0F, 75.0F) * Mth.DEG_TO_RAD;
        float pitch = Mth.clamp(s.xRot, -40.0F, 40.0F) * Mth.DEG_TO_RAD;
        float curious = ramp(Mth.sin(t * 0.021F) * Mth.sin(t * 0.013F + 1), 0.35F, 0.7F);
        this.neck.yRot += yaw * 0.4F;
        this.head.yRot += yaw * 0.55F;
        this.head.xRot += pitch * 0.8F - 0.1F * many;
        this.head.zRot += 0.32F * curious + 0.03F * Mth.sin(t * 0.09F) + many * 0.14F * Mth.sin(t * 0.37F) * Mth.sin(t * 0.11F);
        this.lock.xRot += 0.05F * Mth.sin(t * 0.08F) + 0.25F * speed;
        this.lock.zRot -= this.head.zRot * 0.6F;
        this.bun.zRot += 0.03F * Mth.sin(t * 0.13F);
        for (int i = 0; i < 3; i++) {
            this.strands[i].xRot += 0.07F * Mth.sin(t * 0.07F + i * 2) + 0.4F * speed;
            this.strands[i].zRot -= this.head.zRot * 0.7F;
        }

        // Cloth: a wave runs around the skirt, and it trails behind every step.
        for (int i = 0; i < PANELS; i++) {
            float a = i * Mth.TWO_PI / PANELS;
            float wave = Mth.sin(t * 0.085F + a * 2);
            float drag = Mth.cos(a) * 0.3F * speed;
            this.panels[i].xRot += -0.3F - 0.03F * wave + drag - 0.05F * Math.abs(Mth.cos(walk + a)) * speed;
            this.panels[i].getChild("hem").xRot += 0.13F - 0.07F * Mth.sin(t * 0.085F + a * 2 - 0.9F) + drag * 0.8F + 0.1F * Mth.sin(walk * 2 + a) * speed;
        }
        for (int i = 0; i < 2; i++) {
            this.tapes[i].xRot += 0.05F * Mth.sin(t * 0.08F + i) + 0.15F * speed;
            this.tapes[i].zRot += 0.04F * Mth.sin(t * 0.06F + i * 2);
        }
        for (int i = 0; i < 3; i++) {
            this.toys[i].xRot += -0.18F + 0.09F * Mth.sin(t * 0.09F + i * 1.7F) + 0.3F * Mth.sin(walk + i) * speed;
            this.toys[i].zRot += (i == 2 ? 0.25F : -0.3F) + 0.08F * Mth.sin(t * 0.07F + i);
        }

        // At rest she folds her hands like a shop assistant and lets the needles tick against each other.
        for (int i = 0; i < 2; i++) {
            float dir = i == 0 ? 1.0F : -1.0F;
            turn(this.arms[i], -0.05F + 0.15F * Mth.cos(walk + (i == 0 ? Mth.PI : 0)) * speed, 0, dir * (0.34F + 0.02F * breath));
            turn(this.fores[i], -1.35F + 0.03F * breath, 0, dir * -0.75F);
            turn(this.hands[i], 0.3F, 0, dir * -0.35F);
        }
        for (int i = 2; i < 6; i++) {
            float dir = i % 2 == 0 ? 1.0F : -1.0F;
            boolean upperPair = i < 4;
            // Unfold with a jerk, one after the other, and then never hold still.
            float out = many;
            float twitch = Mth.sin(t * 0.19F + i * 1.9F) * 0.1F + (Mth.sin(t * 0.05F + i * 2.3F) > 0.86F ? 0.12F * Mth.sin(t * 2.1F) : 0.0F);
            turn(this.arms[i], (upperPair ? -0.75F : -0.35F) * out + 1.1F * (1 - out) + twitch * out, 0, dir * ((upperPair ? 1.75F : 1.05F) * out + twitch));
            turn(this.fores[i], (upperPair ? -0.9F : -1.15F) * out - 2.3F * (1 - out), 0, dir * (upperPair ? 0.55F : 0.1F) * out);
            this.hands[i].xRot += 0.35F * out + twitch;
        }
        for (int i = 0; i < 6; i++) {
            for (int k = 0; k < 4; k++) {
                float tick = Math.max(0.0F, Mth.sin(t * 0.23F + k * 1.1F + i * 0.7F)) * 0.16F;
                this.fingers[i][k].xRot -= tick;
                this.fingers[i][k].getChild("tip").xRot += tick * 1.4F;
            }
        }

        if (s.deathTime > 0) {
            this.die(s.deathTime, t);
            return;
        }
        this.act(s, s.action, s.actionTicks, 1.0F, many);
        float old = 1.0F - ramp(s.actionTicks, 0, 5);
        if (old > 0 && s.previous != s.action) {
            this.act(s, s.previous, s.previousTicks, old, many);
        }
    }

    /** Adds the pose of an action at time t, w = how much of it. */
    private void act(BossRenderState s, int action, float t, float w, float many) {
        float age = s.ageInTicks;
        switch (action) {
            case Nui.DODGE -> {
                // Bends out of the way like a sheet on a line.
                float d = hold(t, 0, 2, 5, 9) * w;
                turn(this.torso, -0.55F * d, 0.35F * d, 0.4F * d);
                this.rig.zRot -= 0.25F * d;
                this.head.zRot -= 0.35F * d;
                this.open(0, 1.0F * d, -0.4F * d);
                this.open(1, 1.2F * d, -0.2F * d);
                this.skirt(0.45F * d);
            }
            case Nui.GUARD -> {
                float g = hold(t, 0, 3, 13, 19) * w;
                for (int i = 0; i < 2; i++) {
                    float dir = i == 0 ? 1.0F : -1.0F;
                    turn(this.arms[i], -1.7F * g, 0, dir * -0.35F * g);
                    turn(this.fores[i], -0.5F * g, 0, dir * 0.15F * g);
                    this.spread(i, 0.3F * g);
                }
                this.torso.xRot += 0.25F * g;
                this.head.xRot += 0.35F * g;
                this.rig.y += 2.0F * g;
            }
            case Nui.STAGGER -> {
                float k = hold(t, 0, 8, 50, 62) * w;
                float sway = Mth.sin(t * 0.13F) * k;
                this.kneel(k);
                turn(this.torso, 0.55F * k, 0.1F * sway, 0.12F * sway);
                turn(this.head, 0.45F * k, 0.2F * sway, 0.35F * k + 0.15F * Mth.sin(t * 0.13F - 0.8F) * k);
                for (int i = 0; i < 2; i++) {
                    turn(this.arms[i], -0.3F * k, 0, i == 0 ? 0.25F * k : -0.1F * k);
                    this.fores[i].xRot += (i == 0 ? 0.1F : -0.3F) * k;
                }
                for (int i = 2; i < 6; i++) {
                    turn(this.arms[i], 0.1F * k, 0, (i % 2 == 0 ? -0.3F : 0.3F) * k);
                }
            }
            case Nui.PHASE -> {
                // Both hands to her face; it comes away; the rest of her unfolds behind it.
                float reach = hold(t, 0, 12, Nui.UNMASK + 8, Nui.UNMASK + 20) * w;
                float lift = ramp(t, Nui.UNMASK - 3, Nui.UNMASK + 10);
                float rise = hold(t, Nui.UNMASK + 8, Nui.UNMASK + 20, 46, Nui.PHASE_TICKS) * w;
                turn(this.torso, 0.3F * reach - 0.35F * rise, 0, 0);
                turn(this.head, 0.35F * reach - 0.45F * rise, 0, -0.25F * reach + 0.3F * rise * Mth.sin(age * 0.9F));
                for (int i = 0; i < 2; i++) {
                    float dir = i == 0 ? 1.0F : -1.0F;
                    turn(this.arms[i], -1.45F * reach - 0.7F * lift * reach - 0.4F * rise, 0, dir * (-0.3F * reach + 1.0F * rise));
                    turn(this.fores[i], -0.85F * reach + 0.5F * lift * reach + 0.2F * rise, 0, dir * (0.25F * reach + 0.6F * rise));
                    this.spread(i, 0.4F * reach + 0.5F * rise);
                }
                this.mask.z -= 5.0F * lift;
                this.mask.y += 1.5F * lift + 0.12F * Math.max(0, t - Nui.UNMASK - 2) * Math.max(0, t - Nui.UNMASK - 2);
                this.mask.xRot += 0.7F * lift;
                for (int i = 0; i < 3; i++) {
                    ModelPart shard = this.mask.getChild("shard" + i);
                    shard.x += (i - 1) * 2.2F * lift;
                    shard.zRot += (i - 1) * 0.8F * lift;
                }
                this.rig.y -= 2.0F * rise;
                this.skirt(0.35F * rise);
            }
            case Nui.RAKE -> {
                int strokes = many > 0.5F ? 3 : 1;
                float ready = hold(t, 0, Nui.RAKE_HIT - 4, Nui.RAKE_HIT - 2, Nui.RAKE_HIT) * w;
                turn(this.torso, -0.12F * ready, 0.5F * ready, 0);
                this.rake(0, ready, 0);
                for (int n = 0; n < strokes; n++) {
                    int hit = Nui.RAKE_HIT + n * Nui.RAKE_GAP;
                    boolean last = n == strokes - 1;
                    float side = n == 1 ? -1.0F : 1.0F;
                    float cut = snap(t, hit - 3, hit) * (1.0F - ramp(t, hit + 3, hit + (last ? 13 : 7))) * w;
                    turn(this.torso, 0.3F * cut, -0.75F * side * cut, 0.08F * side * cut);
                    this.rake(n == 0 ? 0 : n == 1 ? 1 : 0, 0, cut);
                    if (n > 0) {
                        float wind = hold(t, hit - 8, hit - 4, hit - 2, hit) * w;
                        this.rake(n == 1 ? 1 : 0, wind, 0);
                    }
                    if (many > 0.5F) {
                        for (int i = 2; i < 6; i++) {
                            if (i % 2 == (n == 1 ? 1 : 0)) {
                                turn(this.arms[i], -0.9F * cut, 0, side * -0.9F * cut);
                                this.fores[i].xRot += 0.6F * cut;
                            }
                        }
                    }
                }
                this.skirt(0.12F * ready);
            }
            case Nui.SEAMS, Nui.NEEDLES -> {
                boolean needles = action == Nui.NEEDLES;
                int at = needles ? Nui.NEEDLES_AT : Nui.SEAMS_AT;
                float weave = hold(t, 0, at - 2, at + 14, at + 24) * w;
                float pull = hold(t, at - 2, at, at + 8, at + 18) * w;
                for (int i = 0; i < 6; i++) {
                    float dir = i % 2 == 0 ? 1.0F : -1.0F;
                    if (i < 2) {
                        float busy = Mth.sin(age * 0.9F + i * Mth.PI) * weave * (1 - pull);
                        turn(this.arms[i], (needles ? -1.35F : -0.55F) * weave + 0.2F * busy - (needles ? 0.8F : -0.35F) * pull, 0, dir * (0.25F * weave + 0.55F * pull));
                        turn(this.fores[i], (needles ? 0.55F : 0.25F) * weave + 0.25F * busy, 0, dir * (0.65F * weave));
                        this.hands[i].xRot -= 0.6F * pull;
                    } else {
                        turn(this.arms[i], -0.5F * weave + 0.12F * Mth.sin(age * 0.8F + i) * weave, 0, dir * 0.3F * pull);
                    }
                    this.spread(i, 0.55F * weave);
                }
                turn(this.torso, needles ? -0.14F * pull : 0.22F * weave, 0, 0);
                turn(this.head, needles ? -0.1F * weave : 0.25F * weave, 0, 0.3F * weave);
            }
            case Nui.SLIP -> {
                int go = Nui.SLIP_START;
                float coil = hold(t, 0, go - 4, go - 1, go + 1) * w;
                float fly = hold(t, go - 1, go + 1, go + 9, go + 16) * w;
                turn(this.torso, -0.2F * coil + 0.7F * fly, 0.5F * coil, 0);
                turn(this.head, 0.15F * coil - 0.6F * fly, 0, 0.35F * coil);
                turn(this.arms[0], -1.1F * coil - 2.0F * fly, 0, 0.1F * fly);
                turn(this.fores[0], 1.0F * coil + 1.2F * fly, 0, 0.6F * fly);
                turn(this.arms[1], 0.5F * coil + 1.0F * fly, 0, -0.4F * fly);
                this.fores[1].xRot += 0.9F * fly;
                this.legs[0].xRot += 0.5F * fly;
                this.legs[1].xRot += 0.9F * fly;
                this.rig.y += 2.0F * coil - 1.0F * fly;
                this.trail(0.75F * fly);
            }
            case Nui.PIN -> {
                int hit = Nui.PIN_HIT;
                float raise = hold(t, 0, 9, hit - 3, hit) * w;
                float cast = snap(t, hit - 3, hit) * (1.0F - ramp(t, hit + 5, hit + 14)) * w;
                turn(this.torso, -0.22F * raise + 0.4F * cast, 0.3F * raise - 0.35F * cast, 0);
                turn(this.arms[0], -2.7F * raise - 1.0F * cast, 0, 0.1F * raise);
                turn(this.fores[0], 0.85F * raise + 1.2F * cast, 0, 0.7F * (raise + cast));
                turn(this.arms[1], -0.7F * raise - 0.2F * cast, 0, -0.1F * raise);
                turn(this.fores[1], 0.6F * raise, 0, -0.6F * raise);
                turn(this.head, 0.2F * raise + 0.1F * cast, 0, 0.25F * raise);
                for (int k = 0; k < 3; k++) {
                    this.fingers[0][k].zRot += (k - 1) * 0.12F * raise; // pinched to one point
                }
            }
            case Nui.DECOY -> {
                float spin = ramp(t, 0, Nui.DECOY_AT + 6);
                float twirl = hold(t, 0, 6, Nui.DECOY_AT, Nui.DECOY_AT + 8) * w;
                this.rig.yRot += spin * Mth.TWO_PI * 2 * w;
                this.open(0, 1.4F * twirl, 1.0F * twirl);
                this.open(1, 1.4F * twirl, 1.0F * twirl);
                this.skirt(0.75F * twirl);
                this.rig.y -= 1.5F * twirl;
            }
            case Nui.HEM -> {
                int snap = Nui.HEM_SNAP;
                float gather = hold(t, 0, 10, snap - 3, snap) * w;
                float tear = snap(t, snap - 3, snap) * (1.0F - ramp(t, snap + 5, snap + 13)) * w;
                if (s.phase2) {
                    int again = Nui.HEM_AGAIN;
                    gather += hold(t, snap + 4, snap + 10, again - 3, again) * w;
                    tear += snap(t, again - 3, again) * (1.0F - ramp(t, again + 5, again + 13)) * w;
                }
                float strain = Mth.sin(age * 2.4F) * 0.04F * gather * ramp(t, 12, snap);
                turn(this.torso, 0.45F * gather - 0.3F * tear, 0, strain);
                turn(this.head, 0.3F * gather - 0.45F * tear, 0, 0.2F * gather);
                for (int i = 0; i < 6; i++) {
                    float dir = i % 2 == 0 ? 1.0F : -1.0F;
                    int pair = i / 2;
                    turn(this.arms[i], (-0.75F + 0.3F * pair) * gather - 0.3F * tear, 0, dir * ((pair == 0 ? -0.2F : -0.7F) * gather + (1.2F - 0.3F * pair) * tear) + strain);
                    turn(this.fores[i], (pair == 0 ? 0.35F : 0.0F) * gather + 0.9F * tear, 0, dir * 0.7F * tear);
                    this.spread(i, 0.2F * gather + 0.6F * tear);
                }
                this.rig.y += 2.5F * gather - 1.5F * tear;
                this.skirt(-0.1F * gather + 0.5F * tear);
            }
            default -> {
            }
        }
    }

    /** One arm drawn back (ready) or through (cut). */
    private void rake(int arm, float ready, float cut) {
        float dir = arm == 0 ? 1.0F : -1.0F;
        turn(this.arms[arm], -1.0F * ready - 1.35F * cut, 0, dir * (1.35F * ready - 0.65F * cut));
        turn(this.fores[arm], 0.2F * ready + 1.1F * cut, 0, dir * (0.75F * ready + 0.65F * cut));
        this.spread(arm, 0.5F * ready + 0.35F * cut);
    }

    /** Arm out to the side, forearm unbent. */
    private void open(int arm, float out, float bend) {
        float dir = arm % 2 == 0 ? 1.0F : -1.0F;
        this.arms[arm].zRot += dir * out;
        turn(this.fores[arm], bend, 0, dir * 0.6F * out);
    }

    /** Needles apart and straight. */
    private void spread(int hand, float f) {
        for (int k = 0; k < 4; k++) {
            this.fingers[hand][k].zRot += k < 3 ? (k - 1) * -0.45F * f : (hand % 2 == 0 ? 0.5F : -0.5F) * f;
            this.fingers[hand][k].xRot -= 0.25F * f;
        }
    }

    private void skirt(float lift) {
        for (ModelPart panel : this.panels) {
            panel.xRot -= lift;
            panel.getChild("hem").xRot -= lift * 0.4F;
        }
    }

    /** Skirt and hair stream backwards. */
    private void trail(float f) {
        for (int i = 0; i < PANELS; i++) {
            float back = Mth.cos(i * Mth.TWO_PI / PANELS);
            this.panels[i].xRot += back * f;
            this.panels[i].getChild("hem").xRot += back * f * 0.5F;
        }
        for (ModelPart strand : this.strands) {
            strand.xRot += f;
        }
    }

    private void kneel(float k) {
        this.rig.y += 9.0F * k;
        this.legs[0].xRot -= 1.35F * k;
        this.legs[1].xRot += 1.25F * k;
        this.legs[0].getChild("shin").xRot += 1.35F * k;
        this.skirt(0.4F * k);
    }

    /** Seam by seam: the arms come off one after the other, then she folds forward and is only a dress on the floor. */
    private void die(float t, float age) {
        float kneel = ramp(t, 2, 24);
        float fall = snap(t, 60, 78);
        this.kneel(kneel);
        this.rig.y += 8.5F * fall;
        turn(this.torso, 0.15F * kneel + 1.12F * fall + 0.05F * ring(t, 78, 0.8F, 5.0F), 0, 0.05F * Mth.sin(age * 0.2F) * kneel * (1.0F - fall));
        this.torso.zScale = 1.0F - 0.4F * ramp(t, 76, 98);
        turn(this.head, (0.35F * ramp(t, 44, 60) - 0.3F * kneel) * (1.0F - fall) - 0.2F * fall, 0.9F * ramp(t, 74, 86), 0.3F * kneel);
        this.mask.visible &= t < 76;
        for (int i = 0; i < 6; i++) {
            float start = 22 + (i * 5 % 6) * 6;
            float loose = ramp(t, start - 12, start);
            float drop = snap(t, start, start + 12);
            float dir = i % 2 == 0 ? 1.0F : -1.0F;
            // Hanging loose first, then flat on the floor beside her.
            this.arms[i].xRot = Mth.lerp(drop, this.arms[i].xRot + 0.6F * loose, 0.0F);
            this.arms[i].yRot *= 1.0F - drop;
            this.arms[i].zRot = Mth.lerp(drop, this.arms[i].zRot, dir * (1.5F - (0.55F - 0.3F * (i / 2)) * fall));
            this.arms[i].x -= dir * 3.0F * drop;
            this.arms[i].y = Mth.lerp(drop, this.arms[i].y, 7.0F + i % 3);
            this.fores[i].xRot = Mth.lerp(drop, this.fores[i].xRot + 0.9F * loose, 0.0F);
            this.fores[i].zRot = Mth.lerp(drop, this.fores[i].zRot, dir * (i % 3 - 0.8F) * 0.7F * fall);
            this.hands[i].xRot *= 1.0F - drop;
        }
        // An empty dress takes its time to come down.
        float sink = ramp(t, 58, 92);
        for (int i = 0; i < PANELS; i++) {
            this.panels[i].xRot -= 0.75F * sink + 0.05F * Mth.sin(age * 0.2F + i) * sink * (1.0F - ramp(t, 84, 98));
            this.panels[i].getChild("hem").xRot -= 0.05F * sink;
        }
        this.apron.xRot -= 1.2F * sink;
        for (ModelPart toy : this.toys) {
            toy.xRot -= 1.3F * sink;
        }
        for (int i = 0; i < 2; i++) {
            this.legs[i].xRot = Mth.lerp(fall, this.legs[i].xRot, i == 0 ? -1.5F : 1.5F);
            this.legs[i].getChild("shin").xRot *= 1.0F - fall;
        }
    }

    /** The red thread and whatever is behind the face. */
    public static double glow(BossRenderState s) {
        float t = s.ageInTicks + s.seed;
        if (s.deathTime > 0) {
            return 0.7F * (1.0F - ramp(s.deathTime, 20, 76));
        }
        float base = (s.phase2 ? 0.8F : 0.45F) + 0.08F * Mth.sin(t * 0.11F);
        float work = switch (s.action) {
            case Nui.SEAMS, Nui.NEEDLES -> hold(s.actionTicks, 0, 10, 24, 36);
            case Nui.HEM -> hold(s.actionTicks, 4, Nui.HEM_SNAP, s.phase2 ? Nui.HEM_AGAIN : Nui.HEM_SNAP + 2, s.phase2 ? Nui.HEM_AGAIN + 10 : Nui.HEM_SNAP + 12);
            case Nui.STAGGER -> -0.6F * hold(s.actionTicks, 0, 8, 50, 62);
            default -> 0.0F;
        };
        return base + 0.4F * work;
    }
}
