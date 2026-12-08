package com.jjkfruits.chars.yuta;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.FruitBirth;
import com.jjkfruits.core.FruitFanfare;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.DomainBlock;
import com.jjkfruits.registry.ModBlocks;

import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup for Yuta: fruit item, Copy and Rika techniques, domain blocks, game-bus listeners. */
public final class YutaContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(JJKFruits.MOD_ID);

    public static final DeferredItem<CursedFruitItem> YUTA_FRUIT = ITEMS.registerItem("yuta_fruit",
        p -> new CursedFruitItem(CursedFruitItem.fruitProperties(p), Sorcerer.YUTA, (pl, st) -> FruitFanfare.eat(pl, Sorcerer.YUTA)));

    /** Authentic Mutual Love barrier: a pale wall. */
    public static final DeferredBlock<DomainBlock> DOMAIN_BARRIER = BLOCKS.registerBlock("yuta_domain_barrier", DomainBlock::new,
        () -> ModBlocks.domainProps(MapColor.SNOW, 8));
    /** Authentic Mutual Love floor. */
    public static final DeferredBlock<DomainBlock> DOMAIN_FLOOR = BLOCKS.registerBlock("yuta_domain_floor", DomainBlock::new,
        () -> ModBlocks.domainProps(MapColor.SNOW, 6));

    private YutaContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        FruitBirth.register(Sorcerer.YUTA, Items.DIAMOND);
        YutaTechniques.init();
        YutaEvents.register(NeoForge.EVENT_BUS);
    }
}
