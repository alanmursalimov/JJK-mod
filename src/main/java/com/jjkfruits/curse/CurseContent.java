package com.jjkfruits.curse;

import com.jjkfruits.JJKFruits;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup of the cursed spirits: entity types, attributes, spawner. Try one with /summon jjkfruits:mumbler. */
public final class CurseContent {
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(JJKFruits.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<Mumbler>> MUMBLER = ENTITIES.registerEntityType(
        "mumbler", Mumbler::new, MobCategory.MONSTER,
        b -> b.sized(1.1F, 1.1F).eyeHeight(0.8F).noLootTable().notInPeaceful().clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<Stairling>> STAIRLING = ENTITIES.registerEntityType(
        "stairling", Stairling::new, MobCategory.MONSTER,
        b -> b.sized(0.95F, 0.8F).eyeHeight(0.55F).noLootTable().notInPeaceful().clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<Lampwick>> LAMPWICK = ENTITIES.registerEntityType(
        "lampwick", Lampwick::new, MobCategory.MONSTER,
        b -> b.sized(0.9F, 2.9F).eyeHeight(2.4F).noLootTable().notInPeaceful().clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<CurseSpit>> CURSE_SPIT = ENTITIES.registerEntityType(
        "curse_spit", CurseSpit::new, MobCategory.MISC,
        b -> b.sized(0.35F, 0.35F).noLootTable().noSave().noSummon().clientTrackingRange(4).updateInterval(10));

    private CurseContent() {
    }

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> {
            e.put(MUMBLER.get(), Mumbler.createAttributes().build());
            e.put(STAIRLING.get(), Stairling.createAttributes().build());
            e.put(LAMPWICK.get(), Lampwick.createAttributes().build());
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> CurseSpawner.tick(e.getServer()));
    }
}
