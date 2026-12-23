package com.jjkfruits.boss.client;

import com.jjkfruits.boss.NuiThread;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Nui's threads: stitches that sew themselves along the floor, the taut strand, and the needle in a shadow. */
public class ThreadRenderer extends EntityRenderer<NuiThread, ThreadRenderer.State> {
    private static final int DULL = 0x8E1626;
    private static final int BRIGHT = 0xFF5A6C;

    private final ModelPart needle;

    public ThreadRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.needle = context.bakeLayer(NeedleRenderer.LAYER);
    }

    public static class State extends EntityRenderState {
        byte kind;
        Vec3 end = Vec3.ZERO;
        float tension;
        float ticks;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(NuiThread entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.kind = entity.kind();
        state.end = new Vec3(entity.end());
        state.tension = entity.tension(partialTicks);
        state.ticks = entity.kindTicks(partialTicks);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.kind == NuiThread.PIN) {
            poseStack.pushPose();
            // Driven in at a slant; it shivers while it holds somebody.
            float in = BossAnim.snap(state.ticks, 0, 3);
            poseStack.translate(0.0F, 0.55F + 1.2F * (1.0F - in), 0.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees((float) (Mth.atan2(state.end.x, state.end.z) * Mth.RAD_TO_DEG)));
            poseStack.mulPose(Axis.XP.rotationDegrees(78 + 2.0F * Mth.sin(state.ticks * 2.6F)));
            poseStack.scale(1.35F, 1.35F, 1.35F);
            NeedleRenderer.submitNeedle(this.needle, poseStack, collector, state.lightCoords);
            poseStack.popPose();
        }
        collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
            Quads quads = new Quads(pose, buffer);
            switch (state.kind) {
                case NuiThread.SEAM -> seam(quads, state);
                case NuiThread.TIGHT -> tight(quads, state);
                default -> pin(quads, state);
            }
        });
        super.submit(state, poseStack, collector, camera);
    }

    private static void seam(Quads quads, State state) {
        double length = state.end.length();
        if (length < 0.1) {
            return;
        }
        Vec3 dir = state.end.scale(1.0 / length);
        Vec3 side = dir.cross(new Vec3(0, 1, 0)).normalize();
        // Sewn within the first third, then the thread draws tighter: straighter, brighter.
        float sewn = Math.min(1.0F, state.tension * 3.0F);
        float pull = BossAnim.ramp(state.tension, 0.35F, 1.0F);
        int rgb = ARGB.srgbLerp(pull, DULL, BRIGHT);
        int color = Quads.argb(0.75F + 0.25F * pull, rgb);
        int glow = Quads.argb(0.10F + 0.25F * pull, BRIGHT);
        int none = Quads.argb(0.0F, BRIGHT);
        Vec3 up = new Vec3(0, 0.06 + 0.05 * pull, 0);
        Vec3 to = dir.scale(length * sewn).add(up);
        double wide = 0.35;
        quads.quad(up, to, to.add(side.scale(wide)), up.add(side.scale(wide)), glow, none);
        quads.quad(up, to, to.subtract(side.scale(wide)), up.subtract(side.scale(wide)), glow, none);
        int count = (int) (length / 0.6);
        double slack = 0.16 * (1.0 - 0.6 * pull);
        for (int i = 0; i < count * sewn; i++) {
            Vec3 a = dir.scale(i * 0.6 + 0.08).add(side.scale(slack * (i % 2 == 0 ? 1 : -1))).add(up);
            Vec3 b = dir.scale(i * 0.6 + 0.5).add(side.scale(slack * (i % 2 == 0 ? -1 : 1))).add(up);
            quads.line(a, b, 0.06 + 0.03 * pull, color, color);
        }
        if (sewn < 1.0F) {
            // The needle point that does the sewing.
            quads.line(to, to.add(dir.scale(0.5)).add(0, 0.35, 0), 0.06, Quads.argb(1.0F, 0xE8EEF2), Quads.argb(0.6F, 0xE8EEF2));
        }
    }

    private static void tight(Quads quads, State state) {
        float left = 1.0F - Mth.clamp(state.ticks / NuiThread.TIGHT_TICKS, 0.0F, 1.0F);
        Vec3 end = state.end;
        Vec3 high = new Vec3(0, 0.75 * left, 0);
        quads.quad(new Vec3(0, 0.05, 0), end.add(0, 0.05, 0), end.add(high), high, Quads.argb(0.6F * left, BRIGHT), Quads.argb(0.0F, BRIGHT));
        Vec3 side = end.cross(new Vec3(0, 1, 0)).normalize();
        for (int k = 0; k < 2; k++) {
            Vec3 last = null;
            for (int i = 0; i <= 12; i++) {
                double swing = Math.sin(i * Math.PI / 12) * Math.sin(state.ticks * 3.4 + k * 2 + i * 0.5) * 0.14 * left;
                Vec3 next = end.scale(i / 12.0).add(side.scale(swing)).add(0, 0.18 + k * 0.22 + swing * 0.5, 0);
                if (last != null) {
                    quads.line(last, next, 0.05, Quads.argb(left, 0xFFD8DC), Quads.argb(left, 0xFFD8DC));
                }
                last = next;
            }
        }
    }

    /** From the eye of the needle to the feet it holds. */
    private static void pin(Quads quads, State state) {
        if (state.end.lengthSqr() < 0.01) {
            return;
        }
        Vec3 eye = state.end.normalize().scale(-0.2).add(0, 1.15, 0);
        float strain = 0.06F * Mth.sin(state.ticks * 1.9F);
        for (int k = 0; k < 3; k++) {
            Vec3 foot = state.end.add((k - 1) * 0.25, 0.08 + k * 0.12, (k % 2) * 0.2 - 0.1);
            Vec3 mid = eye.lerp(foot, 0.5).add(0, strain - 0.08 * k, 0);
            quads.line(eye, mid, 0.04, Quads.argb(1.0F, 0xD02A40), Quads.argb(1.0F, 0xD02A40));
            quads.line(mid, foot, 0.04, Quads.argb(1.0F, 0xD02A40), Quads.argb(1.0F, 0xD02A40));
        }
    }

    @Override
    protected AABB getBoundingBoxForCulling(NuiThread entity) {
        AABB box = super.getBoundingBoxForCulling(entity);
        return box.expandTowards(new Vec3(entity.end())).inflate(1.0);
    }
}
