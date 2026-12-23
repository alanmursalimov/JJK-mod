package com.jjkfruits.curse.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.Lampwick;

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
 * Lampwick: about three blocks tall, a wet coat with nobody in it. The neck grows out of the collar, bends over and
 * ends in a tin shade with a swollen, sour-green bulb held by four finger bones. Three keys are its fingers, moths
 * never leave it. Texture layout 128x128 (drawn at double size); the halo exists only in the glow picture.
 */
public class LampwickModel extends EntityModel<CurseRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("lampwick"), "main");

    private static final float STOOP = 0.38F;
    private static final int MOTHS = 3;
    private static final int FLAPS = 6;

    private final ModelPart rig;
    private final ModelPart torso;
    private final ModelPart neck;
    private final ModelPart neck1;
    private final ModelPart neck2;
    private final ModelPart lamp;
    private final ModelPart bulb;
    private final ModelPart halo;
    private final ModelPart[] moths = new ModelPart[MOTHS];
    private final ModelPart[] flaps = new ModelPart[FLAPS];
    /** Right, left. */
    private final ModelPart[] arms = new ModelPart[2];
    private final ModelPart[] legs = new ModelPart[2];

    public LampwickModel(ModelPart root) {
        super(root);
        this.rig = root.getChild("rig");
        this.torso = this.rig.getChild("torso");
        this.neck = this.torso.getChild("neck");
        this.neck1 = this.neck.getChild("neck1");
        this.neck2 = this.neck1.getChild("neck2");
        this.lamp = this.neck2.getChild("lamp");
        this.bulb = this.lamp.getChild("bulb");
        this.halo = this.lamp.getChild("halo");
        for (int i = 0; i < MOTHS; i++) {
            this.moths[i] = this.lamp.getChild("moth" + i);
        }
        for (int i = 0; i < FLAPS; i++) {
            this.flaps[i] = this.torso.getChild("flap" + i);
        }
        this.arms[0] = this.torso.getChild("right_arm");
        this.arms[1] = this.torso.getChild("left_arm");
        this.legs[0] = this.rig.getChild("right_leg");
        this.legs[1] = this.rig.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition rig = root.addOrReplaceChild("rig", CubeListBuilder.create(), PartPose.offset(0, 2, 0));
        PartDefinition torso = rig.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(48, 0).addBox(-4, -16, -2.5F, 8, 16, 5)
                .texOffs(56, 24).addBox(-6, -18, -3, 12, 4, 6),
            PartPose.rotation(STOOP, 0, 0));

        // The coat hangs in wet strips around the legs.
        for (int i = 0; i < FLAPS; i++) {
            float x = i < 3 ? (i - 1) * 3.2F : (i - 4) * 3.2F;
            boolean front = i < 3;
            torso.addOrReplaceChild("flap" + i, CubeListBuilder.create().texOffs(90, 0).mirror(i % 2 == 0).addBox(-2.5F, 0, -0.5F, 5, 13, 1),
                PartPose.offsetAndRotation(x, -0.6F, front ? -2.2F : 2.2F, -STOOP + (front ? -0.08F : 0.12F), 0, x * -0.03F));
        }

        PartDefinition neck = torso.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(92, 24).addBox(-1.5F, -7, -1.5F, 3, 7, 3),
            PartPose.offsetAndRotation(0, -17, 0.5F, -0.15F, 0, 0));
        PartDefinition neck1 = neck.addOrReplaceChild("neck1", CubeListBuilder.create().texOffs(92, 24).mirror().addBox(-1.5F, -7, -1.5F, 3, 7, 3),
            PartPose.offsetAndRotation(0, -6.3F, 0, 0.65F, 0, 0.06F));
        PartDefinition neck2 = neck1.addOrReplaceChild("neck2", CubeListBuilder.create().texOffs(108, 24).addBox(-1, -6, -1, 2, 6, 2),
            PartPose.offsetAndRotation(0, -6.3F, 0, 1.05F, 0, -0.05F));

        // The lamp hangs from the end of the neck; its own rotation puts it upright again.
        PartDefinition lamp = neck2.addOrReplaceChild("lamp", CubeListBuilder.create()
                .texOffs(28, 36).addBox(-2.5F, -1, -2.5F, 5, 2, 5)
                .texOffs(0, 24).addBox(-4.5F, 1, -4.5F, 9, 3, 9)
                .texOffs(0, 36).addBox(-3.5F, 10.2F, -3.5F, 7, 1, 7),
            PartPose.offsetAndRotation(0, -5.6F, 0, -STOOP + 0.15F - 0.65F - 1.05F, 0, 0));
        lamp.addOrReplaceChild("bulb", CubeListBuilder.create().texOffs(36, 24).addBox(-2.5F, -3, -2.5F, 5, 6, 5), PartPose.offset(0, 7, 0));
        for (int i = 0; i < 4; i++) {
            float x = i % 2 == 0 ? -3.4F : 3.4F;
            float z = i < 2 ? -3.4F : 3.4F;
            lamp.addOrReplaceChild("rib" + i, CubeListBuilder.create().texOffs(104, 24).addBox(-0.5F, 0, -0.5F, 1, 8, 1),
                PartPose.offsetAndRotation(x, 3.4F, z, (z > 0 ? -1 : 1) * 0.06F, 0, (x > 0 ? 1 : -1) * 0.07F));
        }
        PartDefinition halo = lamp.addOrReplaceChild("halo", CubeListBuilder.create(), PartPose.offset(0, 7, 0));
        for (int i = 0; i < 3; i++) {
            halo.addOrReplaceChild("plane" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-12, -12, 0, 24, 24, 0),
                PartPose.rotation(0, i * Mth.PI / 3.0F, 0));
        }
        for (int i = 0; i < MOTHS; i++) {
            PartDefinition moth = lamp.addOrReplaceChild("moth" + i, CubeListBuilder.create().texOffs(84, 36).addBox(-0.5F, -0.5F, -1, 1, 1, 2),
                PartPose.offset(0, 6, 0).scaled(0.8F));
            moth.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(90, 36).addBox(-3, 0, -1.5F, 3, 0, 3), PartPose.offset(-0.4F, -0.4F, 0));
            moth.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(90, 36).mirror().addBox(0, 0, -1.5F, 3, 0, 3), PartPose.offset(0.4F, -0.4F, 0));
        }

        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "right_" : "left_";
            PartDefinition arm = torso.addOrReplaceChild(s + "arm", CubeListBuilder.create().texOffs(82, 0).mirror(side > 0).addBox(-1, -0.5F, -1, 2, 13, 2),
                PartPose.offsetAndRotation(side * 6.3F, -16.5F, 0, -STOOP - 0.12F, 0, side * -0.1F));
            PartDefinition fore = arm.addOrReplaceChild("fore", CubeListBuilder.create().texOffs(74, 0).mirror(side > 0).addBox(-1, 0, -1, 2, 14, 2),
                PartPose.offsetAndRotation(0, 12.3F, 0, -0.3F, 0, 0));
            PartDefinition palm = fore.addOrReplaceChild("palm", CubeListBuilder.create().texOffs(68, 36).mirror(side > 0).addBox(-1.5F, 0, -1, 3, 3, 2),
                PartPose.offset(0, 13.6F, 0));
            for (int i = 0; i < 3; i++) {
                palm.addOrReplaceChild("key" + i, CubeListBuilder.create()
                        .texOffs(64, 36).addBox(-0.5F, 0, -0.5F, 1, 5, 1)
                        .texOffs(78, 36).addBox(-0.5F, 3 - i % 2, -2.2F, 2, 2, 1),
                    PartPose.offsetAndRotation((i - 1) * 1.2F, 2.6F, -0.3F, -0.25F, 0, (i - 1) * -0.2F));
            }
            PartDefinition leg = rig.addOrReplaceChild(s + "leg", CubeListBuilder.create().texOffs(102, 0).mirror(side > 0).addBox(-1, 0, -1, 2, 11, 2),
                PartPose.offsetAndRotation(side * 2.2F, -0.4F, 0.3F, -0.14F, 0, side * -0.03F));
            leg.addOrReplaceChild("shin", CubeListBuilder.create()
                    .texOffs(110, 0).mirror(side > 0).addBox(-1, 0, -1, 2, 11, 2)
                    .texOffs(48, 36).addBox(-1.5F, 10.5F, -3.6F, 3, 1, 5),
                PartPose.offsetAndRotation(0, 10.9F, 0, 0.14F, 0, 0));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(CurseRenderState s) {
        super.setupAnim(s);
        float t = s.ageInTicks + s.seed;
        float walk = s.walkAnimationPos * 0.55F;
        float speed = Math.min(1.0F, s.walkAnimationSpeed * 1.3F);
        float dead = s.dying();
        float swipe = s.in(Lampwick.SWIPE);
        float dark = s.in(Lampwick.DARK);
        float flare = s.in(Lampwick.FLARE);

        // Long, limping steps: the left leg drags.
        for (int i = 0; i < 2; i++) {
            float phase = walk + (i == 0 ? 0 : Mth.PI);
            float reach = i == 0 ? 0.62F : 0.42F;
            this.legs[i].xRot += Mth.cos(phase) * reach * speed;
            this.legs[i].getChild("shin").xRot += Math.max(0.0F, Mth.sin(phase + 0.4F)) * 0.8F * reach * speed * 1.4F;
            this.arms[i].xRot -= Mth.cos(phase) * 0.28F * speed;
            this.arms[i].getChild("fore").xRot -= Math.max(0.0F, Mth.cos(phase + 0.6F)) * 0.2F * speed;
        }
        this.rig.y += Math.abs(Mth.sin(walk)) * -1.2F * speed;
        this.torso.zRot += Mth.cos(walk) * 0.06F * speed;
        this.torso.xRot += Mth.sin(t * 0.06F) * 0.025F;
        for (int i = 0; i < 2; i++) {
            float dir = i == 0 ? 1.0F : -1.0F;
            this.arms[i].zRot += dir * (0.03F + 0.03F * Mth.sin(t * 0.05F + i));
            for (int k = 0; k < 3; k++) {
                // The keys click against each other.
                this.arms[i].getChild("fore").getChild("palm").getChild("key" + k).xRot += Mth.sin(t * 0.17F + k * 1.5F + i) * 0.12F;
            }
        }
        for (int i = 0; i < FLAPS; i++) {
            this.flaps[i].xRot += Mth.sin(t * 0.09F + i * 1.1F) * 0.05F + (i < 3 ? -0.3F : 0.35F) * speed * (0.6F + 0.4F * Mth.cos(walk * 2 + i));
        }

        // The neck does the looking; the lamp swings after it.
        float yaw = Mth.clamp(s.yRot, -80.0F, 80.0F) * Mth.DEG_TO_RAD;
        float pitch = Mth.clamp(s.xRot, -40.0F, 50.0F) * Mth.DEG_TO_RAD;
        this.neck.yRot += yaw * 0.45F + Mth.sin(t * 0.04F) * 0.08F;
        this.neck1.yRot += yaw * 0.3F;
        this.neck1.xRot += pitch * 0.35F;
        this.lamp.yRot += yaw * 0.25F;
        this.lamp.xRot += pitch * 0.45F + Mth.sin(t * 0.1F) * 0.08F + Mth.sin(walk * 2.0F) * 0.12F * speed;
        this.lamp.zRot += Mth.sin(t * 0.07F + 1.0F) * 0.1F + Mth.cos(walk) * 0.14F * speed;

        float light = (float) glow(s);
        float haloSize = 0.45F + 0.35F * light + 0.02F * Mth.sin(t * 1.7F);

        if (swipe >= 0) {
            float back = Anim.hold(swipe, 0, Lampwick.SWIPE_WINDUP - 4, Lampwick.SWIPE_WINDUP - 1, Lampwick.SWIPE_WINDUP + 1);
            float rake = Anim.hold(swipe, Lampwick.SWIPE_WINDUP - 1, Lampwick.SWIPE_WINDUP + 2, Lampwick.SWIPE_WINDUP + 6, 27);
            this.torso.yRot += 0.55F * back - 0.75F * rake;
            this.torso.xRot += -0.15F * back + 0.3F * rake;
            this.arms[0].xRot += -0.6F * back - 1.5F * rake;
            this.arms[0].zRot += 1.5F * back - 0.35F * rake;
            this.arms[0].getChild("fore").xRot += -1.1F * back + 0.1F * rake;
            this.arms[1].xRot += 0.4F * rake;
            this.neck.xRot -= 0.25F * back;
            for (int k = 0; k < 3; k++) {
                this.arms[0].getChild("fore").getChild("palm").getChild("key" + k).zRot += (k - 1) * -0.35F * back;
            }
        }
        if (dark >= 0) {
            // It folds up around the dead lamp.
            float fold = Anim.ramp(dark, 2, 14);
            this.fold(fold);
        }
        if (flare >= 0) {
            float crouch = 1.0F - Anim.ramp(flare, 0, 10);
            this.fold(crouch);
            // Rises to its full height over you, arms wide, then the light breaks out.
            float tower = Anim.hold(flare, 4, Lampwick.FLARE_WINDUP - 3, Lampwick.FLARE_WINDUP + 8, Lampwick.FLARE_WINDUP + 16);
            float burst = Anim.hold(flare, Lampwick.FLARE_WINDUP - 1, Lampwick.FLARE_WINDUP + 1, Lampwick.FLARE_WINDUP + 3, Lampwick.FLARE_WINDUP + 13);
            this.torso.xRot -= 0.32F * tower;
            this.neck.xRot -= 0.2F * tower;
            for (int i = 0; i < 2; i++) {
                float dir = i == 0 ? 1.0F : -1.0F;
                this.arms[i].zRot += dir * (0.9F * tower + 0.3F * burst);
                this.arms[i].getChild("fore").xRot -= 0.5F * tower;
            }
            float shake = Anim.ramp(flare, 8, Lampwick.FLARE_WINDUP) * (1.0F - burst);
            this.lamp.zRot += Mth.sin(t * 3.1F) * 0.12F * shake;
            float swell = 1.0F + 0.25F * shake + 0.45F * burst;
            this.bulb.xScale = swell;
            this.bulb.yScale = swell;
            this.bulb.zScale = swell;
            haloSize += 1.5F * burst;
        }

        // Moths circle the light, wider when it is out, and rush in when it flares.
        for (int i = 0; i < MOTHS; i++) {
            float a = t * (0.13F + i * 0.035F) + i * 2.2F;
            float r = 6.5F + 1.5F * Mth.sin(t * 0.09F + i * 2.0F) + 5.0F * (1.0F - light);
            ModelPart moth = this.moths[i];
            moth.x += Mth.cos(a) * r;
            moth.z += Mth.sin(a) * r;
            moth.y += Mth.sin(t * 0.21F + i * 1.7F) * 3.0F + 10.0F * dead;
            moth.yRot -= a;
            float flap = Mth.sin(t * 2.7F + i) * 0.9F;
            moth.getChild("right_wing").zRot += flap;
            moth.getChild("left_wing").zRot -= flap;
        }

        float lean = Anim.dodge(s);
        this.rig.zRot += 0.28F * lean;
        this.torso.zRot += 0.3F * lean;

        if (dead > 0) {
            // The knees give way, the coat empties, the lamp drops last.
            float sink = Anim.ramp(dead, 0.0F, 0.75F);
            this.rig.y += 14.5F * sink;
            for (int i = 0; i < 2; i++) {
                this.legs[i].xRot -= 1.35F * sink;
                this.legs[i].getChild("shin").xRot += 2.6F * sink;
                this.arms[i].xRot -= 1.6F * sink;
                this.arms[i].zRot += (i == 0 ? 0.7F : -0.7F) * sink;
            }
            this.torso.xRot += 0.6F * Anim.ramp(dead, 0.2F, 1.0F);
            this.torso.yScale = 1.0F - 0.35F * sink;
            this.neck.xRot -= 0.25F * Anim.ramp(dead, 0.35F, 1.0F);
            this.lamp.xRot -= 0.5F * Anim.ramp(dead, 0.4F, 1.0F);
        }
        this.halo.xScale = haloSize;
        this.halo.yScale = haloSize;
        this.halo.zScale = haloSize;
    }

    /** 1: bent double around its own lamp. */
    private void fold(float f) {
        this.torso.xRot += 0.4F * f;
        this.neck.xRot += 0.35F * f;
        this.lamp.xRot -= 0.75F * f;
        for (int i = 0; i < 2; i++) {
            float dir = i == 0 ? 1.0F : -1.0F;
            this.arms[i].xRot -= 0.55F * f;
            this.arms[i].zRot -= dir * 0.22F * f;
            this.arms[i].getChild("fore").xRot -= 1.0F * f;
        }
    }

    /** Dim and unsteady; goes out in the dark phase, swells before the flare and is blinding for a moment. */
    public static double glow(CurseRenderState s) {
        float t = s.ageInTicks + s.seed;
        float flicker = 0.42F + 0.05F * Mth.sin(t * 0.31F) + (Mth.sin(t * 0.9F) * Mth.sin(t * 0.23F) > 0.8F ? -0.2F : 0.0F);
        float dark = s.in(Lampwick.DARK);
        float flare = s.in(Lampwick.FLARE);
        if (dark >= 0) {
            return flicker * (1.0F - Anim.ramp(dark, 0, 5));
        }
        if (flare >= 0) {
            float swell = Anim.ramp(flare, 2, Lampwick.FLARE_WINDUP) * 0.6F;
            float burst = Anim.hold(flare, Lampwick.FLARE_WINDUP - 1, Lampwick.FLARE_WINDUP + 1, Lampwick.FLARE_WINDUP + 5, Lampwick.FLARE_WINDUP + 16);
            return Math.max(swell * (1.0F - Anim.ramp(flare, Lampwick.FLARE_WINDUP + 6, Lampwick.FLARE_WINDUP + 16)) + 0.4F * burst, 0.3F * Anim.ramp(flare, 28, 40));
        }
        return flicker;
    }
}
