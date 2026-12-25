package com.jjkfruits.quest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.quest.Quest.Objective;
import com.jjkfruits.story.Tale;

/** Every quest, in book order. Ids are saved: never rename one. */
public final class Quests {
    private static final Map<String, Quest> ALL = new LinkedHashMap<>();

    /** Finishing this story quest opens the power paths. */
    public static final String AWAKENING = "awakening";
    /** Finger relics are burned or eaten, then the player decides how it ends. */
    public static final String RELICS = "kings_relics";
    /** The ending in which the player takes the king's throne. */
    public static final String CROWN = "finale_crown";

    /** Chapters of the optional quests: the archive's long story, hunts, errands. */
    public static final int TALES = 100;
    public static final int HUNTS = 102;
    public static final int ERRANDS = 103;
    /** Experience for each errand. */
    private static final Map<String, Integer> ERRAND_XP = new java.util.HashMap<>();

    static {
        story("academy", 0, List.of(), o("meet_setsu", 1), o("meet_daigo", 1), o("meet_mio", 1), o("meet_itsuki", 1));
        story("first_sight", 0, List.of("academy"), o("see_curse", 1), o("survive_night", 1));
        story("first_exorcism", 1, List.of("first_sight"), o("kill_curse", 3));
        story("steady_hands", 1, List.of("first_exorcism"), o("kill_infused", 5), o("meditate", 60));
        story(AWAKENING, 1, List.of("steady_hands"), o("kill_curse", 10), o("kill_curse_g3", 1));
        story("first_power", 2, List.of(AWAKENING), o("power", 1));
        // Objectives of a mission quest are played in this order (story.Missions).
        story("grading", 3, List.of("first_power"), o("exam", 1));
        story("nightfall", 4, List.of("grading"), o("rescue", 5), o("hold", 1), o("beat_suzugama", 1));
        story("seamstress", 5, List.of("nightfall"), o("ask_itsuki", 1), o("beat_nui", 1));
        story(RELICS, 6, List.of("seamstress"), o("relic_fate", 5), o("decide", 1));
        // The choice is remembered as if it were a finished quest, so it can be required like one.
        story("finale_dawn", 7, List.of(RELICS, "choice_dawn"), o("beat_remade", 1));
        story(CROWN, 7, List.of(RELICS, "choice_crown"), o("beat_remade", 1));

        path(Sorcerer.GOJO, List.of(o("kill_flawless", 15)), List.of(o("kill_flawless", 20), o("use_gojo", 40)));
        path(Sorcerer.TODO, List.of(o("kill_together", 12)), List.of(o("kill_together", 20), o("use_todo", 40)));
        path(Sorcerer.NANAMI, List.of(o("kill_evening", 10)), List.of(o("kill_evening", 20), o("use_nanami", 30)));
        path(Sorcerer.MEGUMI, List.of(o("tame", 3), o("kill_night", 10)), List.of(o("kill_night", 25), o("use_megumi", 25)));
        path(Sorcerer.YUTA, List.of(o("guard", 300)), List.of(o("guard", 600), o("use_yuta", 25)));
        path(Sorcerer.HAKARI, List.of(o("wager_win", 1)), List.of(o("wager_win", 2), o("use_hakari", 30)));
        path(Sorcerer.HIGURUMA, List.of(o("question", 5), o("kill_illager", 5)), List.of(o("kill_illager", 15), o("use_higuruma", 30)));
        path(Sorcerer.JOGO, List.of(o("kill_burning", 8)), List.of(o("kill_burning", 15), o("use_jogo", 30)));
        path(Sorcerer.KASHIMO, List.of(o("kill_rain", 10)), List.of(o("kill_rain", 20), o("use_kashimo", 40)));
        path(Sorcerer.CHOSO, List.of(o("kill_wounded", 8)), List.of(o("kill_wounded", 15), o("use_choso", 30)));
        path(Sorcerer.INUMAKI, List.of(o("kill_silent", 15)), List.of(o("kill_silent", 25), o("use_inumaki", 40)));
        path(Sorcerer.TOJI, List.of(o("kill_plain", 20)), List.of(o("kill_plain", 40), o("use_toji", 30)));
        path(Sorcerer.MORI, List.of(o("kill_curse", 12), o("kill_curse_g3", 2)), List.of(o("kill_curse_g3", 8), o("use_mori", 40)));
        path(Sorcerer.MAHITO, List.of(o("cure_villager", 1)), List.of(o("cure_villager", 2), o("use_mahito", 30)));
        // The king has no trial quest: the fight for the twentieth finger relic gives his power at mastery 2.
        add(new Quest("sukuna_1", 2, Sorcerer.SUKUNA, 0, List.of(AWAKENING), List.of(o("relic", 20))));

        for (Sorcerer s : List.of(Sorcerer.GOJO, Sorcerer.SUKUNA, Sorcerer.MEGUMI, Sorcerer.YUTA, Sorcerer.HAKARI, Sorcerer.HIGURUMA,
                Sorcerer.JOGO, Sorcerer.MAHITO)) {
            String before = s == Sorcerer.SUKUNA ? "sukuna_1" : s.key() + "_2";
            add(new Quest(s.key() + "_3", 2, s, 3, List.of(before), List.of(o("kill_curse_g3", 15), o("meditate", 180))));
        }

        String before = "first_power";
        for (String id : Tale.CHAPTERS) {
            before = tale(TALES, id, before);
        }
        for (String id : Tale.HUNTS) {
            tale(HUNTS, id, "tale_last_letter");
        }
        for (Tale.Errand e : Tale.loadErrands()) {
            ERRAND_XP.put(e.id(), e.xp());
            add(new Quest(e.id(), ERRANDS, null, 0, List.of(AWAKENING),
                e.objectives().stream().map(x -> o((String) x.get(0), ((Number) x.get(1)).intValue())).toList()));
        }
    }

    private Quests() {
    }

    private static Objective o(String key, int count) {
        return new Objective(key, count);
    }

    private static void story(String id, int chapter, List<String> requires, Objective... objectives) {
        add(new Quest(id, chapter, null, 0, requires, List.of(objectives)));
    }

    /** One objective for each scene. Returns the quest's id. */
    private static String tale(int chapter, String id, String requires) {
        Tale t = Tale.load(id);
        add(new Quest(t.questId(), chapter, null, 0, List.of(requires),
            java.util.stream.IntStream.range(0, t.scenes().size()).mapToObj(i -> o(t.objective(i), 1)).toList()));
        return t.questId();
    }

    /** Experience for an optional quest. */
    static int xp(Quest q) {
        return ERRAND_XP.getOrDefault(q.id(), q.chapter() == TALES ? 800 : 300);
    }

    private static void path(Sorcerer s, List<Objective> trial, List<Objective> mastery) {
        add(new Quest(s.key() + "_1", 2, s, 1, List.of(AWAKENING), trial));
        add(new Quest(s.key() + "_2", 2, s, 2, List.of(s.key() + "_1"), mastery));
    }

    private static void add(Quest q) {
        ALL.put(q.id(), q);
    }

    public static @Nullable Quest get(String id) {
        return ALL.get(id);
    }

    public static Collection<Quest> all() {
        return Collections.unmodifiableCollection(ALL.values());
    }

    public static List<Quest> of(Sorcerer s) {
        List<Quest> out = new ArrayList<>();
        for (Quest q : ALL.values()) {
            if (q.power() == s) {
                out.add(q);
            }
        }
        return out;
    }
}
