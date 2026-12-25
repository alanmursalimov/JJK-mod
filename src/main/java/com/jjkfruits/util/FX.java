package com.jjkfruits.util;

import com.jjkfruits.network.ScreenFxPayload;
import com.jjkfruits.registry.ModSounds;

import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-side particle and screen effect helpers. Everything here is visual only. */
public final class FX {
    public static final int GOJO_BLUE = 0x2E8BFF;
    public static final int LIGHT_BLUE = 0x9ED8FF;
    public static final int RED = 0xFF2A2A;
    public static final int PURPLE = 0xA020F0;
    public static final int LIGHT_PURPLE = 0xE0A8FF;
    public static final int WHITE = 0xFFFFFF;
    public static final int BLACK = 0x0A0A0A;

    private FX() {
    }

    public static DustParticleOptions dust(int color, float scale) {
        return new DustParticleOptions(color, Mth.clamp(scale, 0.01F, 4.0F));
    }

    public static DustColorTransitionOptions dust(int from, int to, float scale) {
        return new DustColorTransitionOptions(from, to, Mth.clamp(scale, 0.01F, 4.0F));
    }

    /** One particle at a point, visible from far away. */
    public static void point(ServerLevel level, ParticleOptions p, Vec3 pos) {
        level.sendParticles(p, true, true, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
    }

    public static void burst(ServerLevel level, ParticleOptions p, Vec3 pos, int count, double spread, double speed) {
        level.sendParticles(p, true, true, pos.x, pos.y, pos.z, count, spread, spread, spread, speed);
    }

    /** Random points on (or inside, when filled) a sphere. */
    public static void sphere(ServerLevel level, ParticleOptions p, Vec3 c, double radius, int count, boolean filled) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < count; i++) {
            double u = r.nextDouble() * 2 - 1;
            double t = r.nextDouble() * Math.PI * 2;
            double s = Math.sqrt(1 - u * u);
            double rad = filled ? radius * Math.cbrt(r.nextDouble()) : radius;
            point(level, p, c.add(s * Math.cos(t) * rad, u * rad, s * Math.sin(t) * rad));
        }
    }

    /** Horizontal ring. */
    public static void ring(ServerLevel level, ParticleOptions p, Vec3 c, double radius, int count) {
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count;
            point(level, p, c.add(Math.cos(a) * radius, 0, Math.sin(a) * radius));
        }
    }

    /** Ring in the plane perpendicular to {@code axis}. */
    public static void ring(ServerLevel level, ParticleOptions p, Vec3 c, Vec3 axis, double radius, int count, double phase) {
        Vec3 n = axis.normalize();
        Vec3 a = Math.abs(n.y) < 0.95 ? n.cross(new Vec3(0, 1, 0)).normalize() : n.cross(new Vec3(1, 0, 0)).normalize();
        Vec3 b = n.cross(a).normalize();
        for (int i = 0; i < count; i++) {
            double ang = phase + Math.PI * 2 * i / count;
            point(level, p, c.add(a.scale(Math.cos(ang) * radius)).add(b.scale(Math.sin(ang) * radius)));
        }
    }

    public static void line(ServerLevel level, ParticleOptions p, Vec3 from, Vec3 to, double step) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 1.0E-4) {
            return;
        }
        Vec3 dir = d.scale(1.0 / len);
        for (double t = 0; t <= len; t += step) {
            point(level, p, from.add(dir.scale(t)));
        }
    }

    /** Particles at {@code count} random points of a shell that fly inward to the centre (suction look). */
    public static void implode(ServerLevel level, ParticleOptions p, Vec3 c, double radius, int count) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < count; i++) {
            Vec3 off = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().scale(radius);
            Vec3 pos = c.add(off);
            Vec3 v = off.scale(-1.0 / radius);
            // count = 0 makes the xyz-dist arguments a velocity
            level.sendParticles(p, true, true, pos.x, pos.y, pos.z, 0, v.x, v.y, v.z, radius * 0.12);
        }
    }

    /** Particles flying outward from the centre. */
    public static void explode(ServerLevel level, ParticleOptions p, Vec3 c, int count, double speed) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < count; i++) {
            Vec3 v = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
            level.sendParticles(p, true, true, c.x, c.y, c.z, 0, v.x, v.y, v.z, speed);
        }
    }

    /** Black Flash: straight pale cuts cross in the very point that was hit, over a dark burst; with its sound. */
    public static void blackFlash(ServerLevel level, Vec3 c) {
        Vfx.burst(level, c, 2.2F, 0x101014, 9);
        RandomSource r = level.getRandom();
        for (int i = 0; i < 5; i++) {
            Vec3 half = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize().scale(1.4 + r.nextDouble() * 0.8);
            Vfx.cut(level, c.subtract(half), c.add(half), 0xF2DFA0, 6 + i);
        }
        explode(level, dust(BLACK, 1.6F), c, 14, 0.6);
        sound(level, c, ModSounds.BLACK_FLASH, 1.8F, 1.0F);
    }

    /** One of the mod's own sounds ({@link ModSounds}), heard by everybody near. */
    public static void sound(ServerLevel level, Vec3 at, Holder<SoundEvent> sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    // ---- screen effects (client side) -----------------------------------------------------------------------

    /** Coloured full-screen flash for one player. {@code color} is RGB, alpha 0..1. */
    public static void flash(ServerPlayer player, int color, float alpha, int ticks) {
        send(player, new ScreenFxPayload(ScreenFxPayload.FLASH, color, alpha, ticks));
    }

    /** Camera shake for one player. */
    public static void shake(ServerPlayer player, float intensity, int ticks) {
        send(player, new ScreenFxPayload(ScreenFxPayload.SHAKE, 0, intensity, ticks));
    }

    private static void send(ServerPlayer player, ScreenFxPayload payload) {
        if (player.connection != null && player.connection.hasChannel(ScreenFxPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    /** Shake + optional flash for all players within {@code radius}, fading with distance. */
    public static void shakeAround(ServerLevel level, Vec3 c, double radius, float intensity, int ticks) {
        for (ServerPlayer p : level.players()) {
            double d = p.position().distanceTo(c);
            if (d < radius) {
                shake(p, (float) (intensity * (1.0 - d / radius)), ticks);
            }
        }
    }

    public static void flashAround(ServerLevel level, Vec3 c, double radius, int color, float alpha, int ticks) {
        for (ServerPlayer p : level.players()) {
            double d = p.position().distanceTo(c);
            if (d < radius) {
                flash(p, color, (float) (alpha * (1.0 - 0.6 * d / radius)), ticks);
            }
        }
    }
}
