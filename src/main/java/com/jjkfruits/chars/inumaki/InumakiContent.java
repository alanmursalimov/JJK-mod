package com.jjkfruits.chars.inumaki;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.FruitBirth;
import com.jjkfruits.core.FruitFanfare;
import com.jjkfruits.core.Sorcerer;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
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

    private InumakiContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        FruitBirth.register(Sorcerer.INUMAKI, Items.HONEY_BOTTLE);
        InumakiTechniques.init();
        InumakiTasks.register(NeoForge.EVENT_BUS);
        InumakiEvents.register(NeoForge.EVENT_BUS);
    }
}
