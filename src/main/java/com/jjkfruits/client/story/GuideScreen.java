package com.jjkfruits.client.story;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.client.JJKClient;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.JJKConfig;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.StartPath;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.network.OpenGuidePayload;
import com.jjkfruits.quest.Parties;
import com.jjkfruits.quest.Quest;
import com.jjkfruits.quest.QuestData;
import com.jjkfruits.quest.QuestEngine;
import com.jjkfruits.quest.Quests;
import com.jjkfruits.relic.RelicItem;
import com.jjkfruits.story.Tale;
import com.jjkfruits.world.Site;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * The sorcerer's guide book. Every tab is written as one long column which {@link Flow} breaks into pages, so it fits
 * any window: two pages side by side, or one when the window is narrow. Quest progress is read live from the synced
 * {@link QuestData}; anything that changes the layout (a quest starts, a power is won) rebuilds the pages.
 */
public final class GuideScreen extends Screen {
    private enum Tab {
        STORY(0), TALES(8), TRAVEL(7), POWERS(1), CURSES(2), DUO(3), CONTROLS(4);

        final int icon;

        Tab(int icon) {
            this.icon = icon;
        }

        Component label() {
            return Component.translatable("guide.jjkfruits.tab." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    private static final List<String> CURSES = List.of("mumbler", "stairling", "toothsack", "moldling", "lampwick", "drownling", "clockwretch",
        "doorman", "crowdcrush", "graveveil", "suzugama", "nui");
    private static final long FLIP_MILLIS = 260;
    private static final long TOAST_MILLIS = 4500;
    /** Only messages this soon after a button press are shown on the book. */
    private static final long LISTEN_MILLIS = 2500;

    // ---- remembered while the game runs, so the book opens where it was closed
    private static Tab tab = Tab.STORY;
    private static @Nullable Sorcerer open;

    private Map<String, String> holders;
    private List<String> party;

    // ---- layout
    private int bookX;
    private int bookY;
    private int bookW;
    private int bookH;
    private int pageW;
    private int pageH;
    private boolean twoPages;
    private List<Page> pages = List.of();
    private int spread;
    private String layoutKey = "";
    private boolean rebuild;

    // ---- animation and messages
    private long flipAt = Long.MIN_VALUE / 2;
    private boolean flipForward;
    private long askedAt = Long.MIN_VALUE / 2;
    private @Nullable Component toast;
    private long toastAt = Long.MIN_VALUE / 2;

    public GuideScreen(OpenGuidePayload data) {
        super(Component.translatable("item.jjkfruits.guide_book"));
        this.holders = data.holders();
        this.party = data.party();
    }

    /** New names from the server while the book is open. */
    void update(OpenGuidePayload data) {
        this.holders = data.holders();
        this.party = data.party();
        this.rebuild = true;
    }

    /** A message arrived: if it answers a button of the book, show it here too. */
    void serverMessage(Component message) {
        if (Util.getMillis() - this.askedAt < LISTEN_MILLIS) {
            this.toast = message;
            this.toastAt = Util.getMillis();
        }
    }

    private void ask(String action, String arg) {
        this.askedAt = Util.getMillis();
        StoryClient.send(action, arg);
    }

    // ------------------------------------------------------------------ pages

    @FunctionalInterface
    private interface Ink {
        void draw(GuiGraphicsExtractor g, int x, int y);
    }

    private record Mark(int y, Ink ink) {
    }

    private static final class Page {
        final List<Mark> marks = new ArrayList<>();
        final List<AbstractWidget> widgets = new ArrayList<>();
    }

    /** Writes one column of content and starts a new page whenever the current one is full. */
    private final class Flow {
        final List<Page> pages = new ArrayList<>(List.of(new Page()));
        final int w = GuideScreen.this.pageW;
        final int h = GuideScreen.this.pageH;
        int y;

        void newPage() {
            if (this.y > 0) {
                this.pages.add(new Page());
                this.y = 0;
            }
        }

        /** Makes sure this much height is left on the page. */
        void need(int height) {
            if (this.y > 0 && this.y + height > this.h) {
                newPage();
            }
        }

        void add(int height, Ink ink) {
            need(height);
            this.pages.getLast().marks.add(new Mark(this.y, ink));
            this.y += height;
        }

        void gap(int height) {
            if (this.y > 0) {
                this.y += height;
            }
        }

        void text(Component text, int color) {
            text(text, color, 0);
        }

        void text(Component text, int color, int indent) {
            for (FormattedCharSequence line : GuideScreen.this.font.split(text, this.w - indent)) {
                add(10, (g, x, y) -> g.text(GuideScreen.this.font, line, x + indent, y, color, false));
            }
        }

        void centred(Component text, int color) {
            for (FormattedCharSequence line : GuideScreen.this.font.split(text, this.w)) {
                add(10, (g, x, y) -> g.text(GuideScreen.this.font, line, x + (this.w - GuideScreen.this.font.width(line)) / 2, y, color, false));
            }
        }

        /** Page title with the brush divider under it. */
        void title(Component text, int color) {
            need(56);
            float scale = Math.min(1.5F, (float) this.w / Math.max(1, GuideScreen.this.font.width(text)));
            add(15, (g, x, y) -> StoryArt.text(g, GuideScreen.this.font, text, x + this.w / 2.0F, y, scale, true, color, false));
            divider();
        }

        void divider() {
            int dw = Math.min(this.w, 160);
            add(12, (g, x, y) -> g.blit(RenderPipelines.GUI_TEXTURED, StoryArt.DIVIDER, x + (this.w - dw) / 2, y, 0.0F, 0.0F, dw, 8, 128, 8, 128, 8));
        }

        /** Section heading; stays with the first lines below it. */
        void heading(Component text, int color) {
            gap(4);
            need(34);
            add(11, (g, x, y) -> {
                g.text(GuideScreen.this.font, text, x, y, color, false);
                g.fill(x, y + 9, x + this.w, y + 10, 0x406B4A2C);
            });
            gap(2);
        }

        void withIcon(int icon, Component text, int color) {
            need(14);
            this.pages.getLast().marks.add(new Mark(this.y, (g, x, y) -> StoryArt.icon(g, icon, x - 2, y - 4, -1)));
            text(text, color, 16);
        }

        /** Buttons side by side, wrapping when they don't fit. */
        void buttons(StoryButton... buttons) {
            gap(2);
            need(18);
            int x = 0;
            for (StoryButton b : buttons) {
                b.setWidth(Math.min(b.getWidth(), this.w));
                if (x > 0 && x + b.getWidth() > this.w) {
                    this.y += 18;
                    need(18);
                    x = 0;
                }
                place(b, x);
                x += b.getWidth() + 5;
            }
            this.y += 20;
        }

        /** Puts a widget at the current height; the page number decides on which side of the book it lies. */
        void place(AbstractWidget widget, int x) {
            int page = this.pages.size() - 1;
            widget.setPosition(pageLeft(page) + x, pageTop() + this.y);
            this.pages.getLast().widgets.add(widget);
        }
    }

    private int pageLeft(int page) {
        int left = this.bookX + 7 + 11;
        return this.twoPages && page % 2 == 1 ? left + this.pageW + 22 : left;
    }

    private int pageTop() {
        return this.bookY + 7 + 10;
    }

    private int spreads() {
        return this.twoPages ? (this.pages.size() + 1) / 2 : this.pages.size();
    }

    // ------------------------------------------------------------------ building

    private @Nullable LocalPlayer player() {
        return this.minecraft.player;
    }

    private static boolean isHuman(CursedData data) {
        return data.path() == StartPath.HUMAN;
    }

    /** Everything the layout depends on; progress numbers are not part of it. */
    private String computeKey(LocalPlayer player) {
        CursedData data = CursedData.get(player);
        QuestData quests = QuestData.get(player);
        StringBuilder sb = new StringBuilder(data.path().name());
        for (Sorcerer s : data.owned()) {
            sb.append('|').append(s.name()).append(data.tier(s));
        }
        return sb.append('/').append(new TreeSet<>(quests.active.keySet())).append(new TreeSet<>(quests.done))
            .append(RelicItem.pending(data)).toString();
    }

    @Override
    protected void init() {
        LocalPlayer player = player();
        if (player == null) {
            return;
        }
        CursedData data = CursedData.get(player);
        boolean human = isHuman(data);
        this.layoutKey = computeKey(player);

        int tabs = human ? 0 : 17;
        this.bookW = Math.min(this.width - 12, human ? 240 : 452);
        this.bookH = Math.min(this.height - tabs - 12, human ? 190 : 270);
        this.bookX = (this.width - this.bookW) / 2;
        this.bookY = tabs + (this.height - tabs - this.bookH) / 2;
        this.twoPages = !human && this.bookW >= 340;
        this.pageW = this.twoPages ? (this.bookW - 14 - 44) / 2 : this.bookW - 14 - 22;
        this.pageH = this.bookH - 14 - 10 - 18;

        Flow f = new Flow();
        if (human) {
            writeHuman(f);
        } else {
            switch (tab) {
                case STORY -> writeStory(f, QuestData.get(player));
                case TALES -> writeTales(f, CursedData.get(player), QuestData.get(player));
                case TRAVEL -> writeTravel(f, QuestData.get(player));
                case POWERS -> {
                    if (open == null) {
                        writePowers(f, data, QuestData.get(player));
                    } else {
                        writePower(f, open, data, QuestData.get(player));
                    }
                }
                case CURSES -> writeCurses(f);
                case DUO -> writeDuo(f);
                case CONTROLS -> writeControls(f);
            }
        }
        this.pages = f.pages;
        this.spread = Mth.clamp(this.spread, 0, spreads() - 1);

        if (!human) {
            addTabs();
        }
        int first = this.twoPages ? this.spread * 2 : this.spread;
        for (int p = first; p < Math.min(this.pages.size(), first + (this.twoPages ? 2 : 1)); p++) {
            this.pages.get(p).widgets.forEach(this::addRenderableWidget);
        }
        int arrowY = this.bookY + this.bookH - 7 - 15;
        if (this.spread > 0) {
            addRenderableWidget(new StoryButton("previous", this.bookX + 7 + 8, arrowY, 22, 12, Component.literal("<"), StoryButton.Look.PAPER, () -> turn(-1)))
                .setTooltip(Tooltip.create(Component.translatable("guide.jjkfruits.previous")));
        }
        if (this.spread < spreads() - 1) {
            addRenderableWidget(new StoryButton("next", this.bookX + this.bookW - 7 - 8 - 22, arrowY, 22, 12, Component.literal(">"), StoryButton.Look.PAPER, () -> turn(1)))
                .setTooltip(Tooltip.create(Component.translatable("guide.jjkfruits.next")));
        }
    }

    private void addTabs() {
        Tab[] all = Tab.values();
        int names = Arrays.stream(all).mapToInt(t -> this.font.width(t.label())).sum() + (all.length - 1) * 2;
        int room = this.bookW - 28;
        int pad = names + all.length * GuideTab.WITH_ICON <= room ? GuideTab.WITH_ICON : 10; // the texts call tabs by name: icons go first
        boolean labels = names + all.length * pad <= room;
        int x = this.bookX + 14;
        for (Tab t : all) {
            int w = labels ? this.font.width(t.label()) + pad : 30;
            GuideTab button = new GuideTab(x, this.bookY - 17, w, 19, t.icon, t.label(), labels, t == tab, () -> show(t, null));
            if (!labels) {
                button.setTooltip(Tooltip.create(t.label()));
            }
            addRenderableWidget(button);
            x += w + 2;
        }
    }

    /** Go to the start of a tab, or to the page of one power. */
    private void show(Tab next, @Nullable Sorcerer power) {
        boolean forward = next.ordinal() > tab.ordinal() || next == tab && power != null;
        tab = next;
        open = power;
        this.spread = 0;
        flip(forward);
        if (next == Tab.POWERS || next == Tab.DUO) {
            StoryClient.refreshGuide();
        }
    }

    private void turn(int by) {
        int next = Mth.clamp(this.spread + by, 0, Math.max(0, spreads() - 1));
        if (next != this.spread) {
            this.spread = next;
            flip(by > 0);
        }
    }

    private void flip(boolean forward) {
        this.flipForward = forward;
        this.flipAt = Util.getMillis();
        this.rebuild = true;
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.8F));
    }

