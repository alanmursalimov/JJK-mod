package com.jjkfruits.client.fx;

import com.jjkfruits.network.DomainStatePayload.Phase;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The caster's camera during their own hand sign: it slowly closes in and leans a little, then snaps wide when the
 * domain opens. The player keeps aiming as usual. The factor is applied to the finished field of view, on top of
 * client/FovLock, and follows the vanilla "FOV Effects" setting.
 */
final class SignCamera {
    private static final float CLOSER = 0.15F;
    private static final float WIDER = 0.09F;
    private static final float LEAN = 2.2F;
    /** A domain in this phase for fewer ticks has just opened. */
    private static final int JUST_OPENED = 6;

    private static float push;
    private static float oldPush;
    private static float snap;
    private static float oldSnap;
    /** This sign's domain is open: no more closing in. */
    private static boolean opened;

    private SignCamera() {
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFov.class, SignCamera::fov);
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeCameraAngles.class, SignCamera::angles);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            return;
        }
        LocalPlayer player = mc.player;
        float forming = player == null ? 0 : HandSigns.forming(player);
        oldPush = push;
        oldSnap = snap;
        snap = fade(snap);
        if (forming == 0) {
            opened = false;
        } else if (!opened && forming > 0.6F && domainOpened(player)) {
            opened = true;
            if (!FxConfig.reducedFlashes()) {
                push = 0;
                snap = 1;
            }
        }
        // a broken sign, a refused domain, death or another world: it simply lets go
        push = forming > 0 && !opened ? (float) Mth.smoothstep(forming) : fade(push);
    }

    private static float fade(float value) {
        return value < 0.01F ? 0 : value * 0.6F;
    }

    private static boolean domainOpened(LocalPlayer player) {
        return DomainVisuals.active().stream().anyMatch(d -> d.casterId() == player.getId() && d.phase() != Phase.COLLAPSE
            && DomainVisuals.age(d, Minecraft.getInstance().level, 0) < JUST_OPENED);
    }

    private static void fov(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov()) { // not the hands
            float partial = (float) event.getPartialTick();
            float change = WIDER * Mth.lerp(partial, oldSnap, snap) - CLOSER * Mth.lerp(partial, oldPush, push);
            event.setFOV(event.getFOV() * (1 + change * Minecraft.getInstance().options.fovEffectScale().get().floatValue()));
        }
    }

    private static void angles(ViewportEvent.ComputeCameraAngles event) {
        float partial = (float) event.getPartialTick();
        event.setRoll(event.getRoll() + LEAN * (Mth.lerp(partial, oldPush, push) - 0.5F * Mth.lerp(partial, oldSnap, snap)));
    }
}
