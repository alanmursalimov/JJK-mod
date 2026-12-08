package com.jjkfruits.sukuna.mixin.client;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jjkfruits.sukuna.client.SukunaRenderData;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** Sukuna's upper arms are angled further outwards (also moves armor sleeves, which use the same state). */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    private static final float OUTWARD = 0.3F;

    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void jjkfruits$sukunaArms(HumanoidRenderState state, CallbackInfo ci) {
        if (state.getRenderData(SukunaRenderData.KEY) != null) {
            this.rightArm.zRot += OUTWARD;
            this.leftArm.zRot -= OUTWARD;
        }
    }
}
