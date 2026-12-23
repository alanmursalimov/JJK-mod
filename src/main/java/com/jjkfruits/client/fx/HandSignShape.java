package com.jjkfruits.client.fx;

import java.util.EnumMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.Sorcerer;

/**
 * The hand sign of one character. Lengths are model pixels, axes are those of the player model (right hand at -x,
 * down is +y, forward is -z) with the point between the shoulders as the origin; angles are degrees.
 *
 * @param left      null: the left arm stays as it is
 * @param yaw       turns both hands together for onlookers, so that the sign is not seen edge-on from the front
 * @param viewPitch the same for the caster's own eyes: tips the fingertips away from him (negative: towards him)
 * @param viewYaw   and turning
 * @param strike    the right hand comes down onto the left one at the end
 */
record HandSignShape(Hand right, @Nullable Hand left, float yaw, float viewPitch, float viewYaw, boolean strike) {
    /**
     * @param at      middle of the palm
     * @param fingers where the straight fingers point
     * @param palm    where the palm faces
     * @param bend    see {@link #fingers}
     */
    record Hand(Vector3f at, Vector3f fingers, Vector3f palm, float[] bend) {
        /** From the hand's own axes (fingers +y, thumb side -z, palm +x on the right hand and -x on the left). */
        Quaternionf rotation(boolean isRight) {
            Vector3f y = this.fingers.normalize(new Vector3f());
            Vector3f x = this.palm.fma(-this.palm.dot(y), y, new Vector3f()).normalize(isRight ? 1.0F : -1.0F);
            return new Quaternionf().setFromNormalized(new Matrix3f(x, y, x.cross(y, new Vector3f())));
        }
    }

    // One finger: knuckle, middle joint, lean away from the thumb. Thumb: away from the fingers, over the palm, wrap.
    private static final float[] STRAIGHT = {0, 0, 0};
    private static final float[] FOLDED = {102, 105, 0};
    private static final float[] THUMB_IN = {8, 12, 0};
    private static final float[] THUMB_OVER_FIST = {0, 38, 76};
    /** An idle hand: what every sign starts from. */
    static final float[] RELAXED = fingers(new float[] {10, 14, 0}, new float[] {12, 16, 0}, new float[] {14, 18, 0}, new float[] {16, 20, 0}, THUMB_IN);
    private static final float[] FIST = fingers(FOLDED, FOLDED, FOLDED, FOLDED, THUMB_OVER_FIST);

    private static final Map<Sorcerer, HandSignShape> SIGNS = new EnumMap<>(Sorcerer.class);
    private static final HandSignShape PRAYER;

