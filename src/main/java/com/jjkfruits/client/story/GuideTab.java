package com.jjkfruits.client.story;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A paper bookmark sticking out above the guide book. */
final class GuideTab extends AbstractButton {
    final int icon;
    private final boolean label;
    private final boolean selected;
    private final Runnable action;

    GuideTab(int x, int y, int width, int height, int icon, Component message, boolean label, boolean selected, Runnable action) {
        super(x, y, width, height, message);
        this.icon = icon;
        this.label = label;
        this.selected = selected;
        this.action = action;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        this.action.run();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        boolean lit = isHovered() || isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        int x = getX();
        int y = getY() + (this.selected ? 0 : lit ? 1 : 3);
        int r = getRight();
        int b = getBottom() + (this.selected ? 5 : -2);
        g.fill(x + 1, y, r - 1, b, 0xFF5A4126);
        g.fill(x, y + 1, r, b, 0xFF5A4126);
        g.fill(x + 1, y + 1, r - 1, b, this.selected ? 0xFFEADCB9 : lit ? 0xFFDCCB9F : 0xFFBFA978);
        StoryArt.icon(g, this.icon, x + (this.label ? 5 : (this.width - 16) / 2), y + 1, -1);
        if (this.label) {
            g.text(Minecraft.getInstance().font, this.message, x + 24, y + 5, this.selected || lit ? StoryArt.INK : 0xFF513C25, false);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
