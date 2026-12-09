package com.jjkfruits.chars.toji;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Short server-side tasks for Toji (the Heavenly Dash). Ticked from the server tick event. */
public final class TojiTasks {
    /** One step per tick. Return false when finished. */
    public interface Task {
        boolean tick();
    }

    private static final List<Task> TASKS = new ArrayList<>();

    private TojiTasks() {
    }

    public static void add(Task task) {
        TASKS.add(task);
    }

    public static void tick() {
        if (TASKS.isEmpty()) {
            return;
        }
        for (int i = TASKS.size() - 1; i >= 0; i--) {
            if (!TASKS.get(i).tick()) {
                TASKS.remove(i);
            }
        }
    }

    public static void clear() {
        TASKS.clear();
    }

    /** Heavenly Dash: a lightning lunge of 12 blocks along the look direction; everything passed through is hit. */
    public static final class DashTask implements Task {
        public static final int STEPS = 6;
        public static final double STEP = 2.0;
        public static final float DAMAGE = 12.0F;

        private final ServerLevel level;
        private final ServerPlayer caster;
        private final Vec3 dir;
        private final Set<UUID> hit = new HashSet<>();
        private int steps;

        public DashTask(ServerPlayer caster, Vec3 dir) {
            this.level = (ServerLevel) caster.level();
            this.caster = caster;
            this.dir = dir;
        }

        @Override
        public boolean tick() {
            if (!this.caster.isAlive() || this.caster.level() != this.level) {
                return false;
            }
            Vec3 from = this.caster.position();
            Vec3 step = this.dir.scale(STEP);
            Vec3 to = from.add(step);

            AABB sweep = this.caster.getBoundingBox().expandTowards(step).inflate(0.6);
            for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, sweep, x -> x != this.caster && x.isAlive() && !x.isSpectator())) {
                if (this.hit.add(e.getUUID())) {
                    e.hurtServer(this.level, CursedPowers.damage(this.level, TojiKeys.DASH, this.caster), DAMAGE);
                    e.knockback(0.6, -this.dir.x, -this.dir.z); // knockback pushes towards -(x, z)
                    e.hurtMarked = true;
                    FX.burst(this.level, ParticleTypes.CRIT, e.position().add(0, e.getBbHeight() * 0.5, 0), 10, 0.3, 0.3);
                }
            }

            if (!this.level.noCollision(this.caster, this.caster.getBoundingBox().move(step))) {
                return false; // a wall: the lunge ends here
            }
            // afterimages where he was
            FX.burst(this.level, FX.dust(0xC8C8C8, 1.1F), from.add(0, 1, 0), 8, 0.3, 0.02);
            this.caster.teleportTo(to.x, to.y, to.z);
            this.caster.fallDistance = 0;
            this.steps++;
            if (this.steps == 1) {
                this.level.playSound(null, from.x, from.y, from.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.0F, 1.8F);
            }
            return this.steps < STEPS;
        }
    }
}
