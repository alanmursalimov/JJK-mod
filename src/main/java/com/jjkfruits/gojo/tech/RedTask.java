package com.jjkfruits.gojo.tech;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.gojo.GojoTasks;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
        FX.explode(level, FX.dust(FX.RED, 1.4F), this.pos, 10, 0.25);
        if (maximum) {
            FX.sound(level, this.pos, ModSounds.CHARGE, 1.5F, 2.0F); // two seconds of sound in the one second of charging
        } else {
            FX.sound(level, this.pos, ModSounds.RED, 1.6F, 1.0F);
        }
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
            Vfx.orb(this.level, this.pos, Vec3.ZERO, (float) (0.15 + 0.5 * grow), FX.RED, 4);
            FX.implode(this.level, FX.dust(0xFF7070, 0.9F), this.pos, 3.0, 5);
            if (this.charge == 0) {
                this.startDomain = DomainManager.domainAt(this.level, this.pos);
                FX.sound(this.level, this.pos, ModSounds.RED, 2.4F, 0.75F);
                FX.shakeAround(this.level, this.pos, 16, 0.5F, 6);
            }
            return true;
        }
        this.age++;
        Vec3 next = this.pos.add(this.dir.scale(this.speed));
        BlockHitResult hit = this.level.clip(new ClipContext(this.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.caster));
        Vec3 end = hit.getType() == HitResult.Type.MISS ? next : hit.getLocation();

        // the orb draws its own tail; a few sparks stay behind
        Vfx.orb(this.level, this.pos, end.subtract(this.pos), (float) (0.55 * this.size), FX.RED, 3);
        FX.line(this.level, FX.dust(FX.RED, (float) (1.2 * this.size)), this.pos, end, 0.9);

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
        FX.explode(this.level, FX.dust(FX.RED, 3.0F), c, (int) (30 * this.size), 1.1 * this.size);
        // burst and wave reach exactly as far as the blast
        Vfx.burst(this.level, c, (float) this.blastRadius, FX.RED, this.maximum ? 14 : 10);
        Vfx.wave(this.level, c, (float) this.blastRadius, FX.RED, this.maximum ? 16 : 12);
        FX.burst(this.level, ParticleTypes.EXPLOSION, c, (int) (4 * this.size), 1.0 * this.size, 0);
        FX.sound(this.level, c, ModSounds.BURST, 3.0F, this.maximum ? 0.75F : 1.0F);
        FX.sound(this.level, c, ModSounds.IMPACT_HEAVY, 2.5F, 1.1F);
        FX.shakeAround(this.level, c, 30 * this.size, (float) (0.8 * this.size), 12);
        FX.flashAround(this.level, c, 20 * this.size, 0xFF2020, 0.35F, 8);
    }
}