    /** Rebuilds the widgets and puts the keyboard focus back on the same button. */
    private void rebuildPages() {
        this.rebuild = false;
        String focus = keyOf(getFocused());
        rebuildWidgets();
        if (focus != null) {
            for (GuiEventListener child : children()) {
                if (focus.equals(keyOf(child))) {
                    setFocused(child);
                    break;
                }
            }
        }
    }

    private static @Nullable String keyOf(@Nullable GuiEventListener widget) {
        return switch (widget) {
            case StoryButton b -> b.key;
            case GuideTab t -> "tab" + t.icon;
            case PowerCard c -> "power" + c.power.key();
            case null, default -> null;
        };
    }

    // ------------------------------------------------------------------ contents

    private static Component tr(String key, Object... args) {
        return Component.translatable("guide.jjkfruits." + key, args);
    }

    private static Component powerName(Sorcerer s) {
        return Component.translatable("ring.jjkfruits.name." + s.key());
    }

    private StoryButton button(String key, Component label, Runnable action) {
        return new StoryButton(key, 0, 0, StoryButton.widthFor(this.font, label), 16, label, StoryButton.Look.PAPER, action);
    }

    private void writeHuman(Flow f) {
        f.title(tr("human.title"), StoryArt.INK);
        f.text(tr("human.text"), StoryArt.INK);
        f.gap(6);
        f.text(tr("human.warning"), StoryArt.FADED);
        f.gap(6);
        StoryButton enrol = button("enrol", tr("human.enrol"), () -> ask("enrol", "")).asking(tr("human.enrol_sure"));
        enrol.setWidth(Math.max(enrol.getWidth(), StoryButton.widthFor(this.font, tr("human.enrol_sure"))));
        f.buttons(enrol);
    }

