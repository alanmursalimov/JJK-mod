package com.jjkfruits.chars.jogo.tech;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.chars.jogo.JogoTasks;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.summons.entity.SummonBase;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One Ember Insect: a small fireball that homes in on the nearest living target (hostiles preferred) within 20 blocks of its caster and
 * explodes in flames on contact. It also hits anything living it flies through. */
public final class EmberInsectTask implements JogoTasks.Task {
    private static final double RANGE = 20.0;
    private static final double SPEED = 0.75;
    private static final int LIFE = 90;
    private static final double HIT_MARGIN = 0.4;
    private static final float DAMAGE = 9.0F;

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
            this.target = nearestTarget();
        }
        if (this.target != null) {
            Vec3 aim = this.target.position().add(0, this.target.getBbHeight() * 0.5, 0).subtract(this.pos);
            if (aim.lengthSqr() > 1.0E-6) {
                this.vel = this.vel.lerp(aim.normalize().scale(SPEED), 0.22);
            }
        } else {
            // nothing to hunt: keep drifting forward at a steady pace so it still hits whatever it meets
            double len = this.vel.length();
            if (len > 1.0E-6 && len < 0.4) {
                this.vel = this.vel.scale(0.4 / len);
            }
        }
        Vec3 from = this.pos;
        this.pos = this.pos.add(this.vel);
        FX.burst(this.level, ParticleTypes.FLAME, this.pos, 2, 0.05, 0.01);
        FX.burst(this.level, ParticleTypes.SMALL_FLAME, this.pos, 1, 0.08, 0.02);

        // Swept check along the whole step, so a fast insect cannot jump over a narrow mob.
        LivingEntity hit = firstHit(from, this.pos);
        if (hit != null) {
            explode(hit);
            return false;
        }
        return true;
    }

    private @Nullable LivingEntity firstHit(Vec3 from, Vec3 to) {
        AABB sweep = new AABB(from, to).inflate(HIT_MARGIN + 0.5);
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, sweep, this::validTarget)) {
            AABB box = e.getBoundingBox().inflate(HIT_MARGIN);
            if (box.contains(from) || box.contains(to) || box.clip(from, to).isPresent()) {
                double d = e.distanceToSqr(from);
                if (d < bestD) {
                    bestD = d;
                    best = e;
                }
            }
        }
        return best;
    }

    private boolean validTarget(LivingEntity e) {
        if (e == this.caster || !e.isAlive() || e.isSpectator() || e instanceof ArmorStand) {
            return false;
        }
        if (e instanceof SummonBase s && this.caster.getUUID().equals(s.getOwnerId())) {
            return false;
        }
        return !(e instanceof TamableAnimal t && t.isOwnedBy(this.caster));
    }

    private void explode(LivingEntity target) {
        // Six insects usually land on the same victim within a few ticks: clear the hurt cooldown so each one counts.
        target.invulnerableTime = 0;
        target.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.FLAME, this.caster), DAMAGE);
        target.setRemainingFireTicks(120);
        FX.burst(this.level, ParticleTypes.FLAME, this.pos, 30, 0.5, 0.15);
        FX.burst(this.level, ParticleTypes.LAVA, this.pos, 6, 0.4, 0.05);
        FX.burst(this.level, ParticleTypes.EXPLOSION, this.pos, 1, 0.0, 0.0);
        this.level.playSound(null, this.pos.x, this.pos.y, this.pos.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.6F, 1.6F);
    }

    private @Nullable LivingEntity nearestTarget() {
        AABB box = this.caster.getBoundingBox().inflate(RANGE);
        List<LivingEntity> found = this.level.getEntitiesOfClass(LivingEntity.class, box, this::validTarget);
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : found) {
            if (e.distanceToSqr(this.caster) > RANGE * RANGE) {
                continue;
            }
            double d = e.distanceToSqr(this.pos);
            if (e instanceof Enemy) {
                d *= 0.25; // hostiles are preferred over passive animals
            }
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }
}
