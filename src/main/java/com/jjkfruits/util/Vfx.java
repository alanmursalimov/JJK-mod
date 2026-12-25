package com.jjkfruits.util;

import com.jjkfruits.network.VfxPayload;
import com.jjkfruits.network.VfxPayload.Kind;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Drawn effects (not particles) that everybody near sees. Server side: each call sends one small packet; the client
 * draws it for {@code ticks} (client.fx.VfxRenderer). Colours are 0xRRGGBB; a very dark one (no part above 0x32) turns
 * the look around: black inside, with a glowing rim of its hue. Purely looks, never damage.
 */
public final class Vfx {
    public static final int SHUTTER_SLAM = 4;
    /** The shutters roll up in the last ticks. */
    public static final int SHUTTER_ROLL = 8;
    private static final double SIGHT = 96.0;

    private Vfx() {
    }

    /** A crescent swept through the air: a blade or a claw. {@code roll} in degrees, 0 = level, 90 = straight down. */
    public static void arc(ServerLevel level, Vec3 center, float yaw, float pitch, float roll, float radius, int color, int ticks) {
        send(level, new VfxPayload(Kind.ARC, center, new Vec3(yaw, pitch, roll), radius, color, ticks));
    }

    /** The same crescent, swept towards {@code dir}. */
    public static void arc(ServerLevel level, Vec3 center, Vec3 dir, float roll, float radius, int color, int ticks) {
        Vec3 d = dir.normalize();
        arc(level, center, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.asin(d.y)), roll, radius, color, ticks);
    }

    /** A thin straight cut hanging in the air. */
    public static void cut(ServerLevel level, Vec3 from, Vec3 to, int color, int ticks) {
        send(level, new VfxPayload(Kind.CUT, from, to.subtract(from), 0.0F, color, ticks));
    }

    /** A thick glowing ray with a white core. */
    public static void beam(ServerLevel level, Vec3 from, Vec3 to, float radius, int color, int ticks) {
        send(level, new VfxPayload(Kind.BEAM, from, to.subtract(from), radius, color, ticks));
    }

    /** Jagged lightning. */
    public static void bolt(ServerLevel level, Vec3 from, Vec3 to, int color, int ticks) {
        send(level, new VfxPayload(Kind.BOLT, from, to.subtract(from), 0.0F, color, ticks));
    }

    /**
     * A glowing ball that flies on by {@code motion} every tick. Sent again close to where it is (same colour), the
     * ball that is already there lives on: a steered one is sent every tick or two with a few {@code ticks} each.
     */
    public static void orb(ServerLevel level, Vec3 at, Vec3 motion, float radius, int color, int ticks) {
        send(level, new VfxPayload(Kind.ORB, at, motion, radius, color, ticks));
    }

    /** A burning arrow with its tip at {@code at}. Flies and lives on like an {@link #orb}. */
    public static void arrow(ServerLevel level, Vec3 at, Vec3 motion, float scale, int color, int ticks) {
        send(level, new VfxPayload(Kind.ARROW, at, motion, scale, color, ticks));
    }

    /** A small burning insect with beating wings. Flies and lives on like an {@link #orb}. */
    public static void insect(ServerLevel level, Vec3 at, Vec3 motion, float scale, int color, int ticks) {
        send(level, new VfxPayload(Kind.INSECT, at, motion, scale, color, ticks));
    }

    /** A spinning disk with a toothed edge. Flies and lives on like an {@link #orb}. */
    public static void disk(ServerLevel level, Vec3 at, Vec3 motion, float radius, int color, int ticks) {
        send(level, new VfxPayload(Kind.DISK, at, motion, radius, color, ticks));
    }

    /**
     * Two steel shutters that rush in from both sides, slam after {@link #SHUTTER_SLAM} ticks, stay shut and roll up at
     * the end of {@code ticks}.
     *
     * @param side level, points to one of the two shutters
     */
    public static void shutter(ServerLevel level, Vec3 middle, Vec3 side, float scale, int color, int ticks) {
        send(level, new VfxPayload(Kind.SHUTTER, middle, side.normalize(), scale, color, ticks));
    }

    /** A ring that runs outwards along the ground up to {@code radius}. */
    public static void wave(ServerLevel level, Vec3 ground, float radius, int color, int ticks) {
        send(level, new VfxPayload(Kind.WAVE, ground, Vec3.ZERO, radius, color, ticks));
    }

    /** A ball of light that bursts open and fades. */
    public static void burst(ServerLevel level, Vec3 at, float radius, int color, int ticks) {
        send(level, new VfxPayload(Kind.BURST, at, Vec3.ZERO, radius, color, ticks));
    }

    /** Warning: a circle on the ground that fills up; the blow comes when it is full. */
    public static void mark(ServerLevel level, Vec3 ground, float radius, int color, int ticks) {
        send(level, new VfxPayload(Kind.MARK, ground, Vec3.ZERO, radius, color, ticks));
    }

    /** Warning: a strip on the ground from one point to another that fills up. */
    public static void lane(ServerLevel level, Vec3 from, Vec3 to, float width, int color, int ticks) {
        send(level, new VfxPayload(Kind.LANE, from, to.subtract(from), width, color, ticks));
    }

    private static void send(ServerLevel level, VfxPayload effect) {
        Vec3 end = switch (effect.kind()) {
            case CUT, BEAM, BOLT, LANE -> effect.at().add(effect.to());
            default -> effect.at();
        };
        for (ServerPlayer p : level.players()) {
            Vec3 eye = p.position();
            if ((eye.closerThan(effect.at(), SIGHT) || eye.closerThan(end, SIGHT)) && p.connection != null && p.connection.hasChannel(VfxPayload.TYPE)) {
                PacketDistributor.sendToPlayer(p, effect);
            }
        }
    }
}
