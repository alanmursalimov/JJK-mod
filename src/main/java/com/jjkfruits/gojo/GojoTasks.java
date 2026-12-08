package com.jjkfruits.gojo;

import java.util.ArrayList;
import java.util.List;

import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Running technique effects (orbs, beams). Ticked on the server; each returns false when finished. */
public final class GojoTasks {
    public interface Task {
        /** @return false when finished */
        boolean tick();

        /** Server stopping or forced end: clean up (drop items, remove entities). */
        default void finish() {
        }
    }

    private static final List<Task> TASKS = new ArrayList<>();

    private GojoTasks() {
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
                com.jjkfruits.JJKFruits.LOGGER.error("Gojo technique task failed", e);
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
