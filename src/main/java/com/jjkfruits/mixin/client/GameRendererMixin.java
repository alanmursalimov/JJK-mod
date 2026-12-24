package com.jjkfruits.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jjkfruits.client.fx.ColorDrain;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;

/** Unlimited Void drains the colours of the finished world, hands included. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderLevel(Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void jjkfruits$colorDrain(DeltaTracker delta, CallbackInfo ci) {
        ColorDrain.draw();
    }
}
