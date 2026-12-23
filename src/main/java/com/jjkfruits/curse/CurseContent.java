package com.jjkfruits.curse;

import com.jjkfruits.JJKFruits;

import net.minecraft.util.RandomSource;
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
    public static final DeferredHolder<EntityType<?>, EntityType<Toothsack>> TOOTHSACK = ENTITIES.registerEntityType(
        "toothsack", Toothsack::new, MobCategory.MONSTER,
        b -> b.sized(0.95F, 0.95F).eyeHeight(0.6F).noLootTable().notInPeaceful().clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<Moldling>> MOLDLING = ENTITIES.registerEntityType(
        "moldling", Moldling::new, MobCategory.MONSTER,
        b -> b.sized(0.75F, 1.1F).eyeHeight(0.7F).noLootTable().notInPeaceful().clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<Drownling>> DROWNLING = ENTITIES.registerEntityType(
        "drownling", Drownling::new, MobCategory.MONSTER,
        b -> b.sized(1.25F, 1.9F).eyeHeight(1.5F).noLootTable().notInPeaceful().clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Clockwretch>> CLOCKWRETCH = ENTITIES.registerEntityType(
        "clockwretch", Clockwretch::new, MobCategory.MONSTER,
        b -> b.sized(0.95F, 2.9F).eyeHeight(2.3F).noLootTable().notInPeaceful().clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Doorman>> DOORMAN = ENTITIES.registerEntityType(
        "doorman", Doorman::new, MobCategory.MONSTER,
        b -> b.sized(1.15F, 2.9F).eyeHeight(2.3F).noLootTable().notInPeaceful().clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Crowdcrush>> CROWDCRUSH = ENTITIES.registerEntityType(
        "crowdcrush", Crowdcrush::new, MobCategory.MONSTER,
        b -> b.sized(2.0F, 2.1F).eyeHeight(1.6F).noLootTable().notInPeaceful().clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Graveveil>> GRAVEVEIL = ENTITIES.registerEntityType(
        "graveveil", Graveveil::new, MobCategory.MONSTER,
        b -> b.sized(1.1F, 4.0F).eyeHeight(3.6F).noLootTable().notInPeaceful().clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<SporeCloud>> SPORE_CLOUD = ENTITIES.registerEntityType(
        "spore_cloud", SporeCloud::new, MobCategory.MISC,
        b -> b.sized(0.5F, 0.5F).noLootTable().noSave().noSummon().clientTrackingRange(4).updateInterval(20));
    public static final DeferredHolder<EntityType<?>, EntityType<CurseSpit>> CURSE_SPIT = ENTITIES.registerEntityType(
        "curse_spit", CurseSpit::new, MobCategory.MISC,
        b -> b.sized(0.35F, 0.35F).noLootTable().noSave().noSummon().clientTrackingRange(4).updateInterval(10));

    private CurseContent() {
    }

    /** Some curse of this grade (4 to 1), for missions. */
    public static EntityType<? extends CurseBase> random(CurseGrade grade, RandomSource random) {
        return switch (grade) {
            case FOUR -> switch (random.nextInt(4)) {
                case 0 -> MUMBLER.get();
                case 1 -> STAIRLING.get();
                case 2 -> TOOTHSACK.get();
                default -> MOLDLING.get();
            };
            case THREE -> switch (random.nextInt(3)) {
                case 0 -> LAMPWICK.get();
                case 1 -> DROWNLING.get();
                default -> CLOCKWRETCH.get();
            };
            case TWO -> random.nextBoolean() ? DOORMAN.get() : CROWDCRUSH.get();
            default -> GRAVEVEIL.get(); // special grades are not random
        };
    }

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> {
            e.put(MUMBLER.get(), Mumbler.createAttributes().build());
            e.put(STAIRLING.get(), Stairling.createAttributes().build());
            e.put(LAMPWICK.get(), Lampwick.createAttributes().build());
            e.put(TOOTHSACK.get(), Toothsack.createAttributes().build());
            e.put(MOLDLING.get(), Moldling.createAttributes().build());
            e.put(DROWNLING.get(), Drownling.createAttributes().build());
            e.put(CLOCKWRETCH.get(), Clockwretch.createAttributes().build());
            e.put(DOORMAN.get(), Doorman.createAttributes().build());
            e.put(CROWDCRUSH.get(), Crowdcrush.createAttributes().build());
            e.put(GRAVEVEIL.get(), Graveveil.createAttributes().build());
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> CurseSpawner.tick(e.getServer()));
    }
}
