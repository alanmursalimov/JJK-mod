package com.jjkfruits.chars.kashimo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedPowers;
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
            // A jagged line: the straight segment, with random sparks along it.
            FX.line(level, ParticleTypes.ELECTRIC_SPARK, a, b, 0.25);
            FX.burst(level, ParticleTypes.ELECTRIC_SPARK, a.lerp(b, 0.5), 4, 0.5, 0.2);
        }
        level.playSound(null, hand.x, hand.y, hand.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.2F, 1.5F);
    }
}
