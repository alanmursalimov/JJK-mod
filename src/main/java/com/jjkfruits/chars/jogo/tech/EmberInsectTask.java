package com.jjkfruits.chars.jogo.tech;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.chars.jogo.JogoTasks;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One Ember Insect: a small fireball that homes in on the nearest enemy within 20 blocks of its caster. */
public final class EmberInsectTask implements JogoTasks.Task {
    private static final double RANGE = 20.0;
    private static final double SPEED = 0.75;
    private static final int LIFE = 90;
    private static final float DAMAGE = 6.0F;

    private final ServerLevel level;
    private final ServerPlayer caster;
    private Vec3 pos;
    private Vec3 vel;
    private @Nullable LivingEntity target;
    private int age;

    public EmberInsectTask(ServerLevel level, ServerPlayer caster, Vec3 start, Vec3 dir) {
        this.level = level;
        this.caster = caster;
        this.pos = start;
        this.vel = dir.scale(0.5);
        FX.burst(level, ParticleTypes.FLAME, start, 3, 0.1, 0.02);
    }

    @Override
    public boolean tick() {
        if (!this.caster.isAlive() || this.caster.level() != this.level) {
            return false;
        }
        this.age++;
        if (this.age > LIFE) {
            FX.burst(this.level, ParticleTypes.SMALL_FLAME, this.pos, 6, 0.2, 0.05);
            return false;
        }
        if (this.target == null || !this.target.isAlive() || this.target.isRemoved() || this.age % 5 == 0) {
            this.target = nearestEnemy();
        }
        if (this.target != null) {
            Vec3 aim = this.target.position().add(0, this.target.getBbHeight() * 0.5, 0).subtract(this.pos);
            Vec3 desired = aim.normalize().scale(SPEED);
            this.vel = this.vel.lerp(desired, 0.22);
        } else {
            this.vel = this.vel.scale(0.96);
        }
        this.pos = this.pos.add(this.vel);
        FX.burst(this.level, ParticleTypes.FLAME, this.pos, 2, 0.05, 0.01);
        FX.burst(this.level, ParticleTypes.SMALL_FLAME, this.pos, 1, 0.08, 0.02);

        if (this.target != null && this.target.getBoundingBox().inflate(0.3).contains(this.pos)) {
            explode(this.target);
            return false;
        }
        return true;
    }

    private void explode(LivingEntity target) {
        target.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.FLAME, this.caster), DAMAGE);
        target.setRemainingFireTicks(100);
        FX.burst(this.level, ParticleTypes.FLAME, this.pos, 14, 0.4, 0.12);
        FX.burst(this.level, ParticleTypes.LAVA, this.pos, 4, 0.3, 0.05);
        this.level.playSound(null, this.pos.x, this.pos.y, this.pos.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.6F, 1.6F);
    }

    private @Nullable LivingEntity nearestEnemy() {
        AABB box = this.caster.getBoundingBox().inflate(RANGE);
        List<LivingEntity> found = this.level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e instanceof Enemy && e.isAlive() && !e.isSpectator());
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : found) {
            if (e.distanceToSqr(this.caster) > RANGE * RANGE) {
                continue;
            }
            double d = e.distanceToSqr(this.pos);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }
}
