package com.jjkfruits.curse.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.Mumbler;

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
 * Mumbler: a sagging, eyeless lump on four stubs. Six mismatched mouths whisper out of step, ears of other people grow
 * wherever there is room. Texture layout 128x128 (the pictures are drawn at double size).
 */
public class MumblerModel extends EntityModel<CurseRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("mumbler"), "main");

    /** x, y, z, xRot, yRot, zRot, scale. The first is the big one that spits. */
    private static final float[][] MOUTHS = {
        {-0.5F, -6.5F, -9.3F, 0.0F, 0.0F, 0.06F, 1.0F},
        {-10.2F, -6.0F, 1.5F, 0.0F, Mth.HALF_PI, -0.35F, 1.15F},
        {10.2F, -5.0F, -3.0F, 0.0F, -Mth.HALF_PI, 0.5F, 0.9F},
        {-2.5F, -15.5F, -4.6F, -0.35F, 0.1F, -0.25F, 0.95F},
        {1.0F, -6.0F, 9.3F, 0.0F, Mth.PI, 0.3F, 0.85F},
        {6.0F, -11.0F, -8.2F, 0.0F, 0.0F, 1.1F, 0.7F},
    };
    private static final float[][] EARS = {
        {-6.0F, -15.5F, 1.0F, -0.1F, 0.3F, -0.5F},
        {5.5F, -15.0F, 2.0F, 0.1F, -0.5F, 0.6F},
        {-9.0F, -11.5F, -4.0F, 0.0F, 0.6F, -1.1F},
        {9.0F, -11.0F, 4.5F, 0.0F, -0.9F, 1.0F},
        {0.5F, -15.8F, 6.0F, 0.5F, 2.6F, 0.1F},
    };
    /** x, y, z, xRot, yRot, zRot, scale. */
    private static final float[][] ROLLS = {
        {-6.5F, -10.5F, 4.0F, 0.25F, 0.5F, -0.5F, 0.9F},
        {6.5F, -10.0F, 0.5F, -0.1F, -0.4F, 0.6F, 0.85F},
        {4.5F, -4.5F, 5.5F, 0.35F, 0.7F, 0.15F, 0.95F},
        {-5.5F, -4.0F, 5.0F, 0.2F, -0.5F, -0.2F, 0.9F},
    };
    private static final float[][] LEGS = {{-7, -6}, {7, -6}, {-7, 6}, {7, 6}};

    private final ModelPart lump;
    private final ModelPart body;
    private final ModelPart sag;
    private final ModelPart hump;
    private final ModelPart tongue;
    private final ModelPart[] mouths = new ModelPart[MOUTHS.length];
    private final ModelPart[] ears = new ModelPart[EARS.length];
    private final ModelPart[] legs = new ModelPart[LEGS.length];

    public MumblerModel(ModelPart root) {
        super(root);
        this.lump = root.getChild("lump");
        this.body = this.lump.getChild("body");
        this.sag = this.body.getChild("sag");
        this.hump = this.body.getChild("hump");
        for (int i = 0; i < this.mouths.length; i++) {
            this.mouths[i] = this.body.getChild("mouth" + i);
        }
        this.tongue = this.mouths[0].getChild("lower").getChild("tongue");
        for (int i = 0; i < this.ears.length; i++) {
            this.ears[i] = this.body.getChild("ear" + i);
        }
        for (int i = 0; i < this.legs.length; i++) {
            this.legs[i] = this.lump.getChild("leg" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // The pivot is on the ground, so squashing keeps the feet down.
        PartDefinition lump = root.addOrReplaceChild("lump", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
        PartDefinition body = lump.addOrReplaceChild("body", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-9, -12.5F, -8, 18, 10, 16), PartPose.ZERO);
        body.addOrReplaceChild("sag", CubeListBuilder.create().texOffs(0, 26).addBox(-10, 0, -9, 20, 6, 18), PartPose.offset(0, -7.2F, 0));
        PartDefinition hump = body.addOrReplaceChild("hump", CubeListBuilder.create().texOffs(76, 26).addBox(-6, -5, -5.5F, 12, 5, 11),
            PartPose.offsetAndRotation(-1.0F, -11.5F, 1.0F, 0.08F, 0.12F, -0.08F));
        hump.addOrReplaceChild("boil", CubeListBuilder.create().texOffs(0, 50).addBox(-2.5F, -4, -2.5F, 5, 4, 5),
            PartPose.offsetAndRotation(4.5F, -2.5F, -2.0F, 0.2F, 0.3F, 0.5F));

        // Rolls of flesh spilling over the edges, so that nothing about it is straight.
        for (int i = 0; i < ROLLS.length; i++) {
            float[] r = ROLLS[i];
            body.addOrReplaceChild("roll" + i, CubeListBuilder.create().texOffs(76, 26).mirror(i % 2 == 1).addBox(-6, -2.5F, -5.5F, 12, 5, 11),
                PartPose.offsetAndRotation(r[0], r[1], r[2], r[3], r[4], r[5]).scaled(r[6]));
        }
        for (int i = 0; i < MOUTHS.length; i++) {
            float[] m = MOUTHS[i];
            boolean big = i == 0;
            PartDefinition mouth = body.addOrReplaceChild("mouth" + i, CubeListBuilder.create(),
                PartPose.offsetAndRotation(m[0], m[1], m[2], m[3], m[4], m[5]).scaled(m[6]));
            CubeListBuilder throat = big ? CubeListBuilder.create().texOffs(54, 50).addBox(-5, -2.5F, 0, 10, 5, 1)
                : CubeListBuilder.create().texOffs(86, 50).addBox(-2.5F, -2, 0, 5, 4, 1);
            mouth.addOrReplaceChild("throat", throat, PartPose.ZERO);
            CubeListBuilder upper = big ? CubeListBuilder.create().texOffs(98, 50).addBox(-6, -2, -1.2F, 12, 2, 2)
                : CubeListBuilder.create().texOffs(0, 59).addBox(-3, -2, -1.2F, 6, 2, 2);
            CubeListBuilder lower = big ? CubeListBuilder.create().texOffs(98, 50).mirror().addBox(-6, 0, -1.2F, 12, 2, 2)
                : CubeListBuilder.create().texOffs(0, 59).mirror().addBox(-3, 0, -1.2F, 6, 2, 2);
            // Teeth of different people: uneven gaps, uneven length.
            float[] top = big ? new float[] {-4.6F, -2.9F, -0.4F, 1.6F, 3.4F} : new float[] {-1.8F, 0.6F};
            float[] bottom = big ? new float[] {-3.6F, -1.2F, 2.4F} : new float[] {-0.7F};
            for (int k = 0; k < top.length; k++) {
                upper.texOffs(16, 59).addBox(top[k], -0.2F - k % 2 * 0.6F, -0.7F, 1, 2, 1);
            }
            for (int k = 0; k < bottom.length; k++) {
                lower.texOffs(16, 59).addBox(bottom[k], -1.8F + k % 2 * 0.5F, -0.7F, 1, 2, 1);
            }
            mouth.addOrReplaceChild("upper", upper, PartPose.ZERO);
            PartDefinition low = mouth.addOrReplaceChild("lower", lower, PartPose.ZERO);
            if (big) {
                low.addOrReplaceChild("tongue", CubeListBuilder.create().texOffs(36, 50).addBox(-1.5F, -0.5F, -6, 3, 1, 6),
                    PartPose.offsetAndRotation(1.0F, 0.0F, 1.0F, 0.2F, 0.0F, 0.0F));
            }
        }
        for (int i = 0; i < EARS.length; i++) {
            float[] e = EARS[i];
            body.addOrReplaceChild("ear" + i, CubeListBuilder.create().texOffs(76, 50).mirror(i % 2 == 1).addBox(-2, -5, -0.5F, 4, 5, 1),
                PartPose.offsetAndRotation(e[0], e[1], e[2], e[3], e[4], e[5]));
        }
        for (int i = 0; i < LEGS.length; i++) {
            lump.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(20, 50).addBox(-2, 0, -2, 4, 4, 4),
                PartPose.offsetAndRotation(LEGS[i][0], -4, LEGS[i][1], 0, i % 2 == 0 ? 0.3F : -0.3F, 0));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** Opens a mouth: 0 closed, 1 wide open. */
    private static void open(ModelPart mouth, float amount) {
        float gap = 0.35F + 2.6F * amount;
        mouth.getChild("upper").y = -gap;
        mouth.getChild("lower").y = gap;
        mouth.getChild("throat").yScale = 0.35F + 0.95F * amount;
    }

    @Override
    public void setupAnim(CurseRenderState s) {
        super.setupAnim(s);
        float t = s.ageInTicks + s.seed;
        float dead = s.dying();
        float spit = s.in(Mumbler.SPIT);
        float slam = s.in(Mumbler.SLAM);

        // Breathing, and the squash of every hop.
        float hop = Mth.sin(s.walkAnimationPos * 0.9F) * Math.min(1.0F, s.walkAnimationSpeed * 1.6F);
        float squash = 0.03F * Mth.sin(t * 0.11F) + 0.14F * hop;

        // Six conversations at once: each mouth has its own rhythm and falls silent for a while.
        for (int i = 0; i < this.mouths.length; i++) {
            float talk = Math.max(0.0F, Mth.sin(t * 0.05F + i * 2.1F)) * Math.abs(Mth.sin(t * (0.55F + i * 0.07F) + i));
            open(this.mouths[i], 0.45F * talk + (s.hasRedOverlay ? 0.5F : 0.0F));
        }
        for (int i = 0; i < this.ears.length; i++) {
            float twitch = Math.max(0.0F, Mth.sin(t * 0.13F + i * 1.9F) - 0.85F) * 5.0F;
            this.ears[i].zRot += Mth.sin(t * 2.2F) * 0.35F * twitch;
        }
        this.tongue.xRot += Mth.sin(t * 0.21F) * 0.12F;

        if (spit >= 0) {
            // Swells, every mouth gapes, throws itself forward.
            float swell = Anim.hold(spit, 0, Mumbler.SPIT_WINDUP - 2, Mumbler.SPIT_WINDUP, Mumbler.SPIT_WINDUP + 3);
            float burst = Anim.hold(spit, Mumbler.SPIT_WINDUP - 1, Mumbler.SPIT_WINDUP + 1, Mumbler.SPIT_WINDUP + 3, 30);
            squash -= 0.16F * swell;
            squash += 0.2F * burst;
            this.body.xRot += -0.28F * swell + 0.35F * burst;
            this.hump.yScale += 0.35F * swell;
            this.body.zRot += Mth.sin(t * 2.6F) * 0.03F * swell;
            for (int i = 0; i < this.mouths.length; i++) {
                open(this.mouths[i], i == 0 ? Math.max(0.55F * swell, 1.15F * burst) : 0.9F * swell);
            }
            this.tongue.xRot += 0.9F * burst;
        }
        if (slam >= 0) {
            float low = Anim.hold(slam, 0, Mumbler.SLAM_WINDUP - 3, Mumbler.SLAM_WINDUP - 1, Mumbler.SLAM_WINDUP + 1);
            float air = Anim.hold(slam, Mumbler.SLAM_WINDUP, Mumbler.SLAM_WINDUP + 3, Mumbler.SLAM_WINDUP + 8, Mumbler.SLAM_WINDUP + 11);
            float land = Anim.hold(slam, Mumbler.SLAM_WINDUP + 9, Mumbler.SLAM_WINDUP + 12, Mumbler.SLAM_WINDUP + 13, 33);
            squash += 0.42F * low - 0.28F * air + 0.38F * land;
            this.body.zRot += Mth.sin(t * 2.4F) * 0.04F * low;
            open(this.mouths[0], air + 0.3F * low);
            for (ModelPart leg : this.legs) {
                leg.y += 1.5F * air;
            }
        }

        float lean = Anim.dodge(s);
        this.lump.zRot += 0.35F * lean;
        this.lump.y -= 2.5F * lean;
        squash -= 0.12F * lean;

        if (dead > 0) {
            // The air goes out of it: it sinks into a puddle, all mouths open.
            squash = 0.88F * Anim.ramp(dead, 0.05F, 1.0F);
            this.body.zRot += Mth.sin(t * 1.4F) * 0.08F * (1.0F - dead);
            this.hump.y += 5.0F * dead;
            for (ModelPart mouth : this.mouths) {
                open(mouth, Anim.hold(dead, 0, 0.25F, 0.7F, 1.0F));
            }
        }
        this.lump.yScale = 1.0F - squash;
        this.lump.xScale = 1.0F + squash * 0.55F;
        this.lump.zScale = 1.0F + squash * 0.55F;
        // The belly lags behind the rest.
        this.sag.yScale += 0.12F * Mth.sin(t * 0.11F - 0.9F) + 0.2F * hop;
        float roll = Mth.cos(s.walkAnimationPos * 0.9F) * s.walkAnimationSpeed * 0.5F;
        for (int i = 0; i < this.legs.length; i++) {
            this.legs[i].xRot += i < 2 ? roll : -roll;
        }
        this.hump.yRot += Mth.clamp(s.yRot, -40.0F, 40.0F) * Mth.DEG_TO_RAD * 0.4F;
    }

    /** The throats light up when it is about to spit. */
    public static double glow(CurseRenderState s) {
        float spit = s.in(Mumbler.SPIT);
        return 0.5 + 0.1 * Mth.sin(s.ageInTicks * 0.15F) + (spit >= 0 ? 0.5 * Anim.hold(spit, 0, 14, 20, 30) : 0.0);
    }
}
