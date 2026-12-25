package com.jjkfruits.chars.megumi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.summons.Summons;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Megumi's timers and sensors: shikigami state sync, shadow puddles, Shadow Sink. Server side only. */
public final class MegumiEvents {
    private static final int SINK_TICKS = 20 * 4;
    /** Fall damage is ignored while sinking and for a short moment after jumping out. */
    private static final int SINK_FALL_GRACE = 20 * 3;

    private record Puddle(ServerLevel level, Vec3 pos, long endTick) {
    }

    /** Dark enough for Vfx to draw it as a shadow. */
    private static final int SHADOW = 0x0C0C1C;
    private static final List<Puddle> PUDDLES = new ArrayList<>();
    /** Player -> game time when the sink ends. */
    private static final Map<UUID, Long> SINKING = new HashMap<>();
    /** Player -> game time until which fall damage is ignored. */
    private static final Map<UUID, Long> NO_FALL = new HashMap<>();

    private MegumiEvents() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, MegumiEvents::onServerTick);
        bus.addListener(EventPriority.HIGH, LivingIncomingDamageEvent.class, MegumiEvents::onIncomingDamage);
    }

    /** Dark hand-sign dust at the caster's hands. */
    public static void handSigns(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 hands = player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0, -0.55, 0);
        Vfx.burst(level, hands, 0.7F, SHADOW, 7);
        FX.burst(level, ParticleTypes.SMOKE, hands, 4, 0.1, 0.01);
        FX.sound(level, hands, ModSounds.SIGN, 0.7F, 1.4F);
    }

    /** A shadow puddle on the ground that lasts {@code ticks}. */
    public static void puddle(Level level, Vec3 pos, int ticks) {
        if (level instanceof ServerLevel server) {
            long now = server.getGameTime();
            PUDDLES.add(new Puddle(server, new Vec3(pos.x, pos.y + 0.05, pos.z), now + ticks));
            // the bigger what was called, the wider the shadow spreads
            boolean big = ticks > 100;
            Vfx.wave(server, pos, big ? 7.0F : 4.0F, SHADOW, 18);
            Vfx.burst(server, pos.add(0, 0.6, 0), big ? 3.5F : 1.8F, SHADOW, 12);
            FX.sound(server, pos, ModSounds.SHADOW, 1.6F, big ? 0.6F : 1.0F);
        }
    }

    /** Shadow Sink: invisible, Speed III, no fall damage, then a jump out at the end. */
    public static void startSink(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, SINK_TICKS, 0, false, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, SINK_TICKS, 2, false, false, false));
        player.fallDistance = 0;
        SINKING.put(player.getUUID(), now + SINK_TICKS);
        NO_FALL.put(player.getUUID(), now + SINK_TICKS + SINK_FALL_GRACE);
        Vec3 feet = player.position();
        Vfx.wave(level, feet, 3.5F, SHADOW, 14);
        FX.burst(level, ParticleTypes.SQUID_INK, feet, 20, 0.6, 0.1);
        FX.sound(level, feet, ModSounds.SHADOW, 1.2F, 1.3F);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long tick = server.getTickCount();

        // Puddles: a few dark particles spread over the disc.
        Iterator<Puddle> pit = PUDDLES.iterator();
        while (pit.hasNext()) {
            Puddle p = pit.next();
            if (p.level().getGameTime() >= p.endTick()) {
                pit.remove();
                continue;
            }
            for (int i = 0; i < 3; i++) {
                double a = p.level().getRandom().nextDouble() * Math.PI * 2;
                double r = Math.sqrt(p.level().getRandom().nextDouble()) * 1.4;
                FX.point(p.level(), FX.dust(FX.BLACK, 1.0F), p.pos().add(Math.cos(a) * r, 0, Math.sin(a) * r));
            }
        }

        // Shadow Sink: dark trail while sinking, then the jump out.
        Iterator<Map.Entry<UUID, Long>> sit = SINKING.entrySet().iterator();
        while (sit.hasNext()) {
            Map.Entry<UUID, Long> e = sit.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null || !player.isAlive()) {
                sit.remove();
                continue;
            }
            ServerLevel level = (ServerLevel) player.level();
            if (level.getGameTime() < e.getValue()) {
                player.fallDistance = 0;
                FX.point(level, FX.dust(FX.BLACK, 1.4F), player.position().add(0, 0.1, 0));
                FX.point(level, ParticleTypes.SMOKE, player.position().add(0, 1.0, 0));
                continue;
            }
            sit.remove();
            Vec3 look = player.getLookAngle();
            player.setDeltaMovement(look.x * 0.6, 0.95, look.z * 0.6);
            player.hurtMarked = true;
            player.fallDistance = 0;
            Vec3 feet = player.position();
            FX.explode(level, FX.dust(FX.BLACK, 1.8F), feet.add(0, 0.5, 0), 60, 0.7);
            FX.flash(player, 0x0A0A0A, 0.35F, 10);
            level.playSound(null, feet.x, feet.y, feet.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 0.8F, 0.7F);
        }
        NO_FALL.values().removeIf(until -> until < server.overworld().getGameTime());

        // Every second: sync the HUD flags with the summons that really exist (the summons can be killed or recalled).
        if (tick % 20 != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            CursedData data = CursedData.get(player);
            if (!data.has(Sorcerer.MEGUMI)) {
                continue;
            }
            for (SummonKind kind : MEGUMI_KINDS) {
                if (ShikigamiTechnique.isOn(data, kind) && !Summons.isActive(player, kind)) {
                    ShikigamiTechnique.setOn(data, kind, false);
                }
            }
        }
    }

    private static final SummonKind[] MEGUMI_KINDS = {
        SummonKind.DIVINE_DOGS, SummonKind.NUE, SummonKind.TOAD, SummonKind.MAX_ELEPHANT, SummonKind.ROUND_DEER, SummonKind.MAHORAGA
    };

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getSource().is(DamageTypeTags.IS_FALL)) {
            return;
        }
        Long until = NO_FALL.get(player.getUUID());
        if (until != null && player.level().getGameTime() <= until) {
            event.setCanceled(true);
        }
    }
}
