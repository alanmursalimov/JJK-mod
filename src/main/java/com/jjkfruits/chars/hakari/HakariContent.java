package com.jjkfruits.chars.hakari;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.FruitBirth;
import com.jjkfruits.core.FruitFanfare;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.DomainBlock;
import com.jjkfruits.registry.ModBlocks;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup for Hakari: fruit item, domain blocks, techniques, game-bus listeners. */
public final class HakariContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(JJKFruits.MOD_ID);
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(JJKFruits.MOD_ID);

    /** The pachinko machines of Idle Death Gamble (only exist while the domain is open). */
    public static final DeferredHolder<EntityType<?>, EntityType<BingoMachine>> BINGO_MACHINE = ENTITIES.registerEntityType("hakari_bingo_machine", BingoMachine::new,
        MobCategory.MISC, b -> b.sized(1.6F, 3.6F).noLootTable().noSummon().fireImmune().clientTrackingRange(10).updateInterval(1));

    public static final DeferredItem<CursedFruitItem> HAKARI_FRUIT = ITEMS.registerItem("hakari_fruit",
        p -> new CursedFruitItem(CursedFruitItem.fruitProperties(p), Sorcerer.HAKARI, (pl, st) -> FruitFanfare.eat(pl, Sorcerer.HAKARI)));

    /** Idle Death Gamble shell: green and gold, lit like a pachinko hall. */
    public static final DeferredBlock<DomainBlock> BARRIER = BLOCKS.registerBlock("hakari_barrier", DomainBlock::new,
        () -> ModBlocks.domainProps(MapColor.COLOR_GREEN, 7));
    /** Idle Death Gamble floor: bright checker of green and gold tiles. */
    public static final DeferredBlock<DomainBlock> FLOOR = BLOCKS.registerBlock("hakari_floor", DomainBlock::new,
        () -> ModBlocks.domainProps(MapColor.COLOR_YELLOW, 12));

    private HakariContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        HakariSounds.SOUNDS.register(modBus);
        modBus.addListener(RegisterPayloadHandlersEvent.class, e ->
            // client handler is registered in HakariClient
            e.registrar("1").playToClient(HakariDomainPayload.TYPE, HakariDomainPayload.CODEC));
        FruitBirth.register(Sorcerer.HAKARI, Items.GOLD_INGOT);
        HakariTechniques.init();
        HakariEvents.register(NeoForge.EVENT_BUS);
    }
}
