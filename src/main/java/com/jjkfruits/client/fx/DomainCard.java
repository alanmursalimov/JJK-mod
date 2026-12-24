package com.jjkfruits.client.fx;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.network.DomainCardPayload;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The name of a domain that opens nearby: a stroke of ink is drawn across the screen and the letters settle on it. It
 * lies just below the crosshair, clear of the boss bars and the quest panel above and of the spoken lines below.
 */
public final class DomainCard {
    private static final int LIFE = 58;
    private static final float STROKE_TICKS = 7.0F;
    private static final float OUT_TICKS = 11.0F;
    /** From the first letter to the last, and the time each one takes. */
    private static final float LETTERS_TICKS = 6.0F;
    private static final float LETTER_TICKS = 5.0F;
    /** Ragged ends of the stroke, left and right of the text. */
    private static final int PAD = 30;
    private static final int BELOW_CENTER = 13;
    private static final int INK = 0x08080E;

    private static @Nullable DomainCardPayload card;
    private static @Nullable ClientLevel level;
    private static int age;
    private static int life;

    private DomainCard() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, e -> e.register(DomainCardPayload.TYPE, (p, ctx) -> show(p)));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAbove(VanillaGuiLayers.CHAT, JJKFruits.id("domain_card"), DomainCard::render));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
    }

    /** The newest card replaces an older one. */
    private static void show(DomainCardPayload p) {
        Minecraft mc = Minecraft.getInstance();
        mc.gui.clearTitles(); // these share the middle of the screen
        card = p;
        level = mc.level;
        age = 0;
        life = LIFE;
    }

    /** A vanilla title begins (Hakari's reels, the judge): fade quickly. */
    public static void makeWay() {
        life = Math.min(life, age + 5);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (card != null && !mc.isPaused() && (++age >= life || mc.level != level)) {
            card = null;
            level = null;
        }
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (card != null && !mc.options.hideGui) {
            g.nextStratum();
            draw(g, mc.font, mc.getWindow().getGuiScale(), card, age + delta.getGameTimeDeltaPartialTick(false), life, FxConfig.reducedFlashes());
        }
    }

    static void draw(GuiGraphicsExtractor g, Font font, int guiScale, DomainCardPayload card, float age, int life, boolean calm) {
        List<FormattedCharSequence> title = letters(Component.translatable("domain.jjkfruits.expansion"));
        List<FormattedCharSequence> name = letters(card.name());
        float scale = Math.min(g.guiHeight() < 330 ? 2 : 3, (g.guiWidth() - 2.0F * PAD) / width(font, name, 0));
        scale = Math.max(1, Mth.floor(scale * guiScale) / (float) guiScale); // letters made of whole pixels
        float nameWidth = width(font, name, 0) * scale;
        float titleWidth = width(font, title, 2);
        float in = ease(age / STROKE_TICKS);
        float out = ease((age - life + OUT_TICKS) / OUT_TICKS);

        // the stroke: every row is a bristle that starts and ends somewhere else
        int width = (int) Math.max(nameWidth, titleWidth) + 2 * PAD;
        int height = 22 + (int) (8 * scale);
        int left = (g.guiWidth() - width) / 2;
        int top = g.guiHeight() / 2 + BELOW_CENTER;
        int bright = light(card.color());
        int ink = ARGB.srgbLerp(0.10F, INK, bright) & 0xFFFFFF;
        RandomSource random = RandomSource.create(card.name().getString().hashCode());
        for (int row = 0; row < height; row++) {
            float rim = (float) Math.pow(Math.abs(2.0F * row / (height - 1) - 1), 5);
            float start = PAD * Math.min(1, 0.45F * random.nextFloat() + 0.5F * rim);
            float end = width - PAD * Math.min(1, 0.75F * random.nextFloat() + 0.5F * rim);
            float alpha = (0.70F + 0.16F * random.nextFloat()) * (1 - 0.45F * rim);
            bristle(g, left, top + row, start, end, in, out, ARGB.color(alpha, ink));
        }
        float line = ease((age - 3) / (STROKE_TICKS + 2));
        bristle(g, left, top + height - 4, PAD * 0.7F, width - PAD * 0.4F, line, out, ARGB.color(1.0F, bright));
        bristle(g, left, top + height - 3, PAD, width - PAD * 1.3F, line, out, ARGB.color(0.35F, bright));

        float glint = calm ? 0 : 1 - ease((age - LETTERS_TICKS) / 8); // the letters arrive white and take on the colour
        letters(g, font, title, (g.guiWidth() - titleWidth) / 2, top + 4, 1, 2, 0xE4E2EC, age - 1, 1 - out);
        letters(g, font, name, (g.guiWidth() - nameWidth) / 2, top + 15, scale, 0, ARGB.srgbLerp(glint, bright, 0xFFFFFF), age - 2, 1 - out);
    }

    /** Drawn from left to right, and wiped away in the same direction. */
    private static void bristle(GuiGraphicsExtractor g, int left, int y, float start, float end, float in, float out, int color) {
        int from = (int) Mth.lerp(out, start, end);
        int to = (int) Mth.lerp(in, start, end);
        if (from < to) {
            g.fill(left + from, y, left + to, y + 1, color);
        }
    }

    private static void letters(GuiGraphicsExtractor g, Font font, List<FormattedCharSequence> letters, float x, float y, float scale, int gap, int color, float age, float alpha) {
        for (int i = 0; i < letters.size(); i++) {
            FormattedCharSequence letter = letters.get(i);
            float settled = ease((age - LETTERS_TICKS * i / letters.size()) / LETTER_TICKS);
            float w = font.width(letter);
            float size = scale * (1.7F - 0.7F * settled);
            g.pose().pushMatrix();
            g.pose().translate(x + w * scale / 2, y + 4 * scale);
            g.pose().scale(size, size);
            g.pose().translate(-w / 2, -4);
            g.text(font, letter, 0, 0, ARGB.color(settled * alpha, color), true);
            g.pose().popMatrix();
            x += w * scale + gap;
        }
    }

    private static List<FormattedCharSequence> letters(Component text) {
        List<FormattedCharSequence> letters = new ArrayList<>();
        text.getVisualOrderText().accept((position, style, codepoint) -> letters.add(FormattedCharSequence.codepoint(codepoint, style)));
        return letters;
    }

    private static int width(Font font, List<FormattedCharSequence> letters, int gap) {
        return letters.stream().mapToInt(font::width).sum() + gap * (letters.size() - 1);
    }

    /** The power's colour, bright enough to read on ink: some of them are dark. */
    private static int light(int color) {
        float full = 255.0F / Math.max(1, Math.max(ARGB.red(color), Math.max(ARGB.green(color), ARGB.blue(color))));
        return ARGB.srgbLerp(0.22F, ARGB.scaleRGB(ARGB.opaque(color), full), 0xFFFFFFFF) & 0xFFFFFF;
    }

    private static float ease(float t) {
        float left = 1 - Mth.clamp(t, 0, 1);
        return 1 - left * left * left;
    }
}
