package com.jjkfruits.story;

import static com.jjkfruits.story.Dialogue.line;

import java.util.Locale;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.quest.Quest;
import com.jjkfruits.quest.QuestData;
import com.jjkfruits.quest.QuestEngine;
import com.jjkfruits.quest.Quests;
import com.jjkfruits.relic.RelicItem;
import com.jjkfruits.start.StoryContent;
import com.jjkfruits.story.Dialogue.Reply;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Every conversation. A person starts with the line "&lt;person&gt;_&lt;current story quest&gt;", or "&lt;person&gt;_idle" when there
 * is none. Text: talk.jjkfruits.&lt;line&gt; and reply.jjkfruits.&lt;reply&gt;.
 */
final class Talks {
    /** Decisions that change something later. */
    static final String TOLD = "told_voice";
    private static final String DAWN = "choice_dawn";
    private static final String KING = "choice_crown";
    /** Relics that must be in you before the throne is on offer. */
    private static final int KING_NEEDS = 5;
    private static final int XP_PER_RELIC = 40;

    private static final Reply[] SETSU_TOPICS = {go("ask_curses", "setsu_curses"), go("ask_powers_again", "setsu_powers"), bye()};
    private static final Reply[] DAIGO_TOPICS = {go("ask_fight", "daigo_fight"), go("ask_grades", "daigo_grades"), bye()};
    private static final Reply[] MIO_TOPICS = {
        go("ask_gojo", "mio_gojo"), go("ask_sukuna", "mio_sukuna"), go("ask_others", "mio_others"), go("ask_domain", "mio_domain"), bye()
    };
    private static final Reply[] ITSUKI_TOPICS = {go("ask_earn", "itsuki_earn"), go("ask_ink", "itsuki_ink"), bye()};

    private Talks() {
    }

    static void init() {
        // The first visit: together they explain the whole world to somebody who has never heard of it.
        line("setsu_meet", go("ask_curses", "setsu_curses"));
        line("setsu_curses", go("ask_energy", "setsu_energy"), bye());
        line("setsu_energy", go("ask_powers", "setsu_powers"), bye());
        line("setsu_powers", bye());
        line("daigo_meet", DAIGO_TOPICS);
        line("daigo_fight", go("ask_grades", "daigo_grades"), bye());
        line("daigo_grades", go("ask_fight", "daigo_fight"), bye());
        line("mio_meet", MIO_TOPICS);
        line("mio_gojo", go("ask_sukuna", "mio_sukuna"), go("ask_others", "mio_others"), go("ask_domain", "mio_domain"), bye());
        line("mio_sukuna", go("ask_gojo", "mio_gojo"), go("ask_others", "mio_others"), go("ask_domain", "mio_domain"), bye());
        line("mio_others", go("ask_gojo", "mio_gojo"), go("ask_sukuna", "mio_sukuna"), go("ask_domain", "mio_domain"), bye());
        line("mio_domain", go("ask_gojo", "mio_gojo"), go("ask_sukuna", "mio_sukuna"), go("ask_others", "mio_others"), bye());
        line("itsuki_meet", ITSUKI_TOPICS);
        line("itsuki_earn", go("ask_ink", "itsuki_ink"), bye());
        line("itsuki_ink", go("ask_earn", "itsuki_earn"), bye());

        // What to do next. Whoever has no line of their own for a quest explains the basics again.
        for (String quest : new String[] {"academy", "first_sight", "first_exorcism", "steady_hands", "awakening", "first_power"}) {
            line("setsu_" + quest, SETSU_TOPICS);
        }
        for (String quest : new String[] {"first_sight", "first_exorcism", "awakening"}) {
            line("daigo_" + quest, DAIGO_TOPICS);
        }
        line("itsuki_first_power", ITSUKI_TOPICS);
        line("setsu_idle", SETSU_TOPICS);
        line("daigo_idle", DAIGO_TOPICS);
        line("mio_idle", MIO_TOPICS);
        line("itsuki_idle", ITSUKI_TOPICS);

        // Grading
        line("daigo_grading", go("exam_what", "daigo_exam"), start("exam_start"), bye());
        line("daigo_exam", start("exam_start"), bye());
        line("mio_grading", bye());

        // Shibuya
        line("setsu_nightfall", go("nightfall_curtain", "setsu_curtain"), bye());
        line("setsu_curtain", bye());
        line("daigo_nightfall", bye());
        line("mio_nightfall", bye());

        // The Seamstress. Telling Itsuki about the voice earns a ward; keeping quiet keeps her bargain open.
        line("itsuki_seamstress", go("seam_dead", "itsuki_seam"), bye());
        line("itsuki_seam",
            new Reply("seam_tell", "itsuki_told").when(p -> !asked(p)).then(p -> {
                QuestEngine.remember(p, TOLD);
                QuestEngine.progressSolo(p, "ask_itsuki", 1);
            }),
            new Reply("seam_quiet", "itsuki_quiet").when(p -> !asked(p)).then(p -> QuestEngine.progressSolo(p, "ask_itsuki", 1)),
            new Reply("seam_where", "itsuki_hall").when(Talks::asked));
        line("itsuki_told", go("seam_where", "itsuki_hall"));
        line("itsuki_quiet", go("seam_where", "itsuki_hall"));
        line("itsuki_hall", bye());
        line("setsu_seamstress", bye());
        line("mio_seamstress", bye());
        line("nui_meet", go("nui_who", "nui_who"), go("nui_why", "nui_why"));
        line("nui_who", go("nui_why", "nui_why"));
        line("nui_why",
            new Reply("nui_bargain", "nui_sewn").when(p -> Missions.nuiWaits() && !QuestData.get(p).done.contains(TOLD)).then(p -> Missions.answerNui(p, true)),
            new Reply("nui_fight", null).then(p -> Missions.answerNui(p, false)));
        line("nui_sewn", bye());

        // The King's relics
        line("setsu_kings_relics",
            new Reply("relics_burn", "setsu_burned").when(p -> burnable(p) > 0).then(Talks::burn),
            go("relics_eat", "setsu_eat"),
            go("relics_decide", "setsu_decide").when(Talks::mayDecide), bye());
        line("setsu_burned", go("relics_decide", "setsu_decide").when(Talks::mayDecide), bye());
        line("setsu_eat", go("relics_decide", "setsu_decide").when(Talks::mayDecide), bye());
        line("setsu_decide",
            new Reply("decide_dawn", "setsu_dawn").when(Talks::mayDecide).then(p -> decide(p, DAWN)),
            new Reply("decide_crown", "setsu_crown").when(p -> mayDecide(p) && (CursedData.get(p).has(Sorcerer.SUKUNA) || RelicItem.eaten(CursedData.get(p)) >= KING_NEEDS)).then(p -> decide(p, KING)),
            bye());
        line("setsu_dawn", bye());
        line("setsu_crown", bye());
        line("daigo_kings_relics", bye());
        line("itsuki_kings_relics", bye());
        line("mio_kings_relics", bye());

        // Finale
        for (String who : new String[] {"setsu", "daigo", "mio", "itsuki"}) {
            for (String when : new String[] {"finale_dawn", "finale_crown", "finale_dawn_done", "finale_crown_done"}) {
                line(who + "_" + when, bye());
            }
        }
    }

