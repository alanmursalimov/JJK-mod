package com.jjkfruits.start;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.FruitRegistry;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.StartPath;
import com.jjkfruits.network.OpenGuidePayload;
import com.jjkfruits.quest.Parties;
import com.jjkfruits.quest.Quest;
import com.jjkfruits.quest.QuestData;
import com.jjkfruits.quest.QuestEngine;
import com.jjkfruits.quest.Quests;
import com.jjkfruits.relic.RelicItem;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What the start screen and guide book buttons do. Runs on the server and trusts nothing the client sends.
 * Actions: choose (human|sorcerer), enrol, guide, start (quest id), abandon (quest id), wager, mindscape,
 * enter (the running tale), travel (a site|home), say (reply id, empty = walk away).
 */
public final class StoryActions {
    private StoryActions() {
    }

    public static void handle(ServerPlayer player, String action, String arg) {
        CursedData data = CursedData.get(player);
        if (action.equals("choose")) {
            if (data.path() == StartPath.UNCHOSEN && (arg.equals("human") || arg.equals("sorcerer"))) {
                choose(player, arg.equals("human") ? StartPath.HUMAN : StartPath.SORCERER);
            }
            return;
        }
        if (data.path() == StartPath.UNCHOSEN || !player.isAlive() || player.isSpectator()) {
            return;
        }
        switch (action) {
            case "enrol" -> {
                if (data.path() == StartPath.HUMAN) {
                    choose(player, StartPath.SORCERER);
                }
            }
            case "guide" -> openGuide(player);
            case "start" -> {
                Quest q = Quests.get(arg);
                if (q != null) {
                    QuestEngine.start(player, q);
                }
            }
            case "abandon" -> {
                Quest q = Quests.get(arg);
                if (q != null) {
                    QuestEngine.abandon(player, q);
                }
            }
            case "wager" -> wager(player);
            case "enter" -> com.jjkfruits.story.TaleRunner.enter(player);
            case "travel" -> com.jjkfruits.world.SiteTravel.travel(player, arg);
            case "say" -> com.jjkfruits.story.Dialogue.reply(player, arg);
            case "mindscape" -> RelicItem.tryTrial(player);
            default -> {
            }
        }
    }

    private static void choose(ServerPlayer player, StartPath path) {
        CursedData data = CursedData.get(player);
        data.startPath = path;
        data.energy = data.maxEnergy();
        CursedPowers.sync(player);
        CursedPowers.refresh(player);
        StartGate.release(player);
        if (path == StartPath.SORCERER) {
            beginStory(player);
            com.jjkfruits.world.SiteTravel.travel(player, "campus"); // the first lesson starts at once
        } else if (player.level().dimension() == com.jjkfruits.world.Site.LEVEL) {
            com.jjkfruits.world.SiteTravel.travel(player, "home"); // a human's guide book has no way back
        }
        player.sendSystemMessage(Component.translatable("message.jjkfruits.path_" + (path == StartPath.HUMAN ? "human" : "sorcerer")).withStyle(ChatFormatting.GRAY));
    }

    /** Hand out the guide book once and start open story quests. Does nothing for humans. */
    public static void beginStory(ServerPlayer player) {
        if (!CursedData.get(player).isSorcerer()) {
            return;
        }
        QuestData quests = QuestData.get(player);
        if (!quests.bookGiven) {
            quests.bookGiven = true;
            net.minecraft.world.item.ItemStack book = new net.minecraft.world.item.ItemStack(StoryContent.GUIDE_BOOK.get());
            if (!player.getInventory().add(book)) {
                player.drop(book, false);
            }
        }
        QuestEngine.startStory(player);
    }

    public static void openGuide(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        Map<String, String> holders = new HashMap<>();
        FruitRegistry reg = FruitRegistry.get(server);
        for (Sorcerer s : Sorcerer.values()) {
            UUID owner = s.isFruit() ? reg.owner(s) : null;
            if (owner != null) {
                holders.put(s.key(), name(server, owner));
            }
        }
        List<String> party = Parties.get(server).members(player.getUUID()).stream().map(id -> name(server, id)).toList();
        PacketDistributor.sendToPlayer(player, new OpenGuidePayload(holders, party));
    }

    private static String name(MinecraftServer server, UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        return p != null ? p.getGameProfile().name() : server.services().nameToIdCache().get(id).map(n -> n.name()).orElse("?");
    }

    /** The gambler's trial: one gold ingot, three reels, all equal wins (about 1 in 16). */
    private static void wager(ServerPlayer player) {
        QuestData quests = QuestData.get(player);
        if (!quests.active.containsKey("hakari_1") && !quests.active.containsKey("hakari_2")) {
            return;
        }
        if (player.getInventory().clearOrCountMatchingItems(i -> i.is(Items.GOLD_INGOT), 1, player.inventoryMenu.getCraftSlots()) < 1) {
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.wager_no_gold").withStyle(ChatFormatting.GRAY));
            return;
        }
        int a = 1 + player.getRandom().nextInt(4);
        int b = 1 + player.getRandom().nextInt(4);
        int c = 1 + player.getRandom().nextInt(4);
        boolean win = a == b && b == c;
        player.sendSystemMessage(Component.translatable(win ? "message.jjkfruits.wager_win" : "message.jjkfruits.wager_lose", a, b, c)
            .withStyle(win ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        player.level().playSound(null, player.blockPosition(), win ? SoundEvents.PLAYER_LEVELUP : SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.8F, win ? 1.5F : 0.7F);
        if (win) {
            QuestEngine.progressSolo(player, "wager_win", 1);
        }
    }
}
