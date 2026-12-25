package com.jjkfruits.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jjkfruits.client.fx.BladeArms;
import com.jjkfruits.client.fx.HandSigns;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** Hand signs, gestures of techniques and blade arms move the arms. Applied after the mod's other pose changes, so that the hands meet. */
@Mixin(value = HumanoidModel.class, priority = 1500)
public abstract class HandSignMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void jjkfruits$handSign(HumanoidRenderState state, CallbackInfo ci) {
        BladeArms.pose((HumanoidModel<?>) (Object) this, state);
        HandSigns.pose((HumanoidModel<?>) (Object) this, state);
    }
}
