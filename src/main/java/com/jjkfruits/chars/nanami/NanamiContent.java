package com.jjkfruits.chars.nanami;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.Sorcerer;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup for Nanami: fruit item, techniques, game-bus listeners. Called from JJKFruits. */
public final class NanamiContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);

    public static final DeferredItem<CursedFruitItem> NANAMI_FRUIT = ITEMS.registerItem("nanami_fruit",
        p -> new CursedFruitItem(p, Sorcerer.NANAMI));

    private NanamiContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        NanamiTechniques.init();
        NanamiEvents.register(NeoForge.EVENT_BUS);
    }
}
