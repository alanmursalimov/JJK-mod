package com.jjkfruits.client.fx;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.kashimo.KashimoTechniques;
import com.jjkfruits.client.fx.Gestures.Frame;
import com.jjkfruits.client.fx.VfxRenderer.Shown;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.network.VfxPayload;
import com.jjkfruits.network.VfxPayload.Kind;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Mythical Beast Amber: in the air the body is not drawn at all, there is only lightning in its place and on its way. */
public final class AmberLightning {
    private static final int COLOR = 0x6FD8FF;
    /** Ticks in the air before the body turns into lightning: not at every step down a stair. */
    private static final int AIR_TICKS = 3;
    /** How long the way stays in the air. */
    private static final int TRAIL_TICKS = 9;

    private static final ContextKey<Boolean> KEY = new ContextKey<>(JJKFruits.id("amber_lightning"));
    /** Ticks in the air of everyone in Amber. */
    private static final Map<Player, Integer> IN_AIR = new HashMap<>();

    private AmberLightning() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterRenderStateModifiersEvent.class, e -> e.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                if (isLightning(avatar)) {
                    state.setRenderData(KEY, true);
                    state.shadowPieces.clear();
                }
            }
        }));
        NeoForge.EVENT_BUS.addListener(RenderLivingEvent.Pre.class, e -> {
            if (e.getRenderState().getRenderData(KEY) != null) {
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, e -> {
            if (isLightning(Minecraft.getInstance().player)) {
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        VfxRenderer.addSource(AmberLightning::light);
    }

    private static boolean isLightning(Avatar who) {
        return who instanceof Player player && IN_AIR.getOrDefault(player, 0) >= AIR_TICKS && !HandSigns.isBusy(who);
    }

    private static boolean isFlying(Player player, long now) {
        CursedData data = CursedData.get(player);
        return data.has(Sorcerer.KASHIMO) && data.getVar(KashimoTechniques.AMBER_END, 0.0) > now && player.isAlive() && !player.isSpectator()
            && !player.onGround() && !player.isInWater() && !player.onClimbable() && !player.isPassenger();
    }

    private static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        IN_AIR.keySet().removeIf(p -> p.isRemoved() || p.level() != level);
        if (level == null || Minecraft.getInstance().isPaused()) {
            return;
        }
        for (Player player : level.players()) {
            if (isFlying(player, level.getGameTime())) {
                IN_AIR.merge(player, 1, Integer::sum);
                Vec3 way = player.position().subtract(player.xo, player.yo, player.zo);
                // the way of this tick; the body is drawn between its two ends, so it hides that the bolt is a bit ahead
                if (isLightning(player) && way.length() > 0.2 && way.length() < 12) {
                    VfxRenderer.receive(new VfxPayload(Kind.BOLT, middle(player, player.position()).subtract(way), way, 0, COLOR, TRAIL_TICKS));
                }
            } else {
                Integer ticks = IN_AIR.remove(player);
                if (ticks != null && ticks >= AIR_TICKS + 3 && player.onGround()) {
                    VfxRenderer.receive(new VfxPayload(Kind.WAVE, player.position(), Vec3.ZERO, 1.8F, COLOR, 8));
                }
            }
        }
    }

    private static Vec3 middle(Player player, Vec3 feet) {
        return feet.add(0, player.getBbHeight() * 0.55, 0);
    }

    private static void light(List<Shown> shown, Camera camera, float partial) {
        for (Player player : IN_AIR.keySet()) {
            if (!isLightning(player)) {
                continue;
            }
            float age = player.tickCount + partial;
            if (!camera.isDetached() && camera.entity() == player) {
                arms(shown, Gestures.eyes(camera), Gestures.wide(camera), age, player.getId());
            } else {
                Vec3 way = player.position().subtract(player.xo, player.yo, player.zo);
                body(shown, middle(player, player.getPosition(partial)), way, player.getBbHeight() / 1.8F, age, player.getId());
            }
        }
    }

    /** One long bolt along the way (upright when hovering), four shorter ones like limbs, and a bright heart. */
    static void body(List<Shown> shown, Vec3 at, Vec3 way, float size, float age, int seed) {
        double speed = way.length();
        Vec3 along = speed < 0.15 ? new Vec3(0, 1, 0) : way.scale(1 / speed).add(0, 0.25, 0).normalize();
        Vec3 side = along.cross(Math.abs(along.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 other = side.cross(along);
        double half = size * (0.95 + Math.min(0.8, speed * 0.6));
        bolt(shown, at.subtract(along.scale(half)), along.scale(half * 2), seed, age);
        bolt(shown, at.add(along.scale(half * 0.9)), along.scale(-half * 1.7), seed + 1, age);
        for (int i = 0; i < 4; i++) {
            Vec3 out = side.scale(i % 2 == 0 ? 0.55 : -0.55).add(other.scale(i < 2 ? 0.25 : -0.25)).scale(size);
            Vec3 from = at.add(along.scale(size * (i < 2 ? 0.35 : -0.25)));
            bolt(shown, from, out.subtract(along.scale(size * (0.45 + 0.3 * speed))), seed + 2 + i, age);
        }
        shown.add(VfxRenderer.still(Kind.ORB, at.add(along.scale(0.25 * size)), way, 0.24F * size, COLOR, seed, 0, Gestures.ENDLESS, 10));
    }

    /** First person: the arms are lightning too. They come from below into the view. */
    static void arms(List<Shown> shown, Frame eyes, double wide, float age, int seed) {
        for (int side = -1; side <= 1; side += 2) {
            Vec3 from = eyes.point(side * 1.35 * wide, -0.95 * wide, 1.25);
            Vec3 hand = eyes.point(side * 0.62 * wide, -0.42 * wide, 1.9);
            bolt(shown, from, hand.subtract(from), seed + side, age);
            bolt(shown, from, hand.subtract(from), seed + 5 + side, age);
            shown.add(VfxRenderer.still(Kind.ORB, hand, Vec3.ZERO, 0.07F, COLOR, seed + side, 0, Gestures.ENDLESS, 10));
        }
    }

    private static void bolt(List<Shown> shown, Vec3 from, Vec3 way, int seed, float age) {
        shown.add(VfxRenderer.still(Kind.BOLT, from, way, 0, COLOR, seed, age, Gestures.ENDLESS, 10));
    }
}
