package com.jjkfruits.client.story;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.StartPath;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * The first screen of the story: an ordinary street at dawn on the left, a stairway up to a tear in the night sky on
 * the right. The player picks a half, confirms, and the picture swallows the screen. It hides the world and can only
 * be left by choosing (the server keeps the player on hold anyway) or by disconnecting.
 */
public final class StartScreen extends Screen {
    private enum Stage { CHOOSE, CONFIRM, SENT }

    private static final Identifier DAWN_SKY = StoryArt.tex("dawn_sky");
    private static final Identifier DAWN_FAR = StoryArt.tex("dawn_far");
    private static final Identifier DAWN_STREET = StoryArt.tex("dawn_street");
    private static final Identifier PETAL = StoryArt.tex("petal");
    private static final Identifier COLD_SKY = StoryArt.tex("cold_sky");
    private static final Identifier COLD_FAR = StoryArt.tex("cold_far");
    private static final Identifier COLD_NEAR = StoryArt.tex("cold_near");
    private static final Identifier ENERGY_A = StoryArt.tex("energy_a");
    private static final Identifier ENERGY_B = StoryArt.tex("energy_b");
    private static final Identifier SEAM = StoryArt.tex("seam");

    /** How far the seam gives way to the half that is pointed at (share of the width). */
    private static final float LEAN = 0.09F;
    /** Milliseconds before the confirm step accepts a yes, so a double click can't make the choice. */
    private static final long SETTLE_MILLIS = 400;
    /** Seconds the chosen picture takes to swallow the screen. */
    private static final float LEAVE_SECONDS = 1.6F;
    /** Seconds without an answer from the server before the choice is offered again. */
    private static final float ANSWER_SECONDS = 6.0F;
    /** Where the sun and the tear in the sky sit in the pictures (0-1). */
    private static final float SUN_X = 0.46F;
    private static final float SUN_Y = 0.55F;
    private static final float RIFT_X = 0.54F;
    private static final float RIFT_Y = 0.34F;

    private final long openedAt = Util.getMillis();
    private long lastFrame = this.openedAt;
    private Stage stage = Stage.CHOOSE;
    /** The picked half (CONFIRM, SENT). */
    private boolean human;
    private long sentAt;
    private long confirmAt;
    /** The key that picked a half is still held: its repeats must not confirm the choice. */
    private boolean waitRelease;
    private boolean failed;
    private boolean rebuild;

    // animated: seam position, brightness of each half, smoothed mouse
    private float split = 0.5F;
    private float litHuman = 0.4F;
    private float litSorcerer = 0.4F;
    private float panX;
    private float panY;
    private int pointed;

    private @Nullable Half left;
    private @Nullable Half right;

    public StartScreen() {
        super(Component.translatable("start.jjkfruits.title"));
    }

    // ------------------------------------------------------------------ widgets

    /** One half of the screen as an invisible button; the screen itself paints the picture. */
    private final class Half extends AbstractButton {
        private final boolean human;

