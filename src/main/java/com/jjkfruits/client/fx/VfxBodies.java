package com.jjkfruits.client.fx;

import java.util.ArrayList;
import java.util.List;

import com.jjkfruits.client.fx.VfxRenderer.Look;
import com.jjkfruits.client.fx.VfxRenderer.Pen;
import com.jjkfruits.client.fx.VfxRenderer.Shown;
import com.jjkfruits.network.VfxPayload;
import com.jjkfruits.util.Vfx;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The effects of {@link Vfx} that are things and not only light: flat coloured faces (they look the same with and
 * without the shader) with fire or blood around them. All points are relative to the camera.
 */
final class VfxBodies {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private VfxBodies() {
    }

    // ---- arrow and bow --------------------------------------------------------------------------------------

    static void arrow(Pen pen, Shown s) {
        Vec3 way = s.live().way(s.age());
        double speed = way.length();
        if (speed < 1.0E-3) {
            return;
        }
        float scale = s.live().orbSize(s.age());
        // it leaves the bow with its tip first: nothing of it is ever behind the one who shot it
        float flown = 0.5F + (float) (s.sinceAge() * speed);
        float length = Math.min(2.7F * scale, flown);
        float fire = Math.min(2.6F * scale, flown - length);
        arrow(pen, s.live().orbAt(s.age()).subtract(pen.f.camera()), way.scale(1.0 / speed), length, scale, fire);
    }

