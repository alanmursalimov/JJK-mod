package com.jjkfruits.start;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.quest.PartyCommand;
import com.jjkfruits.quest.QuestCommands;
import com.jjkfruits.quest.QuestTrackers;
import com.jjkfruits.relic.RelicItem;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The story layer: start choice, guide book, quests, parties and the king's relics. */
public final class StoryContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);

    public static final DeferredItem<GuideBookItem> GUIDE_BOOK = ITEMS.registerItem("guide_book", p -> new GuideBookItem(p.stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<RelicItem> KINGS_RELIC = ITEMS.registerItem("kings_relic", RelicItem::new);

    private StoryContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                e.accept(GUIDE_BOOK.get());
            }
        });
        RelicItem.init();
        IEventBus game = NeoForge.EVENT_BUS;
        StartGate.register(game);
        QuestTrackers.register(game);
        QuestCommands.register(game);
        PartyCommand.register(game);
    }
}
