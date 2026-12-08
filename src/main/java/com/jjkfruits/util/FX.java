package com.jjkfruits.util;

import com.jjkfruits.network.ScreenFxPayload;

import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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

    /** Black Flash: black sparks with dark red lightning-like streaks. */
    public static void blackFlash(ServerLevel level, Vec3 c) {
        explode(level, dust(BLACK, 1.6F), c, 40, 0.6);
        explode(level, dust(0x8B0000, 1.0F), c, 24, 0.9);
        RandomSource r = level.getRandom();
        for (int i = 0; i < 4; i++) {
            Vec3 dir = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
            Vec3 a = c;
            for (int s = 0; s < 4; s++) {
                Vec3 b = a.add(dir.scale(0.5)).add(r.nextGaussian() * 0.2, r.nextGaussian() * 0.2, r.nextGaussian() * 0.2);
                line(level, dust(0xD00000, 0.6F), a, b, 0.12);
                a = b;
            }
        }
        burst(level, net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFF), c, 1, 0, 0);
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
