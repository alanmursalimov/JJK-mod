package com.jjkfruits.story;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;
import com.jjkfruits.boss.Role;
import com.jjkfruits.world.Site;

import net.minecraft.network.chat.Component;

/**
 * A story made of scenes, played by {@link TaleRunner}. Written in jjkfruits_tales/*.json inside the jar (the same on both
 * sides, so nothing is sent); tools/tales/check.py checks them.
 */
public record Tale(String id, String title, String text, String after, boolean side, List<Scene> scenes) {
    public enum Type {
        @SerializedName("talk") TALK,
        @SerializedName("fight") FIGHT,
        @SerializedName("boss") BOSS,
        @SerializedName("survive") SURVIVE,
        @SerializedName("rescue") RESCUE
    }

    /** Lines are {who, words}: a role, "@Name" for somebody without one, or "" for the narrator. */
    public record Scene(String goal, String hint, Site site, String spot, Type type, List<Role> cast, List<Role> allies, List<Role> foes, boolean strong,
            List<List<String>> waves, int seconds, int count, List<List<String>> open, List<List<String>> during, List<List<String>> close) {
        public Scene {
            cast = orEmpty(cast);
            allies = orEmpty(allies);
            foes = orEmpty(foes);
            waves = orEmpty(waves);
            during = orEmpty(during);
        }

        private static <T> List<T> orEmpty(@Nullable List<T> list) {
            return list == null ? List.of() : list;
        }
    }

    /** A small job in the normal world. */
    public record Errand(String id, String title, String text, List<List<Object>> objectives, int xp) {
    }

    /** One long story, in this order. */
    public static final List<String> CHAPTERS = List.of("last_letter", "long_dinner", "silent_drum", "canal", "bone_garden", "last_train", "wrong_side",
        "storm_coat", "no_shore", "unwritten", "empty_throne");
    /** Short and repeatable. */
    public static final List<String> HUNTS = List.of("hunt_field", "hunt_wax", "hunt_mud", "hunt_lamps", "hunt_roses", "hunt_mirror", "hunt_ticket",
        "hunt_ice", "hunt_thunder", "hunt_duel");

    private static final String PREFIX = "tale_";
    private static final Gson GSON = new Gson().newBuilder()
        .registerTypeAdapter(Role.class, (com.google.gson.JsonDeserializer<Role>) (json, type, context) -> Role.valueOf(json.getAsString().toUpperCase(Locale.ROOT)))
        .registerTypeAdapter(Site.class, (com.google.gson.JsonDeserializer<Site>) (json, type, context) -> Site.valueOf(json.getAsString().toUpperCase(Locale.ROOT)))
        .create();
    /** By quest id. */
    private static final Map<String, Tale> ALL = new HashMap<>();
    /** Titles and texts of quests and objectives that are not in the language file. */
    private static final Map<String, String> WORDS = new HashMap<>();

    private static <T> T read(String file, Class<T> type) {
        try (InputStream in = Tale.class.getResourceAsStream("/jjkfruits_tales/" + file + ".json")) {
            return GSON.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), type);
        } catch (IOException e) {
            throw new IllegalStateException("Tale " + file, e);
        }
    }

    /** Reads one tale and returns it; its quest is called {@link #questId}. */
    public static Tale load(String id) {
        Tale t = read(id, Tale.class);
        ALL.put(t.questId(), t);
        WORDS.put("quest.jjkfruits." + t.questId() + ".title", t.title);
        WORDS.put("quest.jjkfruits." + t.questId() + ".text", t.text);
        for (int i = 0; i < t.scenes.size(); i++) {
            WORDS.put("objective.jjkfruits." + t.objective(i), t.scenes.get(i).goal);
        }
        return t;
    }

    public static List<Errand> loadErrands() {
        List<Errand> all = List.of(read("errands", Errand[].class));
        for (Errand e : all) {
            WORDS.put("quest.jjkfruits." + e.id + ".title", e.title);
            WORDS.put("quest.jjkfruits." + e.id + ".text", e.text);
        }
        return all;
    }

    public static @Nullable Tale of(String questId) {
        return ALL.get(questId);
    }

    /** The text for a key, from a tale or the language file. */
    public static Component words(String key) {
        String s = WORDS.get(key);
        return s != null ? Component.literal(s) : Component.translatable(key);
    }

    public String questId() {
        return PREFIX + this.id;
    }

    /** Key of the quest objective for scene {@code i}. */
    public String objective(int i) {
        return questId() + "/" + i;
    }
}
