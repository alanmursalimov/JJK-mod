package com.jjkfruits.chars.inumaki;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Timed results of Inumaki's commands that keep working after the words are spoken, and the visual voice waves. */
public final class InumakiTasks {
    public interface Task {
        /** @return false when finished */
        boolean tick();

        /** Server stopping or forced end: undo changes (AI back on, gravity back on). */
        default void finish() {
        }
    }

    private static final List<Task> TASKS = new ArrayList<>();
    /** Which speaker's command each task belongs to (visual waves have no owner). */
    private static final Map<Task, UUID> OWNERS = new IdentityHashMap<>();
    /** Potion effects each speaker's commands put on victims, so a new command can take them off again. */
    private static final Map<UUID, List<Applied>> APPLIED = new HashMap<>();
    /** The speaker whose command is being applied right now. */
    private static UUID current;

    /** {@code before}: what the victim already had of this effect (a potion, a beacon...), put back on cancel. */
    private record Applied(LivingEntity victim, Holder<MobEffect> effect, int amplifier, int ticks, long until,
            MobEffectInstance before) {
    }

    private InumakiTasks() {
    }

    static void add(Task task) {
        TASKS.add(task);
        if (current != null && !(task instanceof Wave)) {
            OWNERS.put(task, current);
        }
    }

    /** Marks the start of a command by this speaker: tasks and effects added until {@link #endCommand} belong to him. */
    static void beginCommand(ServerPlayer speaker) {
        current = speaker.getUUID();
    }

    static void endCommand() {
        current = null;
    }

    /** Puts a potion effect on a victim and remembers it so that {@link #cancel} can remove exactly this effect. */
    static void giveEffect(LivingEntity victim, Holder<MobEffect> effect, int ticks, int amplifier, boolean ambient, boolean particles) {
        MobEffectInstance had = victim.getEffect(effect);
        MobEffectInstance before = had == null ? null
            : new MobEffectInstance(effect, had.getDuration(), had.getAmplifier(), had.isAmbient(), had.isVisible(), had.showIcon());
        victim.addEffect(new MobEffectInstance(effect, ticks, amplifier, ambient, particles, true));
        if (current == null) {
            return;
        }
        List<Applied> list = APPLIED.computeIfAbsent(current, k -> new ArrayList<>());
        long now = victim.level().getGameTime();
        list.removeIf(a -> a.until < now || a.victim.isRemoved());
        list.add(new Applied(victim, effect, amplifier, ticks, now + ticks, before));
    }

    /**
     * A new command cancels the previous one: every task of this speaker ends right now (AI back on, gravity back on,
     * pulls and pushes stop) and the potion effects his commands applied are taken off their victims again.
     */
    static void cancel(ServerPlayer speaker) {
        UUID id = speaker.getUUID();
        for (Iterator<Task> it = TASKS.iterator(); it.hasNext();) {
            Task t = it.next();
            if (id.equals(OWNERS.get(t))) {
                it.remove();
                OWNERS.remove(t);
                try {
                    t.finish();
                } catch (RuntimeException ex) {
                    com.jjkfruits.JJKFruits.LOGGER.error("Inumaki task cancel failed", ex);
                }
            }
        }
        List<Applied> list = APPLIED.remove(id);
        if (list == null) {
            return;
        }
        for (Applied a : list) {
            LivingEntity v = a.victim;
            if (v.isRemoved() || !v.isAlive() || v.level().getGameTime() > a.until) {
                continue;
            }
            MobEffectInstance cur = v.getEffect(a.effect);
            // Only the effect this command gave: a stronger or longer effect from something else stays.
            if (cur != null && cur.getAmplifier() == a.amplifier && cur.getDuration() <= a.ticks) {
                v.removeEffect(a.effect);
                // removeEffect also drops what the command's effect was covering up: give that back.
                MobEffectInstance b = a.before;
                if (b != null) {
                    long elapsed = v.level().getGameTime() - (a.until - a.ticks);
                    int left = b.isInfiniteDuration() ? MobEffectInstance.INFINITE_DURATION : (int) (b.getDuration() - elapsed);
                    if (left == MobEffectInstance.INFINITE_DURATION || left > 0) {
                        v.addEffect(new MobEffectInstance(a.effect, left, b.getAmplifier(), b.isAmbient(), b.isVisible(), b.showIcon()));
                    }
                }
            }
        }
    }

