package com.jjkfruits.chars.nanami;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.util.FX;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Game-bus logic for Nanami: the Ratio hits and Overtime (evening-only buff that ends at sunrise). */
public final class NanamiEvents {
    /** Cursed-data var: 1 while Overtime is on. */
    static final String OVERTIME_VAR = "nanami.overtime";
    /** Extra cursed energy per tick during Overtime (on top of the normal regeneration). */
    static final float OVERTIME_REGEN = 4.0F;

    /** Overtime is night: from 6 pm (12000 ticks) until sunrise (23000 ticks) of each 24000-tick day. */
    static final long NIGHT_START = 12000L;
    static final long SUNRISE = 23000L;

    private NanamiEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.NORMAL, LivingIncomingDamageEvent.class, NanamiRatio::onIncomingDamage);
        bus.addListener(PlayerTickEvent.Post.class, NanamiEvents::onPlayerTick);
        CursedPowers.addRefreshHook(NanamiEvents::refresh);
    }

    /** Whether it is evening or night in the overworld (after 6 pm, before sunrise). */
    static boolean isOvertimeHour(ServerLevel level) {
        long t = level.getOverworldClockTime() % 24000L;
        return t >= NIGHT_START && t < SUNRISE;
    }

    static boolean overtimeOn(CursedData data) {
        return data.getVar(OVERTIME_VAR, 0.0) > 0.5;
    }

    private static void refresh(ServerPlayer player, CursedData data) {
        if (!data.has(Sorcerer.NANAMI) && overtimeOn(data)) {
            data.setVar(OVERTIME_VAR, 0.0);
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (player.tickCount % 4 == 0 && data.has(Sorcerer.NANAMI)) {
            NanamiRatio.preview(player);
        }
        if (!overtimeOn(data)) {
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        if (!data.has(Sorcerer.NANAMI)) {
            data.setVar(OVERTIME_VAR, 0.0);
            return;
        }
        if (!isOvertimeHour(level)) {
            data.setVar(OVERTIME_VAR, 0.0);
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.nanami.overtime_sunrise").withColor(NanamiRatio.WEAK_POINT_COLOR));
            return;
        }
        data.addEnergy(OVERTIME_REGEN);
        MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
        if (strength == null || strength.getDuration() < 20) {
            player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 40, 1, false, false, true));
        }
        MobEffectInstance speed = player.getEffect(MobEffects.SPEED);
        if (speed == null || speed.getDuration() < 20) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 40, 0, false, false, true));
        }
        if (player.tickCount % 20 == 0) {
            Vec3 c = player.position().add(0, 1, 0);
            FX.burst(level, FX.dust(NanamiRatio.WEAK_POINT_COLOR, 0.8F), c, 2, 0.4, 0.0);
        }
    }
}
