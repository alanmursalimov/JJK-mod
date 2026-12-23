package com.jjkfruits.core;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

/**
 * A withered fruit from before the story update. It gives nothing any more (powers are earned through quests); it stays
 * registered so old inventories load, and as the character ring's icon.
 */
public class CursedFruitItem extends Item {
    private static final java.util.Map<Sorcerer, CursedFruitItem> BY_SORCERER = new java.util.EnumMap<>(Sorcerer.class);

    public static @Nullable CursedFruitItem of(Sorcerer sorcerer) {
        return BY_SORCERER.get(sorcerer);
    }

    public CursedFruitItem(Properties properties, Sorcerer sorcerer) {
        super(properties.stacksTo(1).rarity(Rarity.UNCOMMON));
        BY_SORCERER.put(sorcerer, this);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.fruit_withered").withStyle(ChatFormatting.GRAY));
        }
        return InteractionResult.SUCCESS;
    }
}
