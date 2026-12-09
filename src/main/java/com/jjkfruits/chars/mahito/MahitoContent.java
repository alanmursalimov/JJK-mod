package com.jjkfruits.chars.mahito;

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

/** Common-side setup for Mahito: fruit item, the flesh domain blocks, techniques and events. */
public final class MahitoContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(JJKFruits.MOD_ID);

    public static final DeferredItem<CursedFruitItem> MAHITO_FRUIT = ITEMS.registerItem("mahito_fruit",
        p -> new CursedFruitItem(CursedFruitItem.fruitProperties(p), Sorcerer.MAHITO, (pl, st) -> FruitFanfare.eat(pl, Sorcerer.MAHITO)));

    /** Self-Embodiment of Perfection: pale flesh-grey barrier. Domain blocks: no items, they exist only while open. */
    public static final DeferredBlock<DomainBlock> FLESH_BARRIER = BLOCKS.registerBlock("mahito_flesh_barrier", DomainBlock::new,
        () -> ModBlocks.domainProps(MapColor.COLOR_GRAY, 2));
    /** Self-Embodiment of Perfection: dark, damp flesh floor. */
    public static final DeferredBlock<DomainBlock> FLESH_FLOOR = BLOCKS.registerBlock("mahito_flesh_floor", DomainBlock::new,
        () -> ModBlocks.domainProps(MapColor.COLOR_BROWN, 4));
    /** Self-Embodiment of Perfection: grey stitched skin of the giant hands (only shown through block displays). */
    public static final DeferredBlock<DomainBlock> HAND_FLESH = BLOCKS.registerBlock("mahito_hand_flesh", DomainBlock::new,
        () -> ModBlocks.domainProps(MapColor.COLOR_LIGHT_GRAY, 0));

    private MahitoContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        FruitBirth.register(Sorcerer.MAHITO, Items.SOUL_SAND);
        MahitoTechniques.init();
        MahitoEvents.register(NeoForge.EVENT_BUS);
    }
}
