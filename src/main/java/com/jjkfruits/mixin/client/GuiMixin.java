package com.jjkfruits.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jjkfruits.client.fx.DomainCard;

import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;

/** A vanilla title and the card of a domain never cover each other. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "setTitle(Lnet/minecraft/network/chat/Component;)V", at = @At("HEAD"))
    private void jjkfruits$domainCard(Component title, CallbackInfo ci) {
        DomainCard.makeWay();
    }
}
