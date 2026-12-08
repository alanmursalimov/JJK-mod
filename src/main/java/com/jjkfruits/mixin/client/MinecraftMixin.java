package com.jjkfruits.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.jjkfruits.gojo.SixEyesView;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** Six Eyes: every living thing nearby shows its outline through walls for a blindfolded Gojo. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "shouldEntityAppearGlowing(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void jjkfruits$sixEyesGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (SixEyesView.sees(entity)) {
            cir.setReturnValue(true);
        }
    }
}
