package com.jjkfruits.chars.yuta;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.summons.SummonManager;
import com.jjkfruits.summons.Summons;
import com.jjkfruits.summons.entity.Rika;
import com.jjkfruits.summons.entity.SummonBase;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Yuta's timers: running projectiles of copied techniques and Rika's clock. Like in the anime, Rika can only stay
 * out for {@link #RIKA_TICKS} (5 minutes, both the partial and the full manifestation); then she goes back into the
 * ring and Rika has a {@link #RIKA_COOLDOWN} (5 minutes) cooldown. Sending her back early (using the technique
 * again), or losing her any other way, only costs {@link #RIKA_EARLY_COOLDOWN} (1 minute). Server side only.
 */
public final class YutaEvents {
    /** Rika (partial or full) stays out at most this long. */
    public static final int RIKA_TICKS = 20 * 60 * 5;
    /** Cooldown after Rika's time ran out. */
    public static final int RIKA_COOLDOWN = 20 * 60 * 5;
    /** Cooldown after sending Rika back before her time is up. */
    public static final int RIKA_EARLY_COOLDOWN = 20 * 60;
    /** Warnings this many ticks before she leaves. */
    private static final int WARN_30 = 20 * 30;
    private static final int WARN_10 = 20 * 10;

    private static final List<BooleanSupplier> TASKS = new ArrayList<>();

    private YutaEvents() {
    }

    /** A task ticked on the server; return false when finished. */
    public static void addTask(BooleanSupplier task) {
        TASKS.add(task);
    }

    public static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, YutaEvents::onServerTick);
    }

    /** Clears every Rika flag. */
    public static void clearRika(CursedData data) {
        data.removeVar(YutaTechniques.RIKA_ON);
        data.removeVar(YutaTechniques.RIKA_FULL);
        data.removeVar(YutaTechniques.RIKA_UNTIL);
        data.removeVar(YutaTechniques.RIKA_FULL_UNTIL);
    }

    /** Rika (either form) goes back into the ring with her leaving effect. Does not touch flags or cooldowns. */
    public static void sendRikaBack(ServerPlayer player) {
        for (SummonKind kind : new SummonKind[] {SummonKind.RIKA, SummonKind.RIKA_FULL}) {
            for (SummonBase s : SummonManager.of(player.getUUID(), kind)) {
                if (s instanceof Rika rika) {
                    rika.returnToRing(player);
                }
            }
            Summons.dismiss(player, kind);
        }
    }

    /** Rika is back in the ring: clear her flags and start the cooldown (unless a longer one already runs). */
    static void endRika(ServerPlayer player, CursedData data, int cooldown) {
        long now = player.level().getGameTime();
        clearRika(data);
        if (data.cooldownEnd(YutaTechniques.RIKA.id) < now + cooldown) {
            data.setCooldown(YutaTechniques.RIKA.id, now, cooldown);
        }
        data.markDirty();
        CursedPowers.sync(player);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        TASKS.removeIf(t -> {
            try {
                return !t.getAsBoolean();
            } catch (RuntimeException e) {
                com.jjkfruits.JJKFruits.LOGGER.error("Yuta technique task failed", e);
                return true;
            }
        });

        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            CursedData data = CursedData.get(player);
            if (!data.has(Sorcerer.YUTA) || !YutaTechniques.isRikaOn(data)) {
                continue;
            }
            long now = player.level().getGameTime();
            double untilVar = data.getVar(YutaTechniques.RIKA_UNTIL, -1.0);
            if (untilVar < 0) {
                // summoned before the time limit existed: her five minutes start now
                data.setVar(YutaTechniques.RIKA_UNTIL, now + RIKA_TICKS);
                data.markDirty();
                CursedPowers.sync(player);
                continue;
            }
            long left = (long) untilVar - now;
            if (left <= 0) {
                sendRikaBack(player);
                endRika(player, data, RIKA_COOLDOWN);
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.rika_time_up").withStyle(ChatFormatting.LIGHT_PURPLE));
                continue;
            }
            if (left == WARN_30 || left == WARN_10) {
                player.sendOverlayMessage(Component.translatable(left == WARN_30 ? "message.jjkfruits.yuta.rika_warning_30" : "message.jjkfruits.yuta.rika_warning_10")
                    .withStyle(ChatFormatting.RED));
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BELL, SoundSource.PLAYERS, 1.0F, left == WARN_30 ? 0.7F : 0.5F);
            }
            if (player.tickCount % 20 == 0 && !Summons.isActive(player, SummonKind.RIKA) && !Summons.isActive(player, SummonKind.RIKA_FULL)) {
                // she was lost some other way (killed, Yuta died, changed dimension, logged out)
                endRika(player, data, RIKA_EARLY_COOLDOWN);
            }
        }
    }
}
