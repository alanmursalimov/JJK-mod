package com.jjkfruits.client;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Technique;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** Cursed energy bar and the selected technique, bottom right. Also draws screen flashes. */
public final class CursedHud {
    private CursedHud() {
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        ScreenFx.renderFlash(g, delta);
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.isSorcerer()) {
            return;
        }
        Font font = mc.font;
        int w = 92;
        int right = g.guiWidth() - 8;
        int x = right - w;
        int y = g.guiHeight() - 34;
        java.util.List<com.jjkfruits.core.Sorcerer> owned = data.owned();
        int barColor = owned.size() > 1 ? 0xFFB060FF : owned.isEmpty() ? 0xFFF2F2F2 : 0xFF000000 | owned.get(0).color;
        float frac = Math.max(0.0F, Math.min(1.0F, data.energy / data.maxEnergy()));

        // energy bar (not for Toji alone: he has no cursed energy)
        if (com.jjkfruits.core.SharedTechniques.hasCursedEnergy(data)) {
            g.fill(x - 1, y - 1, x + w + 1, y + 6, 0xC0000000);
            g.fill(x, y, x + (int) (w * frac), y + 5, barColor);
            g.fill(x, y, x + (int) (w * frac), y + 1, 0x60FFFFFF);
            Component energy = Component.translatable("hud.jjkfruits.energy", (int) data.energy);
            g.text(font, energy, right - font.width(energy), y - 10, 0xFFDDDDDD, true);
        }

        // selected technique + cooldown
        Technique t = JJKClient.selectedTechnique(data);
        if (t != null) {
            long now = player.level().getGameTime();
            Component name = Component.empty().append(t.name()).withColor(t.owner.color | 0xFF000000);
            long cd = data.cooldownEnd(t.id) - now;
            Component status = null;
            int statusColor = 0xFFAAAAAA;
            if (cd > 0) {
                status = Component.literal((cd + 19) / 20 + "s");
            } else if (t.isToggle() && t.isToggledOn(data)) {
                status = Component.translatable("hud.jjkfruits.on");
                statusColor = 0xFF7CFC7C;
            }
            // Right-aligned: [name] [status]
            int statusW = status == null ? 0 : font.width(status) + 4;
            int nameX = right - statusW - font.width(name);
            g.text(font, name, nameX, y + 9, 0xFFFFFFFF, true);
            if (status != null) {
                g.text(font, status, right - font.width(status), y + 9, statusColor, true);
            }
        }
        // selected character (name in its colour) + one small pip per fruit (owned: solid; borrowed, e.g. Hakari's
        // jackpot: blinking with a gold rim)
        java.util.List<com.jjkfruits.core.Sorcerer> borrowed = data.borrowed();
        int pips = owned.size() + borrowed.size();
        int py = y + 20;
        int nameW = 0;
        com.jjkfruits.core.Sorcerer chosen = CharacterSelection.current(data);
        if (chosen != null) {
            Component who = Component.translatable("ring.jjkfruits.name." + chosen.key());
            nameW = font.width(who);
            g.text(font, who, right - nameW, py - 2, 0xFF000000 | chosen.color, true);
            nameW += 5;
        }
        if (pips > 1 || !borrowed.isEmpty()) {
            int px = right - nameW - pips * 6 + 1;
            for (com.jjkfruits.core.Sorcerer s : owned) {
                g.fill(px - 1, py - 1, px + 5, py + 5, s == chosen ? 0xFFFFFFFF : 0xC0000000);
                g.fill(px, py, px + 4, py + 4, 0xFF000000 | s.color);
                px += 6;
            }
            boolean blink = (player.tickCount / 8) % 2 == 0;
            for (com.jjkfruits.core.Sorcerer s : borrowed) {
                g.fill(px - 1, py - 1, px + 5, py + 5, blink ? 0xFFFFD94A : s == chosen ? 0xFFFFFFFF : 0xC0000000);
                g.fill(px, py, px + 4, py + 4, 0xFF000000 | s.color);
                px += 6;
            }
        }
        long burn = data.cooldownEnd(CursedPowers.BURNOUT) - player.level().getGameTime();
        if (burn > 0) {
            Component b = Component.translatable("hud.jjkfruits.burnout", (burn + 19) / 20);
            g.text(font, b, right - font.width(b), y - 20, 0xFF888888, true);
        }
    }
}
