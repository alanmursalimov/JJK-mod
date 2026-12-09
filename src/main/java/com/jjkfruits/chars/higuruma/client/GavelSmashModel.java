package com.jjkfruits.chars.higuruma.client;

import com.jjkfruits.JJKFruits;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The gavel on its own (same cubes and texture as the Judgeman's gavel): grip at the origin, handle along -z, a barrel
 * head with gold bands at the far end whose long axis is y. The renderer scales it up and swings it.
 */
public class GavelSmashModel extends EntityModel<GavelSmashRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("higuruma_gavel_smash"), "main");

    public GavelSmashModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("gavel", CubeListBuilder.create()
            .texOffs(0, 80).addBox(-1.0F, -1.0F, -13.0F, 2.0F, 2.0F, 14.0F)
            .texOffs(82, 80).addBox(-1.5F, -1.5F, 1.0F, 3.0F, 3.0F, 2.0F)
            .texOffs(34, 80).addBox(-2.5F, -5.0F, -17.5F, 5.0F, 10.0F, 5.0F)
            .texOffs(56, 80).addBox(-3.0F, -4.0F, -18.0F, 6.0F, 1.0F, 6.0F)
            .texOffs(56, 80).addBox(-3.0F, 3.0F, -18.0F, 6.0F, 1.0F, 6.0F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128);
    }
}
