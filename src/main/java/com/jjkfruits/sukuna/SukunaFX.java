package com.jjkfruits.sukuna;

import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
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
    public static final int FLAME = 0xFF6A10;

    private SukunaFX() {
    }

    public static void sound(ServerLevel level, Vec3 pos, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    public static void sound(ServerLevel level, Vec3 pos, Holder<SoundEvent> sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** A single thin cut hanging in the air, with a spark or two. */
    public static void slashLine(ServerLevel level, Vec3 from, Vec3 to) {
        Vfx.cut(level, from, to, SLASH_SILVER, 8);
        RandomSource r = level.getRandom();
        Vec3 d = to.subtract(from);
        int sparks = Math.max(1, (int) (d.length() / 5.0));
        for (int i = 0; i < sparks; i++) {
            FX.point(level, ParticleTypes.CRIT, from.add(d.scale(r.nextDouble())));
        }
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

    /** Slanted parallel cuts, like the teeth of a comb, over the whole height of a target. */
    public static void slashComb(ServerLevel level, Vec3 c, Vec3 dir, int count, double halfLength) {
        Vec3 side = dir.horizontal().lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : dir.horizontal().normalize().yRot(Mth.HALF_PI);
        double slant = level.getRandom().nextBoolean() ? 0.35 : -0.35;
        Vec3 along = side.add(0, slant, 0).normalize().scale(halfLength);
        for (int i = 0; i < count; i++) {
            Vec3 at = c.add(0, count == 1 ? 0 : halfLength * (1.6 * i / (count - 1) - 0.8), 0);
            slashLine(level, at.subtract(along), at.add(along));
        }
    }

    /** Cursed energy glow gathering in a hand. */
    public static void cursedGlow(ServerLevel level, Vec3 c, int count) {
        FX.implode(level, FX.dust(CURSED_RED, 0.8F), c, 1.2, count);
        FX.burst(level, FX.dust(0x1A0000, 1.0F), c, Math.max(1, count / 3), 0.15, 0.0);
    }

    /** Flame charge spiral for Fuga. */
    public static void flameCharge(ServerLevel level, Vec3 c, int age) {
        Vfx.orb(level, c, Vec3.ZERO, 0.12F + Math.min(age, 30) * 0.011F, FLAME, 4);
        if (age == 0) {
            FX.sound(level, c, ModSounds.CHARGE, 1.4F, 1.33F); // 30 ticks
        }
        for (int i = 0; i < 2; i++) {
            double a = age * 0.6 + i * Math.PI;
            double rad = Math.max(0.2, 1.4 - age * 0.04);
            FX.point(level, ParticleTypes.FLAME, c.add(Math.cos(a) * rad, Math.sin(age * 0.3 + i) * 0.3, Math.sin(a) * rad));
        }
        if (age % 3 == 0) {
            FX.point(level, ParticleTypes.LAVA, c);
        }
    }

    /** The big flame explosion of Fuga (visual only: no blocks are touched). */
    public static void flameExplosion(ServerLevel level, Vec3 c, double radius) {
        Vfx.burst(level, c, (float) radius, FLAME, 14);
        Vfx.wave(level, c, (float) radius, FLAME, 14);
        FX.explode(level, ParticleTypes.FLAME, c, 70, 0.45 * radius / 4.0);
        FX.sphere(level, ParticleTypes.LAVA, c, radius * 0.6, 16, true);
        FX.explode(level, ParticleTypes.LARGE_SMOKE, c, 30, 0.25);
    }
}
