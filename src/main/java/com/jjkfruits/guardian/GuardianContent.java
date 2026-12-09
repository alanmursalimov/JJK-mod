package com.jjkfruits.guardian;

import com.jjkfruits.JJKFruits;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup for the Cursed Guardian (extra preview entity). */
public final class GuardianContent {
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(JJKFruits.MOD_ID);

    /** Yuta's guardian curse: about 3.6 blocks tall, hovers. */
    public static final DeferredHolder<EntityType<?>, EntityType<CursedGuardian>> CURSED_GUARDIAN = ENTITIES.registerEntityType(
        "cursed_guardian", CursedGuardian::new, MobCategory.MISC,
        b -> b.sized(1.4F, 3.6F).eyeHeight(2.9F).fireImmune().noLootTable().clientTrackingRange(10));

    private GuardianContent() {
    }

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> e.put(CURSED_GUARDIAN.get(), CursedGuardian.createAttributes().build()));
    }
}
