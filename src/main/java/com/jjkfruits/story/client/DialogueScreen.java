package com.jjkfruits.story.client;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.client.fx.FxConfig;
import com.jjkfruits.client.story.GuideScreen;
import com.jjkfruits.network.StoryActionPayload;
import com.jjkfruits.story.DialoguePayload;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * A conversation: the speaker's portrait, their words appearing letter by letter and the answers, on a sheet of paper
 * across the lower part of the screen. The server says what is shown; this only sends back which answer was picked.
 */
final class DialogueScreen extends Screen {
    private static final Identifier PAPER = JJKFruits.id("textures/gui/story/paper.png");
    private static final Identifier EDGE = JJKFruits.id("textures/gui/story/page_edge.png");
    private static final Identifier WASH = JJKFruits.id("textures/gui/story/talk_wash.png");

    private static final int INK = 0xFF3A2A1C;
    private static final int PAD = 10;
    private static final float LETTERS_PER_SECOND = 48.0F;
    private static final long SETTLE_MILLIS = 250;
    private static final long ANSWER_MILLIS = 5000;
    private static final float OPEN_SECONDS = 0.25F;
    /** A little beyond the server's reach, so it is never the client that is stricter. */
    private static final double REACH = 8.5;

    /** A talk that arrived while another screen (pause, chat) was in the way. */
    private static @Nullable DialoguePayload pending;

    private final long openedAt = Util.getMillis();
    private DialoguePayload talk;
    /** Nothing more to tell the server. */
    private boolean done;

    private final List<Choice> choices = new ArrayList<>();
    private List<FormattedCharSequence> lines = List.of();
    private int linesPerPage = 4;
    private int page;
    private long pageAt = Util.getMillis();
    private boolean skipped;
    /** When the whole page was there; 0 while still typing. */
    private long revealedAt;
    private int ticked;
    private float speaking;
    private long lastFrame = Util.getMillis();
    private long sentAt;
    private @Nullable Choice sent;
    /** A held key that revealed the text must not also answer. */
    private boolean waitRelease;
    /** Movement keys count as walking away only once they have all been let go. */
    private boolean moveArmed;
    private boolean speakerSeen;

    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private int portraitWidth;
    private int textLeft;
    private int textWidth;

    private DialogueScreen(DialoguePayload talk) {
        super(talk.name());
        this.talk = talk;
    }

    // ------------------------------------------------------------------ coming and going

    static void receive(DialoguePayload payload) {
        Minecraft mc = Minecraft.getInstance();
        pending = null;
        if (payload.talk().isEmpty()) {
            if (mc.screen instanceof DialogueScreen open) {
                open.done = true;
                mc.setScreen(null);
            }
        } else if (mc.screen instanceof DialogueScreen open) {
            open.show(payload);
        } else {
            pending = payload;
            openPending();
        }
    }

    static void openPending() {
        Minecraft mc = Minecraft.getInstance();
        Screen open = mc.screen;
        if (pending != null && mc.player != null && (open == null || open instanceof AbstractContainerScreen<?> || open instanceof GuideScreen)) {
            DialoguePayload payload = pending;
            pending = null;
            mc.setScreen(new DialogueScreen(payload));
        }
    }

    static void forget() {
        pending = null;
    }

    private void show(DialoguePayload payload) {
        this.talk = payload;
        this.page = 0;
        this.sent = null;
        this.speakerSeen = false;
        startPage();
        rebuildWidgets();
        triggerImmediateNarration(false);
    }

    /** Walked away, or closed the conversation: the server is told once. */
    private void leave() {
        answer("");
        this.done = true;
        this.minecraft.setScreen(null);
    }

    private void answer(String reply) {
        if (!this.done && this.minecraft.getConnection() != null) {
            ClientPacketDistributor.sendToServer(new StoryActionPayload("say", reply));
        }
    }

    @Override
    public void removed() {
        // replaced by something else (death screen, a container): that ends the talk too
        answer("");
        this.done = true;
    }

