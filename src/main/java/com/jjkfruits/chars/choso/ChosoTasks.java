package com.jjkfruits.chars.choso;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Choso's running blood effects: the convergence charge, Supernova orbs and the Slicing Exorcism disk. */
public final class ChosoTasks {
    public interface Task {
        /** @return false when finished */
        boolean tick();
    }

    private static final List<Task> TASKS = new ArrayList<>();
    static final int RED_DUST = 0x9A0010;
    static final int BRIGHT_RED = 0xFF1030;

    private ChosoTasks() {
    }

    static void add(Task task) {
        TASKS.add(task);
    }

    static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick());
        bus.addListener(ServerStoppingEvent.class, e -> TASKS.clear());
    }

    private static void tick() {
        for (Task t : new ArrayList<>(TASKS)) {
            boolean alive;
            try {
                alive = t.tick();
            } catch (RuntimeException ex) {
                com.jjkfruits.JJKFruits.LOGGER.error("Choso task failed", ex);
                alive = false;
            }
            if (!alive) {
                TASKS.remove(t);
            }
        }
    }

    /** Convergence: one second of charging into the hand, then the bigger beam fires at wherever Choso looks. */
    static final class Charge implements Task {
        static final int TICKS = 20;
        private final ServerLevel level;
        private final ServerPlayer caster;
        private int age;

        Charge(ServerLevel level, ServerPlayer caster) {
            this.level = level;
            this.caster = caster;
        }

        @Override
        public boolean tick() {
            if (!this.caster.isAlive() || this.caster.isRemoved()) {
                return false;
            }
            Vec3 hand = this.caster.getEyePosition().add(this.caster.getLookAngle().scale(0.9));
            if (this.age == 0) {
                FX.sound(this.level, hand, ModSounds.CHARGE, 1.2F, 2.0F); // two seconds of sound in one
            }
            Vfx.orb(this.level, hand.add(0, -0.3, 0), Vec3.ZERO, 0.08F + 0.012F * this.age, Sorcerer.CHOSO.color, 4);
            FX.implode(this.level, FX.dust(RED_DUST, 1.0F), hand, 2.2, 6);
            this.age++;
            if (this.age >= TICKS) {
                ChosoTechniques.fireBeam(this.level, this.caster, true);
                return false;
            }
            return true;
        }
    }

    /** Supernova: eight blood orbs circle Choso, then fly outward and burst on the first living thing they touch. */
    static final class Supernova implements Task {
        private static final int ORBS = 8;
        private static final double SPEED = 0.9;
        private static final int LIFE = 30;
        private static final float DAMAGE = 8.0F;

        private final ServerLevel level;
        private final ServerPlayer caster;
        private final List<Vec3> pos = new ArrayList<>();
        private final List<Vec3> vel = new ArrayList<>();
        private int age;

        Supernova(ServerLevel level, ServerPlayer caster) {
            this.level = level;
            this.caster = caster;
            Vec3 center = caster.position().add(0, 1.1, 0);
            for (int i = 0; i < ORBS; i++) {
                double a = Math.PI * 2 * i / ORBS;
                Vec3 dir = new Vec3(Math.cos(a), 0.15, Math.sin(a)).normalize();
                this.pos.add(center.add(dir.scale(1.6)));
                this.vel.add(dir.scale(SPEED));
            }
            FX.sound(level, center, ModSounds.BLOOD, 1.4F, 0.8F);
        }

        @Override
        public boolean tick() {
            if (!this.caster.isAlive() || this.caster.isRemoved()) {
                return false;
            }
            this.age++;
            for (int i = this.pos.size() - 1; i >= 0; i--) {
                Vec3 next = this.pos.get(i).add(this.vel.get(i));
                this.pos.set(i, next);
                Vfx.orb(this.level, next, this.vel.get(i), 0.25F, Sorcerer.CHOSO.color, 3);
                LivingEntity victim = null;
                for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(next, next).inflate(0.9),
                        t -> t != this.caster && t.isAlive() && !t.isSpectator())) {
                    victim = e;
                    break;
                }
                if (victim != null) {
                    victim.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.CURSED_TECHNIQUE, this.caster), DAMAGE);
                    Vfx.burst(this.level, next, 1.2F, Sorcerer.CHOSO.color, 7);
                    FX.sound(this.level, next, ModSounds.IMPACT, 0.7F, 1.3F);
                    this.pos.remove(i);
                    this.vel.remove(i);
                }
            }
            if (this.pos.isEmpty() || this.age >= LIFE) {
                for (Vec3 p : this.pos) {
                    FX.burst(this.level, ParticleTypes.CRIMSON_SPORE, p, 2, 0.2, 0.02);
                }
                return false;
            }
            return true;
        }
    }

    /** Slicing Exorcism: a spinning disk flies 20 blocks forward and comes back like a boomerang, cutting what it passes. */
    static final class Disk implements Task {
        static final double RANGE = 20.0;
        static final double SPEED = 0.9;
        static final double RETURN_SPEED = 1.1;
        static final float DAMAGE = 10.0F;

        private final ServerLevel level;
        private final ServerPlayer caster;
        private final Vec3 dir;
        private final Set<LivingEntity> cut = new HashSet<>();
        private Vec3 pos;
        private double travelled;
        private boolean outbound = true;
        private float phase;

        Disk(ServerLevel level, ServerPlayer caster) {
            this.level = level;
            this.caster = caster;
            this.dir = caster.getLookAngle().normalize();
            this.pos = caster.getEyePosition().add(this.dir.scale(1.0));
        }

        @Override
        public boolean tick() {
            if (!this.caster.isAlive() || this.caster.isRemoved()) {
                return false;
            }
            this.phase += 0.7F;
            if (this.outbound) {
                this.pos = this.pos.add(this.dir.scale(SPEED));
                this.travelled += SPEED;
                if (this.travelled >= RANGE) {
                    this.outbound = false;
                    this.cut.clear(); // it may cut the same things again on the way back
                }
            } else {
                Vec3 to = this.caster.getEyePosition().subtract(this.pos);
                double d = to.length();
                if (d < 1.2) {
                    return false;
                }
                this.pos = this.pos.add(to.scale(Math.min(1.0, RETURN_SPEED / d)));
            }
            FX.ring(this.level, FX.dust(RED_DUST, 1.0F), this.pos, this.dir, 1.1, 14, this.phase);
            FX.point(this.level, FX.dust(BRIGHT_RED, 0.8F), this.pos);
            for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(this.pos, this.pos).inflate(1.5),
                    t -> t != this.caster && t.isAlive() && !t.isSpectator())) {
                if (this.cut.add(e)) {
                    e.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.SLASH, this.caster), DAMAGE);
                    FX.burst(this.level, FX.dust(BRIGHT_RED, 1.0F), e.position().add(0, e.getBbHeight() * 0.5, 0), 10, 0.3, 0.1);
                }
            }
            return true;
        }
    }
}