    /** The quest's objectives with live numbers and bars. */
    private void objectives(Flow f, Quest q, boolean active, boolean done) {
        for (int i = 0; i < q.objectives().size(); i++) {
            Quest.Objective o = q.objectives().get(i);
            int index = i;
            int numbers = this.font.width(o.count() + "/" + o.count()) + 4;
            List<FormattedCharSequence> lines = this.font.split(o.text(), f.w - numbers - 8);
            int height = lines.size() * 10 + (active ? 6 : 1);
            f.add(height, (g, x, y) -> {
                LocalPlayer player = player();
                int have = done ? o.count() : active && player != null ? Math.min(o.count(), QuestData.get(player).progress(q, index)) : 0;
                boolean full = have >= o.count();
                int ink = full ? 0xFF3F6B38 : active ? StoryArt.INK : StoryArt.FADED;
                g.fill(x + 1, y + 3, x + 4, y + 6, ink);
                for (int l = 0; l < lines.size(); l++) {
                    g.text(this.font, lines.get(l), x + 8, y + l * 10, ink, false);
                }
                String count = active || done ? have + "/" + o.count() : String.valueOf(o.count());
                g.text(this.font, count, x + f.w - this.font.width(count), y, ink, false);
                if (active) {
                    int by = y + lines.size() * 10;
                    g.fill(x + 8, by, x + f.w, by + 3, 0x506B4A2C);
                    int fill = Math.round((f.w - 8) * (float) have / Math.max(1, o.count()));
                    g.fill(x + 8, by, x + 8 + fill, by + 3, full ? 0xFF5B9150 : q.power() == null ? 0xFFB8772A : StoryArt.onPaper(q.power().color));
                }
            });
        }
    }

