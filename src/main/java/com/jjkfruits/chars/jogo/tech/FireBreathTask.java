package com.jjkfruits.chars.jogo.tech;

import java.util.List;

import com.jjkfruits.chars.jogo.JogoTasks;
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

/** Fire Breath: a flamethrower cone six blocks long, sustained for two seconds while it is cast. */
public final class FireBreathTask implements JogoTasks.Task {
    private static final int DURATION = 40;
    private static final double REACH = 6.0;
    private static final double COS_HALF_ANGLE = Math.cos(Math.toRadians(28));
    private static final float DAMAGE = 2.5F;

    private final ServerLevel level;
    private final ServerPlayer caster;
    private int age;

    public FireBreathTask(ServerLevel level, ServerPlayer caster) {
        this.level = level;
        this.caster = caster;
    }

    @Override
    public boolean tick() {
        if (this.age >= DURATION || !this.caster.isAlive() || this.caster.level() != this.level) {
            return false;
        }
        this.age++;
        Vec3 eye = this.caster.getEyePosition().add(0, -0.15, 0);
        Vec3 dir = this.caster.getLookAngle().normalize();

        if (this.age % 2 == 1) { // the jet, drawn again every two ticks along the look, as long as it burns
            Vfx.beam(this.level, eye.add(dir.scale(0.9)).add(0, -0.3, 0), eye.add(dir.scale(REACH)), 0.35F, Sorcerer.JOGO.color, 3);
        }
        for (int i = 1; i <= 6; i++) {
            FX.burst(this.level, ParticleTypes.FLAME, eye.add(dir.scale(i * 0.95)), 2, 0.12 + 0.05 * i, 0.03);
        }

        List<LivingEntity> near = this.level.getEntitiesOfClass(LivingEntity.class,
            new AABB(eye, eye.add(dir.scale(REACH))).inflate(2.0),
            e -> e != this.caster && e.isAlive() && !e.isSpectator());
        for (LivingEntity e : near) {
            Vec3 to = e.position().add(0, e.getBbHeight() / 2, 0).subtract(eye);
            double dist = to.length();
            if (dist > REACH + 0.5 || dist < 0.01 || to.normalize().dot(dir) < COS_HALF_ANGLE) {
                continue;
            }
            e.setRemainingFireTicks(60);
            if (this.age % 4 == 0) {
                e.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.FLAME, this.caster), DAMAGE);
            }
        }
        if (this.age % 10 == 1) {
            FX.sound(this.level, eye, ModSounds.FIRE, 1.0F, 1.1F);
        }
        return true;
    }
}
