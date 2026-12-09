package com.jjkfruits.chars.hakari.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.hakari.BingoMachine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Pachinko machine of Idle Death Gamble, 1.25x model scale (about 3.8 blocks tall), always fully lit. It shudders
 * while its reels spin, flashes through the rainbow on a jackpot and goes grey on a miss.
 */
public class BingoMachineRenderer extends EntityRenderer<BingoMachine, BingoMachineRenderState> {
    private static final Identifier TEXTURE = JJKFruits.id("textures/entity/hakari_bingo_machine.png");
    private static final float SCALE = 1.25F;

    private final BingoMachineModel model;

    public BingoMachineRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new BingoMachineModel(context.bakeLayer(BingoMachineModel.LAYER));
        this.shadowRadius = 0.8F;
    }

    @Override
    public BingoMachineRenderState createRenderState() {
        return new BingoMachineRenderState();
    }

    @Override
    public void extractRenderState(BingoMachine entity, BingoMachineRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yRot = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        for (int i = 0; i < 3; i++) {
            state.reels[i] = entity.reel(i);
        }
        state.spinBits = entity.spinBits();
        state.phase = entity.getPhase();
        state.lever = Mth.lerp(partialTicks, entity.leverO, entity.lever);
        state.seed = Math.floorMod(entity.getId() * 7, 11);
    }

    @Override
    protected int getBlockLightLevel(BingoMachine entity, BlockPos pos) {
        return 15;
    }

    @Override
    public void submit(BingoMachineRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float a = state.ageInTicks;
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.yRot));
        if (state.spinBits != 0) {
            // the cabinet rattles while the reels run
            poseStack.translate(Mth.sin(a * 2.9F) * 0.025F, 0.0F, Mth.cos(a * 3.7F) * 0.02F);
        } else if (state.phase == BingoMachine.JACKPOT) {
            // bouncing with joy
            poseStack.translate(0.0F, Math.abs(Mth.sin(a * 0.68F + state.seed)) * 0.25F, 0.0F);
        }
        poseStack.scale(SCALE, SCALE, SCALE);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        int tint = switch (state.phase) {
            case BingoMachine.JACKPOT -> 0xFF000000 | Mth.hsvToRgb(((a * 0.05F + state.seed * 0.09F) % 1.0F + 1.0F) % 1.0F, 0.45F, 1.0F);
            case BingoMachine.MISS -> 0xFF8A8A8A;
            default -> -1;
        };
        collector.submitModel(this.model, state, poseStack, this.model.renderType(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY,
            tint, null, state.outlineColor, null);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
