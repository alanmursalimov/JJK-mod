package com.jjkfruits.chars.nanami.client;

import java.util.ArrayList;
import java.util.List;

import com.jjkfruits.chars.nanami.NanamiAim;
import com.jjkfruits.chars.nanami.NanamiRatio;
import com.jjkfruits.client.JJKClient;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.common.NeoForge;

import static com.jjkfruits.chars.nanami.client.RatioRenderer.argb;

/**
 * Client-side setup for Nanami, everything drawn as glowing lines (see {@link RatioRenderer}), on your own screen only:
 * <ul>
 * <li>The Ratio Technique: the living thing you look at (8 blocks) gets a thick yellow band at its 7:3 point, the
 * hit window around it, a 10-part ruler at its side (7 parts above the line, 3 below) and a diamond on the weak point.
 * The diamond fills when your crosshair is on the line (that hit will crit); before every third hit the band turns
 * white and gold and pulses. A weak-point crit flashes the band white and cuts a line across the target.</li>
 * <li>The aim preview of the selected technique: the 5x5 square Collapse will break (or its ring at the end of its
 * reach), and the Machete Slash cone in front of you.</li>
 * </ul>
 */
public final class NanamiClient {
    private static final int YELLOW = NanamiRatio.WEAK_POINT_COLOR;
    private static final int PALE = 0xFFF6C0;
    private static final int ORANGE = 0xFF9A1F;
    private static final int GOLD = 0xFFB000;
    private static final int WHITE = 0xFFFFFF;

    /** The ratio band stays this many ticks after the crosshair slides off the target (no flicker). */
    private static final int LINGER = 8;
    /** Fade in / out length, ticks. */
    private static final int FADE = 4;
    /** Length of the weak-point crit flash, ticks. */
    private static final int FLASH_TICKS = 12;

    private static int targetId = -1;
    private static int linger;
    private static int shown;

