package com.jjkfruits.boss.client;

import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * One posture of a {@link DuelistModel}, all angles in radians, and time lines made of postures. Arms are {forward (negative
 * is up), outward, turned in, elbow (negative bends), elbow in}, legs {forward (negative), outward, knee}.
 * Feet find the ground by themselves.
 */
final class DuelistPose {
    /** Sideways, height above the ground, forward (negative), in units of a sixteenth. */
    static final int MOVE = 0;
    /** The whole body around its middle: pitch, yaw, roll. */
    static final int RIG = 3;
    static final int TORSO = 6;
    /** Against the direction it looks in, not against the torso. */
    static final int HEAD = 9;
    /** Right arm, then left arm. */
    static final int ARMS = 12;
    static final int LEGS = 22;
    /** Right weapon, three angles, then the pitch of the left one. 0 is square to the forearm, 1.5 in line with it. */
    static final int WEAPON = 28;
    static final int SIZE = 32;

    final float[] v;

    private DuelistPose(float[] v) {
        this.v = v;
    }

    static DuelistPose pose() {
        return new DuelistPose(new float[SIZE]);
    }

    DuelistPose copy() {
        return new DuelistPose(this.v.clone());
    }

    private DuelistPose set(int at, float... values) {
        System.arraycopy(values, 0, this.v, at, values.length);
        return this;
    }

    DuelistPose right(float forward, float out, float in, float elbow, float elbowIn) {
        return set(ARMS, forward, out, in, elbow, elbowIn);
    }

    DuelistPose left(float forward, float out, float in, float elbow, float elbowIn) {
        return set(ARMS + 5, forward, out, in, elbow, elbowIn);
    }

    DuelistPose both(float forward, float out, float in, float elbow, float elbowIn) {
        return right(forward, out, in, elbow, elbowIn).left(forward, out, in, elbow, elbowIn);
    }

    /** Lean forward, turn to its right, tilt. */
    DuelistPose torso(float x, float y, float z) {
        return set(TORSO, x, y, z);
    }

    DuelistPose head(float x, float y, float z) {
        return set(HEAD, x, y, z);
    }

    DuelistPose legs(float right, float rightOut, float rightKnee, float left, float leftOut, float leftKnee) {
        return set(LEGS, right, rightOut, rightKnee, left, leftOut, leftKnee);
    }

    DuelistPose move(float x, float up, float z) {
        return set(MOVE, x, up, z);
    }

    DuelistPose rig(float pitch, float yaw, float roll) {
        return set(RIG, pitch, yaw, roll);
    }

    DuelistPose weapon(float x) {
        return weapon(x, 0, 0);
    }

    DuelistPose weapon(float x, float y, float z) {
        return set(WEAPON, x, y, z, x);
    }

    // Ways to stand.

    DuelistPose stand() {
        return legs(-0.02F, 0.04F, 0.04F, 0.02F, 0.04F, 0.04F);
    }

    /** Left foot ahead, knees soft. */
    DuelistPose ready() {
        return legs(0.3F, 0.12F, 0.35F, -0.4F, 0.1F, 0.4F);
    }

    DuelistPose wide() {
        return legs(-0.25F, 0.3F, 0.45F, -0.25F, 0.3F, 0.45F);
    }

    DuelistPose crouch() {
        return legs(-1.0F, 0.22F, 1.75F, -0.75F, 0.22F, 1.55F);
    }

    /** A long step onto the right foot. */
    DuelistPose lungeRight() {
        return legs(-0.95F, 0.1F, 0.95F, 0.6F, 0.1F, 0.35F);
    }

    DuelistPose lungeLeft() {
        return legs(0.6F, 0.1F, 0.35F, -0.95F, 0.1F, 0.95F);
    }

    /** Right knee on the ground. */
    DuelistPose kneel() {
        return legs(0.15F, 0.08F, 1.45F, -1.35F, 0.12F, 1.4F);
    }

    DuelistPose knees() {
        return legs(-0.25F, 0.14F, 1.85F, -0.25F, 0.14F, 1.85F);
    }

    static void mix(float[] into, float[] other, float t) {
        for (int i = 0; i < SIZE; i++) {
            into[i] = Mth.lerp(t, into[i], other[i]);
        }
    }

    /** Postures at fixed ticks; where one is null the body is in its stance. */
    static final class Line {
        private float[] times = new float[0];
        private float[][] poses = new float[0][];
        private boolean[] sudden = new boolean[0];

        static Line line() {
            return new Line().add(0, null, false);
        }

        private Line add(float t, @Nullable DuelistPose pose, boolean snap) {
            int n = this.times.length;
            this.times = java.util.Arrays.copyOf(this.times, n + 1);
            this.poses = java.util.Arrays.copyOf(this.poses, n + 1);
            this.sudden = java.util.Arrays.copyOf(this.sudden, n + 1);
            this.times[n] = t;
            this.poses[n] = pose == null ? null : pose.v;
            this.sudden[n] = snap;
            return this;
        }

        /** Gently there by tick t. */
        Line to(float t, DuelistPose pose) {
            return add(t, pose, false);
        }

        /** Fast at the end: a blow that lands at tick t. */
        Line hit(float t, DuelistPose pose) {
            return add(t, pose, true);
        }

        Line rest(float t) {
            return add(t, null, false);
        }

        void at(float t, float[] stance, float[] out) {
            int n = this.times.length;
            int i = 1;
            while (i < n && this.times[i] < t) {
                i++;
            }
            float[] from = this.poses[i - 1] == null ? stance : this.poses[i - 1];
            System.arraycopy(from, 0, out, 0, SIZE);
            if (i < n) {
                float x = Mth.clamp((t - this.times[i - 1]) / (this.times[i] - this.times[i - 1]), 0.0F, 1.0F);
                mix(out, this.poses[i] == null ? stance : this.poses[i], this.sudden[i] ? x * x * x : x * x * (3.0F - 2.0F * x));
            }
        }
    }
}
