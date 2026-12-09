package com.jjkfruits.chars.nanami.client;

import java.util.ArrayList;
import java.util.List;

import com.jjkfruits.JJKFruits;

import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * Draws Nanami's lines as real geometry in the world instead of particles: glowing, camera-facing ribbons ("beams") and
 * flat translucent fills, unlit (full bright) so they read at night and from range. The scene is built in world
 * coordinates during render-state extraction ({@link NanamiClient}) and submitted here, camera relative, with the
 * translucent position-color quad render type (no culling, depth tested, no depth write).
 */
final class RatioRenderer {
    /** Where the frame's scene is stored on the level render state. */
    static final ContextKey<Scene> KEY = new ContextKey<>(JJKFruits.id("nanami_ratio_lines"));

    /** Beams keep about the same on-screen thickness beyond this distance. */
    private static final float WIDTH_REFERENCE_DISTANCE = 6.0F;

    private RatioRenderer() {
    }

    /** One straight line, always turned to face the camera. {@code layer} lifts it towards the camera (core over glow). */
    record Beam(Vec3 a, Vec3 b, float width, int argb, int layer) {
    }

    /** One flat quad, drawn as is (both sides). */
    record Fill(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, int argb) {
    }

    /** Everything to draw this frame, in world coordinates. */
    static final class Scene {
        final List<Beam> beams = new ArrayList<>();
        final List<Fill> fills = new ArrayList<>();

        boolean isEmpty() {
            return this.beams.isEmpty() && this.fills.isEmpty();
        }

        void beam(Vec3 a, Vec3 b, float width, int argb, int layer) {
            if ((argb >>> 24) > 0 && width > 0) {
                this.beams.add(new Beam(a, b, width, argb, layer));
            }
        }

        /** A bright core line inside a wide soft glow. */
        void glow(Vec3 a, Vec3 b, float coreWidth, int coreArgb, float glowWidth, int glowArgb) {
            beam(a, b, glowWidth, glowArgb, 0);
            beam(a, b, coreWidth, coreArgb, 1);
        }

        /** A closed polyline. */
        void loop(List<Vec3> points, float width, int argb, int layer) {
            for (int i = 0; i < points.size(); i++) {
                beam(points.get(i), points.get((i + 1) % points.size()), width, argb, layer);
            }
        }

        void glowLoop(List<Vec3> points, float coreWidth, int coreArgb, float glowWidth, int glowArgb) {
            loop(points, glowWidth, glowArgb, 0);
            loop(points, coreWidth, coreArgb, 1);
        }

        void fill(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, int argb) {
            if ((argb >>> 24) > 0) {
                this.fills.add(new Fill(p0, p1, p2, p3, argb));
            }
        }

        /** A diamond (rotated square) around {@code c} in the plane of {@code right} and up; filled when {@code fillArgb} is visible. */
        void diamond(Vec3 c, Vec3 right, double r, float width, int argb, int fillArgb, int layer) {
            Vec3 top = c.add(0, r, 0);
            Vec3 bottom = c.add(0, -r, 0);
            Vec3 east = c.add(right.scale(r));
            Vec3 west = c.add(right.scale(-r));
            fill(top, east, bottom, west, fillArgb);
            loop(List.of(top, east, bottom, west), width, argb, layer);
        }
    }

    /** Color with alpha (0..1) on top of a 0xRRGGBB color. */
    static int argb(int rgb, float alpha) {
        int a = (int) (Mth.clamp(alpha, 0.0F, 1.0F) * 255.0F);
        return a << 24 | rgb & 0xFFFFFF;
    }

    /** Turns the frame's scene into camera-relative quads and submits them. */
    static void submit(SubmitCustomGeometryEvent event) {
        Scene scene = event.getLevelRenderState().getRenderData(KEY);
        if (scene == null || scene.isEmpty()) {
            return;
        }
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        int quads = scene.beams.size() + scene.fills.size();
        float[] v = new float[quads * 12];
        int[] colors = new int[quads];
        int q = 0;
        for (Fill f : scene.fills) {
            put(v, q, 0, f.p0(), cam);
            put(v, q, 1, f.p1(), cam);
            put(v, q, 2, f.p2(), cam);
            put(v, q, 3, f.p3(), cam);
            colors[q++] = f.argb();
        }
        for (Beam b : scene.beams) {
            if (beam(v, q, b, cam)) {
                colors[q++] = b.argb();
            }
        }
        int count = q;
        event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), RenderTypes.debugQuads(), (pose, buffer) -> {
            for (int i = 0; i < count; i++) {
                int base = i * 12;
                for (int k = 0; k < 4; k++) {
                    buffer.addVertex(pose, v[base + k * 3], v[base + k * 3 + 1], v[base + k * 3 + 2]).setColor(colors[i]);
                }
            }
        });
    }

    private static void put(float[] v, int quad, int corner, Vec3 p, Vec3 cam) {
        int i = quad * 12 + corner * 3;
        v[i] = (float) (p.x - cam.x);
        v[i + 1] = (float) (p.y - cam.y);
        v[i + 2] = (float) (p.z - cam.z);
    }

    /** Writes a camera-facing ribbon for one beam. Returns false when it is degenerate (nothing written). */
    private static boolean beam(float[] v, int quad, Beam beam, Vec3 cam) {
        float ax = (float) (beam.a().x - cam.x);
        float ay = (float) (beam.a().y - cam.y);
        float az = (float) (beam.a().z - cam.z);
        float bx = (float) (beam.b().x - cam.x);
        float by = (float) (beam.b().y - cam.y);
        float bz = (float) (beam.b().z - cam.z);
        float dx = bx - ax;
        float dy = by - ay;
        float dz = bz - az;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        float mx = (ax + bx) * 0.5F;
        float my = (ay + by) * 0.5F;
        float mz = (az + bz) * 0.5F;
        float dist = Mth.sqrt(mx * mx + my * my + mz * mz);
        if (len < 1.0E-4F || dist < 0.05F) {
            return false;
        }
        // side = direction x (camera -> middle): perpendicular to the line and to the view, so the ribbon faces us
        float sx = dy * mz - dz * my;
        float sy = dz * mx - dx * mz;
        float sz = dx * my - dy * mx;
        float sl = Mth.sqrt(sx * sx + sy * sy + sz * sz);
        if (sl < 1.0E-6F) {
            return false;
        }
        float half = beam.width() * 0.5F * Math.max(1.0F, dist / WIDTH_REFERENCE_DISTANCE);
        sx *= half / sl;
        sy *= half / sl;
        sz *= half / sl;
        // stretch both ends by half the width so joined lines meet without gaps at the corners
        float ex = dx / len * half;
        float ey = dy / len * half;
        float ez = dz / len * half;
        ax -= ex;
        ay -= ey;
        az -= ez;
        bx += ex;
        by += ey;
        bz += ez;
        // lift higher layers a little towards the camera so the core is always drawn over its glow
        float lift = 1.0F - beam.layer() * 0.02F / dist;
        int i = quad * 12;
        v[i] = (ax - sx) * lift;
        v[i + 1] = (ay - sy) * lift;
        v[i + 2] = (az - sz) * lift;
        v[i + 3] = (ax + sx) * lift;
        v[i + 4] = (ay + sy) * lift;
        v[i + 5] = (az + sz) * lift;
        v[i + 6] = (bx + sx) * lift;
        v[i + 7] = (by + sy) * lift;
        v[i + 8] = (bz + sz) * lift;
        v[i + 9] = (bx - sx) * lift;
        v[i + 10] = (by - sy) * lift;
        v[i + 11] = (bz - sz) * lift;
        return true;
    }
}
