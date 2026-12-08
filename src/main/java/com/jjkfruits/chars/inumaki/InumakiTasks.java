package com.jjkfruits.chars.inumaki;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Timed results of Inumaki's commands that keep working after the words are spoken. */
public final class InumakiTasks {
    public interface Task {
        /** @return false when finished */
        boolean tick();

        /** Server stopping or forced end: undo changes (AI back on). */
        default void finish() {
        }
    }

    private static final List<Task> TASKS = new ArrayList<>();

    private InumakiTasks() {
    }

    static void add(Task task) {
        TASKS.add(task);
    }

    static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick());
        bus.addListener(ServerStoppingEvent.class, e -> {
            for (Task t : new ArrayList<>(TASKS)) {
                t.finish();
            }
            TASKS.clear();
        });
    }

    private static void tick() {
        for (Task t : new ArrayList<>(TASKS)) {
            boolean alive;
            try {
                alive = t.tick();
            } catch (RuntimeException ex) {
                com.jjkfruits.JJKFruits.LOGGER.error("Inumaki task failed", ex);
                alive = false;
            }
            if (!alive) {
                TASKS.remove(t);
                t.finish();
            }
        }
    }

    /** Don't move: the target stands still. Mobs lose their AI; everything is held in place every tick. */
    static final class Freeze implements Task {
        private final LivingEntity target;
        private final int ticks;
        private final boolean hadAi;
        private int age;

        Freeze(LivingEntity target, int ticks) {
            this.target = target;
            this.ticks = ticks;
            this.hadAi = target instanceof Mob m ? !m.isNoAi() : false;
            if (target instanceof Mob m) {
                m.setNoAi(true);
            }
        }

        @Override
        public boolean tick() {
            if (!this.target.isAlive() || this.age++ >= this.ticks) {
                return false;
            }
            this.target.setDeltaMovement(Vec3.ZERO);
            this.target.hurtMarked = true;
            return true;
        }

        @Override
        public void finish() {
            if (this.target instanceof Mob m && this.hadAi) {
                m.setNoAi(false);
            }
        }
    }

    /** Sleep: a mob stops targeting anything for the duration. */
    static final class Sleep implements Task {
        private final Mob mob;
        private final int ticks;
        private int age;

        Sleep(Mob mob, int ticks) {
            this.mob = mob;
            this.ticks = ticks;
        }

        @Override
        public boolean tick() {
            if (!this.mob.isAlive() || this.age++ >= this.ticks) {
                return false;
            }
            if (this.age % 5 == 1) {
                this.mob.setTarget(null);
            }
            return true;
        }
    }

    /** Run away: a mob keeps running away from Inumaki and does not attack for the duration. */
    static final class Flee implements Task {
        private final Mob mob;
        private final LivingEntity from;
        private final int ticks;
        private int age;

        Flee(Mob mob, LivingEntity from, int ticks) {
            this.mob = mob;
            this.from = from;
            this.ticks = ticks;
        }

        @Override
        public boolean tick() {
            if (!this.mob.isAlive() || this.age++ >= this.ticks) {
                return false;
            }
            if (this.age % 10 == 1) {
                this.mob.setTarget(null);
                Vec3 away = this.mob.position().subtract(this.from.position());
                Vec3 flat = new Vec3(away.x, 0, away.z);
                if (flat.lengthSqr() < 1.0E-4) {
                    flat = new Vec3(1, 0, 0);
                }
                Vec3 goal = this.mob.position().add(flat.normalize().scale(14.0));
                this.mob.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.4);
            }
            return true;
        }
    }
}
