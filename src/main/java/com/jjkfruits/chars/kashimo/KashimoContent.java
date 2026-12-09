package com.jjkfruits.chars.kashimo;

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

/** Common-side setup for Kashimo: fruit item, techniques, game-bus listeners. Called from JJKFruits. */
public final class KashimoContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);

    public static final DeferredItem<CursedFruitItem> KASHIMO_FRUIT = ITEMS.registerItem("kashimo_fruit",
        p -> new CursedFruitItem(CursedFruitItem.fruitProperties(p), Sorcerer.KASHIMO, (pl, st) -> FruitFanfare.eat(pl, Sorcerer.KASHIMO)));

    private KashimoContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        FruitBirth.register(Sorcerer.KASHIMO, Items.LIGHTNING_ROD);
        KashimoTechniques.init();
        KashimoEvents.register(NeoForge.EVENT_BUS);
    }
}
