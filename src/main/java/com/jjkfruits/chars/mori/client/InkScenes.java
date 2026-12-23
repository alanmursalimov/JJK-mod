package com.jjkfruits.chars.mori.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.chars.mori.InkPath;
import com.jjkfruits.chars.mori.MoriTasks;

import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Every picture the ink makes, as pure functions of time (ticks): nothing here knows the game's state. */
final class InkScenes {
    static final Vec3 UP = new Vec3(0, 1, 0);
    static final int SEAL_END = 46;
    static final int RELEASE_END = 24;
    static final int RECALL_END = 18;
    static final int STROKE_END = 60;
    static final int TIDE_END = 52;

    /** A curse as the scrolls see it. */
    record Body(Vec3 feet, double width, double height, @Nullable Identifier portrait) {
        Vec3 middle() {
            return this.feet.add(0, this.height * 0.5, 0);
        }

        double paperWidth() {
            return Mth.clamp(this.width * 1.25, 0.9, 2.6);
        }

        double paperHeight() {
            return Mth.clamp(this.height * 1.15, 1.4, 3.8);
        }
    }

    private InkScenes() {
    }

    /** 0 before a, 1 after b, smooth in between. */
    static float ramp(float t, float a, float b) {
        float x = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    /** Overshoots a little before it settles at 1. */
    private static float spring(float t, float a, float b) {
        float x = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F) - 1.0F;
        return 1.0F + 2.7F * x * x * x + 1.7F * x * x;
    }

    /** A fixed random number from 0 to 1 for each piece. */
    private static float chance(int i) {
        float f = Mth.sin(i * 12.9898F + 4.137F) * 43758.547F;
        return f - Mth.floor(f);
    }

    private static int ink(float alpha) {
        return ARGB.white(Mth.clamp(alpha, 0.0F, 1.0F));
    }

    static Vec3 flat(double angle) {
        return new Vec3(Math.cos(angle), 0, Math.sin(angle));
    }

    // --- Paper -------------------------------------------------------------------------------------------------------

    /**
     * An open scroll, facing {@code front}: {@code open} from 0 (rolled up) to 1; {@code face} is how clearly the curse
     * shows; {@code stamp} counts ticks since the seal fell, below 0 there is none.
     */
    static void sheet(InkMesh m, Vec3 middle, Vec3 front, double width, double height, float open, Body body, float face, float stamp, float time, float alpha) {
        Vec3 right = front.cross(UP).normalize().reverse();
        double half = height * 0.5 * open;
        int rows = 8;
        for (int i = 0; i < rows; i++) {
            float a = (float) i / rows;
            float b = (float) (i + 1) / rows;
            Vec3 top = middle.add(0, half * (1 - 2 * a), 0).add(front.scale(billow(a, open, time)));
            Vec3 low = middle.add(0, half * (1 - 2 * b), 0).add(front.scale(billow(b, open, time)));
            Vec3 r = right.scale(width * 0.5);
            m.quad(InkMesh.PAPER, top.subtract(r), low.subtract(r), low.add(r), top.add(r), 0, 0.5F + (a - 0.5F) * open, 1, 0.5F + (b - 0.5F) * open, ink(alpha));
        }
        float roll = 0.05F + 0.09F * (1 - open);
        rod(m, middle.add(0, half, 0).add(front.scale(billow(0, open, time))), right, UP, width, roll, alpha);
        rod(m, middle.add(0, -half, 0).add(front.scale(billow(1, open, time))), right, UP, width, roll, alpha);
        double size = Math.min(width * 0.86, height * 0.7) * 0.5;
        if (body.portrait != null && open > 0.6F) {
            m.card(body.portrait, middle.add(front.scale(0.05 + billow(0.5F, open, time))), right.scale(size), UP.scale(size), 0, 0, 1, 1, ink(face * alpha));
        }
        if (stamp >= 0) {
            float fall = ramp(stamp, 0, 3);
            double s = size * 0.42 * (1.9 - 0.9 * fall);
            Vec3 at = middle.add(right.scale(width * 0.22)).add(0, -half * 0.55, 0).add(front.scale(0.09 + billow(0.77F, open, time) + 0.5 * (1 - fall)));
            m.card(InkMesh.STAMP, at, right.scale(s).add(0, s * 0.14, 0), UP.scale(s).add(right.scale(-s * 0.14)), 0, 0, 1, 1, ink(ramp(stamp, 0, 1.5F) * alpha));
        }
    }

