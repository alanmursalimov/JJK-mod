package com.jjkfruits.chars.inumaki;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.FruitBirth;
import com.jjkfruits.core.FruitFanfare;
import com.jjkfruits.core.Sorcerer;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraft.world.damagesource.DamageType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup for Inumaki: fruit item, techniques, game-bus listeners. Called from JJKFruits. */
public final class InumakiContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);

    /** Damage of the cough of blood at full throat strain. */
    public static final ResourceKey<DamageType> COUGH = ResourceKey.create(Registries.DAMAGE_TYPE, JJKFruits.id("inumaki_cough"));

    public static final DeferredItem<CursedFruitItem> INUMAKI_FRUIT = ITEMS.registerItem("inumaki_fruit",
        p -> new CursedFruitItem(CursedFruitItem.fruitProperties(p), Sorcerer.INUMAKI, (pl, st) -> FruitFanfare.eat(pl, Sorcerer.INUMAKI)));

    /** Throat Medicine: a water bottle and a small flower. Drinking it clears all throat strain (see InumakiEvents). */
    public static final DeferredItem<Item> THROAT_MEDICINE = ITEMS.registerSimpleItem("throat_medicine", p -> p
        .stacksTo(16)
        .rarity(Rarity.UNCOMMON)
        .usingConvertsTo(Items.GLASS_BOTTLE)
        .component(DataComponents.CONSUMABLE, Consumable.builder()
            .consumeSeconds(1.6F)
            .animation(ItemUseAnimation.DRINK)
            .sound(SoundEvents.GENERIC_DRINK)
            .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0)))
            .build()));

    private InumakiContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
                e.accept(THROAT_MEDICINE.get());
            }
        });
        FruitBirth.register(Sorcerer.INUMAKI, Items.HONEY_BOTTLE);
        InumakiTechniques.init();
        InumakiTasks.register(NeoForge.EVENT_BUS);
        InumakiEvents.register(NeoForge.EVENT_BUS);
    }
}
