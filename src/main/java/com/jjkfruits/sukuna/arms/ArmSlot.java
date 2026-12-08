package com.jjkfruits.sukuna.arms;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Inventory slot for one of Sukuna's lower arms. Only active (visible and usable) while the player has
 * Sukuna's power. Never look these up by index: other mods (elytra slot) append slots too; use instanceof.
 */
public class ArmSlot extends Slot {
    public static final Identifier EMPTY_ICON = JJKFruits.id("container/slot/sukuna_arm");
    /** Survival inventory: free spots right of the player preview, above the offhand slot. */
    public static final int SURVIVAL_X = 77;
    public static final int[] SURVIVAL_Y = {8, 26};
    /** Creative inventory tab positions (the elytra slot mod uses 134,6). */
    public static final int[] CREATIVE_X = {152, 152};
    public static final int[] CREATIVE_Y = {6, 33};

    private final Player owner;
    public final int arm;

    public ArmSlot(Player owner, int arm) {
        super(new ArmsContainer(owner), arm, SURVIVAL_X, SURVIVAL_Y[arm]);
        this.owner = owner;
        this.arm = arm;
        setBackground(EMPTY_ICON);
    }

    @Override
    public boolean isActive() {
        return CursedData.get(this.owner).sukuna;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return isActive();
    }

    @Override
    public boolean mayPickup(Player player) {
        return true;
    }
}
