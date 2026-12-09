package com.jjkfruits.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * The character ring: opened by a long press of the use key. One segment per character (owned fruits, and borrowed
 * powers with a gold rim). The mouse direction from the centre picks a segment; releasing the use key or clicking
 * selects it, Escape cancels. The game keeps running underneath.
 *
 * The ring itself is baked into textures (anti-aliased, any GUI scale): one base texture with every segment and one
 * highlight overlay per hovered segment (two of them cross-fade). Icons and text are drawn on top.
 */
public final class CharacterRingScreen extends Screen {
    private static final int OPEN_TICKS = 4;
    private static final int BASE_BODY = 0x0B0812;
    private static final int GOLD = 0xFFD94A;

    private static int counter;

    // ---- model
    private final List<Sorcerer> members = new ArrayList<>();
    private final List<Boolean> borrowed = new ArrayList<>();
    private final List<ItemStack> icons = new ArrayList<>();
    private final List<Component> shortNames = new ArrayList<>();
    private int current = -1;

    // ---- layout (gui units, relative to the centre)
    private int cx;
    private int cy;
    private float rOut;
    private float rIn;
    private float rCentre;
    private int extent;
    private int texelsPerUnit;
    private int texSize;
    /** Per texel: distance from the centre (gui units) and clockwise angle from up (radians). */
    private float[] radiusMap = new float[0];
    private float[] angleMap = new float[0];

    // ---- textures
    private final int id = counter++;
    private @Nullable RingTexture base;
    private @Nullable Identifier baseId;
    private final Overlay[] overlays = {new Overlay(), new Overlay()};
    private int liveOverlay;

    // ---- state
    private int hover = -1;
    private int openTicks;
    private long lastFrame;
    private boolean finished;

