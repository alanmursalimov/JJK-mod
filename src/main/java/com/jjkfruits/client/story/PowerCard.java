package com.jjkfruits.client.story;

import com.jjkfruits.core.Sorcerer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** One power in the grid of the guide book: a drop of coloured energy, its name and who has it. */
final class PowerCard extends AbstractButton {
    final Sorcerer power;
    private final Component name;
    private final Component state;
    private final boolean mine;
    private final boolean taken;
    /** One of its quests is running. */
    private final boolean walking;
    private final Runnable action;

    PowerCard(int width, int height, Sorcerer power, Component name, Component state, boolean mine, boolean taken, boolean walking, Runnable action) {
        super(0, 0, width, height, Component.empty().append(name).append(", ").append(state));
        this.power = power;
        this.name = name;
        this.state = state;
        this.mine = mine;
        this.taken = taken;
        this.walking = walking;
        this.action = action;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        this.action.run();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        Font font = Minecraft.getInstance().font;
        boolean lit = isHovered() || isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        int x = getX();
        int y = getY();
        int r = getRight();
        int b = getBottom();
        int ink = StoryArt.onPaper(this.power.color);
        g.fill(x, y, r, b, this.mine ? ink : lit ? 0xFF6B4A2C : 0x906B4A2C);
        g.fill(x + 1, y + 1, r - 1, b - 1, lit ? 0xFFFBF3DC : this.taken ? 0xFFD3C39C : 0xFFEFE2C0);
        // the drop: dark bowl, coloured light; pulses while a quest for it runs
        int cx = x + 11;
        int cy = y + this.height / 2;
        g.fill(cx - 7, cy - 6, cx + 7, cy + 6, 0xFF1C1624);
        g.fill(cx - 6, cy - 7, cx + 6, cy + 7, 0xFF1C1624);
        float pulse = this.walking || lit ? 0.5F + 0.5F * Mth.sin(Util.getMillis() / 260.0F) : 0.4F;
        float strength = this.taken ? 0.45F : 1.0F;
        StoryArt.glow(g, cx, cy, 7.0F + 1.5F * pulse, StoryArt.alpha(this.power.color, strength));
        StoryArt.glow(g, cx, cy, 5.0F, StoryArt.alpha(this.power.color, strength));
        StoryArt.glow(g, cx, cy, 2.5F + pulse, StoryArt.alpha(0xFFFFFF, 0.8F * strength));
        int tx = x + 21;
        int room = r - tx - 2;
        line(g, font, this.name, tx, y + 4, room, this.taken ? StoryArt.FADED : ink);
        line(g, font, this.state, tx, y + 14, room, this.mine ? StoryArt.INK : StoryArt.FADED);
    }

    /** One line, cut off with dots when it is too long (the tooltip has all of it). */
    private static void line(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int room, int color) {
        if (font.width(text) <= room) {
            g.text(font, text, x, y, color, false);
        } else {
            g.text(font, font.plainSubstrByWidth(text.getString(), room - font.width("..")) + "..", x, y, color, false);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