        Half(boolean human) {
            super(0, 0, 1, 1, Component.translatable(human ? "start.jjkfruits.human" : "start.jjkfruits.sorcerer"));
            this.human = human;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            StartScreen.this.human = this.human;
            StartScreen.this.go(Stage.CONFIRM);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    private void go(Stage next) {
        this.stage = next;
        this.failed = false;
        this.confirmAt = Util.getMillis();
        this.waitRelease = this.minecraft.getLastInputType().isKeyboard();
        this.rebuild = true;
    }

    @Override
    protected void init() {
        this.left = null;
        this.right = null;
        if (this.stage == Stage.SENT) {
            return;
        }
        Component bye = CommonComponents.disconnectButtonLabel(this.minecraft.isLocalServer());
        int bw = Math.min(this.width / 2 - 8, StoryButton.widthFor(this.font, bye));
        // first in the list: it lies on top of the left half
        StoryButton leave = new StoryButton("disconnect", 5, this.height - 19, bw, 14, bye, StoryButton.Look.QUIET, this::disconnect);
        if (this.stage == Stage.CONFIRM) {
            StoryButton.Look look = this.human ? StoryButton.Look.WARM : StoryButton.Look.COLD;
            Component yes = Component.translatable(this.human ? "start.jjkfruits.human.yes" : "start.jjkfruits.sorcerer.yes");
            Component back = Component.translatable("gui.back");
            int wy = Math.max(StoryButton.widthFor(this.font, yes) + 10, 80);
            int wb = Math.max(StoryButton.widthFor(this.font, back), 60);
            int x = confirmCentre() - (wy + 8 + wb) / 2;
            int y = confirmTop() + confirmTextHeight() + 12;
            StoryButton first = addRenderableWidget(new StoryButton("yes", x, y, wy, 20, yes, look, this::commit));
            addRenderableWidget(new StoryButton("back", x + wy + 8, y, wb, 20, back, look, () -> go(Stage.CHOOSE)));
            addRenderableWidget(leave);
            setFocused(first);
        } else {
            addRenderableWidget(leave);
            this.left = addRenderableWidget(new Half(true));
            this.right = addRenderableWidget(new Half(false));
            placeHalves();
        }
    }

    @Override
    protected void setInitialFocus() {
        // init() sets the focus of the confirm step; the choice starts with nothing picked
    }

    private void placeHalves() {
        if (this.left != null && this.right != null) {
            int s = Math.round(this.width * this.split);
            this.left.setRectangle(s, this.height, 0, 0);
            this.right.setRectangle(this.width - s, this.height, s, 0);
        }
    }

    private void commit() {
        if (this.stage != Stage.CONFIRM || Util.getMillis() - this.confirmAt < SETTLE_MILLIS) {
            return;
        }
        StoryClient.send("choose", this.human ? "human" : "sorcerer");
        this.sentAt = Util.getMillis();
        go(Stage.SENT);
        this.minecraft.getSoundManager().play(this.human
            ? SimpleSoundInstance.forUI(SoundEvents.BELL_BLOCK, 0.8F, 0.5F)
            : SimpleSoundInstance.forUI(SoundEvents.PORTAL_TRIGGER, 0.7F, 0.3F));
    }

    private void disconnect() {
        this.minecraft.getReportingContext()
            .draftReportHandled(this.minecraft, this, () -> this.minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true);
    }

    // ------------------------------------------------------------------ behaviour

    @Override
    public void tick() {
        if (this.minecraft.player == null) {
            return;
        }
        boolean chosen = CursedData.get(this.minecraft.player).path() != StartPath.UNCHOSEN;
        float since = (Util.getMillis() - this.sentAt) / 1000.0F;
        if (chosen && (this.stage != Stage.SENT || since >= LEAVE_SECONDS)) {
            this.minecraft.setScreen(null);
        } else if (!chosen && this.stage == Stage.SENT && since > ANSWER_SECONDS) {
            go(Stage.CHOOSE);
            this.failed = true;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            if (this.stage == Stage.CONFIRM) {
                go(Stage.CHOOSE);
            }
            return true;
        }
        if (this.stage == Stage.CHOOSE && this.left != null && this.right != null && (event.isLeft() || event.isRight())) {
            setFocused(event.isLeft() ? this.left : this.right);
            return true;
        }
        if (this.waitRelease && event.isSelection()) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        this.waitRelease = false;
        return super.keyReleased(event);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Joining inside a portal must not close the screen. */
    @Override
    public boolean isAllowedInPortal() {
        return true;
    }

    /** -1 = the human half, 1 = the sorcerer half, 0 = neither. */
    private int pointedHalf() {
        if (this.stage != Stage.CHOOSE) {
            return this.human ? -1 : 1;
        }
        if (this.left == null || this.right == null) {
            return 0;
        }
        if (this.minecraft.getLastInputType().isKeyboard()) {
            GuiEventListener f = getFocused();
            return f == this.left ? -1 : f == this.right ? 1 : 0;
        }
        return this.left.isHovered() ? -1 : this.right.isHovered() ? 1 : 0;
    }

    private void animate(int mouseX, int mouseY) {
        long now = Util.getMillis();
        float dt = Mth.clamp((now - this.lastFrame) / 1000.0F, 0.0F, 0.1F);
        this.lastFrame = now;
        int p = pointedHalf();
        if (p != this.pointed) {
            this.pointed = p;
            if (p != 0 && this.stage == Stage.CHOOSE) {
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, p < 0 ? 1.2F : 0.6F, 0.25F));
            }
        }
        float reach = this.stage == Stage.CHOOSE ? LEAN : this.stage == Stage.CONFIRM ? 0.25F : 0.56F;
        float k = 1.0F - (float) Math.exp(-dt * (this.stage == Stage.SENT ? 3.5F : 7.0F));
        this.split += (0.5F - p * reach - this.split) * k;
        this.litHuman += ((p < 0 ? 1.0F : p == 0 ? 0.55F : 0.12F) - this.litHuman) * k;
        this.litSorcerer += ((p > 0 ? 1.0F : p == 0 ? 0.55F : 0.12F) - this.litSorcerer) * k;
        this.panX += (Mth.clamp((float) mouseX / Math.max(1, this.width), 0.0F, 1.0F) - 0.5F - this.panX) * k * 0.7F;
        this.panY += (Mth.clamp((float) mouseY / Math.max(1, this.height), 0.0F, 1.0F) - 0.5F - this.panY) * k * 0.7F;
        placeHalves();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        if (this.rebuild) {
            this.rebuild = false;
            rebuildWidgets();
        }
        animate(mouseX, mouseY);
        float t = (Util.getMillis() - this.openedAt) / 1000.0F;
        int s = Math.round(this.width * this.split);
        g.fill(0, 0, this.width, this.height, 0xFF05060C);
        drawHalf(g, true, 0, Math.min(s, this.width), this.litHuman, t);
        drawHalf(g, false, Math.max(s, 0), this.width, this.litSorcerer, t);
        drawSeam(g, this.width * this.split, t);
    }

