package com.jjkfruits.boss.client;

import static com.jjkfruits.boss.client.BossAnim.hold;
import static com.jjkfruits.boss.client.BossAnim.ramp;
import static com.jjkfruits.boss.client.BossAnim.ring;
import static com.jjkfruits.boss.client.BossAnim.snap;
import static com.jjkfruits.boss.client.BossAnim.turn;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.boss.Suzugama;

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
 * Suzugama: a temple bell that is a furnace, on two cauldron feet. The bell is cast in two halves, which is how it
 * breaks in the end. One arm ends in a hammer, the other in tongs; the clapper hangs out of his mouth like a tongue
 * and swings after every movement. Texture layout 256x256, drawn at double size.
 */
public class SuzugamaModel extends EntityModel<BossRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("suzugama"), "main");

    private static final Boxes BOX = new Boxes()
        .box("rim0", 0, 33, 14, 4, 26)
        .box("rim1", 80, 33, 14, 4, 26)
        .box("lower0", 0, 0, 12, 10, 23)
        .box("lower1", 70, 0, 12, 10, 23)
        .box("mid0", 160, 33, 11, 9, 20)
        .box("mid1", 0, 63, 11, 9, 20)
        .box("dome0", 62, 63, 8, 8, 15)
        .box("dome1", 108, 63, 8, 8, 15)
        .box("cap", 86, 112, 5, 3, 10)
        .box("rope", 90, 92, 7, 3, 13)
        .box("tag", 206, 126, 3, 7, 0)
        .box("horn", 122, 126, 3, 5, 3)
        .box("horntip", 212, 126, 2, 4, 2)
        .box("lip", 180, 126, 9, 3, 4)
        .box("post", 62, 126, 3, 6, 3)
        .box("tooth", 22, 136, 2, 3, 1)
        .box("jaw", 0, 126, 16, 4, 6)
        .box("brow0", 230, 126, 7, 2, 3)
        .box("brow1", 0, 136, 5, 2, 3)
        .box("door0", 90, 126, 7, 7, 1)
        .box("door1", 106, 126, 7, 7, 1)
        .box("chain", 44, 126, 2, 7, 2)
        .box("ball", 116, 112, 6, 6, 6)
        .box("plate", 0, 92, 1, 9, 11)
        .box("shard0", 130, 92, 1, 7, 9)
        .box("shard1", 158, 126, 6, 7, 1)
        .box("stud", 16, 136, 1, 2, 2)
        .box("pipe", 66, 112, 5, 9, 5)
        .box("pipe2", 222, 112, 4, 7, 4)
        .box("piperim", 134, 126, 6, 2, 6)
        .box("stump", 74, 126, 4, 5, 4)
        .box("bowl", 24, 92, 9, 7, 10)
        .box("upper", 182, 92, 5, 10, 5)
        .box("elbow", 164, 112, 7, 4, 7)
        .box("fore0", 200, 63, 9, 12, 9)
        .box("cuff", 202, 92, 11, 3, 11)
        .box("hammer", 154, 63, 9, 9, 14)
        .box("face", 0, 112, 11, 11, 3)
        .box("fore1", 62, 92, 7, 10, 7)
        .box("palm", 192, 112, 8, 4, 7)
        .box("finger", 52, 126, 2, 6, 3)
        .box("claw", 172, 126, 2, 5, 2)
        .box("thigh", 150, 92, 8, 8, 8)
        .box("shank", 140, 112, 6, 6, 6)
        .box("foot", 28, 112, 9, 4, 10)
        .box("toe", 220, 126, 2, 3, 3)
        .box("core", 140, 0, 13, 17, 13)
        .box("halo", 192, 0, 30, 30, 0);

    private static final int TAGS = 5;

    private final ModelPart rig;
    private final ModelPart body;
    /** Right, left. */
    private final ModelPart[] shells = new ModelPart[2];
    private final ModelPart[] arms = new ModelPart[2];
    private final ModelPart[] fores = new ModelPart[2];
    private final ModelPart[] legs = new ModelPart[2];
    private final ModelPart[] doors = new ModelPart[2];
    private final ModelPart[] tags = new ModelPart[TAGS];
    private final ModelPart[] fingers = new ModelPart[4];
    private final ModelPart hand;
    private final ModelPart jaw;
    private final ModelPart tongue;
    private final ModelPart ball;
    private final ModelPart core;
    private final ModelPart halo;
    private final ModelPart shard0;
    private final ModelPart shard1;

    public SuzugamaModel(ModelPart root) {
        super(root);
        this.rig = root.getChild("rig");
        this.body = this.rig.getChild("body");
        for (int i = 0; i < 2; i++) {
            this.shells[i] = this.body.getChild("shell" + i);
            this.arms[i] = this.shells[i].getChild("arm");
            this.fores[i] = this.arms[i].getChild("fore");
            this.legs[i] = this.rig.getChild("leg" + i);
            this.doors[i] = this.shells[i].getChild("door");
        }
        for (int i = 0; i < TAGS; i++) {
            this.tags[i] = this.shells[i % 2].getChild("tag" + i);
        }
        this.hand = this.fores[1].getChild("hand");
        for (int i = 0; i < 4; i++) {
            this.fingers[i] = this.hand.getChild("finger" + i);
        }
        this.jaw = this.body.getChild("jaw");
        this.tongue = this.body.getChild("tongue");
        this.ball = this.tongue.getChild("ball");
        this.core = this.body.getChild("core");
        this.halo = this.body.getChild("halo");
        this.shard0 = this.shells[1].getChild("shard0");
        this.shard1 = this.shells[0].getChild("shard1");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rig = mesh.getRoot().addOrReplaceChild("rig", CubeListBuilder.create(), PartPose.offset(0, 8, 0));
        PartDefinition body = rig.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);

        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1.0F : 1.0F;
            // Everything of a half is measured from the foot of its outer wall, over which it falls in the end.
            float ox = -s * 8;
            CubeListBuilder c = CubeListBuilder.create();
            half(c, "rim" + i, s, ox, 14, -4, 26);
            half(c, "lower" + i, s, ox, 12, -14, 23);
            half(c, "mid" + i, s, ox, 11, -23, 20);
            half(c, "dome" + i, s, ox, 8, -31, 15);
            half(c, "cap", s, ox, 5, -34, 10);
            half(c, "rope", s, ox, 7, -33.4F, 13);
            for (int row = 0; row < 2; row++) {
                for (int k = 0; k < 4; k++) {
                    BOX.add(c, "stud", ox + (s < 0 ? -11.8F : 10.8F), -21.8F + row * 3.4F, -8.0F + k * 4.6F);
                }
            }
            PartDefinition shell = body.addOrReplaceChild("shell" + i, c, PartPose.offset(s * 8, 3, 0));

            // Mouth: a frame that stands out of the bell, with whatever teeth the casting left.
            shell.addOrReplaceChild("lip", BOX.add(CubeListBuilder.create(), "lip", s < 0 ? -9 : 0, -1.5F, -2, 0, i == 1),
                PartPose.offsetAndRotation(ox, -21.4F, -11, 0.12F, 0, s * (i == 0 ? 0.1F : 0.2F)));
            shell.addOrReplaceChild("post", BOX.hang("post", i == 1), PartPose.offsetAndRotation(ox + s * 8.2F, -20.5F, -10.6F, 0, 0, s * -0.06F));
            float[] teeth = i == 0 ? new float[] {-6.6F, -3.4F} : new float[] {1.2F, 6.0F};
            for (int k = 0; k < 2; k++) {
                shell.addOrReplaceChild("tooth" + k, BOX.hang("tooth", k == 1), PartPose.offsetAndRotation(ox + teeth[k], -20.0F, -11.6F, 0.1F, 0, k == 0 ? 0.12F : -0.15F));
            }
            // The right brow is whole and heavy, the left one broken off short.
            shell.addOrReplaceChild("brow", BOX.one("brow" + i, i == 0 ? -7 : 0, -1, -1.5F),
                PartPose.offsetAndRotation(ox + s * 0.8F, i == 0 ? -29.0F : -29.4F, -8.2F, 0.2F, 0, i == 0 ? -0.26F : 0.36F));
            shell.addOrReplaceChild("door", BOX.one("door" + i, i == 0 ? 0 : -7, 0, -1), PartPose.offset(ox + s * 7.4F, -11.4F, -11.6F));

            PartDefinition arm = shell.addOrReplaceChild("arm", BOX.add(BOX.hang("upper", i == 1), "bowl", -4.5F, -4, -5, 0, i == 1),
                PartPose.offsetAndRotation(ox + s * 13.4F, -20.5F, 0, 0, 0, s * -0.16F));
            PartDefinition fore = arm.addOrReplaceChild("fore", BOX.add(BOX.hang("fore" + i, 0, false), "elbow", -3.5F, -1.5F, -3.5F, 0.4F, i == 1),
                PartPose.offsetAndRotation(0, 10, 0, -0.22F, 0, s * 0.1F));
            if (i == 0) {
                PartDefinition fist = fore.addOrReplaceChild("hand", BOX.add(BOX.one("hammer", -4.5F, 1, -7), "cuff", -5.5F, -2, -5.5F), PartPose.offset(0, 12, 0));
                fist.addOrReplaceChild("front", BOX.one("face", -5.5F, -5.5F, -3), PartPose.offset(0, 5.5F, -7));
                fist.addOrReplaceChild("back", BOX.add(CubeListBuilder.create(), "face", -5.5F, -5.5F, 0, 0, true), PartPose.offset(0, 5.5F, 7));
            } else {
                PartDefinition hand = fore.addOrReplaceChild("hand", BOX.one("palm", -4, 0, -3.5F), PartPose.offset(0, 9.6F, 0));
                for (int k = 0; k < 4; k++) {
                    // Three fingers and a thumb: a smith's tongs.
                    PartPose at = k < 3 ? PartPose.offsetAndRotation(-2.8F + k * 2.8F, 3.4F, -2.0F, -0.35F, 0, (k - 1) * -0.12F)
                        : PartPose.offsetAndRotation(0, 3.4F, 2.4F, 0.45F, 0, 0);
                    PartDefinition finger = hand.addOrReplaceChild("finger" + k, BOX.hang("finger", k == 3), at);
                    finger.addOrReplaceChild("claw", BOX.hang("claw", k == 3), PartPose.offsetAndRotation(0, 5.6F, 0, k < 3 ? 0.6F : -0.7F, 0, 0));
                }
            }
        }

        PartDefinition right = body.getChild("shell0");
        PartDefinition left = body.getChild("shell1");
        // A crooked chimney on one side, a torn-off one on the other.
        PartDefinition pipe = right.addOrReplaceChild("pipe", BOX.one("pipe", -2.5F, -9, -2.5F), PartPose.offsetAndRotation(0.5F, -26.5F, 7.0F, -0.22F, 0, -0.22F));
        PartDefinition pipe2 = pipe.addOrReplaceChild("pipe2", BOX.one("pipe2", -2, -7, -2), PartPose.offsetAndRotation(0, -8.4F, 0, 0.28F, 0.3F, 0.42F));
        pipe2.addOrReplaceChild("rim", BOX.one("piperim", -3, -2, -3), PartPose.offsetAndRotation(0, -6.4F, 0, 0.1F, 0, 0.12F));
        left.addOrReplaceChild("stump", BOX.one("stump", -2, -5, -2), PartPose.offsetAndRotation(-1.0F, -28.0F, 6.0F, -0.3F, 0.5F, 0.4F));
        // What is left of the handle it once hung from.
        PartDefinition horn = right.addOrReplaceChild("horn", BOX.one("horn", -1.5F, -5, -1.5F), PartPose.offsetAndRotation(5.2F, -33.5F, 0, 0, 0, -0.5F));
        horn.addOrReplaceChild("tip", BOX.one("horntip", -1, -4, -1), PartPose.offsetAndRotation(0, -4.4F, 0, 0, 0, 1.0F));
        left.addOrReplaceChild("horn", BOX.add(CubeListBuilder.create(), "horntip", -1, -4, -1, 0.4F, true), PartPose.offsetAndRotation(-5.0F, -33.0F, 0, 0.1F, 0, 0.35F));
        // An old repair, and two pieces that will fall out.
        left.addOrReplaceChild("plate", BOX.one("plate", 0, -4.5F, -5.5F), PartPose.offsetAndRotation(4.1F, -8.6F, 2.0F, 0.16F, 0, 0));
        left.addOrReplaceChild("shard0", BOX.one("shard0", 0, -3.5F, -4.5F), PartPose.offsetAndRotation(3.0F, -18.0F, -3.0F, -0.1F, 0, 0));
        right.addOrReplaceChild("shard1", BOX.one("shard1", -3, -3.5F, -1), PartPose.offsetAndRotation(-0.6F, -8.0F, 12.4F, 0, 0, 0.14F));
        // Paper strips that somebody once tied on to calm him.
        float[][] at = {{1.4F, -6.8F, 0.35F}, {-2.2F, -6.9F, -0.2F}, {0.8F, 2.0F, Mth.HALF_PI}, {-0.8F, -2.5F, -Mth.HALF_PI}, {4.0F, 6.8F, Mth.PI}};
        for (int i = 0; i < TAGS; i++) {
            (i % 2 == 0 ? right : left).addOrReplaceChild("tag" + i, BOX.hang("tag", i == 1), PartPose.offsetAndRotation(at[i][0], -30.6F, at[i][1], 0, at[i][2], 0));
        }

        PartDefinition jaw = body.addOrReplaceChild("jaw", BOX.one("jaw", -8, 0, -5), PartPose.offsetAndRotation(0, -12.6F, -9.4F, 0.1F, 0, 0.05F));
        float[] low = {-5.6F, -1.6F, 4.4F};
        for (int k = 0; k < 3; k++) {
            jaw.addOrReplaceChild("tooth" + k, BOX.one("tooth", -1, -3, -0.5F), PartPose.offsetAndRotation(low[k], 0.8F, -4.0F, -0.1F, 0, (k - 1) * 0.16F));
        }
        PartDefinition tongue = body.addOrReplaceChild("tongue", BOX.hang("chain", false), PartPose.offsetAndRotation(1.2F, -15.0F, -9.0F, -1.25F, 0, 0));
        tongue.addOrReplaceChild("ball", BOX.add(BOX.hang("chain", true), "ball", -3, 6, -3), PartPose.offsetAndRotation(0, 6.4F, 0, 1.1F, 0, 0));
        body.addOrReplaceChild("core", BOX.one("core", -6.5F, -17, -6.5F), PartPose.offset(0, -1, 0));
        body.addOrReplaceChild("halo", BOX.one("halo", -15, -15, 0), PartPose.offset(0, -6, -14));

        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1.0F : 1.0F;
            PartDefinition leg = rig.addOrReplaceChild("leg" + i, BOX.hang("thigh", i == 1), PartPose.offsetAndRotation(s * 6.4F, -0.5F, 1, 0, s * -0.12F, 0));
            PartDefinition shank = leg.addOrReplaceChild("shank", BOX.add(BOX.hang("shank", i == 1), "foot", -4.5F, 5.0F, -6, 0, i == 1), PartPose.offset(0, 7.5F, 0));
            for (int k = 0; k < 3; k++) {
                shank.addOrReplaceChild("toe" + k, BOX.one("toe", -1, 0, -3), PartPose.offsetAndRotation(-3.2F + k * 3.2F, 6.0F, -5.4F, 0, (k - 1) * -0.15F, 0));
            }
        }
        return LayerDefinition.create(mesh, 256, 256);
    }

    private static void half(CubeListBuilder c, String box, float s, float ox, float width, float y, float depth) {
        BOX.add(c, box, s < 0 ? ox - width : ox, y, -depth / 2);
    }

    @Override
    public void setupAnim(BossRenderState s) {
        super.setupAnim(s);
        float t = s.ageInTicks + s.seed;
        float walk = s.walkAnimationPos * 0.42F;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.5F);
        float hot = s.phase2 ? 1.0F : 0.0F;
        this.core.visible = s.deathTime > 38;
        this.halo.visible = s.deathTime <= 0;
        this.shard0.visible = s.cracks < 2;
        this.shard1.visible = s.cracks < 3;

        // A heavy waddle: every step lands, and the whole bell nods after it.
        float land = Math.abs(Mth.sin(walk));
        this.rig.y -= land * 2.2F * speed;
        this.body.zRot += Mth.cos(walk) * 0.09F * speed;
        this.body.yRot += Mth.cos(walk) * 0.08F * speed;
        this.body.xRot += (0.06F + 0.05F * Mth.cos(walk * 2 + 0.6F)) * speed;
        for (int i = 0; i < 2; i++) {
            float phase = walk + (i == 0 ? 0 : Mth.PI);
            float dir = i == 0 ? 1.0F : -1.0F;
            float lift = Math.max(0.0F, Mth.sin(phase));
            this.legs[i].xRot += (Mth.cos(phase) * 0.55F - lift * 0.35F) * speed;
            this.legs[i].getChild("shank").xRot += lift * 0.75F * speed;
            this.legs[i].y += (Math.abs(Mth.sin(walk)) * 2.2F - lift * 3.0F) * speed;
            this.arms[i].xRot -= Mth.cos(phase) * 0.35F * speed;
            this.fores[i].xRot -= (0.12F + 0.18F * Math.max(0.0F, Mth.cos(phase - 0.7F))) * speed;
            this.arms[i].zRot += dir * (0.02F * Mth.sin(t * 0.07F + i * 2) + 0.06F * hot);
        }
        // Breathing like a bellows; when he is hot he shakes with it.
        float breath = Mth.sin(t * (0.08F + 0.1F * hot));
        this.body.xRot += breath * 0.02F;
        this.body.y -= breath * 0.35F;
        this.jaw.xRot += 0.07F + 0.06F * breath + hot * (0.18F + 0.07F * Mth.sin(t * 0.9F));
        this.body.x += hot * 0.22F * Mth.sin(t * 2.3F);
        this.body.yRot += Mth.clamp(s.yRot, -50.0F, 50.0F) * Mth.DEG_TO_RAD * 0.45F;
        this.body.xRot += Mth.clamp(s.xRot, -30.0F, 30.0F) * Mth.DEG_TO_RAD * 0.35F;
        // The clapper is always a little late.
        this.tongue.zRot += Mth.sin(walk + 1.1F) * 0.4F * speed + Mth.sin(t * 0.06F) * 0.08F;
        this.ball.xRot += Mth.sin(walk * 2 + 2.0F) * 0.25F * speed + Mth.sin(t * 0.09F) * 0.06F;
        this.ball.zRot += Mth.sin(walk + 0.3F) * 0.3F * speed;
        for (int k = 0; k < 4; k++) {
            this.fingers[k].xRot += (k < 3 ? -1 : 1) * 0.09F * Mth.sin(t * 0.11F + k * 0.8F);
        }
        for (int i = 0; i < TAGS; i++) {
            this.tags[i].xRot -= 0.1F + 0.09F * Mth.sin(t * 0.15F + i * 1.9F) + 0.5F * speed * (0.6F + 0.4F * Mth.sin(t * 0.8F + i)) + 0.25F * hot;
            this.tags[i].zRot += 0.1F * Mth.sin(t * 0.12F + i);
        }
        float open = hot * (0.9F + 0.08F * Mth.sin(t * 0.7F));
        float haloSize = (float) glow(s) * (0.35F + 0.25F * hot);

        if (s.deathTime > 0) {
            this.die(s.deathTime, t);
        } else {
            open = Math.max(open, this.act(s, s.action, s.actionTicks, 1.0F));
            float old = 1.0F - ramp(s.actionTicks, 0, 5);
            if (old > 0 && s.previous != s.action) {
                open = Math.max(open, this.act(s, s.previous, s.previousTicks, old));
            }
            if (s.action == Suzugama.BLAST) {
                haloSize += 1.0F * hold(s.actionTicks, 8, Suzugama.BLAST_START, Suzugama.BLAST_END, 70) + 0.8F * hold(s.actionTicks, Suzugama.BLAST_START - 1, Suzugama.BLAST_START + 1, Suzugama.BLAST_END - 4, Suzugama.BLAST_END + 2);
            }
        }
        this.doors[0].yRot += 2.2F * open;
        this.doors[1].yRot -= 2.0F * open;
        this.doors[0].zRot += 0.12F * open; // one hinge is loose
        this.halo.xScale = haloSize;
        this.halo.yScale = haloSize;
    }

    /** Adds the pose of an action at time t, w = how much of it. Returns how far the hatch opens. */
    private float act(BossRenderState s, int action, float t, float w) {
        float age = s.ageInTicks;
        switch (action) {
            case Suzugama.DODGE, Suzugama.IDLE -> {
            }
            case Suzugama.GUARD -> {
                float g = hold(t, 0, 3, 13, 19) * w;
                turn(this.body, 0.26F * g, 0.12F * g, 0);
                turn(this.arms[0], -1.25F * g, -0.55F * g, 0.1F * g);
                turn(this.arms[1], -1.05F * g, 0.6F * g, -0.1F * g);
                turn(this.fores[0], -0.95F * g, 0, -0.5F * g);
                turn(this.fores[1], -1.1F * g, 0, 0.6F * g);
                this.crouch(2.0F * g);
            }
            case Suzugama.STAGGER -> {
                float k = hold(t, 0, 7, 50, 62) * w;
                float sway = Mth.sin(t * 0.16F) * k;
                this.crouch(6.0F * k);
                turn(this.body, 0.42F * k + 0.05F * Mth.sin(t * 0.3F) * k, 0.12F * sway, 0.16F * sway);
                this.jaw.xRot += 0.5F * k;
                turn(this.arms[0], -0.2F * k, 0, 0.5F * k);
                turn(this.arms[1], -0.3F * k, 0, -0.5F * k);
                this.fores[0].xRot -= 1.0F * k;
                this.fores[1].xRot -= 0.75F * k;
                this.tongue.xRot += 0.35F * k;
                turn(this.ball, 0.2F * k, 0, 0.5F * Mth.sin(t * 0.16F - 0.9F) * k);
                return 0.75F * k;
            }
            case Suzugama.PHASE -> {
                float curl = hold(t, 0, 10, 20, 24) * w;
                float burst = hold(t, 20, 25, 36, Suzugama.PHASE_TICKS) * w;
                this.crouch(5.0F * curl + 1.5F * burst);
                turn(this.body, 0.6F * curl - 0.38F * burst, 0, Mth.sin(age * 2.7F) * 0.05F * (curl + burst));
                turn(this.arms[0], -0.9F * curl - 0.5F * burst, -0.5F * curl, 1.5F * burst);
                turn(this.arms[1], -0.9F * curl - 0.5F * burst, 0.5F * curl, -1.5F * burst);
                this.fores[0].xRot -= 1.2F * curl + 0.4F * burst;
                this.fores[1].xRot -= 1.2F * curl + 0.4F * burst;
                this.jaw.xRot += 0.9F * burst;
                this.tongue.xRot -= 0.5F * burst;
                return burst;
            }
            case Suzugama.HAMMER, Suzugama.COMBO -> {
                int hit = Suzugama.HAMMER_HIT;
                float up = hold(t, 0, hit - 5, hit - 2, hit) * w;
                float down = snap(t, hit - 2.5F, hit) * (1.0F - ramp(t, hit + 5, hit + (action == Suzugama.COMBO ? 10 : 14))) * w;
                float shock = ring(t, hit, 1.5F, 3.0F) * w;
                turn(this.body, -0.28F * up + 0.55F * down + 0.05F * shock, 0.42F * up - 0.4F * down, -0.1F * up + 0.1F * down);
                turn(this.arms[0], -2.75F * up - 1.3F * down, 0, 0.35F * up - 0.1F * down);
                this.fores[0].xRot += -0.75F * up + 0.15F * down;
                turn(this.arms[1], 0.35F * up + 0.5F * down, 0, -0.45F * up - 0.35F * down);
                this.crouch(2.0F * up + 3.0F * down);
                this.legs[1].xRot -= 0.35F * up;
                this.jaw.xRot += 0.25F * up + 0.4F * down;
                this.ball.xRot += 0.6F * up - 0.9F * down + 0.5F * ring(t, hit, 0.6F, 7.0F) * w;
                if (action == Suzugama.COMBO) {
                    int sweep = Suzugama.SWEEP_HIT;
                    float back = hold(t, hit + 5, sweep - 5, sweep - 3, sweep) * w;
                    float through = ramp(t, sweep - 3, sweep + 3) * (1.0F - ramp(t, sweep + 7, sweep + 18)) * w;
                    turn(this.body, 0.12F * back + 0.1F * through, -0.8F * back + 1.0F * through, 0.12F * back - 0.16F * through);
                    turn(this.arms[1], -0.35F * back - 1.3F * through, 0, -1.35F * back - 0.35F * through);
                    this.fores[1].xRot -= 0.6F * back + 0.1F * through;
                    turn(this.arms[0], 0.3F * through, 0, 0.35F * back + 0.45F * through);
                    this.crouch(2.5F * back + 2.0F * through);
                    this.tongue.zRot += -0.6F * back + 0.9F * through;
                    for (int k = 0; k < 4; k++) {
                        this.fingers[k].xRot += (k < 3 ? -0.5F : 0.5F) * back;
                    }
                }
            }
            case Suzugama.TOLL -> {
                int hit = Suzugama.TOLL_HIT;
                float up = hold(t, 0, hit - 7, hit - 3, hit) * w;
                float clap = snap(t, hit - 3, hit) * (1.0F - ramp(t, hit + 6, hit + (s.phase2 ? 12 : 20))) * w;
                float shake = ring(t, hit, 2.2F, 8.0F) * w;
                if (s.phase2) {
                    int again = Suzugama.TOLL_AGAIN;
                    up += 0.7F * hold(t, hit + 5, again - 4, again - 2, again) * w;
                    clap += snap(t, again - 2, again) * (1.0F - ramp(t, again + 6, again + 20)) * w;
                    shake += ring(t, again, 2.2F, 8.0F) * w;
                }
                // Swings himself like a bell first, then both fists meet his own sides.
                float swing = Mth.sin(t * 0.55F) * ramp(t, 2, 14) * (1.0F - ramp(t, hit - 4, hit)) * w;
                turn(this.body, -0.2F * up + 0.18F * clap, 0, 0.2F * swing + 0.05F * shake);
                turn(this.arms[0], -0.35F * up - 0.75F * clap, -0.5F * clap, 1.95F * up - 0.1F * clap);
                turn(this.arms[1], -0.35F * up - 0.75F * clap, 0.5F * clap, -1.95F * up + 0.1F * clap);
                turn(this.fores[0], -0.5F * up - 1.1F * clap, 0, 0.35F * up - 0.75F * clap);
                turn(this.fores[1], -0.5F * up - 1.1F * clap, 0, -0.35F * up + 0.75F * clap);
                this.crouch(-1.0F * up + 3.5F * clap);
                this.jaw.xRot += 0.35F * up + 0.75F * clap;
                this.tongue.zRot += -0.9F * swing + 0.5F * shake;
                this.ball.zRot += -0.7F * swing + 0.4F * shake;
                this.body.xScale += 0.03F * shake;
                this.body.zScale -= 0.03F * shake;
            }
            case Suzugama.EMBERS -> {
                float open = hold(t, 0, 7, 34, 44) * w;
                float scoop = hold(t, 3, 11, 12, 15) * w;
                float toss = ramp(t, 12, 14) * (1.0F - ramp(t, 32, 42)) * w;
                float beat = Mth.sin((t - 13) * Mth.HALF_PI) * toss;
                turn(this.body, 0.22F * scoop - 0.1F * toss, 0.2F * scoop - 0.15F * toss - 0.12F * beat, 0);
                turn(this.arms[1], -0.7F * scoop - 1.9F * toss - 0.55F * beat, 0.55F * scoop, -0.15F * toss);
                turn(this.fores[1], -1.25F * scoop - 0.6F * toss + 0.5F * beat, 0, 0.45F * scoop);
                turn(this.arms[0], 0.25F * open, 0, 0.35F * open);
                this.crouch(1.5F * open);
                this.jaw.xRot += 0.3F * open;
                for (int k = 0; k < 4; k++) {
                    this.fingers[k].xRot += (k < 3 ? 0.35F : -0.35F) * (scoop - beat);
                }
                return open;
            }
            case Suzugama.RUSH -> {
                int go = Suzugama.RUSH_START;
                float ready = hold(t, 0, 10, go - 1, go + 2) * w;
                float run = hold(t, go - 1, go + 3, Suzugama.RUSH_END, Suzugama.RUSH_END + 9) * w;
                float scrape = Mth.sin(t * 0.7F) * ready;
                turn(this.body, 0.42F * ready + 0.68F * run, 0.16F * ready + 0.22F * run, 0.05F * scrape);
                turn(this.arms[0], 0.55F * ready + 0.95F * run, 0, 0.45F * ready + 0.35F * run);
                turn(this.arms[1], 0.55F * ready + 0.8F * run, 0, -0.45F * ready - 0.5F * run);
                this.fores[0].xRot -= 0.8F * ready + 0.25F * run;
                this.fores[1].xRot -= 0.8F * ready + 0.25F * run;
                this.crouch(3.0F * ready + 1.0F * run);
                this.legs[0].xRot += 0.55F * Math.max(0, scrape) + 0.1F * ready;
                this.jaw.xRot += 0.2F * ready + 0.5F * run;
                this.tongue.xRot += 0.5F * run;
                for (ModelPart tag : this.tags) {
                    tag.xRot -= 0.7F * run;
                }
            }
            case Suzugama.BLAST -> {
                int go = Suzugama.BLAST_START;
                float draw = hold(t, 0, go - 12, go - 3, go) * w;
                float roar = snap(t, go - 3, go) * (1.0F - ramp(t, Suzugama.BLAST_END - 2, Suzugama.BLAST_END + 5)) * w;
                float spent = hold(t, Suzugama.BLAST_END, Suzugama.BLAST_END + 6, 68, Suzugama.BLAST_TOTAL) * w;
                float shiver = Mth.sin(age * 2.9F) * (0.03F * draw * ramp(t, 14, go) + 0.05F * roar);
                turn(this.body, -0.42F * draw + 0.4F * roar + 0.34F * spent, 0, shiver);
                turn(this.arms[0], 0.35F * draw - 0.65F * roar - 0.2F * spent, 0, 1.0F * draw + 0.8F * roar + 0.4F * spent);
                turn(this.arms[1], 0.35F * draw - 0.65F * roar - 0.4F * spent, 0, -1.0F * draw - 0.8F * roar - 0.15F * spent);
                this.fores[0].xRot -= 0.9F * draw + 0.5F * roar + 0.7F * spent;
                this.fores[1].xRot -= 0.9F * draw + 0.5F * roar + 0.4F * spent;
                this.crouch(2.0F * draw + 3.5F * roar + 3.0F * spent);
                this.jaw.xRot += 0.55F * draw + 1.0F * roar + 0.4F * spent;
                this.tongue.xRot += 0.4F * draw - 0.55F * roar + 0.3F * spent;
                float swell = 0.05F * draw * ramp(t, 10, go) + 0.03F * roar;
                this.body.xScale += swell;
                this.body.zScale += swell;
                return Math.max(hold(t, 2, 12, 66, Suzugama.BLAST_TOTAL) * w, 0);
            }
            default -> {
            }
        }
        return 0.0F;
    }

    /** Lower by this many pixels, on bent legs. */
    private void crouch(float px) {
        this.rig.y += px;
        float bend = (float) Math.acos(Mth.clamp(1.0F - Math.max(0, px) / 7.5F, 0.0F, 1.0F));
        for (int i = 0; i < 2; i++) {
            this.legs[i].xRot -= bend;
            this.legs[i].getChild("shank").xRot += bend;
        }
    }

    /** Knocking from inside, then the two halves fall apart and the coal in the middle goes dark. */
    private void die(float t, float age) {
        float kneel = ramp(t, 0, 16);
        float split = snap(t, 40, 56);
        float knock = Math.max(0.0F, Mth.sin(t * 0.78F)) * (1.0F - ramp(t, 36, 42)) * kneel;
        float settle = ring(t, 56, 1.1F, 4.0F);
        this.crouch(6.0F * kneel);
        turn(this.body, 0.3F * kneel * (1.0F - split), 0, Mth.sin(age * 2.5F) * 0.05F * knock);
        this.body.xScale += 0.05F * knock;
        this.jaw.xRot += 0.6F * kneel;
        for (int i = 0; i < 2; i++) {
            float out = i == 0 ? -1.0F : 1.0F;
            this.shells[i].zRot += out * (0.05F * knock + 1.42F * split + 0.05F * settle);
            this.shells[i].x += out * 3.0F * split;
            this.shells[i].y += 5.5F * split;
            this.shells[i].xRot += (i == 0 ? 0.12F : -0.2F) * split;
            turn(this.arms[i], -0.2F * kneel - 0.5F * split, 0, -out * 0.45F * kneel + out * 0.4F * split);
            this.arms[i].x -= out * 11.0F * split; // not under the shell
            this.arms[i].z -= 9.0F * split;
            this.fores[i].xRot -= 0.95F * kneel - 0.6F * split;
            turn(this.legs[i], 0, 0, out * -0.5F * split);
        }
        this.jaw.y += 9.0F * split;
        this.jaw.z -= 6.0F * split;
        this.jaw.xRot += 0.6F * split;
        this.tongue.y += 13.0F * split;
        this.tongue.z -= 7.0F * split;
        this.tongue.xRot -= 0.3F * split;
        float crumble = ramp(t, 66, 98);
        this.core.y += 1.0F * split + 2.0F * crumble;
        this.core.yScale = 1.0F - 0.55F * crumble;
        this.core.xScale = 1.0F + 0.15F * crumble;
        this.core.zScale = 1.0F + 0.15F * crumble;
    }

    /** Embers breathing in the cracks; white-hot before the blast; out in the end. */
    public static double glow(BossRenderState s) {
        float t = s.ageInTicks + s.seed;
        if (s.deathTime > 0) {
            float flare = 0.75F + 0.25F * Mth.sin(s.deathTime * 0.78F);
            return Math.max(flare * (1.0F - ramp(s.deathTime, 56, 84)), 0.0F);
        }
        float ember = 0.6F + 0.1F * Mth.sin(t * 0.09F) + 0.05F * Mth.sin(t * 0.53F) + (s.phase2 ? 0.2F : 0.0F);
        float hot = switch (s.action) {
            case Suzugama.BLAST -> hold(s.actionTicks, 4, Suzugama.BLAST_START, 62, 76) - 0.45F * hold(s.actionTicks, 60, 66, 72, 76);
            case Suzugama.EMBERS -> hold(s.actionTicks, 0, 10, 32, 44) * 0.6F;
            case Suzugama.TOLL -> 0.6F * Math.max(0, ring(s.actionTicks, Suzugama.TOLL_HIT, 1.0F, 8.0F));
            case Suzugama.PHASE -> hold(s.actionTicks, 4, 24, 34, 46);
            case Suzugama.STAGGER -> -0.35F * hold(s.actionTicks, 0, 8, 50, 62);
            default -> 0.0F;
        };
        return ember + 0.4F * hot;
    }
}