    private StoryButton travel(String where) {
        return button("travel_" + where, tr("travel." + where), () -> {
            ask("travel", where);
            onClose();
        });
    }

    private void writeStory(Flow f, QuestData quests) {
        f.title(tr("tab.story"), StoryArt.INK);
        List<Quest> story = Quests.all().stream().filter(Quest::isStory).toList();
        List<Quest> now = story.stream().filter(q -> quests.active.containsKey(q.id())).toList();
        if (now.isEmpty()) {
            f.text(quests.done.contains(Quests.CROWN) ? Component.translatable("ending.jjkfruits.crown.after")
                : quests.done.contains("finale_dawn") ? Component.translatable("ending.jjkfruits.dawn.after")
                : tr(quests.done.contains(Quests.AWAKENING) ? "story.finished" : "story.waiting"), StoryArt.INK);
        }
        for (Quest q : now) {
            f.heading(tr("story.now", q.title()), StoryArt.RED);
            f.text(q.text(), StoryArt.INK);
            f.gap(4);
            objectives(f, q, true, false);
        }
        List<Quest> paths = Quests.all().stream().filter(q -> q.power() != null && quests.active.containsKey(q.id())).toList();
        if (!paths.isEmpty()) {
            f.gap(4);
            f.heading(tr("story.paths"), StoryArt.INK);
            for (Quest q : paths) {
                f.need(40);
                f.text(q.title(), StoryArt.onPaper(q.power().color));
                objectives(f, q, true, false);
                f.buttons(button("open_" + q.id(), tr("story.open_page"), () -> show(Tab.POWERS, q.power())));
            }
        }
        f.newPage();
        f.title(tr("basics"), StoryArt.INK);
        for (String word : List.of("curse", "energy", "sorcerer", "grade", "technique", "domain", "earn")) {
            f.need(36);
            f.text(tr("basics." + word), StoryArt.RED);
            f.text(tr("basics." + word + ".text"), StoryArt.INK);
            f.gap(4);
        }
        f.newPage();
        f.title(tr("story.chapters"), StoryArt.INK);
        int chapter = -1;
        for (Quest q : story) {
            if (q.chapter() != chapter) {
                chapter = q.chapter();
                String key = "guide.jjkfruits.chapter." + chapter;
                f.heading(Language.getInstance().has(key) ? Component.translatable(key) : tr("chapter", chapter), StoryArt.INK);
            }
            if (quests.done.contains(q.id())) {
                f.withIcon(StoryArt.ICON_DONE, q.title(), StoryArt.INK);
                f.text(q.text(), StoryArt.FADED, 16);
            } else if (quests.active.containsKey(q.id())) {
                f.withIcon(Tab.STORY.icon, q.title(), StoryArt.RED);
                f.text(tr("story.running"), StoryArt.FADED, 16);
            } else {
                f.withIcon(StoryArt.ICON_LOCK, tr("story.unwritten"), StoryArt.FADED);
            }
            f.gap(5);
        }
    }

    private StoryButton giveUp(Quest q) {
        StoryButton b = button("abandon_" + q.id(), tr("quest.give_up"), () -> ask("abandon", q.id())).asking(tr("quest.give_up_sure"));
        b.setWidth(Math.max(b.getWidth(), StoryButton.widthFor(this.font, tr("quest.give_up_sure"))));
        return b;
    }

