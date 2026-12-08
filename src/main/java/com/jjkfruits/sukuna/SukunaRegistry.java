package com.jjkfruits.sukuna;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.sukuna.arms.ArmsData;
import com.jjkfruits.sukuna.boss.SukunaShadow;
import com.jjkfruits.sukuna.trial.SukunaTrial;
import com.jjkfruits.sukuna.trial.TrialData;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Sukuna's own registries: the fruit, the mindscape boss and per-player attachments. */
public final class SukunaRegistry {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(JJKFruits.MOD_ID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, JJKFruits.MOD_ID);

    /** The Sukuna cursed fruit: eating it starts the mindscape trial. Not craftable, no creative tab. */
    public static final DeferredItem<CursedFruitItem> SUKUNA_FRUIT = ITEMS.registerItem("sukuna_fruit",
        props -> new CursedFruitItem(CursedFruitItem.fruitProperties(props), Sorcerer.SUKUNA, SukunaTrial::begin));

    /** The King of Curses' shadow, the mindscape boss. */
    public static final DeferredHolder<EntityType<?>, EntityType<SukunaShadow>> SUKUNA_SHADOW = ENTITIES.registerEntityType(
        "sukuna_shadow", SukunaShadow::new, MobCategory.MONSTER,
        b -> b.sized(0.7F, 2.3F).eyeHeight(2.05F).fireImmune().noLootTable().clientTrackingRange(10));

    /** Lower arm slot contents: saved, synced to everyone (held items are rendered), dropped on death unless keepInventory. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ArmsData>> ARMS = ATTACHMENTS.register("sukuna_arms",
        () -> AttachmentType.builder(ArmsData::new)
            .serialize(ArmsData.CODEC.fieldOf("arms"))
            .copyOnDeath()
            .sync(ArmsData.STREAM_CODEC)
            .build());

    /** Mindscape trial bookkeeping (return point). Saved so a logout mid-trial can be undone on the next login. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<TrialData>> TRIAL = ATTACHMENTS.register("sukuna_trial",
        () -> AttachmentType.builder(() -> TrialData.NONE)
            .serialize(TrialData.CODEC.fieldOf("trial"))
            .copyOnDeath()
            .build());

    /** Domain Amplification toggle (synced so the HUD can show ON). Not saved: it switches off on relog. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> AMPLIFIED = ATTACHMENTS.register("sukuna_amplified",
        () -> AttachmentType.builder(() -> Boolean.FALSE)
            .sync(ByteBufCodecs.BOOL)
            .build());

    private SukunaRegistry() {
    }

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> e.put(SUKUNA_SHADOW.get(), SukunaShadow.createAttributes().build()));
    }

}
