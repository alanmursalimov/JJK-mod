package com.jjkfruits.sukuna;

import com.jjkfruits.util.FX;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Sukuna visuals. Slashes are white/grey/silver (no blood, ever); red is only used for cursed-energy glow and flames.
 */
public final class SukunaFX {
    public static final int SLASH_WHITE = 0xF4F4F4;
    public static final int SLASH_SILVER = 0xB8BEC8;
    public static final int CURSED_RED = 0xC0101A;
    public static final int DARK_RED = 0x5A0008;

    private SukunaFX() {
    }

    public static void sound(ServerLevel level, Vec3 pos, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    public static void sound(ServerLevel level, Vec3 pos, Holder<SoundEvent> sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** A single thin slash line: white core, silver edge, a few sweep and crit sparks. */
    public static void slashLine(ServerLevel level, Vec3 from, Vec3 to) {
        FX.line(level, FX.dust(SLASH_WHITE, 0.55F), from, to, 0.18);
        RandomSource r = level.getRandom();
        Vec3 d = to.subtract(from);
        double len = d.length();
        int sparks = Math.max(1, (int) (len / 2.5));
        for (int i = 0; i < sparks; i++) {
            Vec3 p = from.add(d.scale(r.nextDouble()));
            FX.point(level, ParticleTypes.SWEEP_ATTACK, p);
            FX.point(level, ParticleTypes.CRIT, p.add(r.nextGaussian() * 0.2, r.nextGaussian() * 0.2, r.nextGaussian() * 0.2));
        }
        FX.line(level, FX.dust(SLASH_SILVER, 0.35F), from.add(0, 0.08, 0), to.add(0, 0.08, 0), 0.4);
    }

    /** A short slash centred on {@code c}, oriented by a random roll in the plane facing {@code dir}. */
    public static void slashAt(ServerLevel level, Vec3 c, Vec3 dir, double halfLength) {
        RandomSource r = level.getRandom();
        Vec3 n = dir.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : dir.normalize();
        Vec3 a = Math.abs(n.y) < 0.95 ? n.cross(new Vec3(0, 1, 0)).normalize() : n.cross(new Vec3(1, 0, 0)).normalize();
        Vec3 b = n.cross(a).normalize();
        double roll = r.nextDouble() * Math.PI;
        Vec3 along = a.scale(Math.cos(roll)).add(b.scale(Math.sin(roll))).scale(halfLength);
        slashLine(level, c.subtract(along), c.add(along));
    }

    /** Several crossing slashes on a target ("Cleave" grid). */
    public static void slashGrid(ServerLevel level, Vec3 c, Vec3 dir, int count, double halfLength) {
        for (int i = 0; i < count; i++) {
            slashAt(level, c.add(level.getRandom().nextGaussian() * 0.2, level.getRandom().nextGaussian() * 0.3, level.getRandom().nextGaussian() * 0.2), dir, halfLength);
        }
    }

    /** Cursed energy glow gathering in a hand. */
    public static void cursedGlow(ServerLevel level, Vec3 c, int count) {
        FX.implode(level, FX.dust(CURSED_RED, 0.8F), c, 1.2, count);
        FX.burst(level, FX.dust(0x1A0000, 1.0F), c, Math.max(1, count / 3), 0.15, 0.0);
    }

    /** Flame charge spiral for Fuga. */
    public static void flameCharge(ServerLevel level, Vec3 c, int age) {
        for (int i = 0; i < 3; i++) {
            double a = age * 0.6 + i * Math.PI * 2 / 3;
            double rad = Math.max(0.2, 1.4 - age * 0.04);
            FX.point(level, ParticleTypes.FLAME, c.add(Math.cos(a) * rad, Math.sin(age * 0.3 + i) * 0.3, Math.sin(a) * rad));
        }
        FX.point(level, ParticleTypes.SMALL_FLAME, c);
        if (age % 3 == 0) {
            FX.point(level, ParticleTypes.LAVA, c);
        }
    }

    /** The big flame explosion of Fuga (visual only: no blocks are touched). */
    public static void flameExplosion(ServerLevel level, Vec3 c, double radius) {
        FX.burst(level, ParticleTypes.EXPLOSION_EMITTER, c, 1, 0, 0);
        FX.explode(level, ParticleTypes.FLAME, c, 160, 0.45 * radius / 4.0);
        FX.explode(level, FX.dust(0xFF5A10, 2.5F), c, 80, 0.6);
        FX.explode(level, FX.dust(CURSED_RED, 2.0F), c, 60, 0.4);
        FX.sphere(level, ParticleTypes.LAVA, c, radius * 0.6, 30, true);
        FX.explode(level, ParticleTypes.LARGE_SMOKE, c, 40, 0.25);
        FX.ring(level, ParticleTypes.FLAME, c.add(0, 0.2, 0), radius, 48);
    }
}
