package com.jjkfruits.summons;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.entity.DivineDog;
import com.jjkfruits.summons.entity.Mahoraga;
import com.jjkfruits.summons.entity.MaxElephant;
import com.jjkfruits.summons.entity.Nue;
import com.jjkfruits.summons.entity.Rika;
import com.jjkfruits.summons.entity.RoundDeer;
import com.jjkfruits.summons.entity.Toad;
import com.jjkfruits.summons.entity.TransfiguredHuman;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Entity types, attributes and damage types of the summons. */
public final class SummonEntities {
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(JJKFruits.MOD_ID);

    /** Mahoraga's sword. */
    public static final ResourceKey<DamageType> MAHORAGA = ResourceKey.create(Registries.DAMAGE_TYPE, JJKFruits.id("summons_mahoraga"));
    /** Mahoraga's sword after it adapted to a defence (must be in jjkfruits:bypasses_infinity). */
    public static final ResourceKey<DamageType> MAHORAGA_ADAPTED = ResourceKey.create(Registries.DAMAGE_TYPE, JJKFruits.id("summons_mahoraga_adapted"));

    public static final DeferredHolder<EntityType<?>, EntityType<DivineDog>> DIVINE_DOG = ENTITIES.registerEntityType("divine_dog", DivineDog::new,
        MobCategory.MISC, b -> b.sized(0.6F, 0.85F).eyeHeight(0.68F).noLootTable().clientTrackingRange(10));

    public static final DeferredHolder<EntityType<?>, EntityType<Nue>> NUE = ENTITIES.registerEntityType("nue", Nue::new,
        MobCategory.MISC, b -> b.sized(0.9F, 0.5F).eyeHeight(0.35F).noLootTable().clientTrackingRange(12));

    public static final DeferredHolder<EntityType<?>, EntityType<Toad>> TOAD = ENTITIES.registerEntityType("toad", Toad::new,
        MobCategory.MISC, b -> b.sized(0.5F, 0.5F).eyeHeight(0.35F).noLootTable().clientTrackingRange(10));

    public static final DeferredHolder<EntityType<?>, EntityType<MaxElephant>> MAX_ELEPHANT = ENTITIES.registerEntityType("max_elephant", MaxElephant::new,
        MobCategory.MISC, b -> b.sized(1.2F, 1.4F).eyeHeight(1.1F).noLootTable().clientTrackingRange(12));

    public static final DeferredHolder<EntityType<?>, EntityType<RoundDeer>> ROUND_DEER = ENTITIES.registerEntityType("round_deer", RoundDeer::new,
        MobCategory.MISC, b -> b.sized(0.8F, 1.8F).eyeHeight(1.5F).noLootTable().clientTrackingRange(10));

    public static final DeferredHolder<EntityType<?>, EntityType<Mahoraga>> MAHORAGA_ENTITY = ENTITIES.registerEntityType("mahoraga", Mahoraga::new,
        MobCategory.MISC, b -> b.sized(0.9F, 1.95F).eyeHeight(1.7F).fireImmune().noLootTable().clientTrackingRange(16));

    public static final DeferredHolder<EntityType<?>, EntityType<Rika>> RIKA = ENTITIES.registerEntityType("rika", Rika::new,
        MobCategory.MISC, b -> b.sized(0.8F, 1.9F).eyeHeight(1.6F).noLootTable().clientTrackingRange(12).updateInterval(1));

    public static final DeferredHolder<EntityType<?>, EntityType<TransfiguredHuman>> TRANSFIGURED_HUMAN = ENTITIES.registerEntityType("transfigured_human",
        TransfiguredHuman::new, MobCategory.MISC, b -> b.sized(0.6F, 1.95F).eyeHeight(1.7F).noLootTable().clientTrackingRange(10));

    private SummonEntities() {
    }

    static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> {
            e.put(DIVINE_DOG.get(), DivineDog.createAttributes().build());
            e.put(NUE.get(), Nue.createAttributes().build());
            e.put(TOAD.get(), Toad.createAttributes().build());
            e.put(MAX_ELEPHANT.get(), MaxElephant.createAttributes().build());
            e.put(ROUND_DEER.get(), RoundDeer.createAttributes().build());
            e.put(MAHORAGA_ENTITY.get(), Mahoraga.createAttributes().build());
            e.put(RIKA.get(), Rika.createAttributes().build());
            e.put(TRANSFIGURED_HUMAN.get(), TransfiguredHuman.createAttributes().build());
        });
    }
}
