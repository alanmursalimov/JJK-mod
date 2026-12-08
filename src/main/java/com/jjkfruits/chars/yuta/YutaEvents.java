package com.jjkfruits.chars.yuta;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.summons.Summons;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Yuta's timers: running projectiles of copied techniques and Rika's full manifestation clock. Server side only. */
public final class YutaEvents {
    /** Full manifestation lasts at most this long, then Rika goes back into Yuta's body. */
    public static final int FULL_TICKS = 20 * 60 * 5;
    /** Cooldown of the full manifestation, starts when it ends. */
    public static final int FULL_COOLDOWN = 20 * 60 * 10;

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
        data.removeVar(YutaTechniques.RIKA_FULL_UNTIL);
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
            if (data.getVar(YutaTechniques.RIKA_FULL, 0.0) == 1.0 && now >= (long) data.getVar(YutaTechniques.RIKA_FULL_UNTIL, 0.0)) {
                Summons.dismiss(player, SummonKind.RIKA_FULL);
                clearRika(data);
                data.setCooldown(YutaTechniques.RIKA.id, now, FULL_COOLDOWN);
                data.markDirty();
                CursedPowers.sync(player);
            } else if (player.tickCount % 20 == 0 && !Summons.isActive(player, SummonKind.RIKA) && !Summons.isActive(player, SummonKind.RIKA_FULL)) {
                clearRika(data);
                data.markDirty();
                CursedPowers.sync(player);
            }
        }
    }
}
