package com.jjkfruits.chars.jogo.tech;

import com.jjkfruits.chars.jogo.JogoTasks;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Meteor (Maximum Volcano): a molten ball falls from 40 blocks above the target over three seconds, then explodes
 * with a radius of 8: 50 damage at the centre (less further out), fire, and the terrain breaks where
 * canTechniqueBreak allows it. The caster is immune to Jogo's own fire and is not hurt.
 */
public final class MeteorTask implements JogoTasks.Task {
    private static final int FALL_TICKS = 60;
    private static final double START_HEIGHT = 40.0;
    private static final double RADIUS = 8.0;
    private static final float CENTER_DAMAGE = 50.0F;

    private final ServerLevel level;
    private final ServerPlayer caster;
    private final Vec3 target;
    private int age;

    public MeteorTask(ServerLevel level, ServerPlayer caster, Vec3 target) {
        this.level = level;
        this.caster = caster;
        this.target = target;
        FX.sound(level, target.add(0, START_HEIGHT * 0.5, 0), ModSounds.FIRE, 3.0F, 0.5F);
        Vfx.mark(level, target, (float) RADIUS, Sorcerer.JOGO.color, FALL_TICKS); // where, how wide and when
    }

    @Override
    public boolean tick() {
        if (this.level.getServer() == null) {
            return false;
        }
        this.age++;
        if (this.age < FALL_TICKS) {
            double t = this.age / (double) FALL_TICKS;
            Vec3 ball = this.target.add(0, START_HEIGHT * (1.0 - t), 0);
            // A molten sphere of magma and flame, with a trail of smoke and sparks behind it.
            Vfx.orb(this.level, ball, new Vec3(0, -START_HEIGHT / FALL_TICKS, 0), 2.0F, Sorcerer.JOGO.color, 4);
            FX.sphere(this.level, ParticleTypes.LAVA, ball, 1.1, 6, true);
            FX.burst(this.level, ParticleTypes.FLAME, ball.add(0, 1.8, 0), 8, 0.7, 0.1);
            FX.burst(this.level, ParticleTypes.LARGE_SMOKE, ball.add(0, 2.5, 0), 5, 0.6, 0.05);
            if (this.age % 10 == 0) {
                FX.sound(this.level, ball, ModSounds.WHOOSH, 2.0F, 0.5F + (float) t * 0.3F);
            }
            return true;
        }
        impact();
        return false;
    }

    private void impact() {
        Vec3 c = this.target.add(0, 1, 0);
        AABB box = new AABB(c, c).inflate(RADIUS + 2);
        for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator() && e != this.caster)) {
            Vec3 away = e.position().add(0, e.getBbHeight() / 2, 0).subtract(c);
            double dist = away.length();
            if (dist > RADIUS) {
                continue;
            }
            double falloff = 1.0 - dist / RADIUS;
            Vec3 push = (dist < 0.1 ? new Vec3(0, 1, 0) : away.normalize()).scale(1.5 + 1.5 * falloff).add(0, 0.6 * falloff, 0);
            e.setDeltaMovement(e.getDeltaMovement().add(push));
            e.hurtMarked = true;
            e.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.FLAME, this.caster), (float) (CENTER_DAMAGE * (0.3 + 0.7 * falloff)));
            e.setRemainingFireTicks(120);
        }

        // Terrain: breakable blocks in the blast sphere break (the nearer, the surer), inside the mobGriefing rule.
        int r = (int) RADIUS;
        BlockPos origin = BlockPos.containing(c);
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    double d2 = dx * dx + dy * dy + dz * dz;
                    if (d2 > RADIUS * RADIUS) {
                        continue;
                    }
                    BlockPos p = origin.offset(dx, dy, dz);
                    BlockState state = this.level.getBlockState(p);
                    if (state.isAir() || !CursedPowers.canTechniqueBreak(this.level, p, state, false)) {
                        continue;
                    }
                    double chance = d2 < 25 ? 1.0 : 0.45;
                    if (this.level.getRandom().nextDouble() < chance) {
                        this.level.destroyBlock(p, this.level.getRandom().nextDouble() < 0.25);
                    }
                }
            }
        }

        Vfx.burst(this.level, c, (float) RADIUS, Sorcerer.JOGO.color, 18);
        Vfx.wave(this.level, this.target, (float) RADIUS, Sorcerer.JOGO.color, 16);
        FX.explode(this.level, FX.dust(0xFF6A00, 3.2F), c, 90, 2.0);
        FX.burst(this.level, ParticleTypes.EXPLOSION, c, 8, 3.0, 0);
        FX.burst(this.level, ParticleTypes.LAVA, c, 50, 2.0, 0.4);
        FX.shakeAround(this.level, c, 70, 1.6F, 30);
        FX.flashAround(this.level, c, 40, 0xFF8020, 0.6F, 15);
        FX.sound(this.level, c, ModSounds.IMPACT_HEAVY, 4.0F, 0.6F);
        FX.sound(this.level, c, ModSounds.FIRE, 4.0F, 0.6F);
    }
}
