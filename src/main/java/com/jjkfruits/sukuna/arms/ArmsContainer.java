package com.jjkfruits.sukuna.arms;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Two-slot container backed by the player's {@link ArmsData} attachment. */
public final class ArmsContainer implements Container {
    private final Player owner;

    public ArmsContainer(Player owner) {
        this.owner = owner;
    }

    private ArmsData data() {
        return ArmsData.get(this.owner);
    }

    @Override
    public int getContainerSize() {
        return ArmsData.SIZE;
    }

    @Override
    public boolean isEmpty() {
        return data().isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < ArmsData.SIZE ? data().get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack stack = getItem(slot);
        if (stack.isEmpty() || count <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = stack.split(count);
        data().set(slot, stack);
        setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = getItem(slot);
        if (slot >= 0 && slot < ArmsData.SIZE) {
            data().set(slot, ItemStack.EMPTY);
            setChanged();
        }
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot < ArmsData.SIZE) {
            data().set(slot, stack);
            setChanged();
        }
    }

    @Override
    public void setChanged() {
        ArmsData.sync(this.owner);
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        data().set(ArmsData.RIGHT, ItemStack.EMPTY);
        data().set(ArmsData.LEFT, ItemStack.EMPTY);
        setChanged();
    }
}
