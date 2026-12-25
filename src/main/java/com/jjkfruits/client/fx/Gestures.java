package com.jjkfruits.client.fx;

import static com.jjkfruits.client.fx.HandSignShape.FOLDED;
import static com.jjkfruits.client.fx.HandSignShape.STRAIGHT;

import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import com.jjkfruits.client.fx.HandSignModel.Moment;
import com.jjkfruits.client.fx.HandSignModel.Placed;
import com.jjkfruits.client.fx.HandSignShape.Hand;
import com.jjkfruits.client.fx.VfxRenderer.Shown;
import com.jjkfruits.network.GesturePayload;
import com.jjkfruits.network.GesturePayload.Gesture;
import com.jjkfruits.network.VfxPayload.Kind;
import com.jjkfruits.sukuna.SukunaFX;
import com.jjkfruits.util.FX;

import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Arm movements that belong to a technique. Unlike a hand sign the arms keep moving and follow the eyes: every frame gets
 * its own {@link HandSignShape}. The light at the hands is drawn here too, because it has to stick to them: at the
 * hands of the body for others, in front of the eyes for the caster himself.
 */
final class Gestures {
    private static final float[] POINTING = HandSignShape.fingers(STRAIGHT, FOLDED, FOLDED, FOLDED, HandSignShape.THUMB_OVER_FIST);
    private static final float[] OPEN = HandSignShape.fingers(new float[] {4, 6, -8}, new float[] {4, 8, 0}, new float[] {6, 10, 4}, new float[] {8, 12, 10}, new float[] {40, 0, 0});
    /** The arm that points up leans forward a little, so that it also rises on that side. */
    private static final float UP = -84.0F;
    /** Lightning takes a new path by its age, so its own life has to be endless. */
    static final int ENDLESS = 1_000_000;

    private Gestures() {
    }

    static int color(Gesture g) {
        return switch (g) {
            case PURPLE -> FX.PURPLE;
            case FLAME_BOW -> SukunaFX.FLAME;
            case DISK_THROW -> 0xD01830;
        };
    }

    private static float ease(float t) {
        return (float) Mth.smoothstep(Mth.clamp(t, 0, 1));
    }

    /** 0: the arm points up, 1: it points where he looks. */
    private static float down(float age, int ticks) {
        return ease((age / ticks - GesturePayload.PURPLE_DOWN) / (GesturePayload.PURPLE_AIMED - GesturePayload.PURPLE_DOWN));
    }

    private static float drawn(float age, int ticks) {
        return ease((age - 5) / (ticks - 9));
    }

    // ---- arms -----------------------------------------------------------------------------------------------

    static Moment onBody(Gesture g, float age, int ticks, LivingEntity who, float partial) {
        float yaw = Mth.wrapDegrees(who.getViewYRot(partial) - Mth.rotLerp(partial, who.yBodyRotO, who.yBodyRot));
        return moment(shape(g, age, ticks, who.getViewXRot(partial), yaw), g, age, ticks);
    }

    static Moment moment(HandSignShape shape, Gesture g, float age, int ticks) {
        float up = switch (g) {
            case PURPLE -> 0.18F * ticks;
            case FLAME_BOW -> 5.0F;
            case DISK_THROW -> 1.5F;
        };
        float lower = 1 - ease((age - ticks - 1) / 5.0F);
        return new Moment(shape, ease(age / up) * lower, ease((age - up * 0.4F) / up) * lower, 0, g == Gesture.DISK_THROW ? 0 : Mth.sin(age * 2.6F) * 0.05F);
    }

    /** Same axes as {@link HandSignShape}; {@code pitch} and {@code yaw}: where the head looks, seen from the body. */
    static HandSignShape shape(Gesture g, float age, int ticks, float pitch, float yaw) {
        return switch (g) {
            case PURPLE -> {
                float down = down(age, ticks);
                Quaternionf turn = turn(Mth.lerp(down, UP, pitch), yaw * down);
                yield new HandSignShape(hand(new Vector3f(0, 0, -13.2F).rotate(turn).add(-6, 0, 0), turn, new Vector3f(0, 1, 0), POINTING), null, 0, 0, 0, false);
            }
            case FLAME_BOW -> {
                Quaternionf turn = turn(pitch, yaw);
                float drawn = drawn(age, ticks);
                yield new HandSignShape(hand(new Vector3f(-2 - 2 * drawn, 0, -10.5F + 3 * drawn).rotate(turn), turn, new Vector3f(1, 0, 0), HandSignShape.FIST),
                    hand(new Vector3f(1.5F, 0.3F, -12).rotate(turn), turn, new Vector3f(-1, 0, 0), HandSignShape.FIST), 0, 0, 0, false);
            }
            case DISK_THROW -> {
                Quaternionf turn = turn(pitch, yaw + Mth.lerp(ease(age / 4.5F), -70, 55));
                yield new HandSignShape(hand(new Vector3f(0, 0, -12.8F).rotate(turn).add(-6, 0, 0), turn, new Vector3f(0, 1, 0), OPEN), null, 0, 0, 0, false);
            }
        };
    }

