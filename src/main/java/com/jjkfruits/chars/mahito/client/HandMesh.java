package com.jjkfruits.chars.mahito.client;

import static com.jjkfruits.chars.mahito.FleshHands.COUNTDOWN;
import static com.jjkfruits.chars.mahito.FleshHands.FOREARM_LEN;
import static com.jjkfruits.chars.mahito.FleshHands.PALM_LEN;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.jjkfruits.chars.mahito.FleshHands;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * Draws one giant hand of {@link FleshHands} for one moment. Every limb is a tube of skin through a row of rings, so it
 * bends softly at the joints. Local frame: +y along the hand, +z out of the palm (toward the victim), +x across it.
 * Bending toward the palm is a positive rotation about x. Lengths are blocks, for a victim of player size.
 */
final class HandMesh {
    private static final int ARM_SIDES = 14;
    private static final int FINGER_SIDES = 8;
    /** Where the skin of the arm and of the fingers lies on the texture (around: u, along: v). The seam is on the side. */
    private static final float[] ARM_SKIN = {0.0F, 0.625F, 0.0F, 1.0F};
    private static final float[] FINGER_SKIN = {0.625F, 1.0F, 0.0F, 0.75F};
    private static final float[] FLOOR_SKIN = {0.625F, 1.0F, 0.78F, 1.0F};

    /** Along the forearm, then along the palm: height, half width, half thickness. */
    private static final float[][] FOREARM = {{-0.7F, 0.50F, 0.46F}, {0.1F, 0.50F, 0.46F}, {0.7F, 0.48F, 0.42F}, {1.2F, 0.42F, 0.35F}, {1.6F, 0.37F, 0.29F}};
    private static final float[][] PALM = {{0.18F, 0.47F, 0.31F}, {0.45F, 0.64F, 0.35F}, {0.8F, 0.78F, 0.34F}, {1.1F, 0.84F, 0.29F}, {1.35F, 0.80F, 0.23F}, {1.48F, 0.64F, 0.14F}, {1.53F, 0.0F, 0.0F}};
    /** Finger roots across the top of the palm, from -x to +x. */
    private static final float[] FINGER_X = {-0.61F, -0.21F, 0.21F, 0.61F};
    /** Length of each finger, pinky to index, and how it is shared by its three bones. */
    private static final float[] FINGER_LEN = {1.08F, 1.40F, 1.56F, 1.40F};
    private static final float[] BONES = {0.46F, 0.31F, 0.23F};
    /** The three joints on the texture, and the finger tip. */
    private static final float[] JOINT_V = {0.12F, 0.45F, 0.72F, 1.0F};
    private static final float HAND_HEIGHT = FOREARM_LEN + PALM_LEN + 1.6F;

    private static final int WET = 0xFF8A4A4C;

    private record Ring(Vector3f at, Quaternionf turn, float w, float d, float v) {
    }

    private final PoseStack.Pose pose;
    private final VertexConsumer buffer;
    private final int light;
    private final List<Ring> rings = new ArrayList<>();
    private float s;

    HandMesh(PoseStack.Pose pose, VertexConsumer buffer, int light) {
        this.pose = pose;
        this.buffer = buffer;
        this.light = light;
    }

