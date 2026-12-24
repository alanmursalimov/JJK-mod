package com.jjkfruits.chars.mahito;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.DomainBlock;
import com.jjkfruits.domain.VoidShellBlock;
import com.jjkfruits.registry.ModBlocks;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup for Mahito: fruit item, the flesh domain blocks and hands, techniques and events. */
public final class MahitoContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(JJKFruits.MOD_ID);
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(JJKFruits.MOD_ID);

    public static final DeferredItem<CursedFruitItem> MAHITO_FRUIT = ITEMS.registerItem("mahito_fruit",
        p -> new CursedFruitItem(p, Sorcerer.MAHITO));

    /** Self-Embodiment of Perfection: pale flesh-grey barrier. Domain blocks: no items, they exist only while open. */
    public static final DeferredBlock<DomainBlock> FLESH_BARRIER = BLOCKS.registerBlock("mahito_flesh_barrier", VoidShellBlock::new,
        () -> ModBlocks.domainProps(MapColor.COLOR_GRAY, 2));
    /** Self-Embodiment of Perfection: dark, damp flesh floor. */
    public static final DeferredBlock<DomainBlock> FLESH_FLOOR = BLOCKS.registerBlock("mahito_flesh_floor", DomainBlock::new,
        () -> ModBlocks.domainProps(MapColor.COLOR_BROWN, 4));
    /** Self-Embodiment of Perfection: the giant hands around one victim. */
    public static final DeferredHolder<EntityType<?>, EntityType<SoulHands>> SOUL_HANDS = ENTITIES.registerEntityType("mahito_soul_hands", SoulHands::new,
        MobCategory.MISC, b -> b.sized(0.5F, 0.5F).noLootTable().noSave().noSummon().fireImmune().clientTrackingRange(10).updateInterval(1));

    private MahitoContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        MahitoTechniques.init();
        MahitoEvents.register(NeoForge.EVENT_BUS);
    }
}