    /** Positive pitch looks down, positive yaw to the right. */
    private static Quaternionf turn(float pitch, float yaw) {
        return new Quaternionf().rotationY(yaw * Mth.DEG_TO_RAD).rotateX(pitch * Mth.DEG_TO_RAD);
    }

    /** A hand whose fingers point forward and whose palm faces {@code palm}, all turned by {@code turn}. */
    private static Hand hand(Vector3f at, Quaternionf turn, Vector3f palm, float[] bend) {
        return new Hand(at, new Vector3f(0, 0, -1).rotate(turn), palm.rotate(turn), bend);
    }

    /** In front of the caster's own eyes; same axes, origin at the eyes. */
    static @Nullable Placed inView(Gesture g, boolean isRight, float age, int ticks, Moment m) {
        if (m.hand(isRight) == null) {
            return null;
        }
        Vector3f wrist;
        Vector3f elbow = new Vector3f(isRight ? -9 : 9, 16, -4);
        Quaternionf turn = turn(0, 0);
        Vector3f palm = new Vector3f(0, 1, 0);
        switch (g) {
            case PURPLE -> {
                float down = down(age, ticks);
                turn = turn(Mth.lerp(down, -78, -4), Mth.lerp(down, 0, -6));
                wrist = new Vector3f(-5.6F, 4.5F, -13).lerp(new Vector3f(-4.6F, 4.4F, -13), down);
                elbow.x = Mth.lerp(down, -7.0F, -9.0F);
            }
            case FLAME_BOW -> {
                palm.set(isRight ? 1 : -1, 0, 0);
                turn = turn(-12, -14);
                wrist = isRight ? new Vector3f(-0.8F, 5.4F, -15).lerp(new Vector3f(-2.8F, 6.6F, -11.2F), drawn(age, ticks)) : new Vector3f(1.6F, 5.3F, -16.8F);
            }
            default -> {
                float out = ease(age / 4.5F);
                turn = turn(-6, Mth.lerp(out, -65, 45));
                wrist = new Vector3f(3, 5, -11).lerp(new Vector3f(-9.5F, 3.5F, -12), out);
            }
        }
        wrist.add(m.tremble(), m.tremble() + 14 * (1 - m.raise()), 0);
        elbow.y += 14 * (1 - m.raise());
        Quaternionf turned = hand(new Vector3f(), turn, palm, POINTING).rotation(isRight);
        Quaternionf along = new Quaternionf().rotationTo(new Vector3f(0, 1, 0).rotate(turned), new Vector3f(wrist).sub(elbow)).mul(turned);
        return new Placed(isRight, wrist, turned, along);
    }

    // ---- light at the hands -----------------------------------------------------------------------------------

    /** Right, up and forward from a point. */
    record Frame(Vec3 at, Vec3 right, Vec3 up, Vec3 forward) {
        Vec3 point(double x, double y, double z) {
            return this.at.add(this.right.scale(x)).add(this.up.scale(y)).add(this.forward.scale(z));
        }
    }

    static Frame eyes(Camera camera) {
        return new Frame(camera.position(), new Vec3(camera.leftVector()).scale(-1), new Vec3(camera.upVector()), new Vec3(camera.forwardVector()));
    }

    /** The first person hands are drawn with a fixed field of view, the world is not: stretches the world to fit. */
    static double wide(Camera camera) {
        return Math.tan(Math.toRadians(camera.getFov() / 2)) / Math.tan(Math.toRadians(35));
    }

    static void lights(List<Shown> shown, LivingEntity who, Gesture g, float age, int ticks, Camera camera, float partial) {
        if (age >= ticks || g == Gesture.DISK_THROW) {
            return;
        }
        if (!camera.isDetached() && camera.entity() == who) {
            inView(shown, g, age, ticks, eyes(camera), wide(camera), who.getId());
        } else {
            double size = who.getBbHeight() / 1.8;
            onBody(shown, g, age, ticks, who.getPosition(partial).add(0, (who.isCrouching() ? 1.05 : 1.30) * size, 0), size,
                Mth.rotLerp(partial, who.yBodyRotO, who.yBodyRot), who.getViewYRot(partial), who.getViewXRot(partial), who.getId());
        }
    }

