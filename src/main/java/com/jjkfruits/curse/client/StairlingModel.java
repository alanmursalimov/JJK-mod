package com.jjkfruits.curse.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.Stairling;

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
 * Stairling: five stair treads grown onto a soft grey spine, carried by ten arms as thin as banisters. The face at the
 * front is a blank slab that splits down the middle; what looks at you sits in the dark under the treads. Standing
 * still it stacks itself up like steps. Texture layout 64x64 (drawn at double size).
 */
public class StairlingModel extends EntityModel<CurseRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("stairling"), "main");

    private static final int SEGMENTS = 5;
    private static final float SCALE = 0.88F;
    /** Uneven broken banisters: segment, x, tilt. */
    private static final float[][] SPINDLES = {{1, -4.5F, -0.25F}, {2, 4.5F, 0.15F}, {3, -4.5F, 0.1F}, {4, 4.5F, 0.4F}, {4, -4.5F, -0.15F}};

    private final ModelPart rig;
    private final ModelPart head;
    private final ModelPart rightJaw;
    private final ModelPart leftJaw;
    private final ModelPart[] segments = new ModelPart[SEGMENTS];
    /** Per segment: right, left. */
    private final ModelPart[][] arms = new ModelPart[SEGMENTS][2];
    private final ModelPart[] hair = new ModelPart[4];

    public StairlingModel(ModelPart root) {
        super(root);
        this.rig = root.getChild("rig");
        ModelPart at = this.rig;
        for (int i = 0; i < SEGMENTS; i++) {
            at = at.getChild("segment" + i);
            this.segments[i] = at;
            this.arms[i][0] = at.getChild("right_arm");
            this.arms[i][1] = at.getChild("left_arm");
        }
        this.head = this.segments[0].getChild("head");
        this.rightJaw = this.head.getChild("right_jaw");
        this.leftJaw = this.head.getChild("left_jaw");
        for (int i = 0; i < this.hair.length; i++) {
            this.hair[i] = this.head.getChild("hair" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition rig = root.addOrReplaceChild("rig", CubeListBuilder.create(), PartPose.offset(0, 26.2F, 0).scaled(SCALE));
        PartDefinition at = rig;
        for (int i = 0; i < SEGMENTS; i++) {
            CubeListBuilder cubes = CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -1, 0, 7, 4, 6)
                .texOffs(0, 10).mirror(i % 2 == 1).addBox(-5.5F, -3, -0.6F, 11, 2, 6);
            at = at.addOrReplaceChild("segment" + i, cubes, i == 0 ? PartPose.offset(0, -7, -14) : PartPose.offset(0, 0, 5.6F));
            for (int side = -1; side <= 1; side += 2) {
                PartDefinition arm = at.addOrReplaceChild(side < 0 ? "right_arm" : "left_arm",
                    CubeListBuilder.create().texOffs(6, 18).addBox(-0.5F, -7, -0.5F, 1, 7, 1),
                    PartPose.offsetAndRotation(side * 3.3F, 1.5F, 3, 0, (i - 2) * -0.28F * side, side * 1.05F));
                PartDefinition fore = arm.addOrReplaceChild("fore", CubeListBuilder.create().texOffs(46, 0).addBox(-0.5F, 0, -0.5F, 1, 9, 1),
                    PartPose.offsetAndRotation(0, -6.6F, 0, 0, 0, side * -1.15F));
                fore.addOrReplaceChild("hand", CubeListBuilder.create().texOffs(40, 18).mirror(side > 0).addBox(-1.5F, -0.5F, -2.2F, 3, 1, 3),
                    PartPose.offset(0, 8.6F, 0));
            }
        }
        for (int i = 0; i < SPINDLES.length; i++) {
            PartDefinition segment = rig;
            for (int k = 0; k <= SPINDLES[i][0]; k++) {
                segment = segment.getChild("segment" + k);
            }
            segment.addOrReplaceChild("spindle" + i, CubeListBuilder.create().texOffs(10, 18).addBox(-0.5F, -6, -0.5F, 1, 6, 1),
                PartPose.offsetAndRotation(SPINDLES[i][1], -2.6F, 2.5F, SPINDLES[i][2], 0, SPINDLES[i][2] * 0.6F));
        }

        PartDefinition head = rig.getChild("segment0").addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(34, 10).addBox(-4, -3, -6, 8, 2, 6)
                .texOffs(14, 18).addBox(-1.5F, -5.5F, -4.5F, 3, 3, 3),
            PartPose.offset(0, 0.5F, 0.4F));
        head.addOrReplaceChild("throat", CubeListBuilder.create().texOffs(26, 18).addBox(-3, -1, -2.5F, 6, 3, 1), PartPose.ZERO);
        head.addOrReplaceChild("right_jaw", CubeListBuilder.create().texOffs(26, 0).addBox(0, -1.2F, -6, 4, 4, 6), PartPose.offset(-4, 0, 0));
        head.addOrReplaceChild("left_jaw", CubeListBuilder.create().texOffs(26, 0).mirror().addBox(-4, -1.2F, -6, 4, 4, 6), PartPose.offset(4, 0, 0));
        for (int i = 0; i < 4; i++) {
            float side = i < 2 ? -1 : 1;
            head.addOrReplaceChild("hair" + i, CubeListBuilder.create().texOffs(0, 18).mirror(i % 2 == 0).addBox(-1.5F, 0, 0, 3, 8, 0),
                PartPose.offsetAndRotation(side * 4.3F, -2.8F, i % 2 == 0 ? -4.2F : -1.2F, 0, side * -Mth.HALF_PI, 0));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(CurseRenderState s) {
        super.setupAnim(s);
        float t = s.ageInTicks + s.seed;
        float walk = s.walkAnimationPos * 1.25F;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.4F);
        float dead = s.dying();
        float grab = s.in(Stairling.GRAB);
        float rear = grab < 0 ? 0 : Anim.hold(grab, 0, 6, Stairling.GRAB_WINDUP - 1, Stairling.GRAB_WINDUP + 2);
        float leap = grab < 0 ? 0 : Anim.hold(grab, Stairling.GRAB_WINDUP - 1, Stairling.GRAB_WINDUP + 2, Stairling.GRAB_WINDUP + 7, 26);

        // Standing still it becomes a flight of stairs again; the arms stretch to hold it up.
        float stair = (1.0F - speed) * (1.0F - s.climb) * (1.0F - Math.max(rear, leap)) * (1.0F - dead);
        for (int i = 0; i < SEGMENTS; i++) {
            ModelPart segment = this.segments[i];
            float lift = 1.5F * stair;
            if (i > 0) {
                segment.y -= lift;
                segment.yRot += Mth.sin(walk * 0.7F - i * 0.9F) * 0.17F * speed + Mth.sin(t * 0.05F - i) * 0.03F;
                segment.xRot += Mth.sin(t * 0.09F - i * 0.8F) * 0.03F;
            }
            for (int side = 0; side < 2; side++) {
                ModelPart arm = this.arms[i][side];
                ModelPart fore = arm.getChild("fore");
                float dir = side == 0 ? -1.0F : 1.0F;
                float phase = walk * 1.4F + i * 1.25F + (side == 0 ? 0 : Mth.PI);
                arm.yRot += Mth.sin(phase) * 0.5F * speed;
                arm.zRot += dir * -Math.max(0.0F, Mth.cos(phase)) * 0.35F * speed;
                fore.yScale += lift * i / 9.0F;
                // Idle: single fingers and arms feel their way over the ground.
                float feel = Math.max(0.0F, Mth.sin(t * 0.08F + i * 1.7F + side * 2.4F) - 0.8F) * 5.0F * (1.0F - speed);
                fore.zRot += dir * Mth.sin(t * 0.9F) * 0.12F * feel;
                arm.yRot += Mth.sin(t * 0.5F) * 0.1F * feel;
            }
        }
        this.head.yRot += Mth.clamp(s.yRot, -55.0F, 55.0F) * Mth.DEG_TO_RAD;
        this.head.xRot += Mth.clamp(s.xRot, -30.0F, 30.0F) * Mth.DEG_TO_RAD * 0.7F;
        this.head.zRot += Mth.sin(t * 0.06F) * 0.14F;
        float mouth = 0.06F + 0.1F * Math.max(0.0F, Mth.sin(t * 0.1F)) + (s.hasRedOverlay ? 0.4F : 0.0F);

        if (rear > 0) {
            // Front half up, all hands spread, the face splits open.
            this.segments[0].y -= 6.0F * rear;
            this.segments[0].z += 2.0F * rear;
            this.segments[0].xRot -= 0.75F * rear;
            this.segments[1].xRot += 0.4F * rear;
            this.segments[2].xRot += 0.35F * rear;
            this.segments[3].y += 1.0F * rear;
            this.head.xRot += 0.6F * rear;
            for (int i = 0; i < 3; i++) {
                for (int side = 0; side < 2; side++) {
                    float dir = side == 0 ? -1.0F : 1.0F;
                    this.arms[i][side].zRot += dir * -0.35F * rear;
                    this.arms[i][side].xRot -= 0.5F * rear;
                    this.arms[i][side].getChild("fore").zRot += dir * (0.75F + 0.1F * Mth.sin(t * 2.5F + i)) * rear;
                }
            }
            mouth += 0.85F * rear;
        }
        if (leap > 0) {
            for (int i = 0; i < SEGMENTS; i++) {
                for (int side = 0; side < 2; side++) {
                    float dir = side == 0 ? -1.0F : 1.0F;
                    // Front arms reach forward and close, back arms trail behind.
                    this.arms[i][side].yRot += dir * (i < 3 ? -1.0F : 0.9F) * leap;
                    this.arms[i][side].getChild("fore").zRot += dir * (i < 3 ? 0.5F : 0.7F) * leap;
                }
            }
            mouth += 0.95F * leap;
        }
        this.rightJaw.yRot += mouth;
        this.leftJaw.yRot -= mouth;
        for (int i = 0; i < this.hair.length; i++) {
            this.hair[i].xRot += Mth.sin(t * 0.12F + i) * 0.06F + 0.35F * speed;
        }

        // Up the wall: the whole rig turns belly to the wall.
        this.rig.xRot -= Mth.HALF_PI * s.climb;
        this.rig.y -= 11.0F * s.climb;
        this.rig.z -= 1.0F * s.climb;

        float lean = Anim.dodge(s);
        this.rig.zRot += 0.5F * lean;
        this.rig.y -= 1.5F * lean;

        if (dead > 0) {
            // Rolls over and curls up, arms folding in like a dying spider.
            float roll = Anim.ramp(dead, 0.0F, 0.5F);
            float curl = Anim.ramp(dead, 0.2F, 1.0F);
            this.rig.zRot += Mth.PI * roll;
            this.rig.y -= 9.0F * roll;
            for (int i = 0; i < SEGMENTS; i++) {
                this.segments[i].xRot += i == 0 ? 0.0F : -0.3F * curl;
                for (int side = 0; side < 2; side++) {
                    float dir = side == 0 ? -1.0F : 1.0F;
                    this.arms[i][side].zRot += dir * -0.5F * curl + Mth.sin(t * 2.0F + i) * 0.12F * (1.0F - dead);
                    this.arms[i][side].getChild("fore").zRot -= dir * 0.8F * curl;
                }
            }
        }
    }

    /** The eyes under the treads narrow when it creeps and widen before it grabs. */
    public static double glow(CurseRenderState s) {
        float blink = Mth.sin((s.ageInTicks + s.seed) * 0.07F) > 0.985F ? 0.1F : 1.0F;
        return blink * (0.7 + 0.1 * Mth.sin(s.ageInTicks * 0.2F) + (s.in(Stairling.GRAB) >= 0 ? 0.3 : 0.0));
    }
}