    static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick());
        bus.addListener(ServerStoppingEvent.class, e -> {
            for (Task t : new ArrayList<>(TASKS)) {
                t.finish();
            }
            TASKS.clear();
            OWNERS.clear();
            APPLIED.clear();
        });
    }

    private static void tick() {
        if (TASKS.isEmpty()) {
            return;
        }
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
                OWNERS.remove(t);
                t.finish();
            }
        }
    }

    private static Vec3 center(LivingEntity e) {
        return e.position().add(0, e.getBbHeight() * 0.5, 0);
    }

    // ---- the visible voice ------------------------------------------------------------------------------------

    /**
     * The voice made visible: rings of sound travelling out along the cone (or a growing sphere and a floor ring when
     * all around), alternating purple and black, with cursed glyphs and sonic booms riding in them. No gameplay effect.
     */
    static final class Wave implements Task {
        private static final int STEPS = 10;
        private final ServerLevel level;
        private final Vec3 origin;
        private final Vec3 dir;
        private final boolean around;
        private int age;

        Wave(ServerLevel level, Vec3 origin, Vec3 dir, boolean around) {
            this.level = level;
            this.origin = origin;
            this.dir = dir.normalize();
            this.around = around;
        }

        @Override
        public boolean tick() {
            double reach = this.around ? InumakiVoice.AROUND_RANGE : InumakiVoice.RANGE;
            double d = reach * (this.age + 1) / STEPS;
            ParticleOptions main = FX.dust(this.age % 2 == 0 ? InumakiVoice.VOICE_PURPLE : InumakiVoice.VOICE_DARK, 1.6F);
            ParticleOptions edge = FX.dust(this.age % 2 == 0 ? InumakiVoice.VOICE_DARK : 0xE6D8FF, 1.1F);
            if (this.around) {
                FX.sphere(this.level, main, this.origin, d, Mth.clamp((int) (d * d * 0.5), 16, 60), false);
                FX.ring(this.level, edge, this.origin.add(0, -1.2, 0), d, Mth.clamp((int) (d * 6), 16, 80));
                FX.ring(this.level, main, this.origin, new Vec3(1, 0, 0), d, Mth.clamp((int) (d * 4), 12, 60), 0.0);
                FX.burst(this.level, ParticleTypes.ENCHANT, this.origin, 16, d * 0.5, 0.6);
                if (this.age == 0 || this.age == 4) {
                    FX.point(this.level, ParticleTypes.SONIC_BOOM, this.origin);
                }
            } else {
                double r = d * Math.tan(Math.toRadians(InumakiVoice.HALF_CONE_DEG));
                Vec3 c = this.origin.add(this.dir.scale(d));
                FX.ring(this.level, main, c, this.dir, r, Mth.clamp((int) (r * 4), 12, 60), this.age * 0.4);
                FX.ring(this.level, edge, c, this.dir, r * 0.6, Mth.clamp((int) (r * 2), 8, 30), -this.age * 0.4);
                FX.burst(this.level, ParticleTypes.ENCHANT, c, 10, Math.max(0.6, r * 0.55), 0.6);
                if (this.age % 2 == 1) { // level crescents run ahead inside the cone that hears it
                    Vfx.arc(this.level, this.origin.add(this.dir.scale(d * 0.5)), this.dir, 0.0F, (float) Mth.clamp(d * 0.5, 1.2, 9.0), Sorcerer.INUMAKI.color, 6);
                }
                if (this.age % 3 == 0) {
                    FX.point(this.level, ParticleTypes.SONIC_BOOM, c);
                }
            }
            return ++this.age < STEPS;
        }
    }

    /** Glyphs and a ring of dark energy around a victim while a command holds it. */
    static final class Aura implements Task {
        private final LivingEntity target;
        private final int ticks;
        private final int color;
        private int age;

        Aura(LivingEntity target, int ticks, int color) {
            this.target = target;
            this.ticks = ticks;
            this.color = color;
        }

        @Override
        public boolean tick() {
            if (!this.target.isAlive() || this.age >= this.ticks) {
                return false;
            }
            if (this.age % 4 == 0 && this.target.level() instanceof ServerLevel level) {
                Vec3 c = center(this.target);
                FX.burst(level, ParticleTypes.ENCHANT, c, 8, Math.max(0.4, this.target.getBbWidth() * 0.6), 0.5);
                FX.ring(level, FX.dust(this.color, 1.0F), this.target.position().add(0, 0.15, 0), this.target.getBbWidth() * 0.8 + 0.3, 10);
                FX.point(level, FX.dust(InumakiVoice.VOICE_DARK, 1.4F), c.add(0, this.target.getBbHeight() * 0.7, 0));
            }
            this.age++;
            return true;
        }
    }

    // ---- command results --------------------------------------------------------------------------------------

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
                Vec3 goal = this.mob.position().add(flat.normalize().scale(24.0));
                this.mob.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.6);
            }
            return true;
        }

        @Override
        public void finish() {
            this.mob.getNavigation().stop();
        }
    }

    /** Run away on a player (or anything that is not a Mob): forced to run away from Inumaki for a few seconds. */
    static final class Repel implements Task {
        private final LivingEntity target;
        private final LivingEntity from;
        private final int ticks;
        private final double speed;
        private int age;

        Repel(LivingEntity target, LivingEntity from, int ticks, double speed) {
            this.target = target;
            this.from = from;
            this.ticks = ticks;
            this.speed = speed;
        }

        @Override
        public boolean tick() {
            if (!this.target.isAlive() || this.age++ >= this.ticks) {
                return false;
            }
            Vec3 away = this.target.position().subtract(this.from.position());
            Vec3 flat = new Vec3(away.x, 0, away.z);
            if (flat.lengthSqr() < 1.0E-4) {
                flat = new Vec3(1, 0, 0);
            }
            Vec3 v = flat.normalize().scale(this.speed);
            this.target.setDeltaMovement(v.x, Math.max(this.target.getDeltaMovement().y, 0.0), v.z);
            this.target.hurtMarked = true;
            return true;
        }
    }

    /** Blast away: after the push, hitting a wall within a second deals extra damage. */
    static final class WallSlam implements Task {
        private final ServerLevel level;
        private final ServerPlayer caster;
        private final LivingEntity target;
        private final float damage;
        private int age;

        WallSlam(ServerLevel level, ServerPlayer caster, LivingEntity target, float damage) {
            this.level = level;
            this.caster = caster;
            this.target = target;
            this.damage = damage;
        }

        @Override
        public boolean tick() {
            if (!this.target.isAlive() || ++this.age > 14) {
                return false;
            }
            if (this.age > 1 && this.target.horizontalCollision) {
                Vec3 c = center(this.target);
                this.target.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.CURSED_TECHNIQUE, this.caster), this.damage);
                FX.burst(this.level, ParticleTypes.CRIT, c, 24, 0.5, 0.4);
                FX.explode(this.level, FX.dust(InumakiVoice.VOICE_PURPLE, 1.4F), c, 24, 0.5);
                this.level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 1.4F);
                return false;
            }
            return true;
        }
    }

    /** Crush: the victim is pressed into the ground by an invisible weight for a few seconds. */
    static final class Press implements Task {
        private final ServerLevel level;
        private final LivingEntity target;
        private final int ticks;
        private int age;

        Press(ServerLevel level, LivingEntity target, int ticks) {
            this.level = level;
            this.target = target;
            this.ticks = ticks;
        }

        @Override
        public boolean tick() {
            if (!this.target.isAlive() || this.age++ >= this.ticks) {
                return false;
            }
            Vec3 m = this.target.getDeltaMovement();
            this.target.setDeltaMovement(m.x * 0.2, Math.min(m.y, 0.0) - 0.7, m.z * 0.2);
            this.target.fallDistance = 0.0F;
            this.target.hurtMarked = true;
            if (this.age % 4 == 1) {
                Vec3 feet = this.target.position().add(0, 0.1, 0);
                double w = this.target.getBbWidth();
                FX.ring(this.level, FX.dust(InumakiVoice.VOICE_DARK, 1.6F), feet, w * 0.9, 14);
                FX.burst(this.level, ParticleTypes.ENCHANT, feet.add(0, this.target.getBbHeight() + 0.5, 0), 6, w * 0.5, 0.5);
                FX.burst(this.level, ParticleTypes.CLOUD, feet, 3, w * 0.5, 0.02);
            }
            return true;
        }
    }

    /** Twist: the victim is spun around violently. Players get their view rotated. */
    static final class Spin implements Task {
        private final ServerLevel level;
        private final LivingEntity target;
        private final int ticks;
        private final float step;
        private int age;

        Spin(ServerLevel level, LivingEntity target, int ticks, float step) {
            this.level = level;
            this.target = target;
            this.ticks = ticks;
            this.step = step;
        }

        @Override
        public boolean tick() {
            if (!this.target.isAlive() || this.age++ >= this.ticks) {
                return false;
            }
            float yaw = Mth.wrapDegrees(this.target.getYRot() + this.step);
            this.target.setYRot(yaw);
            this.target.setYHeadRot(yaw);
            this.target.setYBodyRot(yaw);
            if (this.target instanceof ServerPlayer sp) {
                sp.connection.send(new ClientboundPlayerRotationPacket(yaw, false, sp.getXRot(), false));
            }
            // A corkscrew of dark energy around the body.
            Vec3 c = center(this.target);
            double h = (this.age % 10) / 10.0 * this.target.getBbHeight();
            for (int i = 0; i < 2; i++) {
                double a = this.age * 0.9 + i * Math.PI;
                FX.point(this.level, FX.dust(i == 0 ? InumakiVoice.VOICE_PURPLE : InumakiVoice.VOICE_DARK, 1.3F),
                    this.target.position().add(Math.cos(a) * 0.8, h, Math.sin(a) * 0.8));
            }
            if (this.age % 3 == 0) {
                FX.burst(this.level, ParticleTypes.ENCHANT, c, 5, 0.5, 0.5);
            }
            return true;
        }
    }

    /**
     * Plummet: the victim is thrown up for a moment, then slammed down hard. The damage grows with the height they
     * fell, and the landing sends out a shockwave that hurts whatever stands next to them.
     */
    static final class Plummet implements Task {
        private static final int LIFT_TICKS = 8;
        private final ServerLevel level;
        private final ServerPlayer caster;
        private final LivingEntity target;
        private final boolean weak;
        private double peakY;
        private int age;

        Plummet(ServerLevel level, ServerPlayer caster, LivingEntity target, boolean weak) {
            this.level = level;
            this.caster = caster;
            this.target = target;
            this.weak = weak;
            this.peakY = target.getY();
        }

        @Override
        public boolean tick() {
            if (!this.target.isAlive() || this.age > 100) {
                return false;
            }
            this.age++;
            this.target.fallDistance = 0.0F;
            if (this.age <= LIFT_TICKS) {
                this.target.setDeltaMovement(0, 0.95, 0);
                this.target.hurtMarked = true;
                this.peakY = Math.max(this.peakY, this.target.getY());
                if (this.age % 2 == 0) {
                    FX.burst(this.level, ParticleTypes.ENCHANT, center(this.target), 8, 0.5, 0.5);
                }
                return true;
            }
            this.peakY = Math.max(this.peakY, this.target.getY());
            FX.burst(this.level, FX.dust(InumakiVoice.VOICE_DARK, 1.6F), center(this.target), 5, 0.3, 0.02);
            if (this.age > LIFT_TICKS + 2 && (this.target.onGround() || this.target.isInWater())) {
                land();
                return false;
            }
            this.target.setDeltaMovement(0, -2.6, 0);
            this.target.hurtMarked = true;
            return true;
        }

        private void land() {
            double fell = Math.max(0.0, this.peakY - this.target.getY());
            float cap = this.weak ? 20.0F : 38.0F;
            float damage = Math.min(cap, (float) (8.0 + fell * 1.4) * (this.weak ? 0.7F : 1.0F));
            Vec3 feet = this.target.position().add(0, 0.1, 0);
            this.target.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.CURSED_TECHNIQUE, this.caster), damage);
            this.target.fallDistance = 0.0F;
            for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(feet, feet).inflate(3.5),
                    t -> t != this.caster && t != this.target && t.isAlive() && !t.isSpectator())) {
                e.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.CURSED_TECHNIQUE, this.caster), this.weak ? 3.0F : 6.0F);
                e.setDeltaMovement(e.getDeltaMovement().add(0, 0.5, 0));
                e.hurtMarked = true;
            }
            for (int i = 0; i < 3; i++) {
                FX.ring(this.level, FX.dust(i % 2 == 0 ? InumakiVoice.VOICE_PURPLE : InumakiVoice.VOICE_DARK, 1.8F), feet, 1.2 + i * 1.1, 24 + i * 8);
            }
            FX.burst(this.level, ParticleTypes.EXPLOSION, feet, 3, 0.8, 0);
            FX.burst(this.level, ParticleTypes.CLOUD, feet, 24, 1.2, 0.15);
            FX.burst(this.level, ParticleTypes.ENCHANT, feet.add(0, 1, 0), 30, 1.0, 0.6);
            FX.shakeAround(this.level, feet, 20, 0.8F, 10);
            this.level.playSound(null, feet.x, feet.y, feet.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.6F, 0.7F);
            this.level.playSound(null, feet.x, feet.y, feet.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8F, 0.5F);
        }
    }

    /** Come here: the victim is dragged through the air straight to Inumaki. */
    static final class Pull implements Task {
        private final ServerLevel level;
        private final ServerPlayer caster;
        private final LivingEntity target;
        private final double power;
        private int age;

        Pull(ServerLevel level, ServerPlayer caster, LivingEntity target, double power) {
            this.level = level;
            this.caster = caster;
            this.target = target;
            this.power = power;
        }

        @Override
        public boolean tick() {
            if (!this.target.isAlive() || !this.caster.isAlive() || this.age++ >= 30) {
                return false;
            }
            Vec3 to = this.caster.position().add(0, 0.2, 0).subtract(this.target.position());
            double dist = to.length();
            if (dist < 2.4) {
                this.target.setDeltaMovement(Vec3.ZERO);
                this.target.hurtMarked = true;
                return false;
            }
            Vec3 v = to.scale(1.0 / dist).scale(Math.min(2.6, 0.7 + dist * 0.12) * this.power);
            this.target.setDeltaMovement(v.x, v.y * 0.6 + 0.08, v.z);
            this.target.fallDistance = 0.0F;
            this.target.hurtMarked = true;
            if (this.age % 2 == 0) {
                FX.line(this.level, FX.dust(this.age % 4 == 0 ? InumakiVoice.VOICE_PURPLE : InumakiVoice.VOICE_DARK, 1.2F),
                    this.caster.getEyePosition().add(0, -0.3, 0), center(this.target), 1.2);
            }
            return true;
        }
    }

    /** Stop: a projectile hangs motionless in mid-air for a while, then drops (fireballs are cancelled). */
    static final class Hold implements Task {
        private final ServerLevel level;
        private final Projectile projectile;
        private final Vec3 held;
        private final int ticks;
        private final boolean hadNoGravity;
        private int age;

        Hold(ServerLevel level, Projectile projectile, int ticks) {
            this.level = level;
            this.projectile = projectile;
            this.held = projectile.position();
            this.ticks = ticks;
            this.hadNoGravity = projectile.isNoGravity();
            projectile.setNoGravity(true);
        }

        @Override
        public boolean tick() {
            if (this.projectile.isRemoved() || this.age++ >= this.ticks) {
                return false;
            }
            this.projectile.setNoGravity(true);
            this.projectile.setDeltaMovement(Vec3.ZERO);
            this.projectile.setPos(this.held);
            if (this.age % 5 == 1) {
                FX.burst(this.level, ParticleTypes.ENCHANT, this.held, 6, 0.4, 0.5);
                FX.ring(this.level, FX.dust(InumakiVoice.VOICE_PURPLE, 1.0F), this.held, 0.5, 8);
            }
            return true;
        }

        @Override
        public void finish() {
            if (this.projectile.isRemoved()) {
                return;
            }
            if (this.hadNoGravity) {
                // Fireballs and the like would fly on: the words cancel them for good.
                FX.burst(this.level, ParticleTypes.SMOKE, this.held, 10, 0.3, 0.02);
                this.projectile.discard();
            } else {
                this.projectile.setNoGravity(false);
            }
        }
    }
}