    private static Reply bye() {
        return new Reply("bye", null);
    }

    private static Reply go(String reply, String next) {
        return new Reply(reply, next);
    }

    private static Reply start(String reply) {
        return new Reply(reply, null).then(Missions::startExam);
    }

    /** What this person says first. Meeting somebody counts for the first visit to the academy. */
    static String first(ServerPlayer player, Person who) {
        String name = who.name().toLowerCase(Locale.ROOT);
        QuestData data = QuestData.get(player);
        Quest academy = Quests.get("academy");
        for (int i = 0; data.active.containsKey("academy") && i < academy.objectives().size(); i++) {
            if (academy.objectives().get(i).key().equals("meet_" + name) && data.progress(academy, i) == 0) {
                QuestEngine.progressSolo(player, "meet_" + name, 1);
                return name + "_meet";
            }
        }
        String line = name + "_" + now(data);
        return Dialogue.lines().containsKey(line) ? line : name + "_idle";
    }

    /** The story quest a player is on; the ending when there is none left. */
    static String now(QuestData data) {
        String now = "";
        for (Quest q : Quests.all()) {
            if (q.isStory() && data.active.containsKey(q.id())) {
                now = q.id();
            }
        }
        if (now.isEmpty()) {
            now = data.done.contains(Quests.CROWN) ? "finale_crown_done" : data.done.contains("finale_dawn") ? "finale_dawn_done"
                : data.done.contains(Quests.RELICS) ? Quests.RELICS : ""; // finished by command, not decided yet
        }
        return now;
    }

    private static boolean asked(ServerPlayer p) {
        QuestData data = QuestData.get(p);
        return data.done.contains("seamstress") || data.progress(Quests.get("seamstress"), 0) > 0;
    }

    private static int missing(ServerPlayer p) {
        QuestData data = QuestData.get(p);
        Quest q = Quests.get(Quests.RELICS);
        return data.active.containsKey(q.id()) ? q.objectives().getFirst().count() - data.progress(q, 0) : 0;
    }

    private static int burnable(ServerPlayer p) {
        return Math.min(missing(p), p.getInventory().countItem(StoryContent.KINGS_RELIC.get()));
    }

    private static void burn(ServerPlayer p) {
        int n = p.getInventory().clearOrCountMatchingItems(i -> i.is(StoryContent.KINGS_RELIC.get()), burnable(p), p.inventoryMenu.getCraftSlots());
        p.level().playSound(null, p.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 0.5F);
        p.giveExperiencePoints(n * XP_PER_RELIC);
        QuestEngine.progressSolo(p, "relic_fate", n);
    }

    private static boolean mayDecide(ServerPlayer p) {
        QuestData data = QuestData.get(p);
        return (data.active.containsKey(Quests.RELICS) && missing(p) <= 0 || data.done.contains(Quests.RELICS))
            && !data.done.contains(DAWN) && !data.done.contains(KING);
    }

    private static void decide(ServerPlayer p, String choice) {
        QuestEngine.remember(p, choice);
        QuestEngine.progressSolo(p, "decide", 1);
    }
}
