package com.jjkfruits.sukuna;

import java.util.ArrayList;
import java.util.List;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Tiny server-side scheduler for multi-tick effects (charges, chants, projectiles). */
public final class SukunaTasks {
    /** A repeating task. {@code tick} gets the age (0, 1, 2...) and returns false when finished. */
    @FunctionalInterface
    public interface Ticker {
        boolean tick(int age);
    }

    private static final List<Entry> TASKS = new ArrayList<>();
    private static final List<Entry> PENDING = new ArrayList<>();

    private static final class Entry {
        final Ticker ticker;
        int delay;
        int age;

        Entry(Ticker ticker, int delay) {
            this.ticker = ticker;
            this.delay = delay;
        }
    }

    private SukunaTasks() {
    }

    static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick());
        bus.addListener(ServerStoppingEvent.class, e -> {
            TASKS.clear();
            PENDING.clear();
        });
    }

    /** Run {@code ticker} every tick, starting after {@code delay} ticks, until it returns false. */
    public static void repeat(int delay, Ticker ticker) {
        PENDING.add(new Entry(ticker, delay));
    }

    /** Run once after {@code delay} ticks. */
    public static void later(int delay, Runnable action) {
        repeat(delay, age -> {
            action.run();
            return false;
        });
    }

    private static void tick() {
        TASKS.addAll(PENDING);
        PENDING.clear();
        TASKS.removeIf(e -> {
            if (e.delay > 0) {
                e.delay--;
                return false;
            }
            try {
                return !e.ticker.tick(e.age++);
            } catch (RuntimeException ex) {
                com.jjkfruits.JJKFruits.LOGGER.error("Sukuna task failed", ex);
                return true;
            }
        });
    }
}
