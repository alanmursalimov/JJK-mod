package com.jjkfruits.quest;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.PowerFanfare;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.registry.ModAttachments;
import com.jjkfruits.relic.RelicItem;
import com.jjkfruits.story.Missions;
import com.jjkfruits.story.Tale;
import com.jjkfruits.story.TaleRunner;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Starts, counts and finishes quests. Server side only; the client just draws the synced {@link QuestData}. */
public final class QuestEngine {
    /** Power quests a player can run at once (story quests don't count). */
    public static final int MAX_POWER_QUESTS = 3;

    public static final int MAX_ERRANDS = 3;

    private QuestEngine() {
    }

    /** Why this quest can't be started, or null when it can. */
    public static @Nullable Component whyNot(ServerPlayer player, Quest q) {
        QuestData data = QuestData.get(player);
        if (!CursedData.get(player).isSorcerer() || !data.unlocked(q)) {
            return Component.translatable("message.jjkfruits.quest_locked");
        }
        if (data.active.containsKey(q.id()) || !q.isOptional() && data.done.contains(q.id())) {
            return Component.translatable("message.jjkfruits.quest_known");
        }
        if (q.power() == null) {
            // One tale at a time, and a handful of errands.
            boolean errand = q.chapter() == Quests.ERRANDS;
            long same = data.active.keySet().stream().map(Quests::get).filter(a -> a != null && a.isOptional() && a.chapter() == Quests.ERRANDS == errand).count();
            return !q.isOptional() || same < (errand ? MAX_ERRANDS : 1) ? null
                : Component.translatable("message.jjkfruits." + (errand ? "errand_too_many" : "tale_running"), MAX_ERRANDS);
        }
        if (data.active.keySet().stream().map(Quests::get).filter(a -> a != null && a.power() != null).count() >= MAX_POWER_QUESTS) {
            return Component.translatable("message.jjkfruits.quest_too_many", MAX_POWER_QUESTS);
        }
        CursedData cursed = CursedData.get(player);
        if (cursed.has(q.power())) {
            return cursed.tier(q.power()) >= Math.max(1, q.tier()) ? Component.translatable("message.jjkfruits.power_already") : null;
        }
        return q.tier() > 1 ? Component.translatable("message.jjkfruits.quest_locked") : CursedPowers.whyNot(player, q.power());
    }

