package com.jjkfruits.chars.jogo;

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

/** Common-side setup for Jogo: fruit item, techniques, game-bus listeners. Called from JJKFruits. */
public final class JogoContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);

    public static final DeferredItem<CursedFruitItem> JOGO_FRUIT = ITEMS.registerItem("jogo_fruit",
        p -> new CursedFruitItem(CursedFruitItem.fruitProperties(p), Sorcerer.JOGO, (pl, st) -> FruitFanfare.eat(pl, Sorcerer.JOGO)));

    private JogoContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        FruitBirth.register(Sorcerer.JOGO, Items.MAGMA_CREAM);
        JogoTechniques.init();
        JogoEvents.register(NeoForge.EVENT_BUS);
    }
}