    /** The archive's long story, then hunts and errands. */
    private void writeTales(Flow f, CursedData data, QuestData quests) {
        f.title(tr("tab.tales"), StoryArt.INK);
        f.text(tr("tales.intro"), StoryArt.INK);
        int chapter = 0;
        int number = 0;
        for (Quest q : Quests.all()) {
            if (!q.isOptional()) {
                continue;
            }
            if (q.chapter() != chapter) {
                chapter = q.chapter();
                if (chapter != Quests.TALES) {
                    f.newPage();
                    f.title(tr("tales." + chapter), StoryArt.INK);
                    f.text(tr("tales." + chapter + ".text"), StoryArt.INK);
                }
            }
            boolean story = chapter == Quests.TALES;
            Component title = story ? tr("tales.number", ++number, q.title()) : q.title();
            boolean active = quests.active.containsKey(q.id());
            boolean done = quests.done.contains(q.id());
            f.gap(4);
            if (!active && !quests.unlocked(q)) {
                f.withIcon(StoryArt.ICON_LOCK, story ? tr("story.unwritten") : title, StoryArt.FADED);
                continue;
            }
            f.need(50);
            f.withIcon(done && !active ? StoryArt.ICON_DONE : Tab.TALES.icon, title, active ? StoryArt.RED : StoryArt.INK);
            f.text(q.text(), done && !active ? StoryArt.FADED : StoryArt.INK);
            Tale tale = Tale.of(q.id());
            if (active) {
                f.gap(3);
                objectives(f, q, true, false);
                List<StoryButton> row = new ArrayList<>();
                if (tale != null) {
                    row.add(button("enter_" + q.id(), tr("tales.enter"), () -> {
                        ask("enter", "");
                        onClose();
                    }));
                }
                row.add(giveUp(q));
                f.buttons(row.toArray(StoryButton[]::new));
                continue;
            }
            if (done && tale != null) {
                f.text(Component.literal(tale.after()), StoryArt.INK);
            }
            Component why = whyNot(q, data, quests);
            if (why != null) {
                f.text(why, StoryArt.FADED);
            } else {
                f.buttons(button("start_" + q.id(), tr(done ? "tales.again" : "quest.start"), () -> ask("start", q.id())));
            }
        }
    }

    private void writeTravel(Flow f, QuestData quests) {
        f.title(tr("tab.travel"), StoryArt.INK);
        boolean awake = quests.done.contains(Quests.AWAKENING);
        List<StoryButton> roads = new ArrayList<>();
        for (Site site : Site.values()) {
            if (awake || site == Site.CAMPUS) {
                roads.add(travel(site.name().toLowerCase(Locale.ROOT)));
            }
        }
        if (this.minecraft.level.dimension() == Site.LEVEL) {
            roads.add(travel("home"));
        }
        f.buttons(roads.toArray(StoryButton[]::new));
        if (!awake) {
            f.text(Component.translatable("message.jjkfruits.travel_locked"), StoryArt.FADED);
        }
    }

    /** One line: yours, held by somebody, or free. */
    private Component state(Sorcerer s, CursedData data) {
        if (data.has(s)) {
            return tr("power.yours", Math.min(data.tier(s), Techniques.maxTier(s)), Techniques.maxTier(s));
        }
        String holder = this.holders.get(s.key());
        return holder != null ? tr("power.held", holder) : tr("power.free");
    }

    private void writePowers(Flow f, CursedData data, QuestData quests) {
        f.title(tr("tab.powers"), StoryArt.INK);
        f.text(tr(quests.done.contains(Quests.AWAKENING) ? "powers.open" : "powers.locked"), StoryArt.INK);
        f.gap(3);
        f.text(tr("powers.count", data.owned().size(), JJKConfig.MAX_POWERS.get()), StoryArt.FADED);
        f.gap(5);
        int cols = Math.max(2, f.w / 84);
        int cellW = (f.w - (cols - 1) * 4) / cols;
        int col = 0;
        for (Sorcerer s : Sorcerer.values()) {
            if (!s.isFruit()) {
                continue;
            }
            if (col == 0) {
                f.need(27);
            }
            boolean mine = data.has(s);
            boolean taken = !mine && this.holders.containsKey(s.key());
            boolean walking = Quests.of(s).stream().anyMatch(q -> quests.active.containsKey(q.id()));
            PowerCard card = new PowerCard(cellW, 25, s, Component.translatable("ring.jjkfruits.short." + s.key()), state(s, data), mine, taken, walking,
                () -> show(Tab.POWERS, s));
            card.setTooltip(Tooltip.create(Component.empty().append(powerName(s)).append("\n").append(state(s, data))));
            f.place(card, col * (cellW + 4));
            if (++col == cols) {
                col = 0;
                f.y += 28;
            }
        }
        if (col > 0) {
            f.y += 28;
        }
    }

