package com.jjkfruits.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.jjkfruits.gojo.SixEyesView;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Six Eyes (client side only): entities seen by the Six Eyes glow blue and invisible ones are visible. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "getTeamColor()I", at = @At("HEAD"), cancellable = true)
    private void jjkfruits$sixEyesColor(CallbackInfoReturnable<Integer> cir) {
        Entity self = (Entity) (Object) this;
        if (SixEyesView.sees(self) && self.getTeam() == null) {
            cir.setReturnValue(SixEyesView.GLOW_COLOR);
        }
    }

    @Inject(method = "isInvisibleTo(Lnet/minecraft/world/entity/player/Player;)Z", at = @At("HEAD"), cancellable = true)
    private void jjkfruits$sixEyesInvisible(Player player, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (player != null && player.getUUID().equals(SixEyesView.viewer) && SixEyesView.sees(self)) {
            cir.setReturnValue(false);
        }
    }
}
