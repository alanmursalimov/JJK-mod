package com.jjkfruits.sukuna.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Invokers for the protected slot helpers of every menu. */
@Mixin(AbstractContainerMenu.class)
public interface AbstractContainerMenuInvoker {
    @Invoker("addSlot")
    Slot jjkfruits$invokeAddSlot(Slot slot);

    @Invoker("moveItemStackTo")
    boolean jjkfruits$invokeMoveItemStackTo(ItemStack stack, int startSlot, int endSlot, boolean backwards);
}
