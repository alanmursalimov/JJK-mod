package com.jjkfruits.client.story;

import com.jjkfruits.JJKFruits;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Textures and small drawing helpers shared by the start screen and the guide book. */
final class StoryArt {
    static final Identifier GLOW = tex("glow");
    static final Identifier PAPER = tex("paper");
    static final Identifier PAGE_EDGE = tex("page_edge");
    static final Identifier COVER = tex("cover");
    static final Identifier DIVIDER = tex("divider");
    private static final Identifier ICONS = tex("icons");
    /** Icons in the sheet, left to right. */
    static final int ICON_DONE = 5;
    static final int ICON_LOCK = 6;
    private static final int ICON_COUNT = 7;

    static final int INK = 0xFF3A2A1C;
    static final int FADED = 0xFF765F41;
    static final int RED = 0xFF9A2F22;

    private StoryArt() {
    }

    static Identifier tex(String name) {
        return JJKFruits.id("textures/gui/story/" + name + ".png");
    }

    static int alpha(int rgb, float a) {
        return Mth.clamp((int) (a * 255.0F), 0, 255) << 24 | rgb & 0xFFFFFF;
    }

    static float smooth(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /** A power's colour, darkened until it can be read on paper. */
    static int onPaper(int rgb) {
        float r = (rgb >> 16 & 255) / 255.0F;
        float g = (rgb >> 8 & 255) / 255.0F;
        float b = (rgb & 255) / 255.0F;
        float lum = 0.30F * r + 0.59F * g + 0.11F * b;
        float k = lum > 0.32F ? 0.32F / lum : 1.0F;
        return 0xFF000000 | (int) (r * k * 255) << 16 | (int) (g * k * 255) << 8 | (int) (b * k * 255);
    }

    /** Soft round light. */
    static void glow(GuiGraphicsExtractor g, float x, float y, float radius, int argb) {
        if (argb >>> 24 == 0 || radius <= 0.0F) {
            return;
        }
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(radius / 16.0F, radius / 16.0F);
        g.blit(RenderPipelines.GUI_TEXTURED, GLOW, -16, -16, 0.0F, 0.0F, 32, 32, 32, 32, argb);
        pose.popMatrix();
    }

    static void icon(GuiGraphicsExtractor g, int icon, int x, int y, int argb) {
        g.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, icon * 16.0F, 0.0F, 16, 16, ICON_COUNT * 16, 16, argb);
    }

    /** Stretches a 48x48 texture with 16 pixel corners over the rectangle. */
    static void nineSlice(GuiGraphicsExtractor g, Identifier id, int x, int y, int w, int h) {
        int[] xs = {x, x + 16, x + w - 16};
        int[] ys = {y, y + 16, y + h - 16};
        int[] ws = {16, w - 32, 16};
        int[] hs = {16, h - 32, 16};
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                g.blit(RenderPipelines.GUI_TEXTURED, id, xs[i], ys[j], i * 16.0F, j * 16.0F, ws[i], hs[j], 16, 16, 48, 48);
            }
        }
    }

    static void paper(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, PAPER, x, y, x, y, w, h, 256, 256);
    }

    /** Text at any size; x and y are the top left (or top centre) corner. */
    static void text(GuiGraphicsExtractor g, Font font, Component text, float x, float y, float scale, boolean centred, int argb, boolean shadow) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);
        g.text(font, text, centred ? -font.width(text) / 2 : 0, 0, argb, shadow);
        pose.popMatrix();
    }
}
