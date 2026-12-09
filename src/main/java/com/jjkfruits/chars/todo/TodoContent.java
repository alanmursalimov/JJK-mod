package com.jjkfruits.chars.todo;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.FruitBirth;
import com.jjkfruits.core.FruitFanfare;
import com.jjkfruits.core.Sorcerer;

import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup for Todo: fruit item, techniques, game-bus listeners. Called from JJKFruits. */
public final class TodoContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);

    public static final DeferredItem<CursedFruitItem> TODO_FRUIT = ITEMS.registerItem("todo_fruit",
        p -> new CursedFruitItem(CursedFruitItem.fruitProperties(p), Sorcerer.TODO, (pl, st) -> FruitFanfare.eat(pl, Sorcerer.TODO)));

    private TodoContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        FruitBirth.register(Sorcerer.TODO, Items.NOTE_BLOCK);
        TodoTechniques.init();
        TodoEvents.register(NeoForge.EVENT_BUS);
    }
}
