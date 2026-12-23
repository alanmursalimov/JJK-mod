package com.jjkfruits.chars.mori.client;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.mori.ArchiveClickPayload;
import com.jjkfruits.chars.mori.ArchiveClickPayload.Action;
import com.jjkfruits.chars.mori.Scroll;
import com.jjkfruits.chars.mori.Scrolls;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** The archive: every scroll hangs from a rail. It only shows the synced list and sends clicks; the server decides. */
final class ArchiveScreen extends Screen {
    private static final Identifier WALL = JJKFruits.id("textures/gui/mori_archive.png");
    private static final Identifier STRIP = JJKFruits.id("textures/gui/mori_strip.png");
    private static final int W = 312;
    private static final int H = 212;
    static final int STRIP_W = 44;
    static final int STRIP_H = 76;
    private static final int INK = 0xFF1A1E2C;
    private static final int RED = 0xFFA8201A;
    private static final int GOLD = 0xFFE2C46C;
    private static final long ARMED_MILLIS = 4000;

    private final long openedAt = Util.getMillis();
    private Button release;
    private Button recallAll;
    private Button tear;
    /** The scroll the next press tears up, and until when. */
    private int armed = -1;
    private long armedUntil;

    ArchiveScreen() {
        super(Component.translatable("screen.jjkfruits.mori.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        int x = (this.width - W) / 2;
        int y = (this.height - H) / 2;
        for (int i = 0; i < Scrolls.MAX; i++) {
            addRenderableWidget(new Strip(x + 12 + i % 6 * 48, y + 23 + i / 6 * 86, i));
        }
        this.release = addRenderableWidget(new Button(x + 12, y + 189, 88, () -> {
            Scroll s = selected();
            if (s != null) {
                send(s.isOut() ? Action.RECALL : Action.RELEASE, s.id);
            }
        }));
        this.recallAll = addRenderableWidget(new Button(x + 106, y + 189, 88, () -> send(Action.RECALL_ALL, 0)));
        this.recallAll.setMessage(Component.translatable("screen.jjkfruits.mori.recall_all"));
        this.tear = addRenderableWidget(new Button(x + 212, y + 189, 88, this::tear));
        refresh();
    }

    private static Scrolls scrolls() {
        return Scrolls.get(Minecraft.getInstance().player);
    }

    private static @Nullable Scroll selected() {
        return scrolls().byId(scrolls().selected);
    }

    private static void send(Action action, int id) {
        ClientPacketDistributor.sendToServer(new ArchiveClickPayload(action, id));
    }

    private boolean isArmed(@Nullable Scroll s) {
        return s != null && s.id == this.armed && Util.getMillis() < this.armedUntil;
    }

    private void tear() {
        Scroll s = selected();
        if (isArmed(s)) {
            send(Action.DISCARD, s.id);
            this.armed = -1;
        } else if (s != null) {
            this.armed = s.id;
            this.armedUntil = Util.getMillis() + ARMED_MILLIS;
        }
        refresh();
    }

    @Override
    public void tick() {
        if (this.minecraft.player == null || !this.minecraft.player.isAlive()) {
            onClose();
            return;
        }
        refresh();
    }

    /** The list can change at any moment: the buttons follow it. */
    private void refresh() {
        Scroll s = selected();
        this.release.active = s != null;
        this.release.setMessage(Component.translatable(s != null && s.isOut() ? "screen.jjkfruits.mori.recall" : "screen.jjkfruits.mori.release"));
        this.recallAll.active = scrolls().out() > 0;
        this.tear.active = s != null;
        this.tear.warning = isArmed(s);
        this.tear.setMessage(Component.translatable(this.tear.warning ? "screen.jjkfruits.mori.tear_sure" : "screen.jjkfruits.mori.tear"));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        extractTransparentBackground(g);
        int x = (this.width - W) / 2;
        int y = (this.height - H) / 2;
        g.blit(RenderPipelines.GUI_TEXTURED, WALL, x, y, 0, 0, W, H, W, H);
        g.text(this.font, this.title, x + 12, y + 7, GOLD, true);
        Scrolls scrolls = scrolls();
        Component count = Component.translatable("screen.jjkfruits.mori.count", scrolls.list.size(), Scrolls.MAX, scrolls.out(), Scrolls.MAX_OUT);
        g.text(this.font, count, x + W - 12 - this.font.width(count), y + 7, 0xFFD8C7A0, true);
        if (scrolls.list.isEmpty()) {
            int line = y + 52;
            for (var part : this.font.split(Component.translatable("screen.jjkfruits.mori.empty"), 220)) {
                g.text(this.font, part, x + (W - this.font.width(part)) / 2, line, 0xFFD8C7A0, true);
                line += 11;
            }
        }
    }

    /** Text scaled down until it fits. */
    private static void fit(GuiGraphicsExtractor g, Font font, Component text, float middle, float y, float room, float largest, int color) {
        float s = Math.min(largest, room / font.width(text));
        g.pose().pushMatrix();
        g.pose().translate(middle - font.width(text) * s / 2, y);
        g.pose().scale(s, s);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** One hanging scroll at 0, 0. Also used by the HUD. */
    static void strip(GuiGraphicsExtractor g, Font font, Scroll s, float light) {
        int tint = ARGB.color(1.0F, ARGB.gray(light));
        g.blit(RenderPipelines.GUI_TEXTURED, STRIP, 0, 0, 0, 0, STRIP_W, STRIP_H, STRIP_W, STRIP_H, STRIP_W, STRIP_H, tint);
        fit(g, font, s.name(), STRIP_W / 2.0F, 12, STRIP_W - 8, 0.75F, INK);
        Identifier portrait = InkPortrait.of(s.curse);
        if (portrait != null) { // while it is out only a stain is left on the paper
            int size = InkPortrait.SIZE;
            g.blit(RenderPipelines.GUI_TEXTURED, portrait, 4, 19, 0, 0, 36, 36, size, size, size, size, ARGB.white(s.isOut() ? 0.16F : 1.0F));
        }
        fit(g, font, s.isOut() ? Component.translatable("screen.jjkfruits.mori.out") : Component.translatable("screen.jjkfruits.mori.grade", s.grade.number),
            STRIP_W / 2.0F, 55, STRIP_W - 8, 0.7F, s.isOut() ? RED : INK);
        int full = STRIP_W - 12;
        int left = Mth.ceil(full * Mth.clamp(s.health / s.maxHealth, 0, 1));
        g.fill(6, 62, 6 + full, 65, 0x501A1E2C);
        g.fill(6, 62, 6 + left, 65, s.health <= s.maxHealth * 0.35F ? RED : INK);
        g.fill(6, 62, 6 + left, 63, 0x40FFFFFF);
    }

    private final class Strip extends AbstractButton {
        private final int index;
        /** Pushed by the mouse, swinging out afterwards. */
        private float push;
        private boolean wasLit;
        private long last = Util.getMillis();

        Strip(int x, int y, int index) {
            super(x, y, STRIP_W, STRIP_H, Component.empty());
            this.index = index;
        }

        private @Nullable Scroll scroll() {
            return this.index < scrolls().list.size() ? scrolls().list.get(this.index) : null;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            Scroll s = scroll();
            if (s == null) {
                return;
            }
            if (s.id != scrolls().selected) {
                send(Action.SELECT, s.id);
            } else {
                send(s.isOut() ? Action.RECALL : Action.RELEASE, s.id);
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
            Scroll s = scroll();
            this.active = s != null;
            if (s == null) {
                return;
            }
            setMessage(Component.translatable("screen.jjkfruits.mori.strip", s.name(), s.grade.number, Mth.ceil(s.health), Mth.ceil(s.maxHealth)));
            boolean lit = isHoveredOrFocused();
            boolean chosen = s.id == scrolls().selected;
            long now = Util.getMillis();
            if (lit && !this.wasLit) {
                this.push = 1;
            }
            this.wasLit = lit;
            this.push *= (float) Math.exp((this.last - now) / 700.0);
            this.last = now;
            // Unrolls one after the other when the archive opens, then hangs in a light draught
            float open = InkScenes.ramp((now - openedAt) / 50.0F, this.index * 0.7F, this.index * 0.7F + 6);
            float sway = 0.012F * Mth.sin(now % 100000 / 900.0F + this.index * 1.7F) + 0.07F * this.push * Mth.sin(now % 100000 / 110.0F);
            Minecraft mc = Minecraft.getInstance();
            g.pose().pushMatrix();
            g.pose().translate(getX() + STRIP_W / 2.0F, getY());
            g.pose().rotate(sway);
            g.pose().scale(1, Math.max(0.06F, open));
            g.pose().translate(-STRIP_W / 2.0F, chosen ? 3 : 0);
            g.fill(2, 3, STRIP_W + 3, STRIP_H + 3, 0x60000000);
            if (chosen) {
                g.outline(-1, -1, STRIP_W + 2, STRIP_H + 2, GOLD);
            }
            strip(g, mc.font, s, chosen || lit ? 1.0F : 0.82F);
            g.pose().popMatrix();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** A strip of dark lacquer with gold letters. */
    private static final class Button extends AbstractButton {
        private final Runnable action;
        boolean warning;

        Button(int x, int y, int width, Runnable action) {
            super(x, y, width, 16, Component.empty());
            this.action = action;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            this.action.run();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
            boolean lit = this.active && isHoveredOrFocused();
            int rim = !this.active ? 0xFF4A3427 : this.warning ? 0xFFFF8A6A : lit ? GOLD : 0xFFA88438;
            g.fill(getX(), getY(), getRight(), getBottom(), this.warning ? RED : lit ? 0xFF5C2417 : 0xFF2A0F0B);
            g.outline(getX(), getY(), this.width, this.height, rim);
            Font font = Minecraft.getInstance().font;
            fit(g, font, getMessage(), getX() + this.width / 2.0F, getY() + 4.5F, this.width - 6, 1.0F, this.active ? 0xFFF3E2B4 : 0xFF7A6A55);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
