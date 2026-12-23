package com.jjkfruits.registry;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.mori.Scrolls;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.quest.QuestData;
import com.jjkfruits.sukuna.trial.TrialData;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, JJKFruits.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<CursedData>> CURSED = ATTACHMENT_TYPES.register(
        "cursed",
        () -> AttachmentType.builder(CursedData::new)
            .serialize(CursedData.CODEC.fieldOf("data"))
            .copyOnDeath()
            .sync(CursedData.STREAM_CODEC)
            .build()
    );

    /** Quest progress: only the player themself needs it. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<QuestData>> QUESTS = ATTACHMENT_TYPES.register(
        "quests",
        () -> AttachmentType.builder(QuestData::new)
            .serialize(QuestData.CODEC.fieldOf("data"))
            .copyOnDeath()
            .sync((holder, to) -> holder == to, QuestData.STREAM_CODEC)
            .build()
    );

    /** The Ink Archivist's sealed curses: only the player themself needs them. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Scrolls>> SCROLLS = ATTACHMENT_TYPES.register(
        "scrolls",
        () -> AttachmentType.builder(() -> new Scrolls())
            .serialize(Scrolls.CODEC.fieldOf("data"))
            .copyOnDeath()
            .sync((holder, to) -> holder == to, Scrolls.STREAM_CODEC)
            .build()
    );

    /** Where the player was before travelling to the story dimension. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<TrialData>> CAME_FROM = ATTACHMENT_TYPES.register(
        "came_from",
        () -> AttachmentType.builder(() -> TrialData.NONE)
            .serialize(TrialData.CODEC.fieldOf("from"))
            .copyOnDeath()
            .build()
    );

    private ModAttachments() {
    }

    public static void register(IEventBus bus) {
        ATTACHMENT_TYPES.register(bus);
    }
}
