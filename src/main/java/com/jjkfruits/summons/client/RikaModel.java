package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.entity.Rika;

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
 * Rika, Queen of Curses (JJK 0 look): a hunched, legless upper body that trails off into a curling tail, a huge head
 * whose jaw (separate part, full of big square teeth) opens to roar, small eyes under a heavy brow, hair-like
 * tendrils, a tilted bone ring around the shoulders and two very long arms with big clawed hands. Model space is
 * about 30 px tall (the entity's SCALE attribute makes her 3.8 / 6 blocks tall). The arms use a two-bone IK aimed
 * at {@link Rika#holdOffset} while grabbing, slamming, throwing or smashing, so the hands meet exactly where the
 * held victim is placed.
 */
public class RikaModel extends EntityModel<RikaRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("summons_rika"), "main");

    private static final float CORE_Y = 12.0F;
    private static final float UPPER_LEN = 12.0F;
    private static final float LOWER_LEN = 14.5F;
    private static final float SHOULDER_X = 9.0F;
    private static final float SHOULDER_Y = -9.0F;
    private static final float SHOULDER_Z = -1.0F;
    private static final int TENDRILS = 8;
    private static final float[][] TENDRIL_POSE = {
        // x, y, z, xRot, zRot
        {-4.0F, -10.0F, -7.0F, -0.45F, -0.55F},
        {4.0F, -10.0F, -7.0F, -0.45F, 0.55F},
        {-2.0F, -11.0F, -3.0F, -0.8F, -0.2F},
        {2.0F, -11.0F, -3.0F, -0.8F, 0.2F},
        {-5.0F, -9.0F, 0.0F, -1.25F, -0.75F},
        {5.0F, -9.0F, 0.0F, -1.25F, 0.75F},
        {-3.0F, -5.0F, 0.5F, 2.75F, -0.25F},
        {3.0F, -5.0F, 0.5F, 2.75F, 0.25F},
    };

    private final ModelPart core;
    private final ModelPart torso;
    private final ModelPart tail1;
    private final ModelPart tail2;
    private final ModelPart tail3;
    private final ModelPart ringA;
    private final ModelPart ringB;
    private final ModelPart spikes;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart[] tendrils = new ModelPart[TENDRILS];
    private final ModelPart[] tendrilTips = new ModelPart[TENDRILS];
    private final Arm right;
    private final Arm left;

    /** One arm: upper arm, forearm, hand, four fingers with claws and a thumb. side = -1 right (model -x), +1 left. */
    private static final class Arm {
        final float side;
        final ModelPart upper;
        final ModelPart fore;
        final ModelPart hand;
        final ModelPart[] fingers = new ModelPart[4];
        final ModelPart[] claws = new ModelPart[4];
        final ModelPart thumb;

        Arm(ModelPart torso, String name, float side) {
            this.side = side;
            this.upper = torso.getChild(name);
            this.fore = this.upper.getChild("forearm");
            this.hand = this.fore.getChild("hand");
            for (int i = 0; i < 4; i++) {
                this.fingers[i] = this.hand.getChild("finger" + i);
                this.claws[i] = this.fingers[i].getChild("claw");
            }
            this.thumb = this.hand.getChild("thumb");
        }

        /** Curl the fingers towards the inside (positive) or splay them outwards (negative). */
        void curl(float amount, float age) {
            float in = this.side; // inward rotation sign around z
            for (int i = 0; i < 4; i++) {
                float twitch = Mth.sin(age * 0.15F + i * 1.3F) * 0.04F;
                this.fingers[i].zRot = in * (amount * 0.8F + twitch);
                this.claws[i].zRot = in * amount * 0.7F;
            }
            this.thumb.zRot = -in * (0.5F + amount * 0.4F);
            this.thumb.xRot = -0.3F;
        }
    }

    public RikaModel(ModelPart root) {
        super(root);
        this.core = root.getChild("core");
        this.torso = this.core.getChild("torso");
        this.tail1 = this.torso.getChild("tail1");
        this.tail2 = this.tail1.getChild("tail2");
        this.tail3 = this.tail2.getChild("tail3");
        this.ringA = this.torso.getChild("ring_a");
        this.ringB = this.torso.getChild("ring_b");
        this.spikes = this.torso.getChild("spikes");
        this.head = this.torso.getChild("head");
        this.jaw = this.head.getChild("jaw");
        for (int i = 0; i < TENDRILS; i++) {
            this.tendrils[i] = this.head.getChild("tendril" + i);
            this.tendrilTips[i] = this.tendrils[i].getChild("tip");
        }
        this.right = new Arm(this.torso, "right_arm", -1.0F);
        this.left = new Arm(this.torso, "left_arm", 1.0F);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition core = root.addOrReplaceChild("core", CubeListBuilder.create(), PartPose.offset(0.0F, CORE_Y, 0.0F));
        PartDefinition torso = core.addOrReplaceChild("torso", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-7.0F, -12.0F, -4.0F, 14.0F, 10.0F, 8.0F)
            .texOffs(0, 18).addBox(-5.0F, -2.0F, -3.0F, 10.0F, 6.0F, 6.0F), PartPose.rotation(0.15F, 0.0F, 0.0F));

        // trailing lower body
        PartDefinition tail1 = torso.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(0, 30).addBox(-4.0F, 0.0F, -3.0F, 8.0F, 5.0F, 6.0F),
            PartPose.offset(0.0F, 4.0F, 0.0F));
        PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(28, 30).addBox(-3.0F, 0.0F, -2.0F, 6.0F, 5.0F, 4.0F),
            PartPose.offset(0.0F, 4.6F, 0.5F));
        tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(48, 30).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 5.0F, 3.0F),
            PartPose.offset(0.0F, 4.6F, 0.0F));

        // bone ring around the shoulders (two square frames, one turned 45 degrees -> spiky halo)
        CubeListBuilder ring = CubeListBuilder.create()
            .texOffs(64, 0).addBox(-13.0F, -1.0F, -14.0F, 26.0F, 2.0F, 2.0F)
            .texOffs(64, 0).addBox(-13.0F, -1.0F, 12.0F, 26.0F, 2.0F, 2.0F)
            .texOffs(64, 4).addBox(-14.0F, -1.0F, -13.0F, 2.0F, 2.0F, 26.0F)
            .texOffs(64, 4).mirror().addBox(12.0F, -1.0F, -13.0F, 2.0F, 2.0F, 26.0F);
        torso.addOrReplaceChild("ring_a", ring, PartPose.offsetAndRotation(0.0F, -7.0F, 0.0F, 0.15F, 0.0F, 0.0F));
        torso.addOrReplaceChild("ring_b", ring, PartPose.offsetAndRotation(0.0F, -7.0F, 0.0F, 0.15F, 0.785F, 0.0F));

        // back spikes (full manifestation only)
        torso.addOrReplaceChild("spikes", CubeListBuilder.create()
            .texOffs(8, 42).addBox(-1.0F, -11.0F, 3.0F, 2.0F, 3.0F, 4.0F)
            .texOffs(8, 42).addBox(-1.0F, -7.5F, 3.0F, 2.0F, 3.0F, 4.0F)
            .texOffs(8, 42).addBox(-1.0F, -4.0F, 2.0F, 2.0F, 3.0F, 4.0F)
            .texOffs(8, 42).addBox(-5.0F, -10.0F, 3.0F, 2.0F, 3.0F, 4.0F)
            .texOffs(8, 42).addBox(3.0F, -10.0F, 3.0F, 2.0F, 3.0F, 4.0F), PartPose.ZERO);

        // head: big skull, upper jaw with a row of big square teeth, dark mouth, heavy brow
        CubeListBuilder headCubes = CubeListBuilder.create()
            .texOffs(0, 64).addBox(-6.0F, -11.0F, -10.0F, 12.0F, 9.0F, 11.0F)
            .texOffs(46, 64).addBox(-5.0F, -2.0F, -11.0F, 10.0F, 3.0F, 10.0F)
            .texOffs(86, 64).addBox(-4.0F, -1.0F, -10.0F, 8.0F, 3.0F, 8.0F)
            .texOffs(86, 77).addBox(-6.5F, -8.0F, -11.0F, 13.0F, 2.0F, 2.0F);
        for (int i = 0; i < 7; i++) {
            headCubes.texOffs(0, 42).addBox(-4.6F + i * 1.45F, 1.0F, -11.3F, 1.0F, 2.0F, 1.0F);
        }
        headCubes.texOffs(0, 42).addBox(-5.3F, 1.0F, -9.5F, 1.0F, 2.0F, 1.0F)
            .texOffs(0, 42).addBox(-5.3F, 1.0F, -7.5F, 1.0F, 2.0F, 1.0F)
            .texOffs(0, 42).addBox(4.3F, 1.0F, -9.5F, 1.0F, 2.0F, 1.0F)
            .texOffs(0, 42).addBox(4.3F, 1.0F, -7.5F, 1.0F, 2.0F, 1.0F);
        PartDefinition head = torso.addOrReplaceChild("head", headCubes, PartPose.offset(0.0F, -12.0F, -3.0F));

        CubeListBuilder jawCubes = CubeListBuilder.create().texOffs(46, 77).addBox(-5.0F, 0.0F, -10.0F, 10.0F, 3.0F, 10.0F);
        for (int i = 0; i < 6; i++) {
            jawCubes.texOffs(0, 42).addBox(-3.9F + i * 1.45F, -1.6F, -10.0F, 1.0F, 2.0F, 1.0F);
        }
        jawCubes.texOffs(0, 42).addBox(-5.2F, -1.6F, -8.5F, 1.0F, 2.0F, 1.0F)
            .texOffs(0, 42).addBox(4.2F, -1.6F, -8.5F, 1.0F, 2.0F, 1.0F);
        head.addOrReplaceChild("jaw", jawCubes, PartPose.offset(0.0F, 1.0F, -1.0F));

        for (int i = 0; i < TENDRILS; i++) {
            float[] p = TENDRIL_POSE[i];
            PartDefinition t = head.addOrReplaceChild("tendril" + i, CubeListBuilder.create().texOffs(36, 42).addBox(-1.0F, -9.0F, -1.0F, 2.0F, 9.0F, 2.0F),
                PartPose.offsetAndRotation(p[0], p[1], p[2], p[3], 0.0F, p[4]));
            t.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(44, 42).addBox(-0.5F, -7.0F, -0.5F, 1.0F, 7.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, -8.5F, 0.0F, -0.5F, 0.0F, 0.0F));
        }

        addArm(torso, "right_arm", -1.0F, false);
        addArm(torso, "left_arm", 1.0F, true);
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static void addArm(PartDefinition torso, String name, float side, boolean mirror) {
        PartDefinition upper = torso.addOrReplaceChild(name, CubeListBuilder.create().mirror(mirror)
            .texOffs(0, 96).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F)
            .texOffs(24, 96).addBox(-2.5F, -1.0F, -2.5F, 5.0F, 13.0F, 5.0F),
            PartPose.offset(side * SHOULDER_X, SHOULDER_Y, SHOULDER_Z));
        PartDefinition fore = upper.addOrReplaceChild("forearm", CubeListBuilder.create().mirror(mirror)
            .texOffs(44, 96).addBox(-2.5F, 0.0F, -2.5F, 5.0F, 12.0F, 5.0F), PartPose.offset(0.0F, UPPER_LEN, 0.0F));
        PartDefinition hand = fore.addOrReplaceChild("hand", CubeListBuilder.create().mirror(mirror)
            .texOffs(64, 96).addBox(-2.0F, 0.0F, -3.5F, 4.0F, 5.0F, 7.0F), PartPose.offset(0.0F, 12.0F, 0.0F));
        float[] fz = {-2.6F, -0.9F, 0.8F, 2.5F};
        for (int i = 0; i < 4; i++) {
            PartDefinition f = hand.addOrReplaceChild("finger" + i, CubeListBuilder.create().mirror(mirror)
                .texOffs(20, 42).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F), PartPose.offset(0.0F, 4.6F, fz[i]));
            f.addOrReplaceChild("claw", CubeListBuilder.create().mirror(mirror)
                .texOffs(4, 42).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offset(0.0F, 4.8F, 0.0F));
        }
        PartDefinition thumb = hand.addOrReplaceChild("thumb", CubeListBuilder.create().mirror(mirror)
            .texOffs(28, 42).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.offset(-side * 1.6F, 2.0F, -3.0F));
        thumb.addOrReplaceChild("claw", CubeListBuilder.create().mirror(mirror)
            .texOffs(4, 42).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offset(0.0F, 3.8F, 0.0F));
    }

    // ---- animation ------------------------------------------------------------------------------------------------

    @Override
    public void setupAnim(RikaRenderState state) {
        super.setupAnim(state);
        float age = state.ageInTicks;
        float t = state.stateTime;
        float bob = Mth.sin(age * 0.08F);
        float breath = Mth.sin(age * 0.11F);

        // floating body
        this.core.y = CORE_Y + bob * 1.2F;
        this.torso.xRot = 0.15F + breath * 0.03F;
        this.torso.yRot = 0.0F;
        this.spikes.visible = state.full;
        this.ringB.visible = state.full;
        float headScale = state.full ? 1.35F : 1.25F;
        this.head.xScale = headScale;
        this.head.yScale = headScale;
        this.head.zScale = headScale;

        // tail swaying like a trailing ghost
        this.tail1.xRot = 0.25F + Mth.sin(age * 0.07F) * 0.1F;
        this.tail2.xRot = 0.3F + Mth.sin(age * 0.07F - 0.7F) * 0.15F;
        this.tail3.xRot = 0.35F + Mth.sin(age * 0.07F - 1.4F) * 0.22F;
        this.tail1.zRot = Mth.sin(age * 0.05F) * 0.06F;
        this.tail2.zRot = Mth.sin(age * 0.05F - 0.8F) * 0.1F;
        this.tail3.zRot = Mth.sin(age * 0.05F - 1.6F) * 0.16F;

        // slowly turning bone ring
        this.ringA.yRot = age * 0.012F;
        this.ringB.yRot = 0.785F + age * 0.012F;
        this.ringA.xRot = 0.15F + bob * 0.03F;
        this.ringB.xRot = 0.15F + bob * 0.03F;

        // head: follows the look direction, creepy idle tilt, jaw from the entity
        float headYaw = Mth.clamp(state.yRot, -60.0F, 60.0F) * Mth.DEG_TO_RAD;
        float headPitch = Mth.clamp(state.xRot, -40.0F, 40.0F) * Mth.DEG_TO_RAD;
        this.head.yRot = headYaw;
        this.head.xRot = headPitch * 0.7F - 0.1F;
        this.head.zRot = Mth.sin(age * 0.045F) * 0.09F;
        this.jaw.xRot = 0.05F + state.jaw * 1.05F;

        float tendrilScale = state.full ? 1.35F : 1.0F;
        for (int i = 0; i < TENDRILS; i++) {
            float phase = age * 0.1F + i * 0.9F;
            this.tendrils[i].xRot = TENDRIL_POSE[i][3] + Mth.sin(phase) * 0.1F;
            this.tendrils[i].zRot = TENDRIL_POSE[i][4] + Mth.cos(phase * 0.8F) * 0.07F;
            this.tendrilTips[i].xRot = -0.5F + Mth.sin(phase - 0.8F) * 0.25F;
            this.tendrils[i].xScale = tendrilScale;
            this.tendrils[i].yScale = tendrilScale;
            this.tendrils[i].zScale = tendrilScale;
        }

        switch (state.attackState) {
            case Rika.GRAB, Rika.SLAM, Rika.THROW, Rika.SMASH -> {
                this.torso.xRot = state.attackState == Rika.SMASH && t < Rika.SMASH_HIT - 3 ? -0.15F : 0.25F;
                double[] o = Rika.holdOffset(state.attackState, t);
                boolean holding = state.heldHalfWidth > 0.0F;
                float spread = holding ? state.heldHalfWidth + 2.3F : (state.attackState == Rika.SMASH ? 2.6F : 5.0F);
                float tx = spread;
                float ty = 24.0F - (float) o[1] * 16.0F;
                float tz = -(float) o[0] * 16.0F;
                aim(this.right, -tx, ty, tz);
                aim(this.left, tx, ty, tz);
                float grip = holding || state.attackState == Rika.SMASH ? 1.0F
                    : (state.attackState == Rika.GRAB ? -0.2F + Math.min(1.0F, t / Rika.GRAB_REACH) * 0.6F : 0.3F);
                if (holding) {
                    grip += Mth.sin(age * 0.8F) * 0.1F; // squeezing
                }
                this.right.curl(grip, age);
                this.left.curl(grip, age);
                if (state.attackState == Rika.SLAM || state.attackState == Rika.SMASH) {
                    this.head.xRot -= 0.25F;
                }
                if (holding) {
                    this.head.xRot += 0.25F; // look down at the victim
                }
            }
            case Rika.ROAR -> {
                float k = Math.min(1.0F, t / Rika.ROAR_BLAST);
                float shake = t >= Rika.ROAR_BLAST && t < Rika.ROAR_END - 3 ? Mth.sin(age * 2.2F) * 0.06F : 0.0F;
                this.torso.xRot = Mth.lerp(k, 0.15F, -0.2F);
                this.head.xRot = Mth.lerp(k, -0.1F, -0.55F) + shake;
                this.head.yRot += shake;
                pose(this.right, Mth.lerp(k, -0.7F, -1.1F), 0.0F, Mth.lerp(k, 0.1F, 1.05F), -0.5F);
                pose(this.left, Mth.lerp(k, -0.7F, -1.1F), 0.0F, Mth.lerp(k, 0.1F, 1.05F), -0.5F);
                this.right.curl(-0.4F * k, age);
                this.left.curl(-0.4F * k, age);
                for (ModelPart tendril : this.tendrils) {
                    tendril.xRot -= 0.35F * k; // hair flies up
                }
            }
            case Rika.SWIPE_R, Rika.SWIPE_L -> {
                Arm swing = state.attackState == Rika.SWIPE_R ? this.right : this.left;
                Arm rest = swing == this.right ? this.left : this.right;
                float k = Mth.clamp((t - 1.0F) / (Rika.SWIPE_HIT + 1.0F - 1.0F), 0.0F, 1.0F);
                k = k * k;
                float s = swing.side;
                // raised and out -> sweeping across the front
                float x = Mth.lerp(k, -2.5F, -1.0F);
                float y = Mth.lerp(k, -0.6F, 0.9F);
                pose(swing, x, y, Mth.lerp(k, 0.5F, 0.0F), Mth.lerp(k, -0.3F, -0.5F));
                swing.curl(-0.5F, age);
                idleArm(rest, age, bob);
                this.torso.yRot = Mth.lerp(k, -s * 0.2F, s * 0.3F);
                this.head.yRot -= this.torso.yRot * 0.5F;
            }
            default -> {
                idleArm(this.right, age, bob);
                idleArm(this.left, age, bob);
            }
        }
    }

    /** Guard pose: arms forward and a bit inward, hands at the owner's sides, slowly swaying. */
    private void idleArm(Arm arm, float age, float bob) {
        float sway = Mth.sin(age * 0.06F + (arm.side > 0 ? 1.3F : 0.0F));
        pose(arm, -0.6F + sway * 0.07F + bob * 0.03F, 0.12F + sway * 0.04F, -0.06F + sway * 0.03F, -0.7F - sway * 0.06F);
        arm.curl(0.35F + sway * 0.1F, age);
    }

    /**
     * Pose an arm by hand: upper xRot / yRot (sign-corrected by side: positive y = inward) / zRot (positive = outward),
     * forearm bend.
     */
    private static void pose(Arm arm, float upperX, float upperYIn, float outward, float foreX) {
        arm.upper.xRot = upperX;
        arm.upper.yRot = arm.side * upperYIn;
        arm.upper.zRot = -arm.side * outward;
        arm.fore.xRot = foreX;
        arm.hand.xRot = 0.0F;
        arm.hand.zRot = 0.0F;
    }

    /**
     * Two-bone IK: aim the arm so that the palm centre ends up at the model-space point (tx, ty, tz); the elbow bends
     * downwards. The target is converted into the torso's frame (the torso only pitches).
     */
    private void aim(Arm arm, float tx, float ty, float tz) {
        // model space -> core -> torso frame (undo torso pitch)
        float cy = ty - this.core.y;
        float cz = tz - this.core.z;
        float a = -this.torso.xRot;
        float ly = cy * Mth.cos(a) - cz * Mth.sin(a);
        float lz = cy * Mth.sin(a) + cz * Mth.cos(a);
        float dx = tx - arm.side * SHOULDER_X;
        float dy = ly - SHOULDER_Y;
        float dz = lz - SHOULDER_Z;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-3F) {
            return;
        }
        float nx = dx / len;
        float ny = dy / len;
        float nz = dz / len;
        float horiz = Mth.sqrt(nx * nx + nz * nz);
        float theta = -(float) Mth.atan2(horiz, ny);
        float phi = horiz < 1.0E-4F ? 0.0F : (float) Mth.atan2(-nx, -nz);
        float d = Mth.clamp(len, Math.abs(UPPER_LEN - LOWER_LEN) + 0.5F, UPPER_LEN + LOWER_LEN - 0.05F);
        float cosA = (UPPER_LEN * UPPER_LEN + d * d - LOWER_LEN * LOWER_LEN) / (2.0F * UPPER_LEN * d);
        float cosC = (UPPER_LEN * UPPER_LEN + LOWER_LEN * LOWER_LEN - d * d) / (2.0F * UPPER_LEN * LOWER_LEN);
        float angA = (float) Math.acos(Mth.clamp(cosA, -1.0F, 1.0F));
        float angC = (float) Math.acos(Mth.clamp(cosC, -1.0F, 1.0F));
        arm.upper.xRot = theta + angA;
        arm.upper.yRot = phi;
        arm.upper.zRot = 0.0F;
        arm.fore.xRot = -((float) Math.PI - angC);
        arm.hand.xRot = 0.0F;
        arm.hand.zRot = 0.0F;
    }
}
