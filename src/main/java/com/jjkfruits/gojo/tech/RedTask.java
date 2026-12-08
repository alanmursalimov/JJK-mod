package com.jjkfruits.gojo.tech;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.gojo.GojoTasks;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Reversal: Red. A fast orb of repulsion. On impact it blasts everything away with huge knockback.
 * It never breaks blocks. Maximum Output (sneak): a 1-second charge, then a much bigger, faster, longer-range orb
 * with twice the blast radius, damage and knockback.
 */
public final class RedTask implements GojoTasks.Task {
    private static final double SPEED = 2.4;
    private static final int MAX_TICKS = 22;
    private static final double BLAST_RADIUS = 7.0;
    private static final float DAMAGE = 14.0F;
    /** Maximum Output: charge time before the orb is fired. */
    public static final int MAX_CHARGE = 20;

    private final boolean maximum;
    private final double speed;
    private final int maxTicks;
    private final double blastRadius;
    private final float damage;
    private final double power;
    private final double size;
    private int charge;

    private final ServerLevel level;
    private final ServerPlayer caster;
    private Vec3 pos;
    private Vec3 dir;
    private @Nullable Domain startDomain;
    private int age;

    public RedTask(ServerLevel level, ServerPlayer caster) {
        this(level, caster, false);
    }

