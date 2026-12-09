package com.jjkfruits.chars.toji.client;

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

/**
 * The Weapon Worm coiled around Toji's torso: its head rests on his right shoulder, the segmented body crosses the
 * chest to the left hip, wraps round the side and climbs the back again, ending in a swaying tail tip. All parts hang
 * from the body part, so the worm follows crouching and the attack twist of the torso.
 *
 * Texture (64x32): fat segment at (0,0), thin segment at (0,6), head at (0,16), all with 3x3x3 / 5x5x5 boxes.
 */
public class TojiWormModel extends Model<AvatarRenderState> {
    private static final int DIAGONAL_SEGMENTS = 7;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart[] tail = new ModelPart[3];

    public TojiWormModel(ModelPart root) {
        super(root, RenderTypes::entityTranslucent);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.tail[0] = this.body.getChild("tail0");
        this.tail[1] = this.tail[0].getChild("tail1");
        this.tail[2] = this.tail[1].getChild("tail2");
    }

    private static CubeListBuilder fat() {
        return CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.5F, -1.5F, 3.0F, 3.0F, 3.0F);
    }

    private static CubeListBuilder thin() {
        return CubeListBuilder.create().texOffs(0, 6).addBox(-1.5F, -1.5F, -1.5F, 3.0F, 3.0F, 3.0F, new CubeDeformation(-0.4F));
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);

        // head resting on top of the right shoulder (outside the player's head box x -4..4), looking forward and up
        body.addOrReplaceChild("head",
            CubeListBuilder.create().texOffs(0, 16).addBox(-2.5F, -2.5F, -2.5F, 5.0F, 5.0F, 5.0F),
            PartPose.offsetAndRotation(-6.3F, -2.4F, -1.0F, -0.25F, 0.0F, 0.0F));

        // diagonal across the chest (right shoulder -> left hip) and its mirror up the back (left hip -> right shoulder)
        float x0 = -3.6F, y0 = 1.0F, x1 = 3.4F, y1 = 11.0F;
        float rot = -(float) Math.atan2(x1 - x0, y1 - y0);
        for (int i = 0; i < DIAGONAL_SEGMENTS; i++) {
            float t = (i + 0.5F) / DIAGONAL_SEGMENTS;
            float x = x0 + (x1 - x0) * t;
            float y = y0 + (y1 - y0) * t;
            CubeListBuilder cube = i % 2 == 0 ? fat() : thin();
            body.addOrReplaceChild("front" + i, cube, PartPose.offsetAndRotation(x, y, -2.9F, 0.0F, 0.0F, rot));
            // the back one starts at the hip: walk it from the hip upwards
            CubeListBuilder back = i % 2 == 0 ? fat() : thin();
            float bx = x1 + (x0 - x1) * t;
            float by = y1 + (y0 - y1) * t;
            body.addOrReplaceChild("back" + i, back, PartPose.offsetAndRotation(bx, by, 2.9F, 0.0F, 0.0F, rot));
        }
        // round the left side, between the front and the back (length axis along z)
        for (int i = 0; i < 3; i++) {
            CubeListBuilder cube = i % 2 == 0 ? fat() : thin();
            body.addOrReplaceChild("side" + i, cube, PartPose.offsetAndRotation(4.0F, 11.2F, -2.0F + 2.0F * i, (float) Math.PI / 2.0F, 0.0F, 0.0F));
        }
        // a few segments wound round the waist on the right and across the small of the back
        body.addOrReplaceChild("waist_r0", fat(), PartPose.offsetAndRotation(-4.0F, 10.6F, -1.2F, (float) Math.PI / 2.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("waist_r1", thin(), PartPose.offsetAndRotation(-4.0F, 10.6F, 1.0F, (float) Math.PI / 2.0F, 0.0F, 0.0F));

        // tail tip: climbs past the right shoulder at the back, tapering, swaying
        PartDefinition t0 = body.addOrReplaceChild("tail0", fat(), PartPose.offsetAndRotation(-5.0F, -0.6F, 2.9F, 0.0F, 0.0F, rot));
        PartDefinition t1 = t0.addOrReplaceChild("tail1", thin(), PartPose.offsetAndRotation(0.0F, -2.1F, 0.0F, 0.0F, 0.0F, 0.25F));
        t1.addOrReplaceChild("tail2",
            CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.5F, -1.5F, 3.0F, 3.0F, 3.0F, new CubeDeformation(-0.8F)),
            PartPose.offsetAndRotation(0.0F, -1.9F, 0.0F, 0.0F, 0.0F, 0.3F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        super.setupAnim(state);
        TojiRenderData data = state.getRenderData(TojiRenderData.KEY);
        if (data != null) {
            this.body.loadPose(data.bodyPose);
        }
        float age = state.ageInTicks;
        // the head sways a little and looks around, like a snake guarding its owner
        this.head.xRot += Mth.sin(age * 0.11F) * 0.07F;
        this.head.yRot += Mth.sin(age * 0.07F) * 0.35F;
        this.head.zRot += Mth.cos(age * 0.09F) * 0.05F;
        // the tail tip whips more at the end of the chain
        for (int i = 0; i < this.tail.length; i++) {
            this.tail[i].zRot += Mth.sin(age * 0.13F - i * 0.9F) * (0.10F + 0.07F * i);
            this.tail[i].xRot += Mth.cos(age * 0.1F - i * 0.9F) * 0.10F;
        }
    }
}