    private static double billow(float v, float open, float time) {
        return Mth.sin(v * 5.2F - time * 0.32F) * 0.05 * open * Mth.sin(v * Mth.PI);
    }

    /** The rolled part: paper round a stick with red knobs. The three directions are at right angles. */
    private static void rod(InkMesh m, Vec3 middle, Vec3 along, Vec3 up, double width, float radius, float alpha) {
        Vec3 side = along.cross(up);
        Vec3 out = along.scale(width * 0.5 + 0.03);
        Vec3 knob = along.scale(width * 0.5 + 0.14);
        for (int i = 0; i < 6; i++) {
            Vec3 a = up.scale(Math.cos(i * Mth.PI / 3)).add(side.scale(Math.sin(i * Mth.PI / 3)));
            Vec3 b = up.scale(Math.cos((i + 1) * Mth.PI / 3)).add(side.scale(Math.sin((i + 1) * Mth.PI / 3)));
            int shade = ARGB.multiply(ink(alpha), ARGB.gray(0.72F + 0.28F * (float) (a.y + b.y) / 2));
            Vec3 p = middle.add(a.scale(radius));
            Vec3 q = middle.add(b.scale(radius));
            m.quad(InkMesh.PAPER, p.subtract(out), q.subtract(out), q.add(out), p.add(out), 0, 0, 1, 0.09F, shade);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 k = middle.add(knob.scale(s));
                m.quad(InkMesh.STAMP, p.add(out.scale(s)), k.add(a.scale(radius * 0.6)), k.add(b.scale(radius * 0.6)), q.add(out.scale(s)), 0.04F, 0.3F, 0.09F, 0.6F, shade);
            }
        }
    }

    /** A rolled scroll on its way in an arc, turning over, with a thin trail of ink. */
    static void flyingScroll(InkMesh m, Vec3 from, Vec3 to, float t, Vec3 right, float alpha) {
        List<Vec3> trail = new ArrayList<>();
        List<Vec3> half = new ArrayList<>();
        for (int i = 0; i <= 8; i++) {
            float at = Math.max(0, t - 0.4F + i * 0.05F);
            trail.add(arc(from, to, at));
            half.add(UP.scale(0.015 + 0.012 * i));
        }
        m.ribbon(trail, half, 0.9F, 0.1F, ink(alpha * 0.9F));
        float turn = t * 9.0F;
        Vec3 along = right.scale(Math.cos(turn)).add(0, Math.sin(turn), 0);
        Vec3 up = right.scale(-Math.sin(turn)).add(0, Math.cos(turn), 0);
        rod(m, arc(from, to, t), along, up, 0.6, 0.1F, alpha);
    }

    private static Vec3 arc(Vec3 from, Vec3 to, float t) {
        return from.lerp(to, t).add(0, Mth.sin(t * Mth.PI) * 0.9, 0);
    }

    // --- Sealing -----------------------------------------------------------------------------------------------------

    /** How flat the curse is pressed against the paper, 0 to 1. */
    static float sealPress(float t) {
        return ramp(t, MoriTasks.SEAL_TICKS - 9, MoriTasks.SEAL_TICKS);
    }

    /** {@code away}: from the caster to the curse. {@code broken}: ticks since the seal failed, below 0 if it holds. */
    static void seal(InkMesh m, Body b, Vec3 hand, Vec3 away, float t, float broken) {
        float whole = broken < 0 ? 1 : 1 - ramp(broken, 0, 7);
        Vec3 front = away.reverse();
        Vec3 right = front.cross(UP).normalize().reverse();
        Vec3 wall = b.middle().add(away.scale(b.width * 0.5 + 0.35));
        float fly = ramp(t, 37, SEAL_END);
        if (fly > 0) {
            flyingScroll(m, wall, hand, fly, right, 1 - ramp(t, SEAL_END - 2, SEAL_END));
            return;
        }
        float open = spring(t, 1, 9) * (1 - ramp(t, 31, 38)) * whole;
        sheet(m, wall, front, b.paperWidth(), b.paperHeight(), Mth.clamp(open, 0, 1.08F), b, ramp(t, 17, 24), t - 26, t, whole);
        float grip = ramp(t, 10, 24);
        float drain = ramp(t, 22, 28);
        for (int i = 0; i < 4; i++) { // the strokes climb round the body, tighten, and run into the paper
            float head = ramp(t, 1 + i * 2, 15 + i * 2);
            double r = (b.width * 0.5 + 0.55) * (1 - 0.35 * grip) * (1 + (broken < 0 ? 0 : broken * 0.12));
            helix(m, b.feet.add(away.scale(drain * (b.width * 0.5 + 0.3))), r * (1 - 0.8 * drain), b.height * (0.05 + 0.2 * i), b.height * (0.42 + 0.2 * i),
                1.35F, i * 1.7F + t * 0.09F, head, 0.13 + 0.05 * chance(i), whole * (1 - drain));
        }
        glyphs(m, b.middle(), b.width * 0.5 + 0.85 - 0.5 * grip, b.height * 0.7, 9, t, ramp(t, 3, 9) * (1 - drain) * whole);
        ground(m, b.feet, (b.width * 0.8 + 0.9) * ramp(t, 0, 12), t * 0.01F, (1 - ramp(t, 28, 42)) * whole);
    }

    /** A stroke winding upwards round an axis; {@code head} is how far it is painted. */
    private static void helix(InkMesh m, Vec3 feet, double radius, double y0, double y1, float turns, float phase, float head, double half, float alpha) {
        if (head <= 0 || alpha <= 0) {
            return;
        }
        List<Vec3> points = new ArrayList<>();
        List<Vec3> halves = new ArrayList<>();
        int n = 22;
        for (int i = 0; i <= n; i++) {
            float s = head * i / n;
            double angle = phase + s * turns * Mth.TWO_PI;
            double swell = radius * (1 + 0.07 * Math.sin(s * 11 + phase * 3));
            points.add(feet.add(flat(angle).scale(swell)).add(0, Mth.lerp(s, y0, y1), 0));
            halves.add(UP.scale(half * (0.55 + 0.45 * Math.sin(Math.min(1.0, s * 1.4 + 0.15) * Math.PI))));
        }
        m.ribbon(points, halves, 0.02F, 0.3F + 0.68F * head, ink(alpha));
    }

    /** Characters circling a point, always turned outwards. */
    private static void glyphs(InkMesh m, Vec3 middle, double radius, double height, int count, float time, float alpha) {
        for (int i = 0; i < count; i++) {
            double angle = i * Mth.TWO_PI / count - time * 0.13;
            Vec3 out = flat(angle);
            Vec3 at = middle.add(out.scale(radius)).add(0, (chance(i) - 0.5) * height + 0.08 * Math.sin(time * 0.3 + i * 2), 0);
            double s = 0.13 + 0.06 * chance(i + 40);
            m.card(InkMesh.GLYPHS, at, new Vec3(-out.z, 0, out.x).scale(s), UP.scale(s), i % 8 / 8.0F, 0, (i % 8 + 1) / 8.0F, 1, ink(alpha));
        }
    }

    /** A pool on the ground. */
    private static void ground(InkMesh m, Vec3 at, double radius, float turn, float alpha) {
        m.card(InkMesh.SPLAT, at.add(0, 0.03, 0), flat(turn).scale(radius), flat(turn + Mth.HALF_PI).scale(radius), 0, 0, 1, 1, ink(alpha));
    }

    /** The curse steps out of the paper: how much of its body there is. */
    static float releaseBody(float t) {
        return spring(t, 7, 15);
    }

    static void release(InkMesh m, Body b, Vec3 hand, Vec3 front, float t) {
        Vec3 right = front.cross(UP).normalize().reverse();
        Vec3 wall = b.middle().subtract(front.scale(b.width * 0.5 + 0.3));
        if (t < 4) {
            flyingScroll(m, hand, wall, ramp(t, 0, 4), right, 1);
            return;
        }
        float gone = ramp(t, 14, RELEASE_END);
        sheet(m, wall.add(0, -gone * 0.5, 0), front, b.paperWidth(), b.paperHeight(), Mth.clamp(spring(t, 3, 9) * (1 - gone), 0, 1.08F), b, 1 - ramp(t, 8, 13), -1, t, 1 - ramp(t, 20, RELEASE_END));
        ground(m, b.feet, (b.width * 0.8 + 1.3) * spring(t, 7, 13), 0.4F, 1 - ramp(t, 16, RELEASE_END));
        float ring = ramp(t, 7, 16);
        if (ring > 0) {
            for (int i = 0; i < 3; i++) {
                helix(m, b.feet, b.width * 0.5 + 0.3 + ring * 0.9, 0.1 + i * 0.25, 0.3 + b.height * 0.25 * i, 0.55F, i * 2.1F + t * 0.12F, ring, 0.12, 1 - ramp(t, 13, 21));
            }
        }
    }

    static void recall(InkMesh m, Body b, Vec3 hand, Vec3 front, float t) {
        Vec3 right = front.cross(UP).normalize().reverse();
        float fly = ramp(t, 9, RECALL_END);
        if (fly > 0) {
            flyingScroll(m, b.middle(), hand, fly, right, 1 - ramp(t, RECALL_END - 2, RECALL_END));
            return;
        }
        sheet(m, b.middle(), front, b.paperWidth(), b.paperHeight(), Math.min(1.05F, spring(t, -3, 2)) * (1 - ramp(t, 4, 9)), b, 1, -1, t, 1);
        ground(m, b.feet, b.width + 0.9, 1.1F, 1 - ramp(t, 3, 9));
    }

    // --- Binding stroke ----------------------------------------------------------------------------------------------

    static void stroke(InkMesh m, List<Vec3> path, Vec3 dir, float t) {
        int last = path.size() - 1;
        double head = Math.min(last, t * MoriTasks.STROKE_SPEED / InkPath.STEP);
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        int n = (int) head;
        float dry = 1 - ramp(t, STROKE_END - 18, STROKE_END);
        List<Vec3> points = new ArrayList<>();
        List<Vec3> half = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            points.add(path.get(i).add(side.scale(0.12 * Math.sin(i * 0.55))).add(0, 0.05, 0));
            half.add(side.scale(0.8 + 0.12 * Math.sin(i * 0.9 + 1)));
        }
        Vec3 tip = path.get(n).lerp(path.get(Math.min(last, n + 1)), head - n).add(side.scale(0.12 * Math.sin(head * 0.55))).add(0, 0.05, 0);
        points.add(tip);
        half.add(side.scale(0.8));
        m.ribbon(points, half, 0.01F, (float) (0.99 * Math.max(1, head) / last), ink(dry));
        for (int i = 0; i < n; i += 2) { // drops thrown to both sides as the brush passes
            float age = t - (float) (i * InkPath.STEP / MoriTasks.STROKE_SPEED);
            double s = (0.16 + 0.22 * chance(i)) * spring(age, 0, 4);
            ground(m, path.get(i).add(side.scale((i % 4 == 0 ? 1 : -1) * (0.95 + 0.4 * chance(i + 9)))), s, i, dry);
        }
        float lift = ramp(t, (float) (last * InkPath.STEP / MoriTasks.STROKE_SPEED), (float) (last * InkPath.STEP / MoriTasks.STROKE_SPEED) + 6);
        if (lift < 1) {
            Vec3 lean = dir.scale(-0.55 + 1.2 * lift).add(side.scale(0.35 * Math.sin(t * 1.1))).add(0, 1, 0).normalize();
            bigBrush(m, tip.add(0, -0.1 + lift * 1.6, 0), lean, 3.4, 1 - lift);
        }
    }

    /** A brush taller than a person, standing on its tip and always turned to the viewer. */
    private static void bigBrush(InkMesh m, Vec3 tip, Vec3 axis, double length, float alpha) {
        Vec3 middle = tip.add(axis.scale(length * 0.5));
        Vec3 wide = axis.cross(m.cam.subtract(middle)).normalize().scale(length * 0.125);
        m.card(InkMesh.BRUSH, middle, wide, axis.scale(length * 0.5), 0, 0, 1, 1, ink(alpha));
    }

    /** Ink holding the legs. */
    static void root(InkMesh m, Vec3 feet, double width, double height, float t) {
        float grow = spring(t, 0, 5);
        float hold = 1 - ramp(t, MoriTasks.ROOT_TICKS - 5, MoriTasks.ROOT_TICKS + 3);
        ground(m, feet, (width + 0.7) * grow, 0.7F, hold);
        for (int i = 0; i < 5; i++) {
            double tug = 0.05 * Math.sin(t * 0.9 + i * 2.2);
            helix(m, feet, (width * 0.5 + 0.32 + tug) * (1.5 - 0.5 * grow), 0, Math.min(1.5, height * 0.62) * (0.55 + 0.45 * chance(i)) * hold, 0.62F + 0.3F * chance(i + 3),
                i * Mth.TWO_PI / 5 + 0.2F * Mth.sin(t * 0.2F), Mth.clamp(grow, 0, 1), 0.10, hold);
        }
    }

    // --- Black Tide --------------------------------------------------------------------------------------------------

    /** The wind-up: a pool opens under the caster, the scrolls circle and bleed into it, pillars of ink rise behind. */
    static void gather(InkMesh m, Vec3 feet, Vec3 look, float t, List<Body> scrolls) {
        float pool = ramp(t, 0, 26);
        float end = ramp(t, MoriTasks.GATHER_TICKS - 6, MoriTasks.GATHER_TICKS);
        ground(m, feet, 4.6 * pool, t * 0.012F, 1);
        ground(m, feet.add(0, 0.02, 0), 3.0 * pool, -t * 0.03F, 0.95F);
        int n = scrolls.size();
        double r = 2.5 - 0.7 * ramp(t, 18, 40);
        for (int i = 0; i < n; i++) {
            Body b = scrolls.get(i);
            double angle = i * Mth.TWO_PI / n + t * 0.045 + t * t * 0.0012; // faster and faster
            Vec3 out = flat(angle);
            float open = spring(t, 2 + i * 0.6F, 10 + i * 0.6F);
            float bleed = ramp(t, 14 + i, 32);
            double y = 1.5 + 0.35 * Math.sin(t * 0.17 + i * 1.9) + ramp(t, 4, 24) * 0.5 - end * 2.2;
            Vec3 at = feet.add(out.scale(r)).add(0, y, 0);
            sheet(m, at, out, 0.72, 1.15, Mth.clamp(open, 0, 1.05F), b, 1 - bleed, -1, t + i * 5, 1);
            // what was drawn on it runs down into the pool
            List<Vec3> drip = new ArrayList<>();
            List<Vec3> half = new ArrayList<>();
            Vec3 side = new Vec3(-out.z, 0, out.x);
            for (int k = 0; k <= 7; k++) {
                float s = k / 7.0F * bleed;
                drip.add(at.add(0, -0.25 - s * (y - 0.3), 0).add(side.scale(0.10 * Math.sin(s * 7 + t * 0.35 + i))).add(out.scale(0.06 - s * 0.5)));
                half.add(side.scale(0.17 - 0.09 * s));
            }
            if (bleed > 0) {
                m.ribbon(drip, half, 0.04F, 0.75F, ink(1));
            }
        }
        for (int i = 0; i < 9; i++) {
            float rise = ramp(t, 12 + 1.8F * Math.abs(i - 4), 40);
            pillar(m, feet, look, (i - 4) * 0.3F, rise * (4.2 - 0.4 * Math.abs(i - 4)), t, i);
        }
        glyphs(m, feet.add(0, 0.8 + pool, 0), 1.3 + 0.4 * pool, 2.2, 12, -t * 1.6F, pool * (1 - end));
    }

    /** One tongue of ink behind the caster, leaning over them like the wave it is about to be. */
    private static void pillar(InkMesh m, Vec3 feet, Vec3 look, float turn, double height, float t, int i) {
        if (height < 0.05) {
            return;
        }
        Vec3 back = look.reverse().yRot(turn);
        Vec3 side = new Vec3(-back.z, 0, back.x);
        List<Vec3> points = new ArrayList<>();
        List<Vec3> half = new ArrayList<>();
        for (int k = 0; k <= 9; k++) {
            double s = k / 9.0;
            double bow = 2.5 + 0.35 * Math.sin(s * Math.PI) - 1.5 * s * s * s * height / 3.9;
            points.add(feet.add(back.scale(bow)).add(side.scale(0.10 * Math.sin(s * 6 - t * 0.3 + i * 2) * s)).add(0, s * height, 0));
            half.add(side.scale(0.72 * (1 - 0.72 * s)));
        }
        m.ribbon(points, half, 0.0F, 0.97F, ink(1));
    }

    /** Side view of the breaking wave from its back foot over the crest into the hollow: forward, up, texture row, shade. */
    private static final float[][] PROFILE = {
        {-4.4F, 0.0F, 1.0F, 0.70F}, {-3.3F, 0.45F, 0.88F, 0.78F}, {-2.4F, 1.2F, 0.74F, 0.86F}, {-1.6F, 2.25F, 0.57F, 0.94F}, {-0.8F, 3.35F, 0.40F, 1.0F},
        {0.2F, 4.25F, 0.24F, 1.0F}, {1.4F, 4.55F, 0.11F, 1.0F}, {2.5F, 3.95F, 0.0F, 1.0F},
        {1.8F, 3.9F, 0.10F, 0.95F}, {1.0F, 3.4F, 0.22F, 0.80F}, {0.4F, 2.5F, 0.40F, 0.70F}, {0.3F, 1.5F, 0.60F, 0.74F}, {0.7F, 0.6F, 0.80F, 0.85F}, {1.5F, 0.0F, 0.97F, 0.95F}};
    private static final int LIP = 7;

    /** The wave {@code t} ticks after it broke loose. {@code lanes}: the ground under each part of it. */
    static void tide(InkMesh m, List<List<Vec3>> lanes, Vec3 dir, float t, List<Body> scrolls, boolean simple) {
        float front = Math.min(t, (float) MoriTasks.TIDE_LENGTH);
        float size = (0.3F + 0.7F * spring(t, 0, 7)) * (1 - ramp(t, 26, 33));
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        for (int i = 0; i < lanes.size(); i++) {
            trail(m, lanes.get(i), dir, side, front, 1 - ramp(t, 32, TIDE_END), i);
        }
        if (size <= 0.02F) {
            return;
        }
        int fine = simple ? 1 : 3;
        int columns = (lanes.size() - 1) * fine;
        Vec3[][] mesh = new Vec3[columns + 1][];
        for (int c = 0; c <= columns; c++) {
            mesh[c] = column(lanes, side, dir, (float) c / fine, front, size, t);
        }
        for (int c = 0; c < columns; c++) {
            if (mesh[c] == null || mesh[c + 1] == null) {
                continue;
            }
            float u0 = c / (columns * 0.62F) + t * 0.012F;
            float u1 = (c + 1) / (columns * 0.62F) + t * 0.012F;
            for (int k = 0; k + 1 < PROFILE.length; k++) {
                float shade = (PROFILE[k][3] + PROFILE[k + 1][3]) * 0.5F * (0.92F + 0.08F * Mth.sin(c * 1.7F));
                m.quad(InkMesh.WAVE, mesh[c][k], mesh[c][k + 1], mesh[c + 1][k + 1], mesh[c + 1][k], u0, PROFILE[k][2], u1, PROFILE[k + 1][2], ARGB.color(1.0F, ARGB.gray(shade)));
            }
            // surf in front of its foot
            int foot = PROFILE.length - 1;
            Vec3 ahead = dir.scale((1.1 + 0.4 * Math.sin(c * 1.1 + t * 0.4)) * size);
            m.quad(InkMesh.WAVE, mesh[c][foot].add(ahead).add(0, 0.04, 0), mesh[c][foot].add(0, 0.3 * size, 0), mesh[c + 1][foot].add(0, 0.3 * size, 0), mesh[c + 1][foot].add(ahead).add(0, 0.04, 0),
                u0 + 0.4F, 0.02F, u1 + 0.4F, 0.34F, ink(1));
            if (!simple && c % 2 == 0) {
                fringe(m, mesh[c][LIP + 1], mesh[c + 1][LIP + 1], dir, size, t, c);
            }
        }
        int n = scrolls.size();
        for (int i = 0; i < n; i++) {
            float lane = (i + 0.5F) / n * (lanes.size() - 1);
            Vec3[] at = column(lanes, side, dir, lane, front, size, t);
            if (at == null) {
                continue;
            }
            // The sealed ones look out of the hollow, and their empty paper tumbles over the crest
            float wake = ramp(t, 3 + i, 8 + i) * (Mth.sin(t * 0.21F + i * 2.4F) > -0.92F ? 1 : 0.1F);
            double s = (0.42 + 0.2 * chance(i)) * size;
            Vec3 face = at[10].lerp(at[11], chance(i + 7)).add(dir.scale(0.16));
            m.card(InkMesh.EYES, face, side.scale(-s), UP.scale(s * 0.5 * wake), 0, 0, 1, 1, ink(0.95F * (1 - ramp(t, 24, 30))));
            float loop = (t * 0.055F + chance(i + 21)) % 1.0F;
            Vec3 paper = at[1 + (int) (loop * 6)].lerp(at[2 + (int) (loop * 6)], loop * 6 % 1).add(0, 0.25 + 0.35 * Math.sin(loop * Math.PI), 0);
            double spin = t * 0.3 + i * 2;
            Vec3 h = dir.scale(Math.cos(spin)).add(0, Math.sin(spin), 0);
            m.card(InkMesh.PAPER, paper.add(side.scale(0.7)), side.scale(0.3 * size), h.scale(0.46 * size), 0, 0, 1, 1, ink(1));
        }
    }

    /** One slice of the wave, or null where the ground has stopped it. */
    private static Vec3 @Nullable [] column(List<List<Vec3>> lanes, Vec3 side, Vec3 dir, float lane, float front, float size, float t) {
        int a = Math.min((int) lane, lanes.size() - 2);
        List<Vec3> left = lanes.get(a);
        List<Vec3> right = lanes.get(a + 1);
        if (left.isEmpty() || right.isEmpty()) {
            return null;
        }
        float f = lane - a;
        double power = Mth.lerp(f, power(left, front), power(right, front));
        if (power <= 0.02) {
            return null;
        }
        Vec3 ground = on(left, dir, front).lerp(on(right, dir, front), f);
        float middle = 1 - Math.abs(lane / (lanes.size() - 1) * 2 - 1);
        double s = size * power * (0.55 + 0.45 * ramp(middle, 0, 0.6F)) * (1 + 0.09 * Math.sin(lane * 1.9 + t * 0.35) + 0.05 * Math.sin(lane * 4.3 - t * 0.5));
        double lag = -0.9 * (1 - ramp(middle, 0, 0.8F)) + 0.25 * Math.sin(lane * 2.6 + t * 0.2);
        Vec3[] out = new Vec3[PROFILE.length];
        for (int k = 0; k < out.length; k++) {
            double y = PROFILE[k][1] * s;
            double x = PROFILE[k][0] * s + lag + 0.10 * Math.sin(y * 1.8 - t * 0.6 + lane);
            out[k] = ground.add(dir.scale(x)).add(0, y + 0.02, 0);
        }
        return out;
    }

    /** 1 on open ground, falling to 0 where the lane ends at a wall or an edge. */
    private static double power(List<Vec3> lane, float front) {
        return Mth.clamp(1.0 - (front - (lane.size() - 1) * InkPath.STEP) / 1.5, 0.0, 1.0);
    }

    private static Vec3 on(List<Vec3> lane, Vec3 dir, double distance) {
        double i = distance / InkPath.STEP;
        int last = lane.size() - 1;
        return i >= last ? lane.get(last).add(dir.scale((i - last) * InkPath.STEP)) : lane.get((int) i).lerp(lane.get((int) i + 1), i - (int) i);
    }

    /** Ink torn from the lip: hanging strings that stretch and swing. */
    private static void fringe(InkMesh m, Vec3 a, Vec3 b, Vec3 dir, float size, float t, int c) {
        double length = (0.5 + 1.1 * chance(c + 60)) * size * (0.8 + 0.25 * Math.sin(t * 0.5 + c * 1.3));
        List<Vec3> points = new ArrayList<>();
        List<Vec3> half = new ArrayList<>();
        Vec3 wide = b.subtract(a).scale(0.42);
        Vec3 from = a.lerp(b, 0.5);
        for (int k = 0; k <= 4; k++) {
            double s = k / 4.0;
            points.add(from.add(dir.scale(0.35 * Math.sin(s * 2.2) * size - 0.25 * s * s)).add(0, 0.05 - length * s * s, 0));
            half.add(wide.scale(1 - 0.8 * s));
        }
        m.ribbon(points, half, 0.12F, 0.95F, ink(1));
    }

    /** What the wave leaves on the ground, and the fingers of ink that run ahead of it. */
    private static void trail(InkMesh m, List<Vec3> lane, Vec3 dir, Vec3 side, float front, float alpha, int i) {
        int to = (int) Math.min(lane.size() - 1, (front + 2.2 + 1.6 * chance(i)) / InkPath.STEP);
        if (to < 1) {
            return;
        }
        List<Vec3> points = new ArrayList<>();
        List<Vec3> half = new ArrayList<>();
        for (int k = 0; k <= to; k += 2) {
            points.add(lane.get(k).add(side.scale(0.16 * Math.sin(k * 0.35 + i * 2))).add(0, 0.035 + i % 3 * 0.006, 0));
            half.add(side.scale(MoriTasks.LANE_WIDTH * 0.68));
        }
        if (points.size() > 1) {
            m.ribbon(points, half, 0.02F, 0.98F, ink(alpha));
        }
    }
}
