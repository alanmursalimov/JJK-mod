package com.jjkfruits.chars.megumi;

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

/** Common-side setup for Megumi: fruit item, Ten Shadows techniques, domain blocks, game-bus listeners. */
public final class MegumiContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(JJKFruits.MOD_ID);

    public static final DeferredItem<CursedFruitItem> MEGUMI_FRUIT = ITEMS.registerItem("megumi_fruit",
        p -> new CursedFruitItem(CursedFruitItem.fruitProperties(p), Sorcerer.MEGUMI, (pl, st) -> FruitFanfare.eat(pl, Sorcerer.MEGUMI)));

    /** Chimera Shadow Garden barrier: black shadow wall. */
    public static final DeferredBlock<DomainBlock> SHADOW_BARRIER = BLOCKS.registerBlock("megumi_shadow_barrier", DomainBlock::new,
        () -> ModBlocks.domainProps(MapColor.COLOR_BLACK, 2));
    /** Chimera Shadow Garden floor: the shadow liquid. */
    public static final DeferredBlock<DomainBlock> SHADOW_FLOOR = BLOCKS.registerBlock("megumi_shadow_floor", DomainBlock::new,
        () -> ModBlocks.domainProps(MapColor.COLOR_BLACK, 1));

    private MegumiContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        FruitBirth.register(Sorcerer.MEGUMI, Items.BONE);
        MegumiTechniques.init();
        MegumiEvents.register(NeoForge.EVENT_BUS);
    }
}
