package com.jjkfruits.boss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

/** Bare coloured light for warnings and threads, in the space of the entity (use with RenderTypes.debugQuads). */
record Quads(PoseStack.Pose pose, VertexConsumer buffer) {
    static int argb(float alpha, int rgb) {
        return ARGB.color(Math.clamp((int) (alpha * 255), 0, 255), rgb);
    }

    /** Colour ab along the edge a-b, colour cd along c-d. */
    void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ab, int cd) {
        this.point(a, ab);
        this.point(b, ab);
        this.point(c, cd);
        this.point(d, cd);
    }

    /** A line that can be seen from every side. */
    void line(Vec3 from, Vec3 to, double width, int start, int end) {
        Vec3 dir = to.subtract(from);
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        side = (side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize()).scale(width / 2);
        Vec3 up = side.cross(dir).normalize().scale(width / 2);
        this.quad(from.subtract(side), from.add(side), to.add(side), to.subtract(side), start, end);
        this.quad(from.subtract(up), from.add(up), to.add(up), to.subtract(up), start, end);
    }

    private void point(Vec3 p, int argb) {
        this.buffer.addVertex(this.pose, (float) p.x, (float) p.y, (float) p.z).setColor(argb);
    }
}