    public CharacterRingScreen() {
        super(Component.translatable("ring.jjkfruits.title"));
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void init() {
        CursedData data = CursedData.get(this.minecraft.player);
        this.members.clear();
        this.borrowed.clear();
        this.icons.clear();
        this.shortNames.clear();
        this.members.addAll(CharacterSelection.members(data));
        Sorcerer cur = CharacterSelection.current(data);
        this.current = cur == null ? -1 : this.members.indexOf(cur);
        for (Sorcerer s : this.members) {
            this.borrowed.add(CharacterSelection.isBorrowed(data, s));
            CursedFruitItem fruit = CursedFruitItem.of(s);
            this.icons.add(fruit == null ? ItemStack.EMPTY : new ItemStack(fruit));
            this.shortNames.add(Component.translatable("ring.jjkfruits.short." + s.key()));
        }

        this.cx = this.width / 2;
        this.cy = this.height / 2;
        this.rOut = Mth.clamp(Math.min(this.width, this.height) * 0.40F, 56.0F, 125.0F);
        this.rIn = this.rOut * 0.50F;
        this.rCentre = this.rIn - 5.0F;
        this.extent = (int) Math.ceil(this.rOut + 12.0F);
        double guiScale = this.minecraft.getWindow().getGuiScale();
        this.texelsPerUnit = Mth.clamp((int) Math.round(guiScale), 1, 3);
        this.texSize = this.extent * 2 * this.texelsPerUnit;

        buildPolarMaps();
        releaseTextures();
        this.base = new RingTexture("jjkfruits ring base", this.texSize);
        this.baseId = JJKFruits.id("ring/base_" + this.id);
        bakeBase(this.base);
        this.minecraft.getTextureManager().register(this.baseId, this.base);
        for (int i = 0; i < this.overlays.length; i++) {
            Overlay o = this.overlays[i];
            o.reset();
            o.texture = new RingTexture("jjkfruits ring glow " + i, this.texSize);
            o.textureId = JJKFruits.id("ring/glow_" + this.id + "_" + i);
            this.minecraft.getTextureManager().register(o.textureId, o.texture);
        }
        this.hover = -1;
        this.lastFrame = System.currentTimeMillis();
    }

    private void buildPolarMaps() {
        int size = this.texSize;
        float k = this.texelsPerUnit;
        this.radiusMap = new float[size * size];
        this.angleMap = new float[size * size];
        for (int y = 0; y < size; y++) {
            float dy = (y + 0.5F) / k - this.extent;
            for (int x = 0; x < size; x++) {
                float dx = (x + 0.5F) / k - this.extent;
                int idx = y * size + x;
                this.radiusMap[idx] = (float) Math.sqrt(dx * dx + dy * dy);
                double theta = Math.atan2(dx, -dy);
                this.angleMap[idx] = (float) (theta < 0 ? theta + Math.PI * 2 : theta);
            }
        }
    }

    private void releaseTextures() {
        if (this.baseId != null) {
            this.minecraft.getTextureManager().release(this.baseId);
            this.baseId = null;
            this.base = null;
        }
        for (Overlay o : this.overlays) {
            if (o.textureId != null) {
                this.minecraft.getTextureManager().release(o.textureId);
            }
            o.texture = null;
            o.textureId = null;
            o.reset();
        }
    }

    @Override
    public void removed() {
        releaseTextures();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public void tick() {
        this.openTicks++;
        if (this.minecraft.player == null || !this.minecraft.player.isAlive()) {
            onClose();
            return;
        }
        // the key may have been released without us seeing the event
        if (this.openTicks > 2 && !JJKClient.useHeld(this.minecraft) && !this.finished) {
            confirm();
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (JJKClient.USE.matches(event)) {
            confirm();
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (JJKClient.USE.matchesMouse(event)) {
            confirm();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            updateHover(event.x(), event.y(), false);
            confirm();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void confirm() {
        if (this.finished) {
            return;
        }
        this.finished = true;
        if (this.hover >= 0 && this.hover < this.members.size() && this.minecraft.player != null) {
            Sorcerer s = this.members.get(this.hover);
            CursedData data = CursedData.get(this.minecraft.player);
            CharacterSelection.select(data, s);
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 0.45F));
            this.minecraft.player.sendOverlayMessage(Component.translatable("ring.jjkfruits.name." + s.key()).withColor(s.color));
        }
        onClose();
    }

    // ------------------------------------------------------------------ hover

    private void updateHover(double mouseX, double mouseY, boolean sound) {
        int n = this.members.size();
        double dx = mouseX - this.cx;
        double dy = mouseY - this.cy;
        double dist = Math.sqrt(dx * dx + dy * dy);
        int found = -1;
        if (n > 0 && dist >= Math.max(10.0F, this.rIn * 0.35F)) {
            double theta = Math.atan2(dx, -dy);
            if (theta < 0) {
                theta += Math.PI * 2;
            }
            double span = Math.PI * 2 / n;
            found = (int) Math.floor((theta + span / 2) / span) % n;
        }
        if (found != this.hover) {
            this.hover = found;
            changeHighlight(found);
            if (found >= 0 && sound) {
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.9F, 0.2F));
            }
        }
    }

    private void changeHighlight(int segment) {
        Overlay live = this.overlays[this.liveOverlay];
        live.target = 0.0F;
        if (segment < 0) {
            return;
        }
        this.liveOverlay ^= 1;
        Overlay next = this.overlays[this.liveOverlay];
        next.segment = segment;
        next.alpha = 0.0F;
        next.target = 1.0F;
        bakeOverlay(next, segment);
    }

    private float highlightOf(int segment) {
        float a = 0.0F;
        for (Overlay o : this.overlays) {
            if (o.segment == segment && o.texture != null) {
                a = Math.max(a, o.alpha);
            }
        }
        return a;
    }

    // ------------------------------------------------------------------ rendering

    private float progress(float partial) {
        return Mth.clamp((this.openTicks + partial) / OPEN_TICKS, 0.0F, 1.0F);
    }

    private static float easeOut(float t) {
        float u = 1.0F - t;
        return 1.0F - u * u * u;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        float p = easeOut(progress(partial));
        int top = (int) (0x42 * p) << 24;
        int bottom = (int) (0x70 * p) << 24;
        g.fillGradient(0, 0, this.width, this.height, top, bottom);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        if (this.base == null || this.baseId == null) {
            return;
        }
        long now = System.currentTimeMillis();
        float dt = Mth.clamp((now - this.lastFrame) / 1000.0F, 0.0F, 0.1F);
        this.lastFrame = now;

        var mouse = this.minecraft.mouseHandler;
        updateHover(mouse.getScaledXPos(this.minecraft.getWindow()), mouse.getScaledYPos(this.minecraft.getWindow()), true);
        for (Overlay o : this.overlays) {
            float step = dt / 0.10F;
            o.alpha = o.alpha < o.target ? Math.min(o.target, o.alpha + step) : Math.max(o.target, o.alpha - step * 1.4F);
        }

        float p = easeOut(progress(partial));
        float scale = 0.80F + 0.20F * p;
        int alpha = Mth.clamp((int) (p * 255.0F), 0, 255);
        int tint = alpha << 24 | 0xFFFFFF;

        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(this.cx, this.cy);
        pose.scale(scale, scale);

        // ring + highlights
        int e = this.extent;
        g.blit(RenderPipelines.GUI_TEXTURED, this.baseId, -e, -e, 0, 0, e * 2, e * 2, this.texSize, this.texSize, this.texSize, this.texSize, tint);
        for (Overlay o : this.overlays) {
            if (o.texture != null && o.textureId != null && o.alpha > 0.01F && o.segment >= 0) {
                int a = (int) (o.alpha * p * 255.0F);
                g.blit(RenderPipelines.GUI_TEXTURED, o.textureId, -e, -e, 0, 0, e * 2, e * 2, this.texSize, this.texSize, this.texSize, this.texSize, a << 24 | 0xFFFFFF);
            }
        }

        if (p > 0.3F) {
            drawSegmentContents(g, p);
            drawCentre(g, p);
        }
        pose.popMatrix();

        if (p > 0.5F) {
            Component hint = Component.translatable("ring.jjkfruits.hint", JJKClient.USE.getTranslatedKeyMessage());
            int ha = (int) (p * 0.75F * 255.0F);
            g.centeredText(this.font, hint, this.cx, this.cy + (int) (this.rOut * scale) + 16, ha << 24 | 0xB0B0C0);
        }
    }

    private float iconScale() {
        float s = Mth.clamp(this.rOut / 105.0F, 0.65F, 1.0F);
        return this.members.size() > 10 ? s * 0.85F : s;
    }

    private void drawSegmentContents(GuiGraphicsExtractor g, float p) {
        int n = this.members.size();
        var pose = g.pose();
        float rm = (this.rIn + this.rOut) / 2.0F;
        float is = iconScale();
        float labelScale = Math.max(0.6F, 0.8F * is);
        int textAlpha = Mth.clamp((int) (p * 255.0F), 8, 255);
        for (int i = 0; i < n; i++) {
            double ang = Math.PI * 2 * i / n;
            float px = (float) (Math.sin(ang) * rm);
            float py = (float) (-Math.cos(ang) * rm);
            float h = highlightOf(i);
            float sc = is * (1.0F + 0.25F * h);
            boolean isBorrowed = this.borrowed.get(i);

            pose.pushMatrix();
            pose.translate(px, py - 4.0F * is);
            pose.scale(sc, sc);
            g.item(this.icons.get(i), -8, -8);
            pose.popMatrix();

            Sorcerer s = this.members.get(i);
            int rgb = h > 0.5F ? 0xFFFFFF : isBorrowed ? 0xE8D98A : 0xB4B4C4;
            if (h > 0.5F) {
                rgb = blend(0xFFFFFF, s.color, 0.25F);
            }
            pose.pushMatrix();
            pose.translate(px, py + (9.0F + 3.0F * h) * is);
            pose.scale(labelScale, labelScale);
            g.centeredText(this.font, this.shortNames.get(i), 0, -4, textAlpha << 24 | rgb);
            pose.popMatrix();

            if (i == this.current) {
                // the selected character: a small marker on the inner edge of its segment
                float mr = this.rIn + 6.0F;
                int mx = Math.round((float) (Math.sin(ang) * mr));
                int my = Math.round((float) (-Math.cos(ang) * mr));
                g.fill(mx - 3, my - 3, mx + 3, my + 3, (textAlpha * 3 / 4) << 24);
                g.fill(mx - 2, my - 2, mx + 2, my + 2, textAlpha << 24 | 0xFFFFFF);
            }
        }
    }

    private void drawCentre(GuiGraphicsExtractor g, float p) {
        int n = this.members.size();
        int shown = this.hover >= 0 ? this.hover : this.current;
        if (n == 0 || shown < 0) {
            return;
        }
        Sorcerer s = this.members.get(shown);
        CursedData data = CursedData.get(this.minecraft.player);
        int a = Mth.clamp((int) (p * 255.0F), 8, 255) << 24;
        float rc = this.rCentre;
        float maxW = rc * 1.6F;
        var pose = g.pose();

        // full name, big, in the character's colour
        Component name = Component.translatable("ring.jjkfruits.name." + s.key());
        drawFitted(g, name, 0, -0.30F * rc, maxW, 1.5F, a | s.color);

        // accent line
        int lw = (int) (rc * 0.5F);
        int ly = Math.round(-0.02F * rc);
        g.fill(-lw, ly, lw, ly + 1, a & 0xA0000000 | s.color);

        // technique count + domain
        int count = CharacterSelection.ownTechniqueCount(data, s);
        Component techniques = Component.translatable(count == 1 ? "ring.jjkfruits.technique_one" : "ring.jjkfruits.techniques", count);
        drawFitted(g, techniques, 0, 0.20F * rc, maxW, 0.85F, a | 0xC8C8D8);
        Technique domain = Techniques.domainOf(s);
        Component dom = domain == null
            ? Component.translatable("ring.jjkfruits.no_domain")
            : Component.translatable("ring.jjkfruits.domain", domain.name());
        drawFitted(g, dom, 0, 0.42F * rc, maxW, 0.8F, a | (domain == null ? 0x80808C : 0xE0C870));

        // small tag above the name
        Component tag = null;
        int tagColor = 0xA0A0B0;
        if (this.borrowed.get(shown)) {
            tag = Component.translatable("ring.jjkfruits.borrowed");
            tagColor = GOLD;
        } else if (this.hover < 0 || this.hover == this.current) {
            tag = Component.translatable("ring.jjkfruits.selected");
        }
        if (tag != null) {
            drawFitted(g, tag, 0, -0.62F * rc, maxW, 0.7F, a | tagColor);
        }
    }

    private void drawFitted(GuiGraphicsExtractor g, Component text, float x, float y, float maxWidth, float baseScale, int color) {
        int w = Math.max(1, this.font.width(text));
        float sc = Math.min(baseScale, maxWidth / w);
        sc = Math.max(sc, 0.35F);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(sc, sc);
        g.text(this.font, text, -w / 2, -4, color, true);
        pose.popMatrix();
    }

    private static int blend(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int gr = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return r << 16 | gr << 8 | bl;
    }

    // ------------------------------------------------------------------ texture baking

    /** Texture with linear filtering and edge clamping. */
    private static final class RingTexture extends DynamicTexture {
        RingTexture(String label, int size) {
            super(label, size, size, true);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    private static final class Overlay {
        @Nullable RingTexture texture;
        @Nullable Identifier textureId;
        int segment = -1;
        float alpha;
        float target;

        void reset() {
            this.segment = -1;
            this.alpha = 0.0F;
            this.target = 0.0F;
        }
    }

    /** Layered "over" compositing of straight-alpha colours. */
    private static final class Px {
        float r;
        float g;
        float b;
        float a;

        void clear() {
            this.r = this.g = this.b = this.a = 0.0F;
        }

        void over(int rgb, float alpha) {
            if (alpha <= 0.0F) {
                return;
            }
            float sr = ((rgb >> 16) & 0xFF) / 255.0F;
            float sg = ((rgb >> 8) & 0xFF) / 255.0F;
            float sb = (rgb & 0xFF) / 255.0F;
            float outA = alpha + this.a * (1.0F - alpha);
            this.r = (sr * alpha + this.r * this.a * (1.0F - alpha)) / outA;
            this.g = (sg * alpha + this.g * this.a * (1.0F - alpha)) / outA;
            this.b = (sb * alpha + this.b * this.a * (1.0F - alpha)) / outA;
            this.a = outA;
        }

        int argb() {
            int ia = Mth.clamp(Math.round(this.a * 255.0F), 0, 255);
            int ir = Mth.clamp(Math.round(this.r * 255.0F), 0, 255);
            int ig = Mth.clamp(Math.round(this.g * 255.0F), 0, 255);
            int ib = Mth.clamp(Math.round(this.b * 255.0F), 0, 255);
            return ia << 24 | ir << 16 | ig << 8 | ib;
        }
    }

    private static float cov(float signedDistance, float aa) {
        return Mth.clamp(signedDistance / aa + 0.5F, 0.0F, 1.0F);
    }

    /** Distance (gui units) from the point to the nearest side edge of the wedge it lies in (positive inside). */
    private static float edgeDistance(float r, double theta, int n, int seg) {
        double span = Math.PI * 2 / n;
        double centre = span * seg;
        double d = Math.abs(theta - centre);
        if (d > Math.PI) {
            d = Math.PI * 2 - d;
        }
        double inside = span / 2 - d;
        return (float) (r * Math.sin(Math.min(Math.max(inside, 0.0), Math.PI / 2)));
    }

    private void bakeBase(RingTexture tex) {
        NativeImage img = tex.getPixels();
        int n = this.members.size();
        int size = this.texSize;
        float k = this.texelsPerUnit;
        float aa = 1.0F / k;
        float gap = n >= 2 ? 1.6F : 0.0F;
        double span = n > 0 ? Math.PI * 2 / n : Math.PI * 2;
        Px px = new Px();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int idx = y * size + x;
                float r = this.radiusMap[idx];
                px.clear();
                if (r <= this.rOut + 1.0F && r >= this.rCentre - 3.0F) {
                    if (r >= this.rIn - 1.0F && n > 0) {
                        double theta = this.angleMap[idx];
                        int seg = (int) Math.floor((theta + span / 2) / span) % n;
                        float cr = cov(Math.min(r - this.rIn, this.rOut - r), aa);
                        float ca = n >= 2 ? cov(edgeDistance(r, theta, n, seg) - gap, aa) : 1.0F;
                        float c = cr * ca;
                        if (c > 0.0F) {
                            Sorcerer s = this.members.get(seg);
                            boolean isBorrowed = this.borrowed.get(seg);
                            float t = Mth.clamp((r - this.rIn) / (this.rOut - this.rIn), 0.0F, 1.0F);
                            int accent = s.color;
                            px.over(BASE_BODY, c * (0.74F + 0.10F * t));
                            px.over(accent, c * 0.30F * t * t * t);
                            // thin accent line on the inner edge
                            px.over(isBorrowed ? GOLD : accent, c * cov(this.rIn + 1.3F - r, aa) * (isBorrowed ? 0.75F : 0.40F));
                            // accent rim on the outer edge
                            px.over(isBorrowed ? GOLD : accent, c * cov(r - (this.rOut - 2.4F), aa) * 0.95F);
                            if (isBorrowed) {
                                // second, thin gold line just inside the rim
                                px.over(GOLD, c * cov(1.0F - Math.abs(r - (this.rOut - 5.0F)), aa) * 0.45F);
                            }
                        }
                    }
                    if (r <= this.rCentre) {
                        float c = cov(this.rCentre - r, aa);
                        px.over(0x07050B, c * 0.90F);
                        px.over(0x2A2438, c * 0.18F * (r / this.rCentre));
                    } else if (r <= this.rCentre + 3.0F) {
                        // thin pale ring around the centre disc
                        px.over(0xFFFFFF, cov(1.0F - Math.abs(r - (this.rCentre - 0.6F)), aa) * 0.14F);
                    }
                }
                img.setPixel(x, y, px.argb());
            }
        }
        tex.upload();
    }

    private void bakeOverlay(Overlay o, int segment) {
        RingTexture tex = o.texture;
        if (tex == null || this.members.isEmpty()) {
            return;
        }
        NativeImage img = tex.getPixels();
        int n = this.members.size();
        int size = this.texSize;
        float k = this.texelsPerUnit;
        float aa = 1.0F / k;
        float gap = n >= 2 ? 1.6F : 0.0F;
        double span = Math.PI * 2 / n;
        double centreAngle = span * segment;
        Sorcerer s = this.members.get(segment);
        boolean isBorrowed = this.borrowed.get(segment);
        int accent = s.color;
        int hot = isBorrowed ? blend(GOLD, 0xFFFFFF, 0.4F) : blend(accent, 0xFFFFFF, 0.45F);
        float glow = this.extent - this.rOut;
        Px px = new Px();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int idx = y * size + x;
                float r = this.radiusMap[idx];
                px.clear();
                if (r <= this.extent && r >= this.rCentre - 4.0F) {
                    double theta = this.angleMap[idx];
                    if (r >= this.rIn - 1.0F) {
                        int seg = (int) Math.floor((theta + span / 2) / span) % n;
                        if (seg == segment) {
                            float ed = n >= 2 ? edgeDistance(r, theta, n, seg) : 99.0F;
                            if (r <= this.rOut + 1.0F) {
                                float cr = cov(Math.min(r - this.rIn, this.rOut - r), aa);
                                float ca = n >= 2 ? cov(ed - gap, aa) : 1.0F;
                                float c = cr * ca;
                                float t = Mth.clamp((r - this.rIn) / (this.rOut - this.rIn), 0.0F, 1.0F);
                                px.over(accent, c * (0.26F + 0.16F * t));
                                px.over(0xFFFFFF, c * 0.07F * t);
                                px.over(hot, c * cov(r - (this.rOut - 3.4F), aa) * 1.0F);
                                px.over(hot, c * cov(this.rIn + 1.6F - r, aa) * 0.85F);
                                // soft glow along the side edges
                                px.over(accent, c * Mth.clamp(1.0F - (ed - gap) / 5.0F, 0.0F, 1.0F) * 0.18F);
                            } else {
                                // outer glow
                                float f = 1.0F - (r - this.rOut) / glow;
                                float side = Mth.clamp(ed / 7.0F, 0.0F, 1.0F);
                                px.over(isBorrowed ? GOLD : accent, f * f * 0.55F * side);
                            }
                        }
                    } else if (r <= this.rCentre) {
                        // faint tint of the centre disc
                        px.over(accent, cov(this.rCentre - r, aa) * 0.10F);
                    }
                    if (r <= this.rCentre + 0.5F && r >= this.rCentre - 3.0F) {
                        // pointer arc on the centre ring, facing the hovered segment
                        double d = Math.abs(theta - centreAngle);
                        if (d > Math.PI) {
                            d = Math.PI * 2 - d;
                        }
                        float arc = (float) Mth.clamp(1.0 - d / 0.5, 0.0, 1.0);
                        float band = cov(Math.min(r - (this.rCentre - 3.0F), this.rCentre + 0.5F - r), aa);
                        px.over(hot, band * arc * arc * (3.0F - 2.0F * arc));
                    }
                }
                img.setPixel(x, y, px.argb());
            }
        }
        tex.upload();
    }
}
