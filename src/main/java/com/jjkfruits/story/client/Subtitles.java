package com.jjkfruits.story.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

import com.jjkfruits.client.story.GuideScreen;
import com.jjkfruits.client.story.StartScreen;
import com.jjkfruits.story.SpeechPayload;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** Lines spoken in the world: up to three stacked above the hotbar. They wait while a story screen is open. */
final class Subtitles {
    private static final int SHOWN = 3;
    private static final int WAITING = 12;
    private static final int LETTERS_PER_TICK = 3;
    private static final int FADE = 10;

    private static final class Line {
        final SpeechPayload said;
        final int letters;
        int age;
        int life;

        Line(SpeechPayload said) {
            this.said = said;
            int length = said.line().getString().length();
            this.letters = said.speaker().getString().length() + 2;
            // 2.5 s and 45 ms a letter, after the letters have arrived
            this.life = length / LETTERS_PER_TICK + 50 + Mth.ceil(length * 0.9F);
        }
    }

    private static final Deque<Line> WAIT = new ArrayDeque<>();
    /** Oldest first. */
    private static final List<Line> ON = new ArrayList<>();

    private Subtitles() {
    }

    static void add(SpeechPayload said) {
        WAIT.add(new Line(said));
        while (WAIT.size() > WAITING) {
            WAIT.remove();
        }
    }

    static void clear() {
        WAIT.clear();
        ON.clear();
    }

    private static boolean blocked(Minecraft mc) {
        return mc.screen instanceof DialogueScreen || mc.screen instanceof GuideScreen || mc.screen instanceof StartScreen;
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            clear();
            return;
        }
        if (mc.isPaused() || blocked(mc)) {
            return;
        }
        for (Iterator<Line> it = ON.iterator(); it.hasNext();) {
            Line line = it.next();
            if (++line.age > line.life) {
                it.remove();
            }
        }
        while (ON.size() < SHOWN && !WAIT.isEmpty()) {
            Line line = WAIT.remove();
            ON.add(line);
            mc.getNarrator().saySystemQueued(Component.translatable("talk_ui.jjkfruits.narration", line.said.speaker(), line.said.line()));
        }
        // somebody else is waiting: the oldest makes room
        if (!WAIT.isEmpty()) {
            Line oldest = ON.get(0);
            oldest.life = Math.min(oldest.life, Math.max(oldest.age + FADE, 30));
        }
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || blocked(mc) || ON.isEmpty()) {
            return;
        }
        Font font = mc.font;
        float partial = delta.getGameTimeDeltaPartialTick(false);
        int room = Math.min(300, g.guiWidth() - 24);
        // above the action bar, which itself climbs with hearts and armour
        int bottom = g.guiHeight() - Math.max(Math.max(mc.gui.leftHeight, mc.gui.rightHeight) + 9, 68) - 9;
        g.nextStratum();
        for (int i = ON.size() - 1; i >= 0; i--) {
            Line line = ON.get(i);
            float age = line.age + partial;
            float alpha = Mth.clamp(Math.min(age / 4.0F, (line.life - age) / FADE), 0.0F, 1.0F);
            Component whole = Component.empty()
                .append(line.said.speaker().copy().withColor(line.said.color()))
                .append("  ")
                .append(line.said.line().copy().withColor(0xF4F0EA));
            List<FormattedCharSequence> rows = font.split(whole, room);
            int height = rows.size() * 10 + 6;
            int top = bottom - height;
            // boss bars own the upper third
            if (top < g.guiHeight() / 3 && i < ON.size() - 1) {
                break;
            }
            bottom = top - 3;
            if (alpha < 0.05F) {
                continue;
            }
            int width = rows.stream().mapToInt(font::width).max().orElse(0);
            int left = (g.guiWidth() - width) / 2;
            int ink = (int) (alpha * 255.0F) << 24 | 0xFFFFFF;
            g.fill(left - 7, top, left + width + 7, top + height, (int) (alpha * 176.0F) << 24 | 0x07060C);
            g.fill(left - 7, top, left - 5, top + height, (int) (alpha * 255.0F) << 24 | line.said.color());
            int letters = line.letters + (int) (age * LETTERS_PER_TICK);
            for (int row = 0; row < rows.size() && letters > 0; row++) {
                g.text(font, Text.first(rows.get(row), letters), left, top + 4 + row * 10, ink, true);
                letters -= Text.length(rows.get(row));
            }
        }
    }
}
