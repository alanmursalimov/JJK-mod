package com.jjkfruits.chars.mori.client;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.jjkfruits.JJKFruits;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** One frame of textured ink and paper: quads in world coordinates, stored relative to the camera, one list per texture. */
final class InkMesh {
    static final Identifier STROKE = tex("stroke");
    static final Identifier PAPER = tex("paper");
    static final Identifier WAVE = tex("wave");
    static final Identifier SPLAT = tex("splat");
    static final Identifier GLYPHS = tex("glyphs");
    static final Identifier STAMP = tex("stamp");
    static final Identifier BRUSH = tex("brush");
    static final Identifier EYES = tex("eyes");
    static final Identifier TAG = tex("tag");

    /** x, y, z, u, v per corner. */
    static final int STRIDE = 5;

    static final class Batch {
        float[] v = new float[STRIDE * 4 * 32];
        /** Color and light of each quad. */
        int[] look = new int[2 * 32];
        int quads;
    }

    final Vec3 cam;
    final Map<Identifier, Batch> batches = new LinkedHashMap<>();
    /** Packed light for everything added from now on. */
    int light;

    InkMesh(Vec3 cam) {
        this.cam = cam;
    }

    private static Identifier tex(String name) {
        return JJKFruits.id("textures/effect/mori/" + name + ".png");
    }

    /** Corners in the order top left, bottom left, bottom right, top right of the texture part. */
    void quad(Identifier tex, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float v0, float u1, float v1, int argb) {
        if (argb >>> 24 < 8) {
            return;
        }
        Batch q = this.batches.computeIfAbsent(tex, t -> new Batch());
        if (q.quads * 2 == q.look.length) {
            q.v = Arrays.copyOf(q.v, q.v.length * 2);
            q.look = Arrays.copyOf(q.look, q.look.length * 2);
        }
        int i = q.quads * STRIDE * 4;
        put(q.v, i, a, u0, v0);
        put(q.v, i + STRIDE, b, u0, v1);
        put(q.v, i + STRIDE * 2, c, u1, v1);
        put(q.v, i + STRIDE * 3, d, u1, v0);
        q.look[q.quads * 2] = argb;
        q.look[q.quads * 2 + 1] = this.light;
        q.quads++;
    }

    private void put(float[] v, int i, Vec3 p, float u, float w) {
        v[i] = (float) (p.x - this.cam.x);
        v[i + 1] = (float) (p.y - this.cam.y);
        v[i + 2] = (float) (p.z - this.cam.z);
        v[i + 3] = u;
        v[i + 4] = w;
    }

    /** A flat piece around its middle. */
    void card(Identifier tex, Vec3 middle, Vec3 halfRight, Vec3 halfUp, float u0, float v0, float u1, float v1, int argb) {
        quad(tex, middle.subtract(halfRight).add(halfUp), middle.subtract(halfRight).subtract(halfUp),
            middle.add(halfRight).subtract(halfUp), middle.add(halfRight).add(halfUp), u0, v0, u1, v1, argb);
    }

    /** A brush stroke through the points; {@code half} is half its width as a vector at each point. The texture runs from u0 to u1. */
    void ribbon(List<Vec3> points, List<Vec3> half, float u0, float u1, int argb) {
        int n = points.size() - 1;
        for (int i = 0; i < n; i++) {
            Vec3 a = points.get(i);
            Vec3 b = points.get(i + 1);
            quad(STROKE, a.add(half.get(i)), a.subtract(half.get(i)), b.subtract(half.get(i + 1)), b.add(half.get(i + 1)),
                u0 + (u1 - u0) * i / n, 0, u0 + (u1 - u0) * (i + 1) / n, 1, argb);
        }
    }

    void submit(PoseStack poseStack, SubmitNodeCollector collector) {
        int[] order = {2}; // paper first and stamps last, or they cut holes into each other
        this.batches.forEach((tex, q) -> collector.order(tex == PAPER ? 1 : tex == STAMP ? 1000 : order[0]++).submitCustomGeometry(poseStack, tex == EYES ? RenderTypes.eyes(tex) : RenderTypes.entityTranslucent(tex), (pose, buffer) -> {
            for (int i = 0; i < q.quads * 4; i++) {
                vertex(buffer, pose, q.v, i * STRIDE, q.look[i / 4 * 2], q.look[i / 4 * 2 + 1]);
            }
        }));
    }

    /** Lit as if it faced the sky: thin ink and paper look the same from both sides. */
    static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float[] v, int i, int argb, int light) {
        buffer.addVertex(pose, v[i], v[i + 1], v[i + 2]).setColor(argb).setUv(v[i + 3], v[i + 4])
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }
}