    static void inView(List<Shown> shown, Gesture g, float age, int ticks, Frame eyes, double wide, int seed) {
        if (g == Gesture.PURPLE) {
            float down = down(age, ticks);
            Vec3 at = eyes.point(Mth.lerp(down, 0.42, 0.20) * wide, Mth.lerp(down, 0.52, -0.16) * wide, Mth.lerp(down, 1.5, 2.1));
            purple(shown, new Frame(at, eyes.right, eyes.up.scale(0.8).add(eyes.forward.scale(0.6)), eyes.forward), 0.62F, age, ticks, seed);
        } else {
            // held low and a little askew like the game's own bow, or the hands would hide it
            Vec3 aim = eyes.right.scale(-0.42).add(eyes.up.scale(0.29)).add(eyes.forward.scale(0.86));
            shown.add(bow(eyes.point(-0.05 * wide, -0.24 * wide, 1.2), aim.scale(0.62), age, ticks, seed));
        }
    }

    /** @param shoulders the point between them */
    static void onBody(List<Shown> shown, Gesture g, float age, int ticks, Vec3 shoulders, double size, float body, float head, float pitch, int seed) {
        float down = down(age, ticks);
        float yaw = Mth.rotLerp(g == Gesture.PURPLE ? down : 1, body, head);
        Vec3 dir = Vec3.directionFromRotation(g == Gesture.PURPLE ? Mth.lerp(down, UP, pitch) : pitch, yaw);
        if (g == Gesture.PURPLE) {
            Vec3 tip = shoulders.add(Vec3.directionFromRotation(0, body + 90).scale(0.35 * size)).add(dir.scale(1.12 * size));
            Vec3 across = Vec3.directionFromRotation(0, yaw + 90);
            // the circle is tilted, or from the front one ball would hide the other
            Vec3 tilted = dir.cross(across).scale(0.75).add(dir.scale(0.66));
            purple(shown, new Frame(tip.add(dir.scale(0.5)), across, tilted, dir), 1.0F, age, ticks, seed);
        } else {
            shown.add(bow(shoulders.add(dir.scale(0.80 * size)), dir.scale(0.85 * size), age, ticks, seed));
        }
    }

    private static Shown bow(Vec3 grip, Vec3 aim, float age, int ticks, int seed) {
        return VfxRenderer.still(Kind.BOW, grip, aim.scale(0.3 + 0.7 * ease(age / 6)), drawn(age, ticks), SukunaFX.FLAME, seed, 0, ENDLESS, age);
    }

    /** Red and Blue circle in the plane of right and up, closer and faster, until they are one. */
    static void purple(List<Shown> shown, Frame f, float size, float age, int ticks, int seed) {
        float t = age / ticks;
        float begin = 0.12F;
        if (t < begin) {
            return;
        }
        float since = age - begin * ticks;
        if (t < GesturePayload.PURPLE_MEET) {
            float way = (t - begin) / (GesturePayload.PURPLE_MEET - begin);
            float apart = 0.72F * size * (1 - way * way * way);
            double turn = 1.0 + since * 0.22 + 7.0 * way * way;
            Vec3 out = f.right.scale(Math.cos(turn)).add(f.up.scale(Math.sin(turn))).scale(apart);
            Vec3 ahead = f.up.scale(Math.cos(turn)).subtract(f.right.scale(Math.sin(turn))).scale((0.15 + 0.10 * way) * size * size); // for the tails
            float r = 0.17F * size * (0.4F + 0.6F * ease(since / 5)) * (1 + 0.3F * way);
            shown.add(VfxRenderer.still(Kind.ORB, f.at.add(out), ahead, r, FX.RED, seed, 0, ENDLESS, since));
            shown.add(VfxRenderer.still(Kind.ORB, f.at.subtract(out), ahead.scale(-1), r, FX.GOJO_BLUE, seed + 1, 0, ENDLESS, since));
            if (way > 0.45F && size > 0.8F) { // right before the eyes it would hide the two
                shown.add(VfxRenderer.still(Kind.BOLT, f.at.add(out), out.scale(-2), 0, FX.LIGHT_PURPLE, seed + 2, age, ENDLESS, since));
            }
            return;
        }
        float met = age - GesturePayload.PURPLE_MEET * ticks;
        float r = size * (0.24F + 0.24F * ease(met / (0.35F * ticks))) * (1 + 0.05F * Mth.sin(age * 1.7F));
        shown.add(VfxRenderer.still(Kind.ORB, f.at, Vec3.ZERO, r, FX.PURPLE, seed, 0, ENDLESS, 2 + met));
        if (met < 7) {
            shown.add(VfxRenderer.still(Kind.BURST, f.at, Vec3.ZERO, 0.95F * size, FX.PURPLE, seed, met, 7, met));
        }
    }
}