    /** A square layer of the picture. Coordinates inside are 0-256. */
    private static void layer(GuiGraphicsExtractor g, Identifier id, float x, float y, float size, float scroll, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(size / 256.0F, size / 256.0F);
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, scroll * 0.35F, scroll, 256, 256, 256, 256, color);
        pose.popMatrix();
    }

    private void drawHalf(GuiGraphicsExtractor g, boolean human, int x0, int x1, float lit, float t) {
        if (x1 <= x0) {
            return;
        }
        g.enableScissor(x0, 0, x1, this.height);
        float size = Math.max(x1 - x0, this.height) * (1.12F + 0.04F * lit);
        float x = (x0 + x1 - size) / 2.0F;
        float y = (this.height - size) / 2.0F;
        float px = -this.panX * size;
        float py = -this.panY * size;
        if (human) {
            drawDawn(g, x, y, size, px, py, lit, t);
        } else {
            drawCold(g, x, y, size, px, py, lit, t);
        }
        g.fill(x0, 0, x1, this.height, StoryArt.alpha(human ? 0x2A1626 : 0x02040C, (1.0F - lit) * 0.55F));
        g.fillGradient(x0, this.height / 2, x1, this.height, human ? 0x001E0F1C : 0x0002040C, human ? 0xD81E0F1C : 0xD802040C);
        g.disableScissor();
    }

    /** Repeatable pseudo random number (0-1) for particle i. */
    private static float rnd(int i, int salt) {
        int h = i * 374761393 + salt * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536.0F;
    }

    private static void drawDawn(GuiGraphicsExtractor g, float x, float y, float size, float px, float py, float lit, float t) {
        layer(g, DAWN_SKY, x + px * 0.012F, y + py * 0.012F, size, 0.0F, -1);
        float pulse = 0.5F + 0.5F * Mth.sin(t * 0.7F);
        float sx = x + px * 0.012F + SUN_X * size;
        float sy = y + py * 0.012F + SUN_Y * size;
        StoryArt.glow(g, sx, sy, size * (0.24F + 0.02F * pulse), StoryArt.alpha(0xFFE2A8, 0.35F + 0.25F * lit));
        layer(g, DAWN_FAR, x + px * 0.022F, y + py * 0.018F, size, 0.0F, -1);
        layer(g, DAWN_STREET, x + px * 0.045F, y + py * 0.035F, size, 0.0F, -1);
        // the light reaches into the street
        StoryArt.glow(g, sx, sy + size * 0.05F, size * (0.42F + 0.03F * pulse), StoryArt.alpha(0xFFB870, 0.16F + 0.16F * lit));
        // dust in the light
        for (int i = 0; i < 26; i++) {
            float life = Mth.frac(rnd(i, 1) + t * (0.02F + 0.03F * rnd(i, 2)));
            float mx = x + px * 0.06F + size * (rnd(i, 3) + 0.03F * Mth.sin(t * 0.5F + i * 1.7F));
            float my = y + py * 0.05F + size * (0.95F - 0.65F * life);
            StoryArt.glow(g, mx, my, size * (0.004F + 0.006F * rnd(i, 4)), StoryArt.alpha(0xFFE9BE, Mth.sin(life * Mth.PI) * (0.35F + 0.45F * lit)));
        }
        // petals from a tree out of sight
        for (int i = 0; i < 20; i++) {
            float life = Mth.frac(rnd(i, 5) + t * (0.035F + 0.03F * rnd(i, 6)));
            float mx = x + px * 0.09F + size * (rnd(i, 7) * 1.3F - 0.3F * life - 0.05F + 0.025F * Mth.sin(t * 1.3F + i));
            float my = y + py * 0.08F + size * (life * 1.15F - 0.08F);
            float s = size * (0.008F + 0.009F * rnd(i, 8)) / 16.0F;
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(mx, my);
            pose.rotate(t * (0.6F + rnd(i, 9)) + i);
            pose.scale(s, s * (0.35F + 0.65F * Math.abs(Mth.sin(t * 1.6F + i * 2.1F))));
            g.blit(RenderPipelines.GUI_TEXTURED, PETAL, -16, -16, 0.0F, 0.0F, 32, 32, 32, 32, StoryArt.alpha(0xFFC4C0, 0.55F + 0.4F * lit));
            pose.popMatrix();
        }
    }