    /** Hand {@code k} at time {@code t} of {@link FleshHands}, {@code out} blocks from the victim in direction {@code angle}. */
    void hand(int k, float t, float angle, float size, float out) {
        int side = k % 2 == 0 ? 1 : -1; // where the thumb is: left and right hands alternate
        float openAt = FleshHands.FIRST_OPEN + k * FleshHands.OPEN_STEP;
        float rise = smooth(t / FleshHands.RISE);
        float reach = smooth((t - FleshHands.REACH_START) / (COUNTDOWN - FleshHands.REACH_START));
        float close = smooth((t - COUNTDOWN) / FleshHands.SNAP);
        float burst = smooth((t - FleshHands.BURST) / 3.0F);
        float squeeze = Mth.clamp(t - FleshHands.TWIST_START, 0.0F, 1.0F) * (1.0F - burst);
        this.s = size * (1.0F + 0.3F * burst);

        float lean = Mth.lerp(burst, Mth.lerp(close, 12.0F * reach, 30.0F) + 3.5F * squeeze * shiver(t, k), -40.0F);
        float wrist = Mth.lerp(burst, Mth.lerp(close, 8.0F * reach, 15.0F), -15.0F);
        float jitter = 9.0F * squeeze * shiver(t, k + 7);

        float away = out + 2.0F * burst * size;
        Vector3f base = new Vector3f(Mth.sin(angle) * away, 0.0F, Mth.cos(angle) * away);
        // the palm (local +z) faces the victim
        Quaternionf upright = new Quaternionf().rotateY(angle + Mth.PI);
        this.floor(base, upright, lean, rise);
        base.y = -(HAND_HEIGHT + 0.3F) * size * (1.0F - rise);
        Quaternionf arm = bend(upright, lean);
        for (float[] r : FOREARM) {
            this.ring(base, arm, 0, r[0], 0, r[1], r[2], 0.5F * (r[0] + 0.7F) / (FOREARM_LEN + 0.7F));
        }
        Vector3f palmAt = this.offset(base, arm, 0, FOREARM_LEN, 0);
        this.ring(palmAt, bend(arm, wrist * 0.5F), 0, 0, 0, 0.38F, 0.28F, 0.5F);
        Quaternionf palm = bend(arm, wrist);
        for (float[] r : PALM) {
            this.ring(palmAt, palm, 0, r[0], 0, r[1], r[2], 0.5F + 0.5F * r[0] / 1.53F);
        }
        this.skin(ARM_SIDES, ARM_SKIN);

        for (int j = 0; j < 4; j++) {
            int li = side > 0 ? j : 3 - j; // pinky .. index, the index finger next to the thumb
            // the index finger unfolds first, the pinky last
            float open = smooth((t - openAt - (3 - li) * 2) / FleshHands.OPEN_TICKS);
            float idle = 4.0F * Mth.sin(t * 0.13F + li * 1.1F + k * 2.0F) * open * (1.0F - close);
            float root = Mth.lerp(burst, Mth.lerp(close, Mth.lerp(open, 95.0F, -12.0F), 50.0F) + jitter + idle, -40.0F);
            float tip = Mth.lerp(burst, Mth.lerp(close, Mth.lerp(open, 105.0F, -6.0F), 58.0F) + jitter + idle, -20.0F);
            float splay = (j - 1.5F) * (8.0F * open * (1.0F - 0.7F * close) + 14.0F * burst);
            this.finger(this.offset(palmAt, palm, FINGER_X[j], PALM_LEN, 0), palm, splay, root, tip, FINGER_LEN[li], li == 0 ? 0.155F : 0.18F);
        }

        // the thumb opens last
        float open = smooth((t - openAt - 8) / FleshHands.OPEN_TICKS);
        float spread = Mth.lerp(burst, Mth.lerp(close, Mth.lerp(open, 18.0F, 58.0F), 30.0F), 75.0F);
        float curl = Mth.lerp(burst, Mth.lerp(close, Mth.lerp(open, 70.0F, -5.0F), 45.0F) + jitter * 0.5F, -20.0F);
        float tip = Mth.lerp(burst, Mth.lerp(close, Mth.lerp(open, 60.0F, 0.0F), 40.0F), -10.0F);
        this.thumb(this.offset(palmAt, palm, side * 0.62F, 0.25F, 0.06F), palm, side, spread, curl, tip);
    }

    /** The flesh of the floor clings to the wrist and is pulled along when the arm leans. */
    private void floor(Vector3f at, Quaternionf turn, float lean, float rise) {
        this.ring(at, turn, 0, -0.05F, 0, 1.30F * rise, 1.25F * rise, 0.0F);
        this.ring(at, turn, 0, 0.06F * rise, 0, 0.98F * rise, 0.94F * rise, 0.3F);
        this.ring(at, bend(turn, lean * 0.4F), 0, 0.18F * rise, 0, 0.72F * rise, 0.68F * rise, 0.6F);
        this.ring(at, bend(turn, lean * 0.8F), 0, 0.42F * rise, 0, 0.48F * rise, 0.44F * rise, 1.0F);
        this.skin(ARM_SIDES, FLOOR_SKIN);
    }

    private void finger(Vector3f at, Quaternionf palm, float splay, float root, float tip, float length, float r) {
        Quaternionf q = new Quaternionf(palm).rotateZ(-splay * Mth.DEG_TO_RAD);
        this.ring(at, palm, 0, -0.35F, 0, r * 0.9F, r * 0.7F, 0.0F);
        float[] turns = {root, tip * 0.6F, tip * 0.4F};
        for (int b = 0; b < 3; b++) {
            float len = length * BONES[b];
            float v = JOINT_V[b];
            float step = JOINT_V[b + 1] - v;
            this.joint(at, q, turns[b], r * 1.08F, v);
            q = bend(q, turns[b]);
            this.ring(at, q, 0, len * 0.32F, 0, r * 0.97F, r * 0.92F, v + step * 0.32F);
            if (b < 2) {
                this.ring(at, q, 0, len * 0.70F, 0, r * 0.93F, r * 0.88F, v + step * 0.70F);
                at = this.offset(at, q, 0, len, 0);
                r *= 0.92F;
            } else {
                this.tip(at, q, len, r, v, step);
            }
        }
        this.skin(FINGER_SIDES, FINGER_SKIN);
    }