    private NanamiClient() {
    }

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> onClientTick());
        NeoForge.EVENT_BUS.addListener(ExtractLevelRenderStateEvent.class, NanamiClient::onExtract);
        NeoForge.EVENT_BUS.addListener(SubmitCustomGeometryEvent.class, RatioRenderer::submit);
    }

    /** Picks the ratio target: what you look at, kept a few ticks after you look away. */
    private static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            targetId = -1;
            linger = 0;
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        if (!CursedData.get(player).has(Sorcerer.NANAMI) || player.isSpectator()) {
            targetId = -1;
            linger = 0;
            return;
        }
        LivingEntity looked = NanamiAim.lookedLiving(player, NanamiAim.RATIO_RANGE);
        if (looked != null) {
            if (looked.getId() != targetId) {
                targetId = looked.getId();
                shown = 0;
            }
            linger = LINGER;
        } else if (linger > 0 && --linger == 0) {
            targetId = -1;
        }
        if (targetId != -1 && shown < FADE) {
            shown++;
        }
    }

    /** Builds this frame's lines (world coordinates) and hands them to the renderer through the level render state. */
    private static void onExtract(ExtractLevelRenderStateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.has(Sorcerer.NANAMI)) {
            return;
        }
        ClientLevel level = event.getLevel();
        float pt = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().position();
        RatioRenderer.Scene scene = new RatioRenderer.Scene();
        if (targetId != -1 && level.getEntity(targetId) instanceof LivingEntity target && target.isAlive()) {
            float alpha = Math.min(1.0F, (float) shown / FADE) * Math.min(1.0F, (float) linger / FADE);
            ratio(scene, player, target, data, level, cam, pt, alpha);
        }
        flash(scene, data, level, cam, pt);
        preview(scene, player, data, pt);
        if (!scene.isEmpty()) {
            event.getRenderState().setRenderData(RatioRenderer.KEY, scene);
        }
    }

    // ---- Ratio Technique -------------------------------------------------------------------------------------------

    /** Whether the next melee hit on this target is the third of the combo (synced by the server, see NanamiRatio). */
    private static boolean critReady(CursedData data, LivingEntity target, ClientLevel level) {
        return (int) data.getVar(NanamiRatio.VAR_TARGET, -1) == target.getId()
            && (int) data.getVar(NanamiRatio.VAR_HITS, 0) == 2
            && level.getGameTime() <= data.getVar(NanamiRatio.VAR_UNTIL, 0);
    }

    /** The interpolated hitbox (smooth while the target moves). */
    private static AABB body(LivingEntity e, float pt) {
        return e.getBoundingBox().move(e.getPosition(pt).subtract(e.position()));
    }

    /** Horizontal unit vector from the box towards the camera. */
    private static Vec3 toCamera(AABB box, Vec3 cam) {
        Vec3 d = new Vec3(cam.x - (box.minX + box.maxX) * 0.5, 0, cam.z - (box.minZ + box.maxZ) * 0.5);
        return d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
    }

    /** The four corners of a box at height {@code y}, in order around it. */
    private static List<Vec3> corners(AABB box, double y) {
        List<Vec3> out = new ArrayList<>(4);
        out.add(new Vec3(box.minX, y, box.minZ));
        out.add(new Vec3(box.maxX, y, box.minZ));
        out.add(new Vec3(box.maxX, y, box.maxZ));
        out.add(new Vec3(box.minX, y, box.maxZ));
        return out;
    }

    /** How far the box reaches from its center along a horizontal unit vector. */
    private static double reach(AABB box, Vec3 dir) {
        return Math.abs(dir.x) * box.getXsize() * 0.5 + Math.abs(dir.z) * box.getZsize() * 0.5;
    }

    private static void ratio(RatioRenderer.Scene s, LocalPlayer player, LivingEntity target, CursedData data, ClientLevel level, Vec3 cam,
        float pt, float alpha) {
        if (alpha <= 0.01F) {
            return;
        }
        AABB body = body(target, pt);
        AABB box = body.inflate(0.08);
        double y = NanamiAim.weakY(body);
        double tol = NanamiAim.weakTolerance(body);
        double height = body.getYsize();
        Vec3 center = new Vec3((body.minX + body.maxX) * 0.5, y, (body.minZ + body.maxZ) * 0.5);
        Vec3 toCam = toCamera(body, cam);
        Vec3 right = new Vec3(-toCam.z, 0, toCam.x);
        double front = reach(box, toCam);
        double side = reach(box, right);

        boolean ready = critReady(data, target, level);
        boolean aimed = NanamiAim.aimsAtWeakPoint(player, target);
        // modulo keeps the float precise on old worlds (huge game times would drop the partial tick)
        float time = (level.getGameTime() % 10000L) + pt;
        float pulse = ready ? 1.0F + 0.4F * Mth.sin(time * 0.8F) : 1.0F;
        int core = ready ? WHITE : YELLOW;
        int glow = ready ? GOLD : YELLOW;

        // the hit window: a faint sheet between the two thin edges, all the way around
        List<Vec3> low = corners(box, y - tol);
        List<Vec3> high = corners(box, y + tol);
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            s.fill(low.get(i), low.get(j), high.get(j), high.get(i), argb(glow, (aimed ? 0.32F : 0.18F) * alpha));
        }
        s.loop(low, 0.02F, argb(PALE, 0.6F * alpha), 1);
        s.loop(high, 0.02F, argb(PALE, 0.6F * alpha), 1);

        // the 7:3 band itself
        float coreWidth = (aimed ? 0.1F : 0.065F) * pulse;
        float glowWidth = (aimed ? 0.36F : 0.26F) * pulse;
        s.glowLoop(corners(box, y), coreWidth, argb(core, 0.95F * alpha), glowWidth, argb(glow, 0.35F * alpha));

        // the ruler at the side: 10 parts, 7 above the line (pale) and 3 below (orange)
        Vec3 ruler = center.add(right.scale(side + 0.35));
        Vec3 top = new Vec3(ruler.x, body.maxY, ruler.z);
        Vec3 mid = new Vec3(ruler.x, y, ruler.z);
        Vec3 bottom = new Vec3(ruler.x, body.minY, ruler.z);
        s.glow(top, mid, 0.045F, argb(PALE, 0.85F * alpha), 0.14F, argb(PALE, 0.2F * alpha));
        s.glow(mid, bottom, 0.045F, argb(ORANGE, 0.95F * alpha), 0.14F, argb(ORANGE, 0.25F * alpha));
        for (int i = 0; i <= 10; i++) {
            if (i == 7) {
                continue;
            }
            double ty = body.maxY - height * i / 10.0;
            double half = i == 0 || i == 10 ? 0.14 : 0.07;
            Vec3 c = new Vec3(ruler.x, ty, ruler.z);
            s.beam(c.add(right.scale(-half)), c.add(right.scale(half)), 0.03F, argb(i < 7 ? PALE : ORANGE, 0.9F * alpha), 1);
        }
        // pointer from the ruler to the band, and the 7:3 mark on the ruler
        Vec3 edge = center.add(right.scale(side));
        s.glow(edge, mid, 0.04F, argb(core, 0.9F * alpha), 0.14F, argb(glow, 0.25F * alpha));
        s.diamond(mid, right, 0.13, 0.035F, argb(core, alpha), argb(glow, (ready ? 0.8F : 0.45F) * alpha), 2);

        // the weak point, on the side facing you: filled when the crosshair is on the line
        Vec3 weak = center.add(toCam.scale(front + 0.03));
        float markSize = (float) Math.min(0.2, Math.max(0.1, box.getXsize() * 0.22)) * (aimed ? 1.25F : 1.0F);
        s.diamond(weak, right, markSize, 0.035F, argb(core, alpha), argb(aimed ? WHITE : glow, (aimed ? 0.9F : 0.25F) * alpha), 2);
        if (aimed || ready) {
            // small cross hairs through the mark
            double r = markSize * 1.9;
            s.beam(weak.add(right.scale(-r)), weak.add(right.scale(r)), 0.025F, argb(core, 0.9F * alpha), 2);
            s.beam(weak.add(0, -r, 0), weak.add(0, r, 0), 0.025F, argb(core, 0.9F * alpha), 2);
        }
    }

    /** A weak-point crit: the band flashes white, grows outward and fades, and a white cut runs across the target. */
    private static void flash(RatioRenderer.Scene s, CursedData data, ClientLevel level, Vec3 cam, float pt) {
        double at = data.getVar(NanamiRatio.VAR_FLASH_TIME, -1.0E9);
        float age = (float) (level.getGameTime() - at) + pt;
        if (age < -2.0F || age >= FLASH_TICKS
            || !(level.getEntity((int) data.getVar(NanamiRatio.VAR_FLASH_TARGET, -1)) instanceof LivingEntity target)) {
            return;
        }
        float k = Math.max(0.0F, age) / FLASH_TICKS;
        float fade = 1.0F - k;
        AABB body = body(target, pt);
        double y = NanamiAim.weakY(body);
        AABB grown = body.inflate(0.1 + 0.9 * k, 0, 0.1 + 0.9 * k);
        s.glowLoop(corners(grown, y), 0.03F + 0.1F * fade, argb(WHITE, fade), 0.5F * fade + 0.1F, argb(GOLD, 0.5F * fade));
        Vec3 toCam = toCamera(body, cam);
        Vec3 right = new Vec3(-toCam.z, 0, toCam.x);
        Vec3 center = new Vec3((body.minX + body.maxX) * 0.5, y, (body.minZ + body.maxZ) * 0.5)
            .add(toCam.scale(reach(body, toCam) + 0.15));
        double len = (reach(body, right) + 0.4) + 1.8 * Math.min(1.0, k * 4.0);
        s.glow(center.add(right.scale(-len)), center.add(right.scale(len)), 0.08F * fade + 0.02F, argb(WHITE, fade), 0.3F * fade,
            argb(YELLOW, 0.4F * fade));
    }

    // ---- Aim preview -----------------------------------------------------------------------------------------------

    /** Outline of the selected technique's area: Collapse square / ring, Machete Slash cone. */
    private static void preview(RatioRenderer.Scene s, LocalPlayer player, CursedData data, float pt) {
        Technique selected = JJKClient.selectedTechnique(data);
        if (selected == null || selected.owner != Sorcerer.NANAMI) {
            return;
        }
        int core = argb(YELLOW, 0.9F);
        int glow = argb(YELLOW, 0.25F);
        switch (selected.id) {
            case "nanami_collapse" -> {
                NanamiAim.CollapseAim aim = NanamiAim.collapseAim(player);
                // a huge step gives just the 4 corners of the square; the ring gets 32 points
                List<Vec3> outline = NanamiAim.collapseOutline(aim, player.getLookAngle(), aim.block() != null ? 100.0 : 0.7);
                s.glowLoop(outline, 0.06F, core, 0.22F, glow);
                if (aim.block() != null && outline.size() == 4) {
                    s.fill(outline.get(0), outline.get(1), outline.get(2), outline.get(3), argb(YELLOW, 0.14F));
                    s.beam(outline.get(0), outline.get(2), 0.03F, argb(YELLOW, 0.5F), 1);
                    s.beam(outline.get(1), outline.get(3), 0.03F, argb(YELLOW, 0.5F), 1);
                }
            }
            case "nanami_machete_slash" -> {
                Vec3 o = player.getPosition(pt).add(0, player.getBbHeight() * 0.62, 0);
                Vec3 flat = NanamiAim.flatLook(player);
                double base = Math.atan2(flat.z, flat.x);
                double inner = 0.8;
                double reach = NanamiAim.SLASH_REACH;
                int n = 16;
                Vec3 prevIn = null;
                Vec3 prevOut = null;
                for (int i = 0; i <= n; i++) {
                    double ang = base - NanamiAim.SLASH_HALF_ANGLE + 2 * NanamiAim.SLASH_HALF_ANGLE * i / n;
                    Vec3 dir = new Vec3(Math.cos(ang), 0, Math.sin(ang));
                    Vec3 in = o.add(dir.scale(inner));
                    Vec3 out = o.add(dir.scale(reach));
                    if (i == 0 || i == n) {
                        s.glow(in, out, 0.05F, core, 0.2F, glow);
                    }
                    if (prevOut != null) {
                        s.glow(prevOut, out, 0.05F, core, 0.2F, glow);
                        s.fill(prevIn, prevOut, out, in, argb(YELLOW, 0.1F));
                    }
                    prevIn = in;
                    prevOut = out;
                }
            }
            default -> {
            }
        }
    }
}