    /** Why this quest can't be started now, or null. Only for display: the server decides. */
    private @Nullable Component whyNot(Quest q, CursedData data, QuestData quests) {
        if (!quests.unlocked(q)) {
            return tr("quest.needs", q.requires().stream().filter(id -> !quests.done.contains(id)).map(Quests::get)
                .map(r -> r == null ? "?" : r.title().getString()).collect(Collectors.joining(", ")));
        }
        Sorcerer s = q.power();
        if (s == null) {
            boolean errand = q.chapter() == Quests.ERRANDS;
            long same = quests.active.keySet().stream().map(Quests::get).filter(a -> a != null && a.isOptional() && a.chapter() == Quests.ERRANDS == errand).count();
            return same < (errand ? QuestEngine.MAX_ERRANDS : 1) ? null : errand ? tr("tales.errands_full", QuestEngine.MAX_ERRANDS) : tr("tales.one");
        }
        if (data.has(s)) {
            if (data.tier(s) >= Math.max(1, q.tier())) {
                return tr("quest.mastered");
            }
        } else if (q.tier() > 1) {
            return tr("quest.needs_power");
        } else if (JJKConfig.EXCLUSIVE_POWERS.get() && this.holders.containsKey(s.key())) {
            return tr("quest.taken", this.holders.get(s.key()));
        } else if (data.owned().size() >= JJKConfig.MAX_POWERS.get()) {
            return tr("quest.limit", JJKConfig.MAX_POWERS.get());
        }
        long running = quests.active.keySet().stream().map(Quests::get).filter(a -> a != null && a.power() != null).count();
        return running >= QuestEngine.MAX_POWER_QUESTS ? tr("quest.too_many", QuestEngine.MAX_POWER_QUESTS) : null;
    }

    private void writePower(Flow f, Sorcerer s, CursedData data, QuestData quests) {
        int ink = StoryArt.onPaper(s.color);
        f.title(powerName(s), ink);
        f.centred(state(s, data), StoryArt.FADED);
        f.gap(3);
        f.text(tr("legend." + s.key()), StoryArt.INK);
        f.gap(3);
        f.text(tr("power." + s.key()), StoryArt.INK);
        List<StoryButton> top = new ArrayList<>(List.of(button("back", tr("power.back"), () -> show(Tab.POWERS, null))));
        if (s == Sorcerer.SUKUNA && !data.has(s) && RelicItem.pending(data)) {
            top.add(button("mindscape", tr("quest.mindscape"), () -> {
                ask("mindscape", "");
                onClose();
            }));
        }
        f.buttons(top.toArray(StoryButton[]::new));

        for (Quest q : Quests.of(s)) {
            boolean done = quests.done.contains(q.id());
            boolean active = quests.active.containsKey(q.id());
            f.heading(q.title(), ink);
            f.text(q.text(), done ? StoryArt.FADED : StoryArt.INK);
            f.gap(3);
            objectives(f, q, active, done);
            f.gap(2);
            if (done) {
                f.withIcon(StoryArt.ICON_DONE, tr("quest.done"), 0xFF3F6B38);
            } else if (active) {
                List<StoryButton> row = new ArrayList<>();
                if (q.id().equals("hakari_1") || q.id().equals("hakari_2")) {
                    row.add(button("wager", tr("quest.wager"), () -> ask("wager", "")));
                }
                row.add(giveUp(q));
                f.buttons(row.toArray(StoryButton[]::new));
            } else {
                Component why = whyNot(q, data, quests);
                if (why != null) {
                    f.withIcon(StoryArt.ICON_LOCK, why, StoryArt.FADED);
                } else {
                    f.buttons(button("start_" + q.id(), tr("quest.start"), () -> ask("start", q.id())));
                }
            }
            f.gap(4);
        }

        f.heading(tr("power.techniques"), StoryArt.INK);
        for (int tier = 1; tier <= Techniques.maxTier(s); tier++) {
            int level = tier;
            List<Technique> list = Techniques.all().stream().filter(t -> t.owner == s && Techniques.tierOf(t) == level).toList();
            if (list.isEmpty()) {
                continue;
            }
            boolean known = data.tier(s) >= tier;
            f.need(22);
            f.text(tr("power.mastery", tier), known ? ink : StoryArt.FADED);
            for (Technique t : list) {
                f.text(t.name(), known ? StoryArt.INK : StoryArt.FADED, 8);
            }
            f.gap(3);
        }
    }

    private void writeCurses(Flow f) {
        f.title(tr("tab.curses"), StoryArt.INK);
        f.text(tr("curses.intro"), StoryArt.INK);
        f.gap(6);
        for (String id : CURSES) {
            Component text = tr("curse." + id + ".text");
            int iw = Math.min(f.w, 108);
            int ih = iw * 2 / 3;
            // keep picture and text together when they fit on one page
            f.need(Math.min(f.h, 13 + ih + 14 + this.font.split(text, f.w).size() * 10));
            f.heading(tr("curse." + id + ".name"), StoryArt.INK);
            f.add(ih + 2, (g, x, y) -> g.blit(RenderPipelines.GUI_TEXTURED, StoryArt.tex("emblem_" + id), x + (f.w - iw) / 2, y, 0.0F, 0.0F, iw, ih, 192, 128, 192, 128));
            f.centred(tr("curse." + id + ".grade"), StoryArt.RED);
            f.gap(2);
            f.text(text, StoryArt.INK);
            f.gap(8);
        }
    }