    private void thumb(Vector3f at, Quaternionf palm, int side, float spread, float curl, float tip) {
        this.ring(at, palm, -side * 0.35F, -0.12F, 0, 0.22F, 0.20F, 0.0F);
        Quaternionf q = new Quaternionf(palm).rotateZ(-side * spread * Mth.DEG_TO_RAD);
        this.joint(at, new Quaternionf(palm).slerp(q, 0.6F), curl, 0.27F, 0.12F);
        q = bend(q, curl);
        this.ring(at, q, 0, 0.32F, 0, 0.235F, 0.22F, 0.33F);
        this.ring(at, q, 0, 0.60F, 0, 0.195F, 0.18F, 0.60F);
        at = this.offset(at, q, 0, 0.78F, 0);
        this.joint(at, q, tip, 0.205F, JOINT_V[2]);
        q = bend(q, tip);
        this.ring(at, q, 0, 0.17F, 0, 0.19F, 0.17F, 0.81F);
        this.tip(at, q, 0.52F, 0.185F, JOINT_V[2], 1.0F - JOINT_V[2]);
        this.skin(FINGER_SIDES, FINGER_SKIN);
    }

    /** The round end of a finger. */
    private void tip(Vector3f at, Quaternionf q, float len, float r, float v, float step) {
        this.ring(at, q, 0, len * 0.72F, 0, r * 0.90F, r * 0.80F, v + step * 0.72F);
        this.ring(at, q, 0, len * 0.92F, 0, r * 0.62F, r * 0.52F, v + step * 0.92F);
        this.ring(at, q, 0, len, 0, 0, 0, v + step);
    }

    /** A joint turns half as far as the bone after it and gets thicker, so the skin does not fold in. */
    private void joint(Vector3f at, Quaternionf before, float degrees, float r, float v) {
        this.ring(at, bend(before, degrees * 0.5F), 0, 0, 0, r, r * (1.0F + 0.25F * Mth.sin(Math.abs(degrees) * 0.5F * Mth.DEG_TO_RAD)), v);
    }

    // ---- skin -----------------------------------------------------------------------------------------------

    private void ring(Vector3f origin, Quaternionf turn, float x, float y, float z, float w, float d, float v) {
        this.rings.add(new Ring(this.offset(origin, turn, x, y, z), turn, w * this.s, d * this.s, v));
    }

    /** Covers the collected rings and starts over. */
    private void skin(int sides, float[] part) {
        int n = this.rings.size();
        float[] last = null;
        for (int i = 0; i < n; i++) {
            Ring r = this.rings.get(i);
            Ring a = this.rings.get(Math.max(0, i - 1));
            Ring b = this.rings.get(Math.min(n - 1, i + 1));
            // how fast the limb gets thinner here: its skin faces that much upward
            float slope = (a.w + a.d - b.w - b.d) * 0.5F / Math.max(0.001F, a.at.distance(b.at));
            int color = part == FLOOR_SKIN ? -1 : this.wet(r);
            float[] now = new float[(sides + 1) * 6];
            for (int j = 0; j <= sides; j++) {
                float c = Mth.cos(j * Mth.TWO_PI / sides);
                float si = Mth.sin(j * Mth.TWO_PI / sides);
                Vector3f p = r.turn.transform(new Vector3f(r.w * c, 0, r.d * si)).add(r.at);
                Vector3f face = new Vector3f(c * (r.d + 0.001F), 0, si * (r.w + 0.001F)).normalize();
                face.y = slope;
                r.turn.transform(face.normalize());
                float[] point = {p.x, p.y, p.z, face.x, face.y, face.z};
                System.arraycopy(point, 0, now, j * 6, 6);
            }
            if (last != null) {
                float v0 = Mth.lerp(a.v, part[2], part[3]);
                float v1 = Mth.lerp(r.v, part[2], part[3]);
                int before = part == FLOOR_SKIN ? -1 : this.wet(a);
                for (int j = 0; j < sides; j++) {
                    float u0 = Mth.lerp(j / (float) sides, part[0], part[1]);
                    float u1 = Mth.lerp((j + 1) / (float) sides, part[0], part[1]);
                    this.point(last, j, before, u0, v0);
                    this.point(now, j, color, u0, v1);
                    this.point(now, j + 1, color, u1, v1);
                    this.point(last, j + 1, before, u1, v0);
                }
            }
            last = now;
        }
        this.rings.clear();
    }

    /** Skin that just came out of the floor is dark and red. */
    private int wet(Ring r) {
        return ARGB.srgbLerp(smooth(r.at.y / (1.1F * this.s)), WET, -1);
    }

    private void point(float[] ring, int j, int color, float u, float v) {
        int i = j * 6;
        this.buffer.addVertex(this.pose, ring[i], ring[i + 1], ring[i + 2]).setColor(color).setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(this.light).setNormal(this.pose, ring[i + 3], ring[i + 4], ring[i + 5]);
    }

    private Vector3f offset(Vector3f origin, Quaternionf q, float x, float y, float z) {
        return q.transform(new Vector3f(x, y, z).mul(this.s)).add(origin);
    }

    private static Quaternionf bend(Quaternionf q, float degrees) {
        return new Quaternionf(q).rotateX(degrees * Mth.DEG_TO_RAD);
    }

    /** -1..1, fast and uneven. */
    private static float shiver(float t, int k) {
        return 0.6F * Mth.sin(t * 1.9F + k * 1.7F) + 0.4F * Mth.sin(t * 3.1F + k * 4.1F);
    }

    private static float smooth(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }
}
