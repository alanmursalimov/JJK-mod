package com.jjkfruits.chars.higuruma;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.FruitBirth;
import com.jjkfruits.core.FruitFanfare;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.DomainBlock;
import com.jjkfruits.registry.ModBlocks;

import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup for Higuruma: fruit item, gavel, executioner's sword, courtroom blocks, techniques, events. */
public final class HigurumaContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(JJKFruits.MOD_ID);
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(JJKFruits.MOD_ID);

    /** The Judgeman of Deadly Sentencing (only exists while the court is open). */
    public static final DeferredHolder<EntityType<?>, EntityType<Judgeman>> JUDGEMAN = ENTITIES.registerEntityType("higuruma_judgeman", Judgeman::new,
        MobCategory.MISC, b -> b.sized(1.2F, 3.4F).eyeHeight(3.0F).fireImmune().noLootTable().noSummon().clientTrackingRange(10));

    /** The giant gavel slammed down by the Gavel technique (a short-lived visual; the hit happens when it lands). */
    public static final DeferredHolder<EntityType<?>, EntityType<GavelSmash>> GAVEL_SMASH = ENTITIES.registerEntityType("higuruma_gavel_smash", GavelSmash::new,
        MobCategory.MISC, b -> b.sized(0.5F, 0.5F).noLootTable().noSummon().clientTrackingRange(10).updateInterval(20));

    public static final DeferredItem<CursedFruitItem> HIGURUMA_FRUIT = ITEMS.registerItem("higuruma_fruit",
        p -> new CursedFruitItem(CursedFruitItem.fruitProperties(p), Sorcerer.HIGURUMA, (pl, st) -> FruitFanfare.eat(pl, Sorcerer.HIGURUMA)));

    /** Higuruma's gavel: summoned into his hand by the Gavel techniques; it swells during Gavel Growth. */
    public static final DeferredItem<Item> GAVEL = ITEMS.registerItem("higuruma_gavel",
        p -> new Item(p.sword(ToolMaterial.NETHERITE, 4.0F, -3.0F).stacksTo(1).fireResistant().rarity(Rarity.EPIC)
            .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)));

    /** Only exists for 60 s after a guilty verdict; one hit on a guilty target, then it crumbles. */
    public static final DeferredItem<Item> EXECUTIONERS_SWORD = ITEMS.registerItem("higuruma_executioner_sword",
        p -> new Item(p.sword(ToolMaterial.NETHERITE, 3.0F, -2.4F).stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    /** Courtroom wall: dark wood with gold trim. */
    public static final DeferredBlock<DomainBlock> BARRIER = BLOCKS.registerBlock("higuruma_barrier", DomainBlock::new,
        () -> ModBlocks.domainProps(MapColor.COLOR_BROWN, 4));
    /** Courtroom floor: dark wood planks. */
    public static final DeferredBlock<DomainBlock> FLOOR = BLOCKS.registerBlock("higuruma_floor", DomainBlock::new,
        () -> ModBlocks.domainProps(MapColor.COLOR_ORANGE, 3));
    /** Invisible wall around the defendant's dock (solid, but no outline: it never stops a swing). */
    public static final DeferredBlock<DockBarrierBlock> DOCK_BARRIER = BLOCKS.registerBlock("higuruma_dock_barrier", DockBarrierBlock::new,
        () -> ModBlocks.domainProps(MapColor.NONE, 0).noOcclusion().noTerrainParticles()
            .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));

    private HigurumaContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> e.put(JUDGEMAN.get(), Judgeman.createAttributes().build()));
        FruitBirth.register(Sorcerer.HIGURUMA, Items.BOOK);
        HigurumaTechniques.init();
        HigurumaEvents.register(NeoForge.EVENT_BUS);
    }
}