    private static void drawCold(GuiGraphicsExtractor g, float x, float y, float size, float px, float py, float lit, float t) {
        layer(g, COLD_SKY, x + px * 0.012F, y + py * 0.012F, size, 0.0F, -1);
        layer(g, ENERGY_B, x, y, size, Mth.positiveModulo(t * 5.0F, 25600.0F), StoryArt.alpha(0x8C78FF, 0.16F + 0.20F * lit));
        // the tear breathes, with a short flare now and then
        float beat = 0.5F + 0.5F * Mth.sin(t * 1.9F);
        float flare = (float) Math.pow(Math.max(0.0F, Mth.sin(t * 0.83F) * Mth.sin(t * 2.31F + 1.0F)), 6.0);
        float rx = x + px * 0.012F + RIFT_X * size;
        float ry = y + py * 0.012F + RIFT_Y * size;
        StoryArt.glow(g, rx, ry, size * (0.26F + 0.03F * beat + 0.08F * flare), StoryArt.alpha(0x6FC8FF, 0.22F + 0.28F * lit + 0.3F * flare));
        layer(g, COLD_FAR, x + px * 0.024F, y + py * 0.02F, size, 0.0F, -1);
        layer(g, ENERGY_A, x, y, size, Mth.positiveModulo(t * 9.0F, 25600.0F), StoryArt.alpha(0x63CCFF, 0.14F + 0.26F * lit));
        layer(g, COLD_NEAR, x + px * 0.045F, y + py * 0.035F, size, 0.0F, -1);
        // three strands of energy climb the stairs into the tear
        for (int k = 0; k < 3; k++) {
            float side = k - 1;
            for (int i = 0; i < 30; i++) {
                float s = Mth.frac(i / 30.0F + t * 0.05F);
                float w = 1.0F - s;
                float mx = x + px * 0.05F + size * (RIFT_X + side * 0.34F * w * w + 0.07F * w * Mth.sin(s * 7.0F - t * 1.1F + k * 2.1F));
                float my = y + py * 0.04F + size * (1.04F - 0.62F * s + 0.015F * Mth.sin(s * 11.0F + t * 1.7F + k));
                float a = Mth.sin(s * Mth.PI) * (0.10F + 0.30F * lit);
                StoryArt.glow(g, mx, my, size * (0.008F + 0.034F * w), StoryArt.alpha(k == 1 ? 0xB8ECFF : 0x6D8CFF, a));
            }
        }
        // sparks drawn towards the light
        for (int i = 0; i < 34; i++) {
            float life = Mth.frac(rnd(i, 11) + t * (0.05F + 0.08F * rnd(i, 12)));
            float from = rnd(i, 13);
            float mx = x + px * 0.07F + size * (from + (RIFT_X - from) * life * life + 0.02F * Mth.sin(t * 2.0F + i));
            float my = y + py * 0.06F + size * (1.0F - 0.62F * life);
            StoryArt.glow(g, mx, my, size * (0.003F + 0.006F * rnd(i, 14)), StoryArt.alpha(0xD6F6FF, Mth.sin(life * Mth.PI) * (0.4F + 0.6F * lit)));
        }
    }