    private void writeDuo(Flow f) {
        f.title(tr("tab.duo"), StoryArt.INK);
        f.text(tr("duo.text", Parties.MAX_SIZE, (int) Parties.SHARE_RANGE), StoryArt.INK);
        f.heading(tr("duo.members"), StoryArt.INK);
        if (this.party.size() < 2) {
            f.text(tr("duo.alone"), StoryArt.FADED);
        } else {
            for (String name : this.party) {
                f.text(Component.literal("- " + name), StoryArt.INK, 4);
            }
        }
        f.gap(4);
        f.heading(tr("duo.how"), StoryArt.INK);
        for (String c : List.of("invite", "accept", "leave")) {
            f.need(20);
            f.text(tr("duo." + c + ".command"), StoryArt.RED);
            f.text(tr("duo." + c), StoryArt.INK, 8);
            f.gap(3);
        }
    }

    private void writeControls(Flow f) {
        f.title(tr("tab.controls"), StoryArt.INK);
        for (KeyMapping key : this.minecraft.options.keyMappings) {
            if (!key.getCategory().equals(JJKClient.CATEGORY)) {
                continue;
            }
            Component bound = key.getTranslatedKeyMessage();
            int kw = this.font.width(bound) + 8;
            List<FormattedCharSequence> lines = this.font.split(Component.translatable(key.getName()), Math.max(40, f.w - kw - 6));
            f.add(Math.max(15, lines.size() * 10 + 5), (g, x, y) -> {
                for (int i = 0; i < lines.size(); i++) {
                    g.text(this.font, lines.get(i), x, y + 2 + i * 10, StoryArt.INK, false);
                }
                int kx = x + f.w - kw;
                g.fill(kx, y, kx + kw, y + 13, 0xFF6B4A2C);
                g.fill(kx + 1, y + 1, kx + kw - 1, y + 11, 0xFFF8EFD6);
                g.text(this.font, bound, kx + 4, y + 2, StoryArt.INK, false);
            });
        }
        f.gap(3);
        f.heading(tr("controls.tips"), StoryArt.INK);
        f.text(tr("controls.ring", JJKClient.USE.getTranslatedKeyMessage()), StoryArt.INK);
        f.gap(3);
        f.text(tr("controls.sneak"), StoryArt.INK);
        f.gap(3);
        f.text(tr("controls.change"), StoryArt.INK);
        f.gap(3);
        f.text(tr("controls.book"), StoryArt.FADED);
    }

    // ------------------------------------------------------------------ behaviour

