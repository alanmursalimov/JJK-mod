package com.jjkfruits.chars.hakari.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.hakari.BingoMachine;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Pachinko / slot machine (model pixels, ground at y = 24, front facing -z): a red and gold cabinet with a pink
 * "BINGO" topper, a black reel window with three reels (each reel is 7 number faces plus a motion-blur face, only
 * one shown at a time), a "777" plate, coin tray, two sets of chasing lamps down the sides, under the reels and on
 * top, and a lever with a red ball on the side.
 */
public class BingoMachineModel extends EntityModel<BingoMachineRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(JJKFruits.id("hakari_bingo_machine"), "main");

    private static final int FACES = 8;
    private static final int BLUR = 7;

    private final ModelPart lampsA;
    private final ModelPart lampsB;
    private final ModelPart lever;
    private final ModelPart[][] reelFaces = new ModelPart[3][FACES];

    public BingoMachineModel(ModelPart root) {
        super(root);
        this.lampsA = root.getChild("lamps_a");
        this.lampsB = root.getChild("lamps_b");
        this.lever = root.getChild("lever");
        for (int r = 0; r < 3; r++) {
            ModelPart reel = root.getChild("reel" + r);
            for (int f = 0; f < FACES; f++) {
                this.reelFaces[r][f] = reel.getChild("face" + f);
            }
        }
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("cabinet", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-11.0F, -16.0F, -6.0F, 22.0F, 40.0F, 12.0F)      // body
            .texOffs(0, 52).addBox(-12.0F, -24.0F, -7.0F, 24.0F, 8.0F, 14.0F)      // BINGO topper
            .texOffs(80, 0).addBox(-9.0F, -11.0F, -7.0F, 18.0F, 11.0F, 1.0F)       // reel window
            .texOffs(80, 14).addBox(-8.0F, 14.0F, -9.0F, 16.0F, 3.0F, 3.0F)        // coin tray
            .texOffs(118, 24).addBox(11.0F, -2.0F, -1.5F, 2.0F, 3.0F, 3.0F),       // lever base
            PartPose.ZERO);

        // reels: every face sits in the same spot, the model shows one per reel
        for (int r = 0; r < 3; r++) {
            float x = -8.0F + r * 6.0F;
            CubeListBuilder none = CubeListBuilder.create();
            PartDefinition reel = root.addOrReplaceChild("reel" + r, none, PartPose.ZERO);
            for (int f = 0; f < FACES; f++) {
                reel.addOrReplaceChild("face" + f, CubeListBuilder.create().texOffs(f * 12, 76).addBox(x, -10.0F, -7.5F, 5.0F, 8.0F, 1.0F), PartPose.ZERO);
            }
        }

        // two interleaved sets of lamps: they alternate so the lights chase
        CubeListBuilder a = CubeListBuilder.create();
        CubeListBuilder b = CubeListBuilder.create();
        int n = 0;
        for (float y = -15.0F; y <= 21.0F; y += 3.0F, n++) {
            CubeListBuilder left = n % 2 == 0 ? a : b;
            CubeListBuilder right = n % 2 == 0 ? b : a;
            left.texOffs(100, 90).addBox(-10.7F, y, -7.0F, 1.5F, 1.5F, 1.0F);
            right.texOffs(106, 90).addBox(9.2F, y, -7.0F, 1.5F, 1.5F, 1.0F);
        }
        n = 0;
        for (float x = -8.5F; x <= 7.5F; x += 3.0F, n++) {
            (n % 2 == 0 ? a : b).texOffs(n % 2 == 0 ? 112 : 118, 90).addBox(x, 0.8F, -7.0F, 1.5F, 1.5F, 1.0F);
        }
        n = 0;
        for (float x = -11.0F; x <= 9.5F; x += 3.0F, n++) {
            (n % 2 == 0 ? a : b).texOffs(n % 2 == 0 ? 100 : 118, 90).addBox(x, -25.5F, -1.0F, 1.5F, 1.5F, 1.5F);
        }
        root.addOrReplaceChild("lamps_a", a, PartPose.ZERO);
        root.addOrReplaceChild("lamps_b", b, PartPose.ZERO);

        root.addOrReplaceChild("lever", CubeListBuilder.create()
            .texOffs(120, 0).addBox(-0.5F, -12.0F, -0.5F, 1.0F, 12.0F, 1.0F)
            .texOffs(116, 40).addBox(-1.5F, -15.0F, -1.5F, 3.0F, 3.0F, 3.0F),
            PartPose.offset(13.5F, -0.5F, 0.0F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(BingoMachineRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        int tick = (int) t + state.seed;

        boolean on;
        boolean bothOn;
        switch (state.phase) {
            case BingoMachine.SPIN -> {
                on = tick / 2 % 2 == 0;
                bothOn = false;
            }
            case BingoMachine.JACKPOT -> {
                on = tick % 2 == 0;
                bothOn = true;
            }
            case BingoMachine.MISS -> {
                on = false;
                bothOn = false;
            }
            default -> {
                on = tick / 6 % 2 == 0;
                bothOn = false;
            }
        }
        if (state.phase == BingoMachine.MISS) {
            this.lampsA.visible = false;
            this.lampsB.visible = false;
        } else if (bothOn) {
            this.lampsA.visible = on;
            this.lampsB.visible = on;
        } else {
            this.lampsA.visible = on;
            this.lampsB.visible = !on;
        }

        for (int r = 0; r < 3; r++) {
            int show;
            if ((state.spinBits >> r & 1) != 0) {
                // spinning: numbers whizz past, every few frames a blur
                int k = (int) (t * 1.5F) + r * 3 + state.seed;
                show = k % 4 == 3 ? BLUR : Math.floorMod(k, 7);
            } else {
                int v = state.reels[r];
                show = v >= 1 && v <= 7 ? v - 1 : 6;
            }
            for (int f = 0; f < FACES; f++) {
                this.reelFaces[r][f].visible = f == show;
            }
        }

        this.lever.xRot = state.lever * 1.3F;
    }
}