    private void drawSeam(GuiGraphicsExtractor g, float x, float t) {
        if (x < -12.0F || x > this.width + 12.0F) {
            return;
        }
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x - 12.0F, 0.0F);
        g.blit(RenderPipelines.GUI_TEXTURED, SEAM, 0, 0, 0.0F, Mth.positiveModulo(t * 6.0F, 128.0F), 24, this.height, 24, 128, -1);
        pose.popMatrix();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        if (this.stage == Stage.CHOOSE) {
            drawHeading(g);
            // wrapped for the smallest width a half shrinks to, so the text never re-wraps or touches the seam
            drawChoice(g, true, this.width * this.split / 2.0F, this.litHuman);
            drawChoice(g, false, this.width * (1.0F + this.split) / 2.0F, this.litSorcerer);
        } else if (this.stage == Stage.CONFIRM) {
            drawConfirm(g);
        }
        super.extractRenderState(g, mouseX, mouseY, partial);
        if (this.stage == Stage.SENT) {
            float a = StoryArt.smooth(((Util.getMillis() - this.sentAt) / 1000.0F / LEAVE_SECONDS - 0.4F) / 0.6F);
            g.nextStratum();
            g.fill(0, 0, this.width, this.height, StoryArt.alpha(this.human ? 0xFFEFD2 : 0x04060E, a));
        }
    }

    private void drawHeading(GuiGraphicsExtractor g) {
        float scale = this.font.width(this.title) * 1.5F < this.width - 20 ? 1.5F : 1.0F;
        g.fillGradient(0, 0, this.width, 44, 0xB0080610, 0x00080610);
        StoryArt.text(g, this.font, this.title, this.width / 2.0F, 10, scale, true, 0xFFFFFFFF, true);
        if (this.failed) {
            Component c = Component.translatable("start.jjkfruits.no_answer");
            g.centeredText(this.font, c, this.width / 2, 28, 0xFFFFB0A0);
        }
    }

    /** One size for both titles. */
    private float titleScale(int room) {
        int widest = Math.max(this.font.width(Component.translatable("start.jjkfruits.human")), this.font.width(Component.translatable("start.jjkfruits.sorcerer")));
        float s = (float) room / Math.max(1, widest);
        return s >= 2.0F && this.height >= 280 ? 2.0F : s >= 1.5F ? 1.5F : Math.min(1.0F, s);
    }

    private void drawChoice(GuiGraphicsExtractor g, boolean human, float cx, float lit) {
        String key = human ? "start.jjkfruits.human" : "start.jjkfruits.sorcerer";
        int room = Math.min((int) (this.width * (0.5F - LEAN)) - 24, 230);
        Component title = Component.translatable(key);
        List<FormattedCharSequence> lines = this.font.split(Component.translatable(key + ".text"), room);
        float scale = titleScale(room);
        int y = this.height - 40 - lines.size() * 10 - (int) (9 * scale) - 6;
        float a = 0.62F + 0.38F * lit;
        StoryArt.text(g, this.font, title, cx, y - 3.0F * lit, scale, true, StoryArt.alpha(human ? 0xFFE3B4 : 0xB6E9FF, a), true);
        y += (int) (9 * scale) + 6;
        for (FormattedCharSequence line : lines) {
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(cx, y);
            g.centeredText(this.font, line, 0, 0, StoryArt.alpha(0xF4F0F4, a));
            pose.popMatrix();
            y += 10;
        }
    }

    // ---- confirm step

    private int confirmCentre() {
        // the middle of the picked half once it has grown
        return Math.round(this.width * (this.human ? 0.375F : 0.625F));
    }

    private int confirmRoom() {
        return Math.min((int) (this.width * 0.75F) - 36, 270);
    }

    private List<FormattedCharSequence> confirmLines() {
        String key = this.human ? "start.jjkfruits.human.confirm" : "start.jjkfruits.sorcerer.confirm";
        return this.font.split(Component.translatable(key, StoryClient.GUIDE.getTranslatedKeyMessage()), confirmRoom());
    }

    private int confirmTextHeight() {
        return 24 + confirmLines().size() * 10;
    }

    private int confirmTop() {
        return Math.max(24, (this.height - confirmTextHeight() - 32) / 2);
    }

    private void drawConfirm(GuiGraphicsExtractor g) {
        int cx = confirmCentre();
        int y = confirmTop();
        int half = confirmRoom() / 2 + 12;
        int bottom = y + confirmTextHeight() + 42;
        int rim = this.human ? 0xC0FFD59A : 0xC09BE0FF;
        g.fill(cx - half, y - 12, cx + half, bottom, this.human ? 0xB8261420 : 0xB8050A18);
        g.fill(cx - half, y - 12, cx + half, y - 11, rim);
        g.fill(cx - half, bottom - 1, cx + half, bottom, rim);
        Component title = Component.translatable(this.human ? "start.jjkfruits.human.ask" : "start.jjkfruits.sorcerer.ask");
        StoryArt.text(g, this.font, title, cx, y, Math.min(1.5F, (float) confirmRoom() / Math.max(1, this.font.width(title))), true, this.human ? 0xFFFFE3B4 : 0xFFB6E9FF, true);
        y += 22;
        for (FormattedCharSequence line : confirmLines()) {
            g.centeredText(this.font, line, cx, y, 0xFFF4F0F4);
            y += 10;
        }
    }
}