    /** Starts the quest, or tells the player why not. */
    public static boolean start(ServerPlayer player, Quest q) {
        Component why = whyNot(player, q);
        if (why != null) {
            player.sendOverlayMessage(why);
            return false;
        }
        List<Integer> zero = new ArrayList<>();
        q.objectives().forEach(o -> zero.add(0));
        QuestData data = QuestData.get(player);
        data.active.put(q.id(), zero);
        data.dirty = true;
        player.sendSystemMessage(Component.translatable("message.jjkfruits.quest_started", q.title()).withStyle(ChatFormatting.GOLD));
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.9F);
        if (Tale.of(q.id()) != null) {
            TaleRunner.begun(player, q, zero);
        }
        // Fingers taken in before the quest was started still count.
        if (q.id().equals("sukuna_1") || q.id().equals(Quests.RELICS)) {
            progressSolo(player, q.objectives().getFirst().key(), RelicItem.eaten(CursedData.get(player)));
        }
        return true;
    }

    public static void abandon(ServerPlayer player, Quest q) {
        QuestData data = QuestData.get(player);
        if (!q.isStory() && data.active.remove(q.id()) != null) {
            data.dirty = true;
            if (Tale.of(q.id()) != null) {
                TaleRunner.left(player.getUUID());
            }
        }
    }

    /** The power is gone: its path starts over. */
    public static void forget(ServerPlayer player, Sorcerer s) {
        QuestData data = QuestData.get(player);
        for (Quest q : Quests.of(s)) {
            data.active.remove(q.id());
            data.done.remove(q.id());
        }
        data.dirty = true;
    }

    /** Story quests start by themselves as soon as they are open. */
    public static void startStory(ServerPlayer player) {
        QuestData data = QuestData.get(player);
        for (Quest q : Quests.all()) {
            if (q.isStory() && !data.active.containsKey(q.id()) && !data.done.contains(q.id()) && data.unlocked(q)) {
                start(player, q);
            }
        }
    }

    /** A decision in the story: from now on it counts like a finished quest. */
    public static void remember(ServerPlayer player, String decision) {
        QuestData data = QuestData.get(player);
        data.done.add(decision);
        data.dirty = true;
        startStory(player);
    }

    /** Something happened: count it for this player and for party members nearby who have the same objective. */
    public static void progress(ServerPlayer player, String key, int amount) {
        for (ServerPlayer p : Parties.near(player)) {
            progressSolo(p, key, amount);
        }
    }

    /** Count it for this player only. */
    public static void progressSolo(ServerPlayer player, String key, int amount) {
        QuestData data = QuestData.get(player);
        for (String id : List.copyOf(data.active.keySet())) {
            Quest q = Quests.get(id);
            if (q == null) {
                continue; // from a newer version of the mod: leave it alone
            }
            List<Integer> p = data.active.get(id);
            while (p.size() < q.objectives().size()) {
                p.add(0);
            }
            boolean all = true;
            for (int i = 0; i < q.objectives().size(); i++) {
                Quest.Objective o = q.objectives().get(i);
                if (o.key().equals(key) && p.get(i) < o.count()) {
                    p.set(i, Math.min(o.count(), p.get(i) + amount));
                    data.dirty = true;
                    if (o.count() < 60 || p.get(i) >= o.count()) { // not every second of a timed objective
                        player.sendOverlayMessage(Component.empty().append(o.text()).append(" " + p.get(i) + "/" + o.count()).withStyle(ChatFormatting.GOLD));
                    }
                }
                all &= p.get(i) >= o.count();
            }
            if (all) {
                finish(player, q);
            }
        }
    }

    /** Finish a quest and hand out its reward. If the power was claimed by someone else meanwhile, it stays open. */
    public static void finish(ServerPlayer player, Quest q) {
        QuestData data = QuestData.get(player);
        if (q.power() != null && q.tier() > 0) {
            boolean isNew = !CursedData.get(player).has(q.power());
            if (!CursedPowers.earn(player, q.power(), q.tier())) {
                Component why = CursedPowers.whyNot(player, q.power());
                if (why != null) {
                    player.sendOverlayMessage(why);
                }
                return;
            }
            if (isNew) {
                PowerFanfare.play(player, q.power());
            } else {
                player.sendSystemMessage(Component.translatable("message.jjkfruits.mastery_up", CursedPowers.powerName(q.power()), q.tier()).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        data.active.remove(q.id());
        boolean first = data.done.add(q.id());
        if (q.isOptional()) {
            player.giveExperiencePoints(Quests.xp(q));
            if (first && q.chapter() == Quests.TALES || q.chapter() == Quests.HUNTS && player.getRandom().nextInt(3) == 0) {
                net.minecraft.world.item.ItemStack relic = new net.minecraft.world.item.ItemStack(com.jjkfruits.start.StoryContent.KINGS_RELIC.get());
                if (!player.getInventory().add(relic)) {
                    player.drop(relic, false);
                }
            }
        }
        data.dirty = true;
        player.sendSystemMessage(Component.translatable("message.jjkfruits.quest_done", q.title()).withStyle(ChatFormatting.GREEN));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 0.8F);
        AdvancementHolder adv = player.level().getServer().getAdvancements().get(JJKFruits.id("story/" + q.id()));
        if (adv != null) {
            player.getAdvancements().award(adv, "quest");
        }
        Missions.whisperAfter(player, q);
        startStory(player);
    }

    static void syncIfDirty(ServerPlayer player) {
        QuestData data = QuestData.get(player);
        if (data.dirty) {
            data.dirty = false;
            player.syncData(ModAttachments.QUESTS.get());
        }
    }
}
