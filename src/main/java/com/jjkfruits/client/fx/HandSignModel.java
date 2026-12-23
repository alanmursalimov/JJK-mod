package com.jjkfruits.client.fx;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import com.jjkfruits.client.fx.HandSignShape.Hand;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * Hands with real fingers for the hand signs, and how the arms get there. One hand model serves both sides: the boxes
 * are symmetric, so the left hand only bends the other way.
 */
final class HandSignModel {
    private static final float PALM_LENGTH = 3.5F;
    private static final float PALM_WIDTH = 3.8F;
    private static final float PALM_THICKNESS = 1.4F;
    private static final float FINGER_WIDTH = 0.8F;
    /** Length of the first and second half of each finger, from the index finger on. */
    private static final float[][] FINGERS = {{2.3F, 1.8F}, {2.5F, 2.0F}, {2.3F, 1.9F}, {2.0F, 1.4F}};
    /** From the shoulder joint to the end of the arm. */
    private static final float ARM_LENGTH = 10.0F;
    /** How deep the hands hide in the arms before a sign: their whole length. */
    private static final float HIDDEN = 7.0F;
    /** The arms are thick: they stop this far before the wrist, or they would swallow the palm. */
    private static final float GAP = 1.5F;
    /** How far behind the hands their rim of light is drawn, in blocks. */
    private static final float RIM_DEPTH = 0.2F;
    /** The rows of the hand on the skin's right arm: palms and fingers show nothing else (sleeves). */
    private static final float FIRST_ROW = 29.05F / 64.0F;
    private static final float LAST_ROW = 31.95F / 64.0F;

    private static final ModelPart HAND = createHand();
    private static final ModelPart ARMS = createArms(false);
    private static final ModelPart SLIM_ARMS = createArms(true);

    /**
     * One moment of a sign.
     *
     * @param raise 0 arms as they were, 1 arms in place
     * @param close 0 relaxed fingers, 1 the sign
     * @param fall  1 the striking hand is still up, 0 it has landed
     */
    record Moment(HandSignShape shape, float raise, float close, float fall, float tremble) {
        @Nullable Hand hand(boolean isRight) {
            return isRight ? this.shape.right() : this.shape.left();
        }

        private Vector3f at(Hand hand, boolean isRight) {
            float lift = this.shape.strike() && isRight ? this.fall * 5.0F : 0.0F;
            return new Vector3f(hand.at()).add(this.tremble, this.tremble * (isRight ? 0.7F : -0.7F) - lift, 0);
        }
    }

    /** A hand (and the arm behind it) in place: the wrist and the directions of both. */
    record Placed(boolean isRight, Vector3f wrist, Quaternionf hand, Quaternionf arm) {
    }

    private HandSignModel() {
    }

