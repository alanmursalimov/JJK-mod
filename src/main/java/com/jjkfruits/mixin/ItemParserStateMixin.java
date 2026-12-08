package com.jjkfruits.mixin;

import java.util.stream.Stream;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.jjkfruits.JJKFruits;

import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/** The cursed fruits never show up in the item suggestions of /give and similar commands. */
@Mixin(targets = "net.minecraft.commands.arguments.item.ItemParser$State")
public abstract class ItemParserStateMixin {
    @Redirect(method = "suggestItem", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/core/HolderLookup$RegistryLookup;listElementIds()Ljava/util/stream/Stream;"))
    private Stream<ResourceKey<Item>> jjkfruits$hideFruits(HolderLookup.RegistryLookup<Item> items) {
        return items.listElementIds().filter(key -> !(key.identifier().getNamespace().equals(JJKFruits.MOD_ID)
            && key.identifier().getPath().endsWith("_fruit")));
    }
}