    static {
        // index and middle finger crossed, the other two held down by the thumb
        SIGNS.put(Sorcerer.GOJO, new HandSignShape(
            new Hand(v(-1.5F, 0.5F, -8.5F), v(0.12F, -1, 0), v(0.35F, 0, 1),
                fingers(new float[] {16, -4, 11}, new float[] {-4, 4, -11}, FOLDED, FOLDED, new float[] {-28, 62, 62})),
            null, 0, 0, 0, false));
        // palms together, middle and ring fingers folded in between, index and little fingers meeting at the tips
        float[] horns = fingers(new float[] {14, 0, -6}, new float[] {80, 95, 0}, new float[] {80, 95, 0}, new float[] {14, 0, 6}, new float[] {20, 25, 0});
        SIGNS.put(Sorcerer.SUKUNA, both(v(-1.5F, 1.5F, -8.5F), v(0, -1, 0), v(1, 0, 0), horns, 50, 0, 50));
        // fingers laced through each other, thumbs crossed, in front of the mouth
        float[] laced = fingers(new float[] {50, 48, 0}, new float[] {50, 48, 0}, new float[] {50, 48, 0}, new float[] {50, 48, 0}, new float[] {15, 50, 0});
        SIGNS.put(Sorcerer.MAHITO, new HandSignShape(
            new Hand(v(-1.35F, -0.6F, -8), v(0.22F, -1, 0), v(1, 0.22F, 0), laced),
            new Hand(v(1.35F, -0.6F, -8.5F), v(-0.22F, -1, 0), v(-1, 0.22F, 0), laced), 0, -38, 0, false));
        // clasped hands, only the index fingers up
        float[] steeple = fingers(new float[] {17, 0, 0}, new float[] {70, 85, 0}, new float[] {70, 85, 0}, new float[] {70, 85, 0}, new float[] {20, 45, 0});
        SIGNS.put(Sorcerer.YUTA, both(v(-1.5F, 1.5F, -8.5F), v(0, -1, 0), v(1, 0, 0), steeple, 30, 0, 30));
        // fist on fist, the upper thumb up
        SIGNS.put(Sorcerer.JOGO, new HandSignShape(
            new Hand(v(-0.8F, -0.8F, -8.5F), v(0.25F, 0, -1), v(1, 0, 0.25F), fingers(FOLDED, FOLDED, FOLDED, FOLDED, new float[] {88, 0, 0})),
            new Hand(v(0.8F, 2.7F, -8.5F), v(-0.25F, 0, -1), v(-1, 0, 0.25F), FIST), 0, 0, 0, false));
        // a ring of thumb and index finger over the open left palm
        SIGNS.put(Sorcerer.HAKARI, new HandSignShape(
            new Hand(v(-1.5F, -1.2F, -8.5F), v(0, -1, 0), v(1, 0, 0),
                fingers(new float[] {55, 78, 0}, new float[] {8, 6, 0}, new float[] {0, 4, 6}, new float[] {-6, 2, 14}, new float[] {0, 52, 0})),
            new Hand(v(1.0F, 3.5F, -8.5F), v(-1, 0, -0.3F), v(0, -1, 0), fingers(STRAIGHT, STRAIGHT, STRAIGHT, STRAIGHT, new float[] {40, 0, 0})),
            0, 0, 20, false));
        // the fist falls on the open palm like a gavel
        SIGNS.put(Sorcerer.HIGURUMA, new HandSignShape(
            new Hand(v(-0.5F, 0.2F, -8.5F), v(0.5F, 0, -1), v(1, 0, 0.5F), FIST),
            new Hand(v(0.6F, 2.8F, -8.5F), v(-1, 0, -0.35F), v(0, -1, 0), fingers(STRAIGHT, STRAIGHT, STRAIGHT, STRAIGHT, new float[] {40, 0, 0})),
            0, 0, 0, true));
        // hooked thumbs, spread fingers: a shadow bird
        SIGNS.put(Sorcerer.MEGUMI, both(v(-3.4F, 1, -8.5F), v(-0.5F, -1, 0), v(0, 0, -1),
            fingers(new float[] {4, 6, -14}, new float[] {4, 6, 2}, new float[] {4, 6, 17}, new float[] {4, 6, 32}, new float[] {62, 0, 0}), 0, 0, 0));
        PRAYER = both(v(-0.7F, 1.5F, -8.5F), v(0, -1, 0), v(1, 0, 0), fingers(STRAIGHT, STRAIGHT, STRAIGHT, STRAIGHT, THUMB_IN), 30, 0, 30);
    }

    static HandSignShape of(Sorcerer sorcerer) {
        return SIGNS.getOrDefault(sorcerer, PRAYER);
    }

    /** The left hand mirrors the right one, half a finger further forward: bent fingers then pass between each other. */
    private static HandSignShape both(Vector3f at, Vector3f fingers, Vector3f palm, float[] bend, float yaw, float viewPitch, float viewYaw) {
        return new HandSignShape(new Hand(at, fingers, palm, bend),
            new Hand(v(-at.x, at.y, at.z - 0.5F), v(-fingers.x, fingers.y, fingers.z), v(-palm.x, palm.y, palm.z), bend), yaw, viewPitch, viewYaw, false);
    }

    private static Vector3f v(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    /** Index, middle, ring, little finger, thumb: three angles each. */
    private static float[] fingers(float[]... each) {
        float[] all = new float[15];
        for (int i = 0; i < 5; i++) {
            System.arraycopy(each[i], 0, all, i * 3, 3);
        }
        return all;
    }
}
