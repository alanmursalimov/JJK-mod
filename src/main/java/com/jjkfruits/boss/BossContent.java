package com.jjkfruits.boss;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedPowers;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup of the talking special grades. Try one with /summon jjkfruits:suzugama. */
public final class BossContent {
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(JJKFruits.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<Suzugama>> SUZUGAMA = ENTITIES.registerEntityType(
        "suzugama", Suzugama::new, MobCategory.MONSTER, b -> b.sized(1.6F, 3.2F).eyeHeight(2.6F).noLootTable().noSave().clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Nui>> NUI = ENTITIES.registerEntityType(
        "nui", Nui::new, MobCategory.MONSTER, b -> b.sized(0.9F, 2.8F).eyeHeight(2.5F).noLootTable().noSave().clientTrackingRange(10));

    /** Everybody of the tales; who it is, is a synced {@link Role}. */
    public static final DeferredHolder<EntityType<?>, EntityType<Duelist>> DUELIST = ENTITIES.registerEntityType(
        "duelist", Duelist::new, MobCategory.MONSTER, b -> b.sized(0.7F, 1.95F).eyeHeight(1.7F).noLootTable().noSave().noSummon().clientTrackingRange(10));

    public static final DeferredHolder<EntityType<?>, EntityType<Ember>> EMBER = ENTITIES.registerEntityType(
        "suzugama_ember", Ember::new, MobCategory.MISC, b -> b.sized(0.5F, 0.5F).noLootTable().noSave().noSummon().fireImmune().clientTrackingRange(5).updateInterval(5));
    public static final DeferredHolder<EntityType<?>, EntityType<NuiDecoy>> NUI_DECOY = ENTITIES.registerEntityType(
        "nui_decoy", NuiDecoy::new, MobCategory.MONSTER, b -> b.sized(0.9F, 2.8F).eyeHeight(2.5F).noLootTable().noSave().noSummon().clientTrackingRange(6));
    public static final DeferredHolder<EntityType<?>, EntityType<NuiNeedle>> NUI_NEEDLE = ENTITIES.registerEntityType(
        "nui_needle", NuiNeedle::new, MobCategory.MISC, b -> b.sized(0.25F, 0.25F).noLootTable().noSave().noSummon().clientTrackingRange(5).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<NuiThread>> NUI_THREAD = ENTITIES.registerEntityType(
        "nui_thread", NuiThread::new, MobCategory.MISC, b -> b.sized(0.6F, 1.2F).noLootTable().noSave().noSummon().clientTrackingRange(5).updateInterval(20));

    private BossContent() {
    }

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> {
            e.put(SUZUGAMA.get(), TalkingBoss.createAttributes(320.0, 0.26, 8.0).build());
            e.put(NUI.get(), TalkingBoss.createAttributes(300.0, 0.29, 3.0).build());
            e.put(DUELIST.get(), TalkingBoss.createAttributes(300.0, 0.31, 4.0).build());
            e.put(NUI_DECOY.get(), TalkingBoss.createAttributes(20.0, 0.27, 0.0).build());
        });
        // Never blocks anything: it only lets a boss see a technique coming.
        CursedPowers.addUseBlocker((player, technique) -> {
            TalkingBoss.onTechnique(player, technique);
            return null;
        });
    }
}
