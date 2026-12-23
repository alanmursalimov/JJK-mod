package com.jjkfruits.chars.todo;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.Sorcerer;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup for Todo: fruit item, techniques, game-bus listeners. Called from JJKFruits. */
public final class TodoContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);

    public static final DeferredItem<CursedFruitItem> TODO_FRUIT = ITEMS.registerItem("todo_fruit",
        p -> new CursedFruitItem(p, Sorcerer.TODO));

    private TodoContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        TodoTechniques.init();
        TodoEvents.register(NeoForge.EVENT_BUS);
    }
}
