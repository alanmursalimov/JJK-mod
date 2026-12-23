package com.jjkfruits.quest;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.Sorcerer;

import net.minecraft.network.chat.Component;

/**
 * One quest. Defined in {@link Quests} on both sides, so the guide book can show it from the id alone.
 * Lang: quest.jjkfruits.&lt;id&gt;.title / .text, and objective.jjkfruits.&lt;key&gt; for each objective.
 *
 * @param power the power this quest leads to, or null for a story quest
 * @param tier  mastery of that power it rewards (1 trial, 2 mastery, 3 domain)
 */
public record Quest(String id, int chapter, @Nullable Sorcerer power, int tier, List<String> requires, List<Objective> objectives) {
    /** Counted by {@link QuestEngine#progress} calls with the same key. */
    public record Objective(String key, int count) {
        public Component text() {
            return Component.translatable("objective.jjkfruits." + this.key);
        }
    }

    public Component title() {
        return Component.translatable("quest.jjkfruits." + this.id + ".title");
    }

    public Component text() {
        return Component.translatable("quest.jjkfruits." + this.id + ".text");
    }

    public boolean isStory() {
        return this.power == null;
    }
}