    /** @param tip where its point is, {@code fire}: how far the flames reach behind it */
    private static void arrow(Pen pen, Vec3 tip, Vec3 dir, float length, float scale, float fire) {
        Vec3 r = right(dir);
        Vec3 u = r.cross(dir);
        int color = pen.color;
        pen.look = Look.FLAME;
        pen.ribbon(VfxRenderer.line(tip.add(dir.scale(0.25 * scale)), dir.scale(-length - fire - 0.25 * scale), 12), 1.0F, 0.50 * scale);

        Solid solid = new Solid();
        int white = 0xFFF6CF;
        int yellow = 0xFFC84A;
        int dark = ARGB.srgbLerp(0.45F, color, 0x3A0800);
        double w = 0.035 * scale;
        solid.box(tip.subtract(dir.scale(0.55 * scale + (length - 0.55 * scale) / 2)), r.scale(w), u.scale(w), dir.scale((length - 0.55 * scale) / 2), yellow, false);
        Vec3 notch = tip.subtract(dir.scale(0.52 * scale));
        Vec3[] barb = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            Vec3 out = i % 2 == 0 ? r.scale(i == 0 ? 1 : -1) : u.scale(i == 1 ? 0.55 : -0.55);
            barb[i] = tip.subtract(dir.scale(0.80 * scale)).add(out.scale(0.26 * scale));
        }
        for (int i = 0; i < 4; i++) {
            Vec3 a = barb[i];
            Vec3 b = barb[(i + 1) % 4];
            solid.quad(tip, a, b, tip, white, i % 2 == 0 ? yellow : color, i % 2 == 0 ? color : yellow, white);
            solid.quad(notch, b, a, notch, dark, color, color, dark);
        }
        // feathers, turned a little so that they can also be seen from behind
        Vec3 end = tip.subtract(dir.scale(length));
        for (int i = 0; i < 4 && length > 0.9F * scale; i++) {
            double a = Math.PI / 2 * i + Math.PI / 4;
            Vec3 out = r.scale(Math.cos(a)).add(u.scale(Math.sin(a)));
            Vec3 late = r.scale(Math.cos(a + 0.7)).add(u.scale(Math.sin(a + 0.7)));
            solid.quad(end.add(dir.scale(0.62 * scale)), end.add(dir.scale(0.36 * scale)).add(out.scale(0.24 * scale)),
                end.subtract(dir.scale(0.18 * scale)).add(late.scale(0.27 * scale)), end, yellow, color, dark, color);
        }
        solid.draw(pen);
        pen.color = color;
    }

    /** A bow of fire, {@code size} is how far it is drawn: 0..1. An arrow burns on the string. */
    static void bow(Pen pen, Vec3 grip, VfxPayload p) {
        Vec3 dir = p.to().normalize();
        Vec3 side = right(dir);
        Vec3 u = side.cross(dir).add(side.scale(0.18)).normalize(); // never quite upright
        double high = p.to().length();
        float drawn = p.size();
        int color = pen.color;
        Vec3 nock = grip.subtract(dir.scale((0.18 + 0.50 * drawn) * high));
        Vec3[] tips = new Vec3[2];
        for (int k = 0; k < 2; k++) {
            Vec3[] limb = new Vec3[9];
            for (int i = 0; i <= 8; i++) {
                double s = i / 8.0;
                double back = (0.30 + 0.16 * drawn) * s * s - 0.16 * s * s * s * s;
                limb[i] = grip.add(u.scale((k == 0 ? s : -s) * high * (0.95 - 0.08 * drawn))).subtract(dir.scale(back * high));
            }
            tips[k] = limb[8];
            pen.color = color;
            pen.look = Look.FLAME;
            Vec3[] fire = new Vec3[9];
            for (int i = 0; i <= 8; i++) { // the fire starts at the other side of the grip and reaches over the tip
                fire[i] = i == 0 ? grip.lerp(limb[1], -1.0) : i == 8 ? limb[8].add(limb[8].subtract(limb[7])) : limb[i];
            }
            pen.ribbon(fire, 0.8F, 0.12 * high);
            pen.look = Look.SOLID;
            for (int i = 0; i < 8; i++) {
                pen.color = ARGB.srgbLerp(i / 8.0F, 0xFFFFF0C0, 0xFF000000 | color);
                pen.ribbon(new Vec3[] {limb[i], limb[i + 1]}, 1.0F, (0.026 - 0.002 * i) * high);
            }
        }
        pen.look = Look.SOLID;
        pen.color = 0xFFE8A0;
        pen.ribbon(new Vec3[] {tips[0], nock}, 1.0F, 0.008 * high);
        pen.ribbon(new Vec3[] {tips[1], nock}, 1.0F, 0.008 * high);
        pen.color = color;
        float length = 1.05F * (float) high;
        arrow(pen, nock.add(dir.scale(length)), dir, length, 0.55F * (float) high * (0.4F + 0.6F * drawn), 0.0F);
    }

    // ---- shutters -------------------------------------------------------------------------------------------

    static void shutter(Pen pen, Vec3 middle, Shown s) {
        float scale = s.live().p.size();
        int ticks = s.live().p.ticks();
        float age = s.age();
        Vec3 side = s.live().p.to();
        Vec3 along = new Vec3(-side.z, 0, side.x);
        float light = s.live().light;
        float close = Math.min(1.0F, age / Vfx.SHUTTER_SLAM);
        float after = age - Vfx.SHUTTER_SLAM;
        // they speed up, and shake after the slam
        double out = 3.4 - 2.3 * Math.pow(close, 1.7) + (after > 0 ? 0.14 * Math.exp(-0.55 * after) * Math.abs(Math.sin(after * 1.9)) : 0.0);
        float rolled = (float) Mth.smoothstep(Mth.clamp((age - (ticks - Vfx.SHUTTER_ROLL)) / (Vfx.SHUTTER_ROLL - 2.0F), 0.0F, 1.0F));
        pen.alpha = Math.min(1.0F, 0.3F + age) * Mth.clamp((ticks - age) / 2.5F, 0.0F, 1.0F);

        double deep = 1.2 * scale;
        double wide = 1.1 * scale;
        double top = 1.55 * scale;
        double low = -1.05 * scale; // the middle of a body is 0.9 above the ground
        double bottom = low + rolled * (top - low);
        int post = dim(0x4A515B, light);
        int box = dim(0x7B838E, light);
        int paint = dim(s.live().p.color(), light);
        Solid solid = new Solid();
        // each half is a wall with a leaf in front and one behind: shut, they lock in whoever stands between them
        for (int k = -1; k <= 1; k += 2) {
            Vec3 at = middle.add(side.scale(k * out * scale));
            Vec3 in = side.scale(-k * wide);
            Vec3 front = along.scale(-deep);
            curtain(solid, at.add(front), along.scale(2 * deep), side.scale(scale), bottom, top, scale, paint, light);
            for (int e = -1; e <= 1; e += 2) {
                Vec3 corner = at.add(along.scale(e * deep));
                curtain(solid, corner, in, along.scale(scale), bottom, top, scale, paint, light);
                solid.box(corner.add(0, (top + low) / 2, 0), side.scale(0.09 * scale), new Vec3(0, (top - low) / 2, 0), along.scale(0.09 * scale), post, true);
                // the edge where the two halves meet
                solid.box(corner.add(in.scale(0.975)).add(0, (top + bottom) / 2, 0), side.scale(0.03 * scale), new Vec3(0, (top - bottom) / 2, 0), along.scale(0.10 * scale), paint, true);
                Vec3 lintel = corner.add(in.scale(0.5)).add(0, top + 0.17 * scale, 0);
                solid.box(lintel, side.scale(0.55 * scale), new Vec3(0, 0.19 * scale, 0), along.scale(0.17 * scale), box, true);
                solid.box(lintel, side.scale(0.555 * scale), new Vec3(0, 0.045 * scale, 0), along.scale(0.18 * scale), paint, true);
            }
            solid.box(at.add(0, top + 0.17 * scale, 0), side.scale(0.17 * scale), new Vec3(0, 0.19 * scale, 0), along.scale(deep), box, true);
        }
        solid.draw(pen);
    }

    /** One roll of slats that hangs from {@code top} down to {@code bottom}; below it a bar painted in stripes. */
    private static void curtain(Solid solid, Vec3 from, Vec3 way, Vec3 out, double bottom, double top, float scale, int paint, float light) {
        int bright = dim(0xD2D8DF, light);
        int grey = dim(0x959DA8, light);
        int shade = dim(0x5F6771, light);
        double row = 0.26 * scale;
        for (int j = 0; bottom + j * row < top - 1.0E-3; j++) {
            double y0 = bottom + j * row;
            double y1 = Math.min(top, y0 + row);
            if (j == 0) {
                int n = (int) Math.round(way.length() / (0.28 * scale));
                for (int i = 0; i < n; i++) {
                    solid.box(from.add(way.scale((i + 0.5) / n)).add(0, (y0 + y1) / 2, 0), out.scale(0.08), new Vec3(0, (y1 - y0) / 2, 0), way.scale(0.5 / n),
                        i % 2 == 0 ? paint : dim(0x24262A, light), true);
                }
                continue;
            }
            // each slat is bent outwards: its upper part catches the light
            double fold = y0 + (y1 - y0) * 0.45;
            for (int face = -1; face <= 1; face += 2) {
                Vec3 bulge = out.scale(face * 0.075);
                Vec3 flat = out.scale(face * 0.025);
                Vec3 end = from.add(way);
                Vec3 facing = out.scale(face);
                solid.facing(facing, from.add(flat).add(0, y0, 0), end.add(flat).add(0, y0, 0), end.add(bulge).add(0, fold, 0), from.add(bulge).add(0, fold, 0), shade, shade, grey, grey);
                solid.facing(facing, from.add(bulge).add(0, fold, 0), end.add(bulge).add(0, fold, 0), end.add(flat).add(0, y1, 0), from.add(flat).add(0, y1, 0), bright, bright, grey, grey);
            }
        }
    }

    private static int dim(int color, float light) {
        return ARGB.scaleRGB(0xFF000000 | color, light);
    }

    // ---- insect ---------------------------------------------------------------------------------------------

    static void insect(Pen pen, Shown s) {
        Vec3 way = s.live().way(s.age());
        if (way.lengthSqr() < 1.0E-6) {
            return;
        }
        double k = s.live().p.size();
        float time = s.sinceAge() + s.live().seed % 17;
        Vec3 f = way.normalize();
        Vec3 r = right(f);
        Vec3 u = r.cross(f);
        Vec3 at = s.live().orbAt(s.age()).subtract(pen.f.camera()).add(u.scale(0.05 * k * Mth.sin(time * 1.1F)));
        int color = pen.color;
        float alpha = pen.alpha;
        pen.look = Look.FLARE;
        pen.alpha = alpha * 0.30F;
        pen.disc(at, (float) (0.75 * k), 2.6F);
        pen.alpha = alpha;
        pen.look = Look.FLAME;
        pen.ribbon(VfxRenderer.line(at.add(f.scale(0.02 * k)), f.scale(-0.95 * k), 8), 1.0F, 0.13 * k);

        int coal = 0x2B0E06;
        int hot = ARGB.srgbLerp(0.35F, 0xFF000000 | color, 0xFFFFE070);
        Solid solid = new Solid();
        for (int i = 0; i < 4; i++) { // the hind body: rings of coal, fire between them
            double thick = (0.066 - 0.012 * i) * k;
            Vec3 c = at.subtract(f.scale((0.115 + 0.082 * i) * k)).subtract(u.scale(0.012 * i * k));
            solid.box(c, r.scale(thick), u.scale(thick * 0.9), f.scale(0.030 * k), coal, true);
            solid.box(c.add(f.scale(0.041 * k)), r.scale(thick * 0.86), u.scale(thick * 0.76), f.scale(0.012 * k), hot, false);
        }
        solid.box(at, r.scale(0.07 * k), u.scale(0.065 * k), f.scale(0.068 * k), 0x3A140A, true);
        solid.box(at.add(f.scale(0.125 * k)), r.scale(0.055 * k), u.scale(0.05 * k), f.scale(0.045 * k), coal, true);
        for (int e = -1; e <= 1; e += 2) {
            solid.box(at.add(f.scale(0.145 * k)).add(r.scale(e * 0.05 * k)).add(u.scale(0.018 * k)), r.scale(0.02 * k), u.scale(0.024 * k), f.scale(0.024 * k), 0xFFF3B0, false);
            double beat = 0.25 + 0.85 * Mth.sin(time * 3.3F);
            wing(solid, at.add(f.scale(0.035 * k)).add(u.scale(0.055 * k)), f, r.scale(e), u, beat, 0.48 * k, 0.17 * k, hot, color);
            wing(solid, at.subtract(f.scale(0.045 * k)).add(u.scale(0.05 * k)), f, r.scale(e), u, beat * 0.8 - 0.25, 0.34 * k, 0.16 * k, hot, color);
        }
        pen.look = Look.SOLID;
        pen.color = coal;
        for (int e = -1; e <= 1; e += 2) {
            Vec3 out = r.scale(e);
            for (int i = -1; i <= 1; i++) {
                Vec3 hip = at.add(f.scale(0.045 * i * k)).add(out.scale(0.05 * k)).subtract(u.scale(0.04 * k));
                Vec3 knee = hip.add(out.scale(0.11 * k)).add(f.scale(0.05 * i * k)).add(u.scale(0.03 * k));
                Vec3 foot = knee.add(out.scale(0.03 * k)).add(f.scale((0.03 * i - 0.05) * k)).subtract(u.scale(0.15 * k));
                pen.ribbon(new Vec3[] {hip, knee, foot}, 1.0F, 0.011 * k);
            }
            Vec3 brow = at.add(f.scale(0.165 * k)).add(out.scale(0.025 * k)).add(u.scale(0.035 * k));
            pen.ribbon(new Vec3[] {brow, brow.add(f.scale(0.08 * k)).add(u.scale(0.07 * k)).add(out.scale(0.03 * k)), brow.add(f.scale(0.17 * k)).add(u.scale(0.05 * k)).add(out.scale(0.06 * k))}, 1.0F, 0.008 * k);
        }
        solid.draw(pen);
        pen.color = color;
    }

    /** @param out to the side, away from the body; {@code beat}: how far the wing is up, in radians */
    private static void wing(Solid solid, Vec3 root, Vec3 f, Vec3 out, Vec3 u, double beat, double length, double width, int hot, int color) {
        Vec3 reach = out.scale(Math.cos(beat)).add(u.scale(Math.sin(beat)));
        Vec3 front = root.add(reach.scale(length * 0.72)).add(f.scale(width * 0.75));
        Vec3 tip = root.add(reach.scale(length)).add(f.scale(width * 0.05));
        Vec3 back = root.add(reach.scale(length * 0.62)).subtract(f.scale(width * 0.8));
        solid.alpha = 0.78F;
        solid.quad(root, front, tip, back, hot, 0xFFE9A0, color, color);
        solid.alpha = 1.0F;
    }

    // ---- disk -----------------------------------------------------------------------------------------------

    static void disk(Pen pen, Shown s) {
        Vec3 way = s.live().way(s.age());
        if (way.lengthSqr() < 1.0E-6) {
            return;
        }
        Vec3 f = way.normalize();
        Vec3 r = right(f);
        // it lies in the way it flies, but leans back and sideways: from its thrower's eyes it would be a line otherwise
        Vec3 n = r.cross(f).scale(0.80).subtract(f.scale(0.52)).add(r.scale(0.30)).normalize();
        Vec3 x = n.cross(f).normalize();
        Vec3 y = x.cross(n);
        double size = s.live().orbSize(s.age()) * Math.min(1.0F, 0.45F + 0.25F * s.sinceAge());
        Vec3 at = s.live().orbAt(s.age()).subtract(pen.f.camera());
        int color = pen.color;
        double trail = Math.min(s.sinceAge() * way.length(), 4.0 * size);
        if (trail > 0.05) {
            pen.look = Look.TAIL;
            pen.alpha *= 0.8F;
            Vec3[] a = VfxRenderer.line(at.add(x.scale(size * 0.9)), f.scale(-trail), 8);
            Vec3[] b = VfxRenderer.line(at.subtract(x.scale(size * 0.9)), f.scale(-trail), 8);
            pen.strip(a, b, 1.0F);
            pen.alpha /= 0.8F;
        }
        Solid solid = new Solid();
        int teeth = 14;
        double turn = -s.sinceAge() * 0.85;
        int bright = ARGB.srgbLerp(0.25F, 0xFF000000 | color, 0xFFFF3A4C);
        int dark = ARGB.srgbLerp(0.72F, 0xFF000000 | color, 0xFF1C0004);
        int body = 0xFF000000 | color;
        boolean above = n.dot(at) < 0; // which of its two faces is seen
        Vec3 thick = n.scale((above ? 0.045 : -0.045) * size);
        for (int i = 0; i < teeth; i++) {
            double a = turn + Math.PI * 2 * i / teeth;
            double b = turn + Math.PI * 2 * (i + 1) / teeth;
            double lead = 0.34; // the inner rings run ahead: a swirl
            Vec3 a0 = ring(x, y, a + 2 * lead, 0.16 * size);
            Vec3 b0 = ring(x, y, b + 2 * lead, 0.16 * size);
            Vec3 a1 = ring(x, y, a + lead, 0.52 * size);
            Vec3 b1 = ring(x, y, b + lead, 0.52 * size);
            Vec3 a2 = ring(x, y, a, 0.84 * size);
            Vec3 b2 = ring(x, y, b, 0.84 * size);
            Vec3 tooth = ring(x, y, a - 0.10, 1.08 * size);
            Vec3 c = at.add(thick);
            int stripe = i % 2 == 0 ? body : dark;
            solid.quad(c, c.add(a0), c.add(b0), c, dark, bright, bright, dark);
            solid.quad(c.add(a0), c.add(a1), c.add(b1), c.add(b0), dark, stripe, stripe, dark);
            solid.quad(c.add(a1), c.add(a2), c.add(b2), c.add(b1), stripe, i % 2 == 0 ? bright : body, i % 2 == 0 ? bright : body, stripe);
            solid.quad(c.add(a2), at.add(tooth), c.add(b2), c.add(a2), bright, 0xE8505A, body, bright);
            // the rim, so that it still has a body when it is seen from the side
            solid.quad(at.add(thick).add(a2), at.subtract(thick).add(a2), at.subtract(thick).add(b2), at.add(thick).add(b2), bright, dark, dark, bright);
        }
        solid.draw(pen);
        pen.color = color;
    }

    private static Vec3 ring(Vec3 x, Vec3 y, double angle, double radius) {
        return x.scale(Math.cos(angle) * radius).add(y.scale(Math.sin(angle) * radius));
    }

    /** Level, to the right of a direction. */
    private static Vec3 right(Vec3 dir) {
        Vec3 r = dir.cross(UP);
        return r.lengthSqr() < 1.0E-5 ? new Vec3(1, 0, 0) : r.normalize();
    }

    // ---- faces ----------------------------------------------------------------------------------------------

    /** Collects flat faces and draws them from the farthest to the nearest: the pipeline of the effects writes no depth. */
    private static final class Solid {
        private record Face(Vec3[] p, int[] color, float alpha, double distance) {
        }

        private final List<Face> faces = new ArrayList<>();
        float alpha = 1.0F;

        void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
            Vec3 middle = a.add(b).add(c).add(d).scale(0.25);
            this.faces.add(new Face(new Vec3[] {a, b, c, d}, new int[] {ca, cb, cc, cd}, this.alpha, middle.lengthSqr()));
        }

        /** Only if its front side is turned to the camera. */
        void facing(Vec3 normal, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
            if (normal.dot(a.add(c)) < 0) {
                this.quad(a, b, c, d, ca, cb, cc, cd);
            }
        }

        /** x, y, z: from the middle to the faces. {@code shaded}: darker on the sides and below, like a block. */
        void box(Vec3 at, Vec3 x, Vec3 y, Vec3 z, int color, boolean shaded) {
            this.pair(at, x, y, z, color, shaded);
            this.pair(at, y, z, x, color, shaded);
            this.pair(at, z, x, y, color, shaded);
        }

        private void pair(Vec3 at, Vec3 n, Vec3 s, Vec3 t, int color, boolean shaded) {
            for (int k = -1; k <= 1; k += 2) {
                Vec3 out = n.scale(k);
                double up = out.y / Math.max(1.0E-6, out.length());
                int c = shaded ? ARGB.scaleRGB(0xFF000000 | color, (float) (0.78 + 0.22 * up)) : color;
                Vec3 m = at.add(out);
                this.facing(out, m.add(s).add(t), m.subtract(s).add(t), m.subtract(s).subtract(t), m.add(s).subtract(t), c, c, c, c);
            }
        }

        void draw(Pen pen) {
            this.faces.sort((a, b) -> Double.compare(b.distance, a.distance));
            pen.look = Look.SOLID;
            for (Face f : this.faces) {
                float light = f.alpha * pen.near(f.p[0].add(f.p[2]).scale(0.5));
                for (int i = 0; i < 4; i++) {
                    pen.color = f.color[i];
                    pen.vertex(f.p[i], 0.0F, 0.0F, light);
                }
            }
        }
    }
}
