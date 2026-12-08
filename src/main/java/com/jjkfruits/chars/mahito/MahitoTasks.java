package com.jjkfruits.chars.mahito;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.jjkfruits.util.FX;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Short server-side tasks for Mahito (the Polymorphic Soul Isomer). Ticked from the server tick event. */
public final class MahitoTasks {
    /** One step per tick. Return false when finished. */
    public interface Task {
        boolean tick();
    }

    private static final List<Task> TASKS = new ArrayList<>();

    private MahitoTasks() {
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

    /**
     * Polymorphic Soul Isomer: a compressed ball of transfigured souls flies along the look direction. On impact (or
     * after its range) it bursts into four fragments that fly outward and each hit what they touch once.
     */
    public static final class SoulIsomerTask implements Task {
        public static final int BALL_TICKS = 24;
        public static final double BALL_SPEED = 1.0;
        public static final int FRAGMENT_TICKS = 10;
        public static final double FRAGMENT_SPEED = 0.8;
        public static final float DAMAGE = 6.0F;

        private final ServerLevel level;
        private final ServerPlayer caster;
        private final Vec3 dir;
        private Vec3 pos;
        private int age;
        private boolean burst;
        private final Vec3[] fragDirs = new Vec3[4];
        private final Set<UUID> hit = new HashSet<>();

        public SoulIsomerTask(ServerPlayer caster, Vec3 start, Vec3 dir) {
            this.level = (ServerLevel) caster.level();
            this.caster = caster;
            this.pos = start;
            this.dir = dir;
        }

        @Override
        public boolean tick() {
            if (!this.caster.isAlive() || this.caster.level() != this.level) {
                return false;
            }
            if (!this.burst) {
                Vec3 next = this.pos.add(this.dir.scale(BALL_SPEED));
                this.pos = next;
                this.age++;
                FX.point(this.level, FX.dust(0x3A2A4A, 1.2F), this.pos);
                FX.point(this.level, ParticleTypes.SOUL, this.pos);
                LivingEntity hitTarget = firstVictimNear(this.pos, 1.0);
                BlockPos block = BlockPos.containing(this.pos);
                boolean solid = !this.level.getBlockState(block).getCollisionShape(this.level, block).isEmpty();
                if (hitTarget != null || solid || this.age >= BALL_TICKS) {
                    explode();
                }
                return true;
            }
            // fragments fly outward for a few ticks
            this.age++;
            for (int i = 0; i < this.fragDirs.length; i++) {
                Vec3 f = this.fragDirs[i];
                Vec3 p = this.pos.add(f.scale(FRAGMENT_SPEED * (this.age - BALL_TICKS)));
                FX.point(this.level, FX.dust(0x6A5A8A, 1.0F), p);
                for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(1.0), x -> x != this.caster && x.isAlive() && !x.isSpectator())) {
                    if (this.hit.add(e.getUUID())) {
                        MahitoEvents.soulHit(this.caster, e, DAMAGE);
                    }
                }
            }
            return this.age < BALL_TICKS + FRAGMENT_TICKS;
        }

        private void explode() {
            this.burst = true;
            this.age = BALL_TICKS;
            FX.explode(this.level, FX.dust(0x3A2A4A, 1.6F), this.pos, 40, 0.5);
            FX.burst(this.level, ParticleTypes.SCULK_SOUL, this.pos, 20, 0.5, 0.2);
            this.level.playSound(null, this.pos.x, this.pos.y, this.pos.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.4F, 0.5F);
            // four fragments: spread around the horizontal plane
            Vec3 base = this.dir.multiply(1, 0, 1);
            if (base.lengthSqr() < 1.0E-4) {
                base = new Vec3(1, 0, 0);
            }
            base = base.normalize();
            Vec3 side = new Vec3(-base.z, 0, base.x);
            this.fragDirs[0] = base.add(side.scale(0.5)).normalize();
            this.fragDirs[1] = base.add(side.scale(-0.5)).normalize();
            this.fragDirs[2] = side.add(base.scale(-0.2)).normalize();
            this.fragDirs[3] = side.scale(-1).add(base.scale(-0.2)).normalize();
        }

        private LivingEntity firstVictimNear(Vec3 p, double radius) {
            List<LivingEntity> near = this.level.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(radius),
                x -> x != this.caster && x.isAlive() && !x.isSpectator());
            return near.isEmpty() ? null : near.get(0);
        }
    }
}
