package com.jjkfruits.sukuna.arms;

import com.jjkfruits.sukuna.SukunaRegistry;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Contents of Sukuna's two lower arms (index 0 = lower right arm, 1 = lower left arm).
 * Stored in a synced attachment so every client can draw the held items.
 */
public final class ArmsData {
    public static final int RIGHT = 0;
    public static final int LEFT = 1;
    public static final int SIZE = 2;

    private final ItemStack[] stacks = {ItemStack.EMPTY, ItemStack.EMPTY};

    public ArmsData() {
    }

    private ArmsData(ItemStack right, ItemStack left) {
        this.stacks[RIGHT] = right;
        this.stacks[LEFT] = left;
    }

    public static final Codec<ArmsData> CODEC = RecordCodecBuilder.create(i -> i.group(
        ItemStack.OPTIONAL_CODEC.optionalFieldOf("right", ItemStack.EMPTY).forGetter(d -> d.stacks[RIGHT]),
        ItemStack.OPTIONAL_CODEC.optionalFieldOf("left", ItemStack.EMPTY).forGetter(d -> d.stacks[LEFT])
    ).apply(i, ArmsData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ArmsData> STREAM_CODEC = StreamCodec.composite(
        ItemStack.OPTIONAL_STREAM_CODEC, d -> d.stacks[RIGHT],
        ItemStack.OPTIONAL_STREAM_CODEC, d -> d.stacks[LEFT],
        ArmsData::new
    );

    public static ArmsData get(Player player) {
        return player.getData(SukunaRegistry.ARMS.get());
    }

    public ItemStack get(int index) {
        return this.stacks[index];
    }

    public void set(int index, ItemStack stack) {
        this.stacks[index] = stack.isEmpty() ? ItemStack.EMPTY : stack;
    }

    public boolean isEmpty() {
        return this.stacks[RIGHT].isEmpty() && this.stacks[LEFT].isEmpty();
    }

    /** Re-send the attachment to the owner and every tracking client. Call after any change. */
    public static void sync(Player player) {
        if (!player.level().isClientSide()) {
            player.syncData(SukunaRegistry.ARMS.get());
        }
    }
}
