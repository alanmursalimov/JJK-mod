package com.jjkfruits.client.story;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** The buttons of the story screens: ink on paper in the book, glass on the start screen. */
class StoryButton extends AbstractButton {
    enum Look { PAPER, WARM, COLD, QUIET }

    private static final long ARMED_MILLIS = 4000;

    /** Stays the same when the screen is rebuilt, so the keyboard focus can be put back. */
    final String key;
    private final Look look;
    private final Runnable action;
    private final Component label;
    /** Asked on the first press; only a second press runs the action. */
    private @Nullable Component question;
    private long armedAt = Long.MIN_VALUE / 2;

    StoryButton(String key, int x, int y, int width, int height, Component label, Look look, Runnable action) {
        super(x, y, width, height, label);
        this.key = key;
        this.look = look;
        this.action = action;
        this.label = label;
    }

    StoryButton asking(Component question) {
        this.question = question;
        return this;
    }

    static int widthFor(Font font, Component label) {
        return Math.max(44, font.width(label) + 14);
    }

    private boolean armed() {
        return this.question != null && Util.getMillis() - this.armedAt < ARMED_MILLIS;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        if (this.question != null && !armed()) {
            this.armedAt = Util.getMillis();
            setMessage(this.question);
            return;
        }
        this.action.run();
    }

    /** Pointed at with the mouse, or focused while the player uses the keyboard. */
    boolean lit() {
        return this.active && (isHovered() || isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard());
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        boolean armed = armed();
        if (this.question != null && !armed && this.message == this.question) {
            setMessage(this.label);
        }
        boolean lit = lit();
        int x = getX();
        int y = getY();
        int r = getRight();
        int b = getBottom();
        int fill;
        int rim;
        int ink;
        switch (this.look) {
            case PAPER -> {
                fill = armed ? 0xFF9A2F22 : lit ? 0xFF54402C : 0xFFF3E8CB;
                rim = armed ? 0xFF5E1A12 : 0xFF6B4A2C;
                ink = armed || lit ? 0xFFFFF3D8 : StoryArt.INK;
            }
            case WARM -> {
                fill = lit ? 0xF0FFD59A : 0xB0452838;
                rim = 0xFFFFD59A;
                ink = lit ? 0xFF43242E : 0xFFFFF0D8;
            }
            case COLD -> {
                fill = lit ? 0xF09BE0FF : 0xB00E1E3E;
                rim = 0xFF9BE0FF;
                ink = lit ? 0xFF0B1630 : 0xFFE4F6FF;
            }
            default -> {
                fill = lit ? 0xB0202030 : 0x70101018;
                rim = lit ? 0xFFFFFFFF : 0x80FFFFFF;
                ink = lit ? 0xFFFFFFFF : 0xFFD8D8E0;
            }
        }
        if (!this.active) {
            fill = this.look == Look.PAPER ? 0x40F3E8CB : 0x60101018;
            rim = this.look == Look.PAPER ? 0x806B4A2C : 0x60FFFFFF;
            ink = this.look == Look.PAPER ? StoryArt.FADED : 0xFF9A9AA6;
        }
        g.fill(x + 1, y + 1, r - 1, b - 1, fill);
        // rim with open corners
        g.fill(x + 1, y, r - 1, y + 1, rim);
        g.fill(x + 1, b - 1, r - 1, b, rim);
        g.fill(x, y + 1, x + 1, b - 1, rim);
        g.fill(r - 1, y + 1, r, b - 1, rim);
        Font font = Minecraft.getInstance().font;
        Component text = this.message;
        int w = font.width(text);
        int room = this.width - 4;
        if (w > room) {
            float s = (float) room / w;
            StoryArt.text(g, font, text, x + this.width / 2.0F, y + (this.height - 8 * s) / 2.0F, s, true, ink, false);
        } else {
            g.text(font, text, x + (this.width - w) / 2, y + (this.height - 8) / 2, ink, false);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