    @Override
    public void onClose() {
        leave();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public Component getNarrationMessage() {
        return Component.translatable("talk_ui.jjkfruits.narration", this.talk.name(), line());
    }

    private Component line() {
        return Component.translatable("talk.jjkfruits." + this.talk.talk());
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        this.panelWidth = Math.min(this.width - 8, 430);
        this.left = (this.width - this.panelWidth) / 2;
        this.portraitWidth = this.width >= 420 && this.height >= 260 ? 92 : this.width >= 300 ? 70 : 54;
        this.textLeft = this.left + PAD + this.portraitWidth + PAD;
        this.textWidth = this.left + this.panelWidth - PAD - this.textLeft;

        this.choices.clear();
        int answersHeight = 0;
        List<String> replies = this.talk.replies();
        for (int i = 0; i < Math.max(1, replies.size()); i++) {
            String id = replies.isEmpty() ? "" : replies.get(i);
            Component label = replies.isEmpty() ? Component.translatable("talk_ui.jjkfruits.close") : Component.translatable("reply.jjkfruits." + id);
            Choice c = new Choice(i, id, label, this.textWidth);
            this.choices.add(c);
            answersHeight += c.getHeight() + 2;
        }

        this.lines = this.font.split(line(), this.textWidth);
        this.linesPerPage = Mth.clamp((this.height - 2 * PAD - 30 - answersHeight) / 10, 2, 6);
        this.page = Math.min(this.page, pages() - 1);
        int rows = Math.min(this.lines.size(), this.linesPerPage);
        this.panelHeight = Math.max(2 * PAD + 16 + rows * 10 + 6 + answersHeight, this.portraitWidth + PAD);
        this.top = this.height - this.panelHeight - Mth.clamp(this.height / 24, 3, 20);

        int y = this.top + PAD + 16 + rows * 10 + 6;
        for (Choice c : this.choices) {
            c.setPosition(this.textLeft, y);
            y += c.getHeight() + 2;
            c.visible = false;
            addRenderableWidget(c);
        }
    }

    @Override
    protected void setInitialFocus() {
        // the answers take the focus once they appear
    }

    private int pages() {
        return Math.max(1, Mth.positiveCeilDiv(this.lines.size(), this.linesPerPage));
    }

    private void startPage() {
        this.pageAt = Util.getMillis();
        this.skipped = false;
        this.revealedAt = 0;
        this.ticked = 0;
    }

    private List<FormattedCharSequence> pageLines() {
        int from = Math.min(this.page * this.linesPerPage, this.lines.size());
        return this.lines.subList(from, Math.min(from + this.linesPerPage, this.lines.size()));
    }

    /** Letters of this page that have arrived; sentences and commas take a breath. */
    private int typed() {
        float budget = (Util.getMillis() - this.pageAt) / 1000.0F * LETTERS_PER_SECOND;
        int shown = 0;
        float[] cost = {0};
        for (FormattedCharSequence row : pageLines()) {
            int[] n = {0};
            row.accept((position, style, codepoint) -> {
                cost[0] += 1;
                if (!this.skipped && cost[0] > budget) {
                    return false;
                }
                cost[0] += ".?!".indexOf(codepoint) >= 0 ? 9 : ",;:".indexOf(codepoint) >= 0 ? 4 : 0;
                n[0]++;
                return true;
            });
            shown += n[0];
        }
        return shown;
    }

    private boolean revealed() {
        return this.revealedAt != 0;
    }

    private boolean lastPage() {
        return this.page >= pages() - 1;
    }

    /** Shows the rest of the page, or turns to the next one. True if the press was used up by that. */
    private boolean advance() {
        if (!revealed()) {
            this.skipped = true;
            return true;
        }
        if (!lastPage()) {
            this.page++;
            startPage();
            return true;
        }
        return false;
    }

    private void choose(Choice c) {
        if (this.sent != null || !revealed() || !lastPage() || Util.getMillis() - this.revealedAt < SETTLE_MILLIS) {
            return;
        }
        if (c.id.isEmpty()) {
            leave();
            return;
        }
        this.sent = c;
        this.sentAt = Util.getMillis();
        answer(c.id);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        int digit = key >= GLFW.GLFW_KEY_KP_1 && key <= GLFW.GLFW_KEY_KP_9 ? key - GLFW.GLFW_KEY_KP_0 : event.getDigit();
        if (event.isSelection() && this.waitRelease) {
            return true;
        }
        if ((event.isSelection() || digit > 0) && advance()) {
            this.waitRelease = event.isSelection();
            return true;
        }
        if (digit > 0 && digit <= this.talk.replies().size()) {
            Choice c = this.choices.get(digit - 1);
            if (c.visible) {
                c.playDownSound(this.minecraft.getSoundManager());
                choose(c);
            }
            return true;
        }
        if (this.moveArmed && movement(event)) {
            leave();
            return true;
        }
        return super.keyPressed(event);
    }

    private boolean movement(KeyEvent event) {
        for (KeyMapping k : movementKeys()) {
            if (k.matches(event) && !event.isUp() && !event.isDown() && !event.isLeft() && !event.isRight()) {
                return true;
            }
        }
        return false;
    }

    private KeyMapping[] movementKeys() {
        return new KeyMapping[] {this.minecraft.options.keyUp, this.minecraft.options.keyDown, this.minecraft.options.keyLeft, this.minecraft.options.keyRight};
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        this.waitRelease = false;
        return super.keyReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return advance() || super.mouseClicked(event, doubleClick);
    }

    @Override
    public void tick() {
        if (this.minecraft.player == null || this.minecraft.level == null || !this.minecraft.player.isAlive()) {
            leave();
            return;
        }
        Entity speaker = this.minecraft.level.getEntity(this.talk.speaker());
        if (speaker != null && !speaker.isRemoved()) {
            this.speakerSeen = true;
            if (speaker.distanceToSqr(this.minecraft.player) > REACH * REACH) {
                leave();
                return;
            }
        } else if (this.speakerSeen) {
            leave();
            return;
        }
        if (!this.moveArmed) {
            boolean held = false;
            for (KeyMapping k : movementKeys()) {
                held |= k.getKey().getType() == InputConstants.Type.KEYSYM
                    && GLFW.glfwGetKey(this.minecraft.getWindow().handle(), k.getKey().getValue()) == GLFW.GLFW_PRESS;
            }
            this.moveArmed = !held;
        }
        if (this.sent != null && Util.getMillis() - this.sentAt > ANSWER_MILLIS) {
            this.sent = null; // no answer came: let them try again
        }
    }

    // ------------------------------------------------------------------ drawing

    private float opened() {
        if (FxConfig.reducedFlashes()) {
            return 1.0F;
        }
        float t = Mth.clamp((Util.getMillis() - this.openedAt) / 1000.0F / OPEN_SECONDS, 0.0F, 1.0F);
        return 1.0F - (1.0F - t) * (1.0F - t);
    }

    /** Cinematic bars instead of the usual blur: the world stays readable, the server keeps running. */
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        float open = opened();
        int bar = Math.round(Mth.clamp(this.height / 10, 12, 44) * open);
        g.fill(0, 0, this.width, this.height, 0x22000000);
        g.fill(0, 0, this.width, bar, 0xE0050308);
        g.fillGradient(0, bar, this.width, bar + 10, 0x80050308, 0x00050308);
        g.fillGradient(0, this.top - 34, this.width, this.height - bar, 0x00050308, 0x90050308);
        g.fill(0, this.height - bar, this.width, this.height, 0xE0050308);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        int rise = Math.round((1.0F - opened()) * 16.0F);
        int y = this.top + rise;
        paper(g, this.left, y, this.panelWidth, this.panelHeight);
        drawPortrait(g, this.left + PAD, y, partial);

        // name, in the speaker's colour made dark enough for paper, over a brush stroke of the colour itself
        float scale = Math.min(1.25F, (float) this.textWidth / Math.max(1, this.font.width(this.talk.name())));
        int nameWidth = Math.round(this.font.width(this.talk.name()) * scale);
        g.fill(this.textLeft - 2, y + PAD + 7, this.textLeft + nameWidth + 6, y + PAD + 11, 0x70000000 | this.talk.color());
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(this.textLeft, y + PAD - 1);
        pose.scale(scale, scale);
        g.text(this.font, this.talk.name(), 0, 0, onPaper(this.talk.color()), false);
        pose.popMatrix();

        int typed = typed();
        int letters = typed;
        int row = y + PAD + 16;
        boolean whole = true;
        for (FormattedCharSequence line : pageLines()) {
            int length = Text.length(line);
            if (letters > 0) {
                g.text(this.font, Text.first(line, letters), this.textLeft, row, INK, false);
            }
            whole &= letters >= length;
            letters -= length;
            row += 10;
        }
        if (whole && !revealed()) {
            this.revealedAt = Util.getMillis();
        }
        if (!revealed() && typed / 3 > this.ticked) {
            this.ticked = typed / 3;
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), 1.7F, 0.12F));
        }
        if (revealed() && !lastPage()) {
            // more to come
            int x = this.left + this.panelWidth - PAD - 7;
            int bob = (int) (Util.getMillis() / 300 % 2);
            for (int i = 0; i < 4; i++) {
                g.fill(x + i, row + bob + i, x + 7 - i, row + bob + i + 1, INK);
            }
        }
        showAnswers();
        super.extractRenderState(g, mouseX, mouseY, partial);
    }

    private void showAnswers() {
        boolean ready = revealed() && lastPage();
        boolean first = !this.choices.isEmpty() && !this.choices.get(0).visible;
        for (Choice c : this.choices) {
            // one after another, like strips of paper being laid down
            c.visible = ready && (FxConfig.reducedFlashes() || Util.getMillis() - this.revealedAt >= c.index * 70L);
            c.active = this.sent == null;
        }
        if (first && ready && this.choices.get(0).visible && getFocused() == null) {
            setFocused(this.choices.get(0));
        }
    }

    private void drawPortrait(GuiGraphicsExtractor g, int x, int panelTop, float partial) {
        // the frame stands a little above the sheet
        int over = Math.min(16, Math.max(0, panelTop - 4));
        int w = this.portraitWidth;
        int y = panelTop - over;
        int h = Math.min(this.panelHeight + over - PAD, w * 4 / 3);
        int color = this.talk.color();
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, 0xFF2A1C12);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000 | color);
        g.fillGradient(x, y, x + w, y + h, 0xFF15111E, shade(color, 0.42F));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x + w / 2.0F, y + h * 0.44F);
        pose.scale(w / 128.0F, w / 128.0F);
        g.blit(RenderPipelines.GUI_TEXTURED, WASH, -64, -64, 0.0F, 0.0F, 128, 128, 128, 128, 0x90000000 | color);
        pose.popMatrix();

        long now = Util.getMillis();
        float dt = Mth.clamp((now - this.lastFrame) / 1000.0F, 0.0F, 0.1F);
        this.lastFrame = now;
        this.speaking = Mth.approach(this.speaking, revealed() ? 0.0F : 1.0F, dt * 5.0F);
        Entity speaker = this.minecraft.level == null ? null : this.minecraft.level.getEntity(this.talk.speaker());
        if (speaker instanceof LivingEntity living) {
            drawSpeaker(g, living, x, y, w, h, partial);
        }
    }

    private void drawSpeaker(GuiGraphicsExtractor g, LivingEntity speaker, int x, int y, int w, int h, float partial) {
        EntityRenderer<? super LivingEntity, ?> renderer = this.minecraft.getEntityRenderDispatcher().getRenderer(speaker);
        EntityRenderState state = renderer.createRenderState(speaker, partial);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.nameTag = null;
        float focus;
        float tall;
        float wide;
        if (state instanceof PersonRenderState person) {
            person.portrait = true;
            person.talking = this.speaking;
            person.walkAnimationSpeed = 0.0F;
            // head and shoulders
            focus = PersonRenderer.headHeight(person.variant) - 0.1F;
            tall = 0.95F;
            wide = 0.8F;
        } else {
            // whatever else talks is bigger: the upper half, eyes a little above the middle
            tall = Math.max(0.95F, speaker.getBbHeight() * 0.55F);
            focus = speaker.getEyeHeight() - tall * 0.12F;
            wide = Math.max(0.9F, speaker.getBbWidth() * 1.35F);
        }
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 198.0F;
            living.yRot = -13.0F;
            living.xRot = 0.0F;
            living.boundingBoxWidth /= living.scale;
            living.boundingBoxHeight /= living.scale;
            living.scale = 1.0F;
        }
        float size = Math.min(h / tall, w / wide);
        g.entity(state, size, new Vector3f(0.0F, focus, 0.0F), new Quaternionf().rotateZ(Mth.PI), null, x, y, x + w, y + h);
    }

    private static int shade(int rgb, float k) {
        return 0xFF000000 | (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k);
    }

    /** A colour darkened until it can be read on paper. */
    private static int onPaper(int rgb) {
        float lum = (0.30F * (rgb >> 16 & 255) + 0.59F * (rgb >> 8 & 255) + 0.11F * (rgb & 255)) / 255.0F;
        return shade(rgb, lum > 0.3F ? 0.3F / lum : 1.0F);
    }

    private static void paper(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF2A1C12);
        for (int dx = 0; dx < w; dx += 256) {
            for (int dy = 0; dy < h; dy += 256) {
                g.blit(RenderPipelines.GUI_TEXTURED, PAPER, x + dx, y + dy, 0.0F, 0.0F, Math.min(256, w - dx), Math.min(256, h - dy), 256, 256);
            }
        }
        // the worn rim: 48x48 with 16 pixel corners
        int[] xs = {x, x + 16, x + w - 16};
        int[] ys = {y, y + 16, y + h - 16};
        int[] ws = {16, w - 32, 16};
        int[] hs = {16, h - 32, 16};
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                g.blit(RenderPipelines.GUI_TEXTURED, EDGE, xs[i], ys[j], i * 16.0F, j * 16.0F, ws[i], hs[j], 16, 16, 48, 48);
            }
        }
    }

    /** One answer: a numbered strip of paper. */
    private final class Choice extends AbstractButton {
        final int index;
        final String id;
        private final List<FormattedCharSequence> rows;

        Choice(int index, String id, Component label, int width) {
            super(0, 0, width, 15, label);
            this.index = index;
            this.id = id;
            this.rows = DialogueScreen.this.font.split(label, width - 22);
            setHeight(Math.max(15, this.rows.size() * 10 + 5));
        }

        @Override
        public void onPress(InputWithModifiers input) {
            choose(this);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
            boolean picked = DialogueScreen.this.sent == this;
            boolean lit = picked || this.active && (isHovered() || isFocused() && DialogueScreen.this.minecraft.getLastInputType().isKeyboard());
            int x = getX() + (lit ? 3 : 0); // the strip under the finger slides out
            int y = getY();
            int r = getRight();
            int b = getBottom();
            g.fill(x, y, r, b, lit ? 0xFF54402C : this.active ? 0x80F6ECD2 : 0x40F6ECD2);
            g.fill(x, b - 1, r, b, 0xFF6B4A2C);
            g.fill(x, y, x + 2, b, 0xFF000000 | DialogueScreen.this.talk.color());
            int ink = lit ? 0xFFFFF3D8 : this.active ? INK : 0xFF8A7656;
            if (!this.id.isEmpty()) {
                g.text(DialogueScreen.this.font, String.valueOf(this.index + 1), x + 6, y + (this.height - 8) / 2, lit ? 0xFFFFD59A : 0xFF9A2F22, false);
            }
            int row = y + (this.height - this.rows.size() * 10) / 2 + 1;
            for (FormattedCharSequence line : this.rows) {
                g.text(DialogueScreen.this.font, line, x + 16, row, ink, false);
                row += 10;
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            if (this.id.isEmpty()) {
                output.add(net.minecraft.client.gui.narration.NarratedElementType.TITLE, Component.translatable("talk_ui.jjkfruits.leave"));
            } else {
                defaultButtonNarrationText(output);
            }
        }
    }
}