    @Override
    public void tick() {
        LocalPlayer player = player();
        if (player == null) {
            return;
        }
        if (!player.isAlive()) {
            onClose();
            return;
        }
        if (!computeKey(player).equals(this.layoutKey)) {
            this.rebuild = true;
            StoryClient.refreshGuide();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY != 0) {
            turn(scrollY > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (StoryClient.GUIDE.matches(event)) {
            onClose();
            return true;
        }
        switch (event.key()) {
            case InputKeys.LEFT, InputKeys.PAGE_UP -> {
                turn(-1);
                return true;
            }
            case InputKeys.RIGHT, InputKeys.PAGE_DOWN -> {
                turn(1);
                return true;
            }
            case InputKeys.BACKSPACE -> {
                if (tab == Tab.POWERS && open != null) {
                    show(Tab.POWERS, null);
                }
                return true;
            }
            default -> {
            }
        }
        int digit = event.getDigit();
        LocalPlayer player = player();
        if (digit >= 1 && digit <= Tab.values().length && player != null && !isHuman(CursedData.get(player))) {
            show(Tab.values()[digit - 1], null);
            return true;
        }
        return super.keyPressed(event);
    }

    /** GLFW key codes as constants a switch can use. */
    private static final class InputKeys {
        static final int BACKSPACE = org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE;
        static final int LEFT = org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT;
        static final int RIGHT = org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT;
        static final int PAGE_UP = org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP;
        static final int PAGE_DOWN = org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        if (this.rebuild) {
            rebuildPages();
        }
        g.fillGradient(0, 0, this.width, this.height, 0x90080610, 0xC0080610);
        int x = this.bookX;
        int y = this.bookY;
        int w = this.bookW;
        int h = this.bookH;
        g.fill(x + 3, y + 4, x + w + 3, y + h + 4, 0x60000000);
        StoryArt.nineSlice(g, StoryArt.COVER, x, y, w, h);
        // the edges of the pages below
        for (int i = 0; i < 3; i++) {
            int c = i % 2 == 0 ? 0xFFCDBB92 : 0xFFA99365;
            g.fill(x + 4 + i, y + 6, x + w - 4 - i, y + h - 4 - i, c);
        }
        int ph = h - 14;
        if (this.twoPages) {
            int pw = (w - 14) / 2;
            int mid = x + 7 + pw;
            sheet(g, x + 7, y + 7, pw, ph);
            sheet(g, mid, y + 7, w - 14 - pw, ph);
            // the fold
            for (int i = 0; i < 12; i++) {
                int shade = StoryArt.alpha(0x3A2410, 0.30F * (1.0F - i / 12.0F) * (1.0F - i / 12.0F));
                g.fill(mid - i - 1, y + 7, mid - i, y + 7 + ph, shade);
                g.fill(mid + i, y + 7, mid + i + 1, y + 7 + ph, shade);
            }
        } else {
            sheet(g, x + 7, y + 7, w - 14, ph);
        }
    }

    private static void sheet(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        StoryArt.paper(g, x, y, w, h);
        StoryArt.nineSlice(g, StoryArt.PAGE_EDGE, x, y, w, h);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        int per = this.twoPages ? 2 : 1;
        int first = this.spread * per;
        for (int p = first; p < Math.min(this.pages.size(), first + per); p++) {
            int x = pageLeft(p);
            for (Mark m : this.pages.get(p).marks) {
                m.ink().draw(g, x, pageTop() + m.y());
            }
        }
        if (this.pages.size() > 1) {
            int y = this.bookY + this.bookH - 7 - 13;
            for (int p = first; p < Math.min(this.pages.size(), first + per); p++) {
                String number = p + 1 + " / " + this.pages.size();
                g.text(this.font, number, pageLeft(p) + (this.pageW - this.font.width(number)) / 2, y, StoryArt.FADED, false);
            }
        }
        super.extractRenderState(g, mouseX, mouseY, partial);
        drawFlip(g);
        drawToast(g);
    }

    /** A blank sheet sweeps over the book from one side to the other. */
    private void drawFlip(GuiGraphicsExtractor g) {
        float t = (Util.getMillis() - this.flipAt) / (float) FLIP_MILLIS;
        if (t < 0.0F || t >= 1.0F) {
            return;
        }
        t = StoryArt.smooth(t);
        int x0 = this.bookX + 7;
        int full = this.bookW - 14;
        int mid = this.twoPages ? x0 + full / 2 : x0;
        int reach = this.twoPages ? full / 2 : full;
        // side: 1 = the sheet still lies right of the fold, -1 = left of it
        float turn = this.flipForward ? 1.0F - 2.0F * t : 2.0F * t - 1.0F;
        int w = Math.round(reach * Math.abs(turn));
        if (!this.twoPages) {
            w = Math.round(full * (this.flipForward ? 1.0F - t : t));
            turn = 1.0F;
        }
        if (w < 1) {
            return;
        }
        int x = turn >= 0 ? mid : mid - w;
        int y = this.bookY + 7;
        int h = this.bookH - 14;
        // let the new page show through at the end of the turn
        float a = Math.min(1.0F, (1.0F - t) * 3.0F);
        g.nextStratum();
        g.blit(RenderPipelines.GUI_TEXTURED, StoryArt.PAPER, x, y, 0.0F, 0.0F, w, h, 256, 256, StoryArt.alpha(0xFFFFFF, a));
        g.fill(x, y, x + w, y + h, StoryArt.alpha(0x3A2410, a * 0.22F * (1.0F - Math.abs(turn))));
        int edge = turn >= 0 ? x + w : x;
        for (int i = 0; i < 8; i++) {
            int c = StoryArt.alpha(0x2A1808, a * 0.28F * (1.0F - i / 8.0F));
            int ex = turn >= 0 ? edge + i : edge - i - 1;
            if (ex >= x0 && ex < x0 + full) {
                g.fill(ex, y, ex + 1, y + h, c);
            }
        }
    }

    private void drawToast(GuiGraphicsExtractor g) {
        float age = Util.getMillis() - this.toastAt;
        if (this.toast == null || age > TOAST_MILLIS) {
            return;
        }
        float a = Math.min(1.0F, Math.min(age / 150.0F, (TOAST_MILLIS - age) / 500.0F));
        if (a < 0.05F) {
            return;
        }
        List<FormattedCharSequence> lines = this.font.split(this.toast, Math.min(this.bookW - 40, 280));
        int w = lines.stream().mapToInt(this.font::width).max().orElse(0) + 16;
        int h = lines.size() * 10 + 8;
        int x = (this.width - w) / 2;
        int y = this.bookY + this.bookH - h - 24;
        g.nextStratum();
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, StoryArt.alpha(0xC79A52, a));
        g.fill(x, y, x + w, y + h, StoryArt.alpha(0x1A2038, a));
        for (int i = 0; i < lines.size(); i++) {
            g.centeredText(this.font, lines.get(i), this.width / 2, y + 5 + i * 10, StoryArt.alpha(0xFFFFFF, a));
        }
    }
}
