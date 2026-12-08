package com.jjkfruits.sukuna.client;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Sukuna's lower pair of arms for the player model. Uses the player's own skin (arm and sleeve UVs, wide or slim).
 * The arms hang from the body part, so they follow crouching and the attack twist of the torso.
 */
public class LowerArmsModel extends Model<AvatarRenderState> {
    private final ModelPart body;
    public final ModelPart rightArm;
    public final ModelPart leftArm;
    private final ModelPart rightSleeve;
    private final ModelPart leftSleeve;

    public LowerArmsModel(ModelPart root) {
        super(root, RenderTypes::entityTranslucent);
        this.body = root.getChild("body");
        this.rightArm = this.body.getChild("lower_right_arm");
        this.leftArm = this.body.getChild("lower_left_arm");
        this.rightSleeve = this.rightArm.getChild("lower_right_sleeve");
        this.leftSleeve = this.leftArm.getChild("lower_left_sleeve");
    }

    public static LayerDefinition create(boolean slim) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        CubeDeformation g = CubeDeformation.NONE;
        float w = slim ? 3.0F : 4.0F;
        PartDefinition right = body.addOrReplaceChild("lower_right_arm",
            CubeListBuilder.create().texOffs(40, 16).addBox(slim ? -2.0F : -3.0F, -2.0F, -2.0F, w, 12.0F, 4.0F, g),
            PartPose.offset(-4.6F, 7.0F, 0.6F));
        right.addOrReplaceChild("lower_right_sleeve",
            CubeListBuilder.create().texOffs(40, 32).addBox(slim ? -2.0F : -3.0F, -2.0F, -2.0F, w, 12.0F, 4.0F, g.extend(0.25F)), PartPose.ZERO);
        PartDefinition left = body.addOrReplaceChild("lower_left_arm",
            CubeListBuilder.create().texOffs(32, 48).addBox(-1.0F, -2.0F, -2.0F, w, 12.0F, 4.0F, g),
            PartPose.offset(4.6F, 7.0F, 0.6F));
        left.addOrReplaceChild("lower_left_sleeve",
            CubeListBuilder.create().texOffs(48, 48).addBox(-1.0F, -2.0F, -2.0F, w, 12.0F, 4.0F, g.extend(0.25F)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    public ModelPart body() {
        return this.body;
    }

    public ModelPart arm(int index) {
        return index == 0 ? this.rightArm : this.leftArm;
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        super.setupAnim(state);
        SukunaRenderData data = state.getRenderData(SukunaRenderData.KEY);
        if (data != null) {
            this.body.loadPose(data.bodyPose);
        }
        this.rightSleeve.visible = state.showRightSleeve;
        this.leftSleeve.visible = state.showLeftSleeve;
        float age = state.ageInTicks;
        float sway = Mth.sin(age * 0.067F) * 0.06F;
        // relaxed, slightly forward and outward, so they read clearly below the main arms
        this.rightArm.xRot = -0.3F + sway;
        this.leftArm.xRot = -0.3F - sway;
        this.rightArm.zRot = 0.22F + Mth.cos(age * 0.09F) * 0.03F;
        this.leftArm.zRot = -0.22F - Mth.cos(age * 0.09F) * 0.03F;
        // walking: swing opposite to the upper arms
        float walk = Mth.cos(state.walkAnimationPos * 0.6662F) * state.walkAnimationSpeed * 0.6F / Math.max(0.01F, state.speedValue);
        this.rightArm.xRot += walk;
        this.leftArm.xRot -= walk;
        // the lower arms strike along with every attack: the opposite lower arm punches hardest
        if (state.attackTime > 0.0F) {
            float punch = Mth.sin(Mth.sqrt(state.attackTime) * (float) Math.PI);
            boolean rightAttack = state.attackArm == HumanoidArm.RIGHT;
            ModelPart main = rightAttack ? this.leftArm : this.rightArm;
            ModelPart other = rightAttack ? this.rightArm : this.leftArm;
            main.xRot -= punch * 1.5F;
            main.zRot *= 1.0F - punch;
            other.xRot -= Mth.sin(state.attackTime * (float) Math.PI) * 0.7F;
        }
        if (state.isCrouching) {
            this.rightArm.xRot += 0.4F;
            this.leftArm.xRot += 0.4F;
        }
    }
}