    private static ModelPart createHand() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("palm", CubeListBuilder.create().texOffs(40, 25)
            .addBox(-PALM_THICKNESS / 2, 0, -PALM_WIDTH / 2, PALM_THICKNESS, PALM_LENGTH, PALM_WIDTH), PartPose.ZERO);
        root.addOrReplaceChild("palm_wrist", CubeListBuilder.create().texOffs(40, 26)
            .addBox(-0.65F, -GAP - 0.3F, -1.3F, 1.3F, GAP + 0.5F, 2.6F), PartPose.ZERO);
        float pitch = (PALM_WIDTH - FINGER_WIDTH) / 3;
        for (int i = 0; i < 4; i++) {
            float middle = 0.48F - i * 0.03F;
            finger(root, "finger" + i, 41 + i * 3, FINGER_WIDTH / 2, middle, FINGERS[i],
                PartPose.offset(0, PALM_LENGTH - 0.45F, (i - 1.5F) * pitch));
        }
        finger(root, "thumb", 41, 0.48F, 0.5F, new float[] {2.0F, 1.6F}, PartPose.offset(0, 1.0F, -PALM_WIDTH / 2 + 0.25F));
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static void finger(PartDefinition root, String name, int u, float halfWidth, float halfThickness, float[] lengths, PartPose at) {
        root.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, 28)
                .addBox(-halfThickness, 0, -halfWidth, halfThickness * 2, lengths[0], halfWidth * 2), at)
            .addOrReplaceChild("tip", CubeListBuilder.create().texOffs(u, 29)
                .addBox(-halfThickness * 0.94F, 0, -halfWidth * 0.94F, halfThickness * 1.88F, lengths[1], halfWidth * 1.88F),
                PartPose.offset(0, lengths[0] - 0.12F, 0));
    }

    private static ModelPart createArms(boolean slim) {
        return LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64).bakeRoot();
    }

    private static float armCentre(boolean isRight, boolean slim) {
        return (slim ? 0.5F : 1.0F) * (isRight ? -1 : 1);
    }

    // ---- where the arms and hands go --------------------------------------------------------------------------------

    /** Third person: turns the arms of a posed model towards the sign, also on armor models of the same shape. */
    static void poseArms(ModelPart rightArm, ModelPart leftArm, Moment m, boolean slim) {
        Vector3f middle = new Vector3f(rightArm.x + leftArm.x, rightArm.y + leftArm.y, rightArm.z + leftArm.z).mul(0.5F);
        poseArm(rightArm, true, middle, m, slim);
        poseArm(leftArm, false, middle, m, slim);
    }

    private static void poseArm(ModelPart arm, boolean isRight, Vector3f middle, Moment m, boolean slim) {
        Hand hand = m.hand(isRight);
        if (hand == null) {
            return;
        }
        Quaternionf yaw = new Quaternionf().rotationY(m.shape.yaw() * Mth.DEG_TO_RAD);
        Vector3f centre = centre(m.shape);
        Vector3f wrist = m.at(hand, isRight).sub(centre).rotate(yaw).add(centre).add(middle)
            .sub(new Vector3f(0, PALM_LENGTH / 2, 0).rotate(yaw.mul(hand.rotation(isRight))));
        // the arm's middle line does not go through the shoulder joint: aim, correct for that, aim again
        Quaternionf aim = new Quaternionf();
        Vector3f reach = new Vector3f();
        for (int i = 0; i < 4; i++) {
            wrist.sub(arm.x, arm.y, arm.z, reach).sub(new Vector3f(armCentre(isRight, slim), 0, 0).rotate(aim));
            aim.rotationTo(new Vector3f(0, 1, 0), reach);
        }
        Vector3f angles = armRotation(arm).slerp(aim, m.raise).getEulerAnglesZYX(new Vector3f());
        arm.setRotation(angles.x, angles.y, angles.z);
        arm.yScale = Mth.lerp(m.raise, 1.0F, Mth.clamp((reach.length() - GAP) / ARM_LENGTH, 0.5F, 1.25F));
    }

    private static Quaternionf armRotation(ModelPart arm) {
        return new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot);
    }

    private static Vector3f centre(HandSignShape shape) {
        Vector3f centre = new Vector3f(shape.right().at());
        return shape.left() == null ? centre : centre.add(shape.left().at()).mul(0.5F);
    }

    /** The hand at the end of an arm that {@link #poseArms} has posed; it slides out of the arm while that rises. */
    static @Nullable Placed onArm(ModelPart arm, boolean isRight, Moment m, boolean slim) {
        Hand hand = m.hand(isRight);
        if (hand == null) {
            return null;
        }
        Quaternionf along = armRotation(arm);
        Vector3f wrist = new Vector3f(armCentre(isRight, slim), ARM_LENGTH * arm.yScale + GAP - HIDDEN * (1 - m.raise), 0).rotate(along).add(arm.x, arm.y, arm.z);
        Quaternionf turned = new Quaternionf().rotationY(m.shape.yaw() * Mth.DEG_TO_RAD).mul(hand.rotation(isRight));
        return new Placed(isRight, wrist, new Quaternionf(along).slerp(turned, m.raise), along);
    }

    /** First person: the sign in front of the eyes, both arms coming up from below. Same axes, origin at the eyes. */
    static @Nullable Placed inView(boolean isRight, Moment m) {
        Hand hand = m.hand(isRight);
        if (hand == null) {
            return null;
        }
        Quaternionf view = new Quaternionf().rotationX(m.shape.viewPitch() * Mth.DEG_TO_RAD).rotateY(m.shape.viewYaw() * Mth.DEG_TO_RAD);
        Quaternionf turned = new Quaternionf(view).mul(hand.rotation(isRight));
        float side = isRight ? -1 : 1;
        Vector3f wrist = m.at(hand, isRight).sub(centre(m.shape)).rotate(view)
            .add(side * 2.5F * (1 - m.close), 1.8F + 12 * (1 - m.raise), -12)
            .sub(new Vector3f(0, PALM_LENGTH / 2, 0).rotate(turned));
        Vector3f fromElbow = new Vector3f(wrist).sub(side * 9, 15, -4);
        // the least turn away from the hand, so that arm and hand share a thumb side
        Quaternionf along = new Quaternionf().rotationTo(new Vector3f(0, 1, 0).rotate(turned), fromElbow).mul(turned);
        return new Placed(isRight, wrist, turned, along);
    }

    // ---- drawing ----------------------------------------------------------------------------------------------------

    /** The hand in the player's own skin; {@code overlay} is the skin's second layer (gloves, sleeves). */
    static void drawHand(PoseStack.Pose pose, VertexConsumer buffer, Placed at, Moment m, boolean overlay, int light, int overlayCoords) {
        // the hand is laid out on the right arm of the skin: from there to the left arm and to the second layer
        float du = ((at.isRight ? 0 : -8) + (overlay && !at.isRight ? 16 : 0)) / 64.0F;
        float dv = ((at.isRight ? 0 : 32) + (overlay && at.isRight ? 16 : 0)) / 64.0F;
        poseHand(m, at.isRight);
        HAND.visit(stack(pose, at.wrist, at.hand), (p, path, i, cube) -> {
            Vector3f scratch = new Vector3f();
            int tint = ARGB.colorFromFloat(1, shade(path), shade(path), shade(path));
            for (ModelPart.Polygon polygon : cube.polygons) {
                Vector3f normal = p.transformNormal(polygon.normal(), new Vector3f());
                for (ModelPart.Vertex v : polygon.vertices()) {
                    grown(p, cube, v, overlay ? 0.1F : 0, scratch);
                    buffer.addVertex(scratch.x, scratch.y, scratch.z, tint, v.u() + du, Mth.clamp(v.v(), FIRST_ROW, LAST_ROW) + dv, overlayCoords, light, normal.x, normal.y, normal.z);
                }
            }
        });
    }

    /** Neighbouring fingers differ a little, or a flat skin colour would melt them together. */
    private static float shade(String path) {
        float shade = path.startsWith("/palm") ? 0.86F : path.startsWith("/finger1") || path.startsWith("/finger3") ? 0.88F : 1.0F;
        return path.endsWith("/tip") ? shade : shade * 0.95F;
    }

    /** The arm behind the hand, for the first person view where no player model is drawn. */
    static void drawArm(PoseStack.Pose pose, VertexConsumer buffer, Placed at, boolean slim, boolean sleeve, int light, int overlayCoords) {
        ModelPart arm = (slim ? SLIM_ARMS : ARMS).getChild(at.isRight ? "right_arm" : "left_arm");
        arm.loadPose(PartPose.ZERO);
        arm.yScale = 1.4F;
        arm.xScale = arm.zScale = 0.85F; // this close to the eyes the full width hides the fingers
        arm.getChild(at.isRight ? "right_sleeve" : "left_sleeve").visible = sleeve;
        PoseStack stack = stack(pose, at.wrist, at.arm);
        stack.translate(-armCentre(at.isRight, slim) * arm.xScale / 16, -(ARM_LENGTH * arm.yScale + GAP) / 16, 0);
        arm.render(stack, buffer, light, overlayCoords);
    }

    /**
     * Light around the edges of a hand: slightly larger boxes seen from the inside and moved away from the camera along
     * the line of sight, so the hands themselves cover all but the rim.
     */
    static void drawRim(PoseStack.Pose pose, VertexConsumer buffer, Placed at, Moment m, float size, int color) {
        poseHand(m, at.isRight);
        HAND.visit(stack(pose, at.wrist, at.hand), (p, path, i, cube) -> {
            Vector3f scratch = new Vector3f();
            for (ModelPart.Polygon polygon : cube.polygons) {
                for (int k = 3; k >= 0; k--) {
                    grown(p, cube, polygon.vertices()[k], size, scratch);
                    scratch.mul(1 + RIM_DEPTH / scratch.length());
                    buffer.addVertex(scratch.x, scratch.y, scratch.z).setColor(color);
                }
            }
        });
    }

    private static PoseStack stack(PoseStack.Pose pose, Vector3fc at, Quaternionf rotation) {
        PoseStack stack = new PoseStack();
        stack.last().set(pose);
        stack.translate(at.x() / 16, at.y() / 16, at.z() / 16);
        stack.mulPose(rotation);
        return stack;
    }

    private static void grown(PoseStack.Pose pose, ModelPart.Cube cube, ModelPart.Vertex v, float by, Vector3f out) {
        pose.pose().transformPosition(
            (v.x() + (v.x() > (cube.minX + cube.maxX) / 2 ? by : -by)) / 16,
            (v.y() + (v.y() > (cube.minY + cube.maxY) / 2 ? by : -by)) / 16,
            (v.z() + (v.z() > (cube.minZ + cube.maxZ) / 2 ? by : -by)) / 16, out);
    }

    private static void poseHand(Moment m, boolean isRight) {
        float side = isRight ? 1 : -1;
        for (int i = 0; i < 4; i++) {
            ModelPart finger = HAND.getChild("finger" + i);
            finger.zRot = -side * angle(m, isRight, i * 3);
            finger.xRot = angle(m, isRight, i * 3 + 2);
            finger.getChild("tip").zRot = -side * angle(m, isRight, i * 3 + 1);
        }
        ModelPart thumb = HAND.getChild("thumb");
        float over = angle(m, isRight, 13);
        thumb.x = side * (0.1F + 0.5F * Mth.sin(over));
        thumb.xRot = -angle(m, isRight, 12);
        thumb.zRot = -side * over;
        thumb.getChild("tip").xRot = angle(m, isRight, 14);
    }

    private static float angle(Moment m, boolean isRight, int index) {
        return Mth.lerp(m.close, HandSignShape.RELAXED[index], m.hand(isRight).bend()[index]) * Mth.DEG_TO_RAD;
    }
}
