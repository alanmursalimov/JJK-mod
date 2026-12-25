package com.jjkfruits.quest;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.story.Tale;

import net.minecraft.network.chat.Component;

/**
 * One quest. Defined in {@link Quests} on both sides, so the guide book can show it from the id alone.
 * Lang: quest.jjkfruits.&lt;id&gt;.title / .text, and objective.jjkfruits.&lt;key&gt; for each objective.
 *
 * @param power the power this quest leads to, or null for a story quest, a tale or an errand
 * @param tier  mastery of that power it rewards (1 trial, 2 mastery, 3 domain)
 */
public record Quest(String id, int chapter, @Nullable Sorcerer power, int tier, List<String> requires, List<Objective> objectives) {
    /** Counted by {@link QuestEngine#progress} calls with the same key. */
    public record Objective(String key, int count) {
        public Component text() {
            return Tale.words("objective.jjkfruits." + this.key);
        }
    }

    public Component title() {
        return Tale.words("quest.jjkfruits." + this.id + ".title");
    }

    public Component text() {
        return Tale.words("quest.jjkfruits." + this.id + ".text");
    }

    /** The main story: starts by itself. */
    public boolean isStory() {
        return this.power == null && this.chapter < Quests.TALES;
    }

    /** Taken from the guide book's page of tales, and as often as you like. */
    public boolean isOptional() {
        return this.chapter >= Quests.TALES;
    }
}
