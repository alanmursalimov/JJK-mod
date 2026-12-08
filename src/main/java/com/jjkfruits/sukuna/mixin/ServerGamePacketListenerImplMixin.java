package com.jjkfruits.sukuna.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.jjkfruits.sukuna.arms.ArmSlot;

import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Creative mode writes slots through a packet that vanilla only accepts for indices 1..45; allow the lower-arm slots. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleSetCreativeModeSlot(Lnet/minecraft/network/protocol/game/ServerboundSetCreativeModeSlotPacket;)V", at = @At("HEAD"), cancellable = true)
    private void jjkfruits$creativeArmSlot(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
        int index = packet.slotNum();
        if (index < 0 || index >= this.player.inventoryMenu.slots.size()) {
            return;
        }
        Slot slot = this.player.inventoryMenu.getSlot(index);
        if (!(slot instanceof ArmSlot)) {
            return;
        }
        ci.cancel();
        PacketUtils.ensureRunningOnSameThread(packet, (ServerGamePacketListenerImpl) (Object) this, this.player.level());
        ItemStack stack = packet.itemStack();
        if (!this.player.hasInfiniteMaterials() || !stack.isItemEnabled(this.player.level().enabledFeatures())) {
            return;
        }
        if (!slot.isActive() || !stack.isEmpty() && stack.getCount() > stack.getMaxStackSize()) {
            this.player.inventoryMenu.broadcastFullState();
            return;
        }
        slot.setByPlayer(stack);
        this.player.inventoryMenu.setRemoteSlot(index, stack);
        this.player.inventoryMenu.broadcastChanges();
    }
}
