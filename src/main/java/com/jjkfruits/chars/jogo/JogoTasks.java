package com.jjkfruits.chars.jogo;

import java.util.ArrayList;
import java.util.List;

import com.jjkfruits.JJKFruits;

import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Jogo's running effects (insects, eruptions, meteors, breath). Ticked on the server; each returns false when done. */
public final class JogoTasks {
    public interface Task {
        /** @return false when finished */
        boolean tick();

        /** Server stopping or forced end: restore whatever the task changed. */
        default void finish() {
        }
    }

    private static final List<Task> TASKS = new ArrayList<>();

    private JogoTasks() {
    }

    public static void add(Task task) {
        TASKS.add(task);
    }

    static void onServerTick(ServerTickEvent.Post event) {
        for (Task t : new ArrayList<>(TASKS)) {
            boolean alive;
            try {
                alive = t.tick();
            } catch (RuntimeException e) {
                JJKFruits.LOGGER.error("Jogo task failed", e);
                alive = false;
            }
            if (!alive) {
                TASKS.remove(t);
                t.finish();
            }
        }
    }

    static void onServerStopping(ServerStoppingEvent event) {
        for (Task t : new ArrayList<>(TASKS)) {
            t.finish();
        }
        TASKS.clear();
    }
}
