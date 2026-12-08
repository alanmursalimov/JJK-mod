package com.jjkfruits.sukuna.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.jjkfruits.sukuna.arms.ArmSlot;
import com.jjkfruits.sukuna.arms.ArmsData;
import com.jjkfruits.sukuna.SukunaEvents;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Adds the two lower-arm slots to the player inventory menu. Priority 1500 so this is applied after the
 * elytra-slot mod (which hard-codes its slot at index 46); our slots are always found by instanceof.
 */
@Mixin(value = InventoryMenu.class, priority = 1500)
public abstract class InventoryMenuMixin {
    @Inject(method = "<init>(Lnet/minecraft/world/entity/player/Inventory;ZLnet/minecraft/world/entity/player/Player;)V", at = @At("TAIL"))
    private void jjkfruits$addArmSlots(Inventory inventory, boolean active, Player owner, CallbackInfo ci) {
        AbstractContainerMenuInvoker access = (AbstractContainerMenuInvoker) (Object) this;
        access.jjkfruits$invokeAddSlot(new ArmSlot(owner, ArmsData.RIGHT));
        access.jjkfruits$invokeAddSlot(new ArmSlot(owner, ArmsData.LEFT));
    }

    @Inject(method = "quickMoveStack(Lnet/minecraft/world/entity/player/Player;I)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true)
    private void jjkfruits$quickMoveArms(Player player, int slotIndex, CallbackInfoReturnable<ItemStack> cir) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (slotIndex < 0 || slotIndex >= menu.slots.size()) {
            return;
        }
        Slot source = menu.slots.get(slotIndex);
        AbstractContainerMenuInvoker access = (AbstractContainerMenuInvoker) (Object) this;
        if (source instanceof ArmSlot) {
            // Out of a lower arm: back into the main inventory and hotbar (vanilla range 9..44).
            cir.setReturnValue(jjkfruits$move(player, source, access, 9, 45));
            return;
        }
        // Weapons shift-clicked from the main inventory (not the hotbar) go into an empty, active lower arm.
        if (slotIndex >= 9 && slotIndex < 36 && source.hasItem() && SukunaEvents.isWeapon(source.getItem())) {
            for (Slot s : menu.slots) {
                if (s instanceof ArmSlot arm && arm.isActive() && !arm.hasItem()) {
                    cir.setReturnValue(jjkfruits$move(player, source, access, arm.index, arm.index + 1));
                    return;
                }
            }
        }
    }

    private static ItemStack jjkfruits$move(Player player, Slot slot, AbstractContainerMenuInvoker access, int start, int end) {
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack clicked = stack.copy();
        if (!access.jjkfruits$invokeMoveItemStackTo(stack, start, end, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY, clicked);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == clicked.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return clicked;
    }
}
