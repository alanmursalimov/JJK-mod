package com.jjkfruits.core;

import java.util.EnumMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * How the newer fruits are born: throw a chest into water together with the fruit's catalyst item (both item
 * entities touching the water within 2 blocks of each other). The chest and one catalyst are used up.
 * A chest alone in water is still Gojo's fruit, a chest in lava Sukuna's (see CursedEvents).
 * Register the catalyst in the character's init: {@code FruitBirth.register(Sorcerer.TODO, Items.NOTE_BLOCK);}
 */
public final class FruitBirth {
    private static final Map<Sorcerer, Item> CATALYSTS = new EnumMap<>(Sorcerer.class);

    private FruitBirth() {
    }

    public static void register(Sorcerer sorcerer, Item catalyst) {
        CATALYSTS.put(sorcerer, catalyst);
    }

    public static @Nullable Sorcerer catalystFor(ItemStack stack) {
        for (Map.Entry<Sorcerer, Item> e : CATALYSTS.entrySet()) {
            if (stack.is(e.getValue())) {
                return e.getKey();
            }
        }
        return null;
    }

    public static @Nullable Item catalystOf(Sorcerer s) {
        return CATALYSTS.get(s);
    }
}
