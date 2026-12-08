package com.jjkfruits.sukuna.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jjkfruits.sukuna.client.SukunaRenderData;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** Sukuna looks 15% taller, but only visually: the hitbox stays normal so doors still fit. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    private static final float SUKUNA_SCALE = 1.15F;

    @Inject(method = "scale(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V", at = @At("TAIL"))
    private void jjkfruits$sukunaScale(AvatarRenderState state, PoseStack poseStack, CallbackInfo ci) {
        if (state.getRenderData(SukunaRenderData.KEY) != null) {
            poseStack.scale(SUKUNA_SCALE, SUKUNA_SCALE, SUKUNA_SCALE);
        }
    }
}
