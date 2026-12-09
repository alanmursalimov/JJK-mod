package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;

import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Round Deer: slender deer with a long neck and two big circular antlers. */
public class DeerModel extends QuadrupedModel<BeastRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("summons_deer"), "main");

    private final ModelPart tail;

    public DeerModel(ModelPart root) {
        super(root);
        this.tail = this.body.getChild("tail");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -4.0F, -9.0F, 7.0F, 8.0F, 18.0F),
            PartPose.offset(0.0F, 10.0F, 0.0F));
        body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(44, 44).addBox(-1.0F, -1.0F, 0.0F, 2.0F, 3.0F, 2.0F), PartPose.offsetAndRotation(0.0F, -3.0F, 9.0F, -0.5F, 0.0F, 0.0F));
        PartDefinition head = root.addOrReplaceChild("head",
            CubeListBuilder.create().texOffs(0, 28).addBox(-2.0F, -9.0F, -2.0F, 4.0F, 10.0F, 4.0F).texOffs(0, 44).addBox(-2.5F, -12.0F, -6.0F, 5.0F, 5.0F, 8.0F),
            PartPose.offsetAndRotation(0.0F, 7.0F, -8.0F, 0.35F, 0.0F, 0.0F));
        head.addOrReplaceChild("left_ear", CubeListBuilder.create().texOffs(44, 28).addBox(-0.5F, -4.0F, -1.0F, 1.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(2.8F, -11.0F, 0.0F, 0.0F, 0.0F, 0.9F));
        head.addOrReplaceChild("right_ear", CubeListBuilder.create().texOffs(44, 28).addBox(-0.5F, -4.0F, -1.0F, 1.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(-2.8F, -11.0F, 0.0F, 0.0F, 0.0F, -0.9F));
        // antlers: a short stem and an octagonal ring on each side
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "r" : "l";
            head.addOrReplaceChild("stem_" + s, CubeListBuilder.create().texOffs(52, 28).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 5.0F, 1.0F),
                PartPose.offsetAndRotation(side * 1.6F, -11.5F, -1.0F, 0.0F, 0.0F, side * 0.45F));
            float cx = side * 7.5F;
            float cy = -20.0F;
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4.0;
                head.addOrReplaceChild("ring_" + s + k, CubeListBuilder.create().texOffs(56, 36).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F),
                    PartPose.offset(cx + (float) Math.cos(a) * 4.6F, cy + (float) Math.sin(a) * 4.6F, -1.0F));
            }
        }
        CubeListBuilder leg = CubeListBuilder.create().texOffs(28, 44).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 10.0F, 2.0F);
        root.addOrReplaceChild("right_hind_leg", leg, PartPose.offset(-2.2F, 14.0F, 6.5F));
        root.addOrReplaceChild("left_hind_leg", leg, PartPose.offset(2.2F, 14.0F, 6.5F));
        root.addOrReplaceChild("right_front_leg", leg, PartPose.offset(-2.2F, 14.0F, -6.5F));
        root.addOrReplaceChild("left_front_leg", leg, PartPose.offset(2.2F, 14.0F, -6.5F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(BeastRenderState state) {
        super.setupAnim(state);
        this.head.xRot += 0.35F + Mth.sin(state.ageInTicks * 0.05F) * 0.03F;
        this.tail.xRot = -0.5F + Mth.sin(state.ageInTicks * 0.2F) * 0.15F;
    }
}
