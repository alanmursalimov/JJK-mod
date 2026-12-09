package com.jjkfruits.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jjkfruits.chars.hakari.client.HakariDance;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** Hakari's jackpot dance: overrides the player pose (and the armor on it) while he dances. */
@Mixin(HumanoidModel.class)
public abstract class HakariDanceMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void jjkfruits$hakariDance(HumanoidRenderState state, CallbackInfo ci) {
        HakariDance.pose((HumanoidModel<?>) (Object) this, state);
    }
}
