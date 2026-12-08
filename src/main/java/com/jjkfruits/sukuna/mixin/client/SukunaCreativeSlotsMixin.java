package com.jjkfruits.sukuna.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import com.jjkfruits.sukuna.arms.ArmSlot;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.Slot;

/** The creative inventory tab lays slots out by index; move the lower-arm slots to free spots. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class SukunaCreativeSlotsMixin {
    @ModifyArgs(
        method = "selectTab(Lnet/minecraft/world/item/CreativeModeTab;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;<init>(Lnet/minecraft/world/inventory/Slot;III)V")
    )
    private void jjkfruits$placeArmSlots(Args args) {
        Slot target = args.get(0);
        if (target instanceof ArmSlot arm) {
            args.set(2, ArmSlot.CREATIVE_X[arm.arm]);
            args.set(3, ArmSlot.CREATIVE_Y[arm.arm]);
        }
    }
}
