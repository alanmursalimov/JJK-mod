package com.jjkfruits.chars.kashimo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.gojo.Aim;
import com.jjkfruits.util.FX;

import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shared lightning helpers: aiming, the visual bolt (never damages anyone) and the charge bonus. */
public final class KashimoLightning {
    /** Entity tag put on a target by Kashimo's melee hits; his next lightning on it deals double damage. */
    public static final String CHARGED = "kashimo_charged";

    public static final ResourceKey<DamageType> LIGHTNING = ResourceKey.create(Registries.DAMAGE_TYPE, JJKFruits.id("kashimo_lightning"));

    private KashimoLightning() {
    }

    /** The living entity the player looks at within range, or null. */
    public static @Nullable LivingEntity aimEntity(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        AABB box = new AABB(eye, end).inflate(1.5);
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, box,
            e -> e.isAlive() && e != player && !e.isSpectator())) {
            if (e.getBoundingBox().inflate(0.3).clip(eye, end).isPresent()) {
                double d = e.distanceToSqr(eye);
                if (d < bestD) {
                    bestD = d;
                    best = e;
                }
            }
        }
        return best;
    }

    /** Strikes one target: visual bolt (no damage from it), damage, and the charge bonus if present. */
    public static void strike(ServerLevel level, ServerPlayer caster, LivingEntity target, float base) {
        boolean charged = target.entityTags().contains(CHARGED);
        if (charged) {
            target.removeTag(CHARGED);
        }
        float damage = charged ? base * 2.0F : base;
        showBolt(level, target.position());
        target.hurtServer(level, CursedPowers.damage(level, LIGHTNING, caster), damage);
        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, target.position().add(0, target.getBbHeight() / 2, 0), charged ? 30 : 16, 0.4, 0.3);
    }

    /** A purely visual lightning bolt: no damage, no fire, no block changes. */
    public static void showBolt(ServerLevel level, Vec3 at) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.COMMAND);
        if (bolt != null) {
            bolt.setPos(at.x, at.y, at.z);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.WEATHER, 1.0F, 1.3F);
    }

    /** Living entities within the radius of a point that are not yet in the list, nearest first. */
    static @Nullable LivingEntity nextHop(ServerLevel level, ServerPlayer caster, Vec3 from, double radius, Set<LivingEntity> hit) {
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(radius),
            e -> e.isAlive() && e != caster && !e.isSpectator() && !hit.contains(e));
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : near) {
            double d = e.position().distanceToSqr(from);
            if (d <= radius * radius && d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    /** Chain Lightning: arc from the hand to the first target, then up to four more hops. */
    public static void chain(ServerLevel level, ServerPlayer caster, LivingEntity first, Vec3 hand, float base, int extraHops) {
        Set<LivingEntity> hit = new HashSet<>();
        List<Vec3> points = new ArrayList<>();
        points.add(hand);
        LivingEntity current = first;
        for (int i = 0; i <= extraHops && current != null; i++) {
            hit.add(current);
            Vec3 at = current.position().add(0, current.getBbHeight() / 2, 0);
            points.add(at);
            strike(level, caster, current, base);
            current = nextHop(level, caster, at, 6.0, hit);
        }
        for (int i = 1; i < points.size(); i++) {
            Vec3 a = points.get(i - 1);
            Vec3 b = points.get(i);
            jaggedArc(level, a, b);
        }
        level.playSound(null, hand.x, hand.y, hand.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.2F, 1.5F);
    }

    /**
     * Where the player's lightning lands when no living thing is in the way: the looked-at block, or the point at
     * {@code range} in the look direction dropped onto the ground below it (when the ground is within 48 blocks).
     */
    public static Vec3 aimPoint(ServerPlayer player, double range) {
        Aim aim = Aim.of(player, range);
        if (aim.hitSomething) {
            return aim.pos;
        }
        Vec3 end = aim.pos;
        BlockHitResult down = player.level().clip(new ClipContext(end, end.add(0, -48, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return down.getType() == HitResult.Type.MISS ? end : down.getLocation();
    }

    /** Lightning Strike on a spot without a target: a bolt, a scorched ring, and everything within 3 blocks is hit. */
    public static int strikeAt(ServerLevel level, ServerPlayer caster, Vec3 at, float base) {
        showBolt(level, at);
        int hits = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(3.0, 3.0, 3.0),
                e -> e.isAlive() && e != caster && !e.isSpectator())) {
            if (e.position().add(0, e.getBbHeight() / 2, 0).distanceTo(at) <= 3.2) {
                strike(level, caster, e, base);
                hits++;
            }
        }
        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, at.add(0, 0.3, 0), 36, 0.6, 0.5);
        FX.explode(level, FX.dust(0x9FE8FF, 1.4F), at.add(0, 0.3, 0), 30, 0.5);
        FX.ring(level, FX.dust(0x6FD8FF, 1.1F), at.add(0, 0.1, 0), 2.2, 24);
        FX.burst(level, ParticleTypes.SMOKE, at.add(0, 0.2, 0), 8, 0.4, 0.03);
        FX.shakeAround(level, at, 24, 0.5F, 6);
        return hits;
    }

    /** A crackling arc between two points: a jagged chain of sparks (the straight segment with random kinks). */
    public static void jaggedArc(ServerLevel level, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a);
        double len = d.length();
        if (len < 1.0E-3) {
            return;
        }
        int segs = Math.max(2, (int) (len / 1.4));
        Vec3 prev = a;
        for (int i = 1; i <= segs; i++) {
            Vec3 next = a.add(d.scale((double) i / segs));
            if (i < segs) {
                double k = 0.4;
                next = next.add((level.getRandom().nextDouble() - 0.5) * k, (level.getRandom().nextDouble() - 0.5) * k, (level.getRandom().nextDouble() - 0.5) * k);
            }
            FX.line(level, FX.dust(0x9FE8FF, 0.8F), prev, next, 0.3);
            FX.line(level, ParticleTypes.ELECTRIC_SPARK, prev, next, 0.9);
            prev = next;
        }
        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, a.lerp(b, 0.5), 4, 0.5, 0.2);
    }

    /** Chain Lightning with nothing to hit: the arc runs into the ground or ends in the air, with a bolt and sparks there. */
    public static void arcToPoint(ServerLevel level, Vec3 hand, Vec3 at, boolean ground) {
        jaggedArc(level, hand, at);
        if (ground) {
            showBolt(level, at);
        }
        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, at, 30, 0.5, 0.5);
        FX.explode(level, FX.dust(0x9FE8FF, 1.2F), at, 20, 0.4);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.0F, 1.6F);
        level.playSound(null, hand.x, hand.y, hand.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.8F, 1.8F);
    }

    /** Whether the aim point is on a block (as opposed to empty air at maximum range). */
    public static boolean hitsBlock(ServerPlayer player, double range) {
        return Aim.of(player, range).hitSomething;
    }
}
