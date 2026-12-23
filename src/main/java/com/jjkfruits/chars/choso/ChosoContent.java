package com.jjkfruits.chars.choso;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.Sorcerer;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup for Choso: fruit item, techniques, game-bus listeners. Called from JJKFruits. */
public final class ChosoContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);

    public static final DeferredItem<CursedFruitItem> CHOSO_FRUIT = ITEMS.registerItem("choso_fruit",
        p -> new CursedFruitItem(p, Sorcerer.CHOSO));

    private ChosoContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        ChosoTechniques.init();
        ChosoTasks.register(NeoForge.EVENT_BUS);
        ChosoEvents.register(NeoForge.EVENT_BUS);
    }
}
