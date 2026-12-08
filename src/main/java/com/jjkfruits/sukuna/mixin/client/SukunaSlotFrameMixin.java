package com.jjkfruits.sukuna.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jjkfruits.sukuna.arms.ArmsContainer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;

/** Draws a slot frame behind the lower-arm slots (the inventory textures have none there). */
@Mixin(AbstractContainerScreen.class)
public abstract class SukunaSlotFrameMixin {
    private static final Identifier JJKFRUITS$SLOT_FRAME = Identifier.withDefaultNamespace("container/slot");

    @Inject(method = "extractSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/inventory/Slot;II)V", at = @At("HEAD"))
    private void jjkfruits$drawArmSlotFrame(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        // Creative wrappers share the target's container, so this matches both survival and creative slots.
        if (slot.container instanceof ArmsContainer && slot.isActive()) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, JJKFRUITS$SLOT_FRAME, slot.x - 1, slot.y - 1, 18, 18);
        }
    }
}