    public RedTask(ServerLevel level, ServerPlayer caster, boolean maximum) {
        this.level = level;
        this.caster = caster;
        this.maximum = maximum;
        this.speed = maximum ? 3.2 : SPEED;
        this.maxTicks = maximum ? 30 : MAX_TICKS;
        this.blastRadius = maximum ? BLAST_RADIUS * 2 : BLAST_RADIUS;
        this.damage = maximum ? DAMAGE * 2 : DAMAGE;
        this.power = maximum ? 2.0 : 1.0;
        this.size = maximum ? 2.0 : 1.0;
        this.charge = maximum ? MAX_CHARGE : 0;
        if (maximum) {
            caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, MAX_CHARGE, 3, false, false, false));
        }
        this.dir = caster.getLookAngle().normalize();
        this.pos = caster.getEyePosition().add(this.dir.scale(1.2)).add(0, -0.2, 0);
        this.startDomain = DomainManager.domainAt(level, this.pos);
        FX.explode(level, FX.dust(FX.RED, 1.4F), this.pos, 25, 0.25);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2F, 0.6F);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    @Override
    public boolean tick() {
        if (this.charge > 0) {
            // Maximum Output: the orb swells in front of Gojo, then fires where he is looking.
            if (!this.caster.isAlive() || this.caster.level() != this.level) {
                return false;
            }
            this.charge--;
            this.dir = this.caster.getLookAngle().normalize();
            this.pos = this.caster.getEyePosition().add(this.dir.scale(1.6)).add(0, -0.2, 0);
            double grow = 1.0 - this.charge / (double) MAX_CHARGE;
            FX.sphere(this.level, FX.dust(FX.RED, 2.0F), this.pos, 0.3 + 0.9 * grow, 20, true);
            FX.implode(this.level, FX.dust(0xFF7070, 0.9F), this.pos, 3.0, 8);
            FX.ring(this.level, FX.dust(0xFFB0B0, 0.7F), this.pos, this.dir, 1.2 + grow, 16, this.charge * 0.5);
            if (this.charge % 5 == 0) {
                this.level.playSound(null, this.pos.x, this.pos.y, this.pos.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2F, 0.6F + (float) grow);
            }
            if (this.charge == 0) {
                this.startDomain = DomainManager.domainAt(this.level, this.pos);
                this.level.playSound(null, this.pos.x, this.pos.y, this.pos.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 2.0F, 0.4F);
                this.level.playSound(null, this.pos.x, this.pos.y, this.pos.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.2F, 1.8F);
                FX.shakeAround(this.level, this.pos, 16, 0.5F, 6);
            }
            return true;
        }
        this.age++;
        Vec3 next = this.pos.add(this.dir.scale(this.speed));
        BlockHitResult hit = this.level.clip(new ClipContext(this.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.caster));
        Vec3 end = hit.getType() == HitResult.Type.MISS ? next : hit.getLocation();

        // trail
        FX.line(this.level, FX.dust(FX.RED, (float) (1.8 * this.size)), this.pos, end, 0.35);
        FX.sphere(this.level, FX.dust(0xFF6060, (float) (1.2 * this.size)), end, 0.5 * this.size, (int) (8 * this.size * this.size), true);
        FX.ring(this.level, FX.dust(0xFF9090, 0.6F), end, this.dir, 0.8 * this.size, (int) (10 * this.size), this.age * 0.8);

        if (DomainManager.domainAt(this.level, end) != this.startDomain) {
            explode(this.pos);
            return false;
        }
        LivingEntity target = firstEntity(this.pos, end);
        if (target != null) {
            explode(target.position().add(0, target.getBbHeight() / 2, 0));
            return false;
        }
        if (hit.getType() != HitResult.Type.MISS || this.age >= this.maxTicks) {
            explode(end);
            return false;
        }
        this.pos = end;
        return true;
    }

    private @Nullable LivingEntity firstEntity(Vec3 from, Vec3 to) {
        AABB box = new AABB(from, to).inflate(1.0 * this.size);
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e != this.caster && !e.isSpectator())) {
            if (e.getBoundingBox().inflate(0.6 * this.size).clip(from, to).isPresent()) {
                double d = e.distanceToSqr(from);
                if (d < bestD) {
                    bestD = d;
                    best = e;
                }
            }
        }
        return best;
    }

    private void explode(Vec3 c) {
        AABB box = new AABB(c, c).inflate(this.blastRadius);
        for (Entity e : this.level.getEntities((Entity) null, box, e -> e.isAlive() && !e.isSpectator() && e != this.caster)) {
            Vec3 away = e.position().add(0, e.getBbHeight() / 2, 0).subtract(c);
            double dist = away.length();
            if (dist > this.blastRadius) {
                continue;
            }
            double falloff = 1.0 - dist / this.blastRadius;
            Vec3 push = (dist < 0.1 ? this.dir : away.normalize()).scale((1.2 + 2.6 * falloff) * this.power).add(0, (0.5 + 0.6 * falloff) * Math.min(this.power, 1.5), 0);
            if (e instanceof LivingEntity le) {
                le.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.CURSED_TECHNIQUE, this.caster), (float) (this.damage * (0.35 + 0.65 * falloff)));
            }
            e.setDeltaMovement(e.getDeltaMovement().add(push));
            e.hurtMarked = true;
        }
        FX.explode(this.level, FX.dust(FX.RED, 3.0F), c, (int) (90 * this.size), 1.1 * this.size);
        FX.explode(this.level, FX.dust(0xFFB0B0, 1.5F), c, (int) (50 * this.size), 0.7 * this.size);
        FX.sphere(this.level, FX.dust(FX.RED, 2.0F), c, 2.5 * this.size, (int) (60 * this.size), false);
        FX.ring(this.level, FX.dust(0xFF5050, 1.5F), c, 4.0 * this.size, (int) (48 * this.size));
        if (this.maximum) {
            FX.ring(this.level, FX.dust(0xFF2020, 2.0F), c, this.blastRadius, 90);
            FX.burst(this.level, ParticleTypes.EXPLOSION_EMITTER, c, 3, 2.0, 0);
        }
        FX.burst(this.level, ParticleTypes.EXPLOSION_EMITTER, c, 1, 0, 0);
        FX.burst(this.level, net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFF3030), c, 2, 0.2, 0);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.0F, 1.2F);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.5F, 1.5F);
        FX.shakeAround(this.level, c, 30 * this.size, (float) (0.8 * this.size), 12);
        FX.flashAround(this.level, c, 20 * this.size, 0xFF2020, 0.35F, 8);
    }
}
