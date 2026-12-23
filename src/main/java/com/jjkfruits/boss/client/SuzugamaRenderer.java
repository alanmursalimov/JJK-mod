package com.jjkfruits.boss.client;

import static com.jjkfruits.boss.client.BossAnim.hold;
import static com.jjkfruits.boss.client.BossAnim.ramp;

import com.jjkfruits.boss.Suzugama;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Suzugama and the light he throws on the ground: where the ring is, where the blast and the rush will go. */
public class SuzugamaRenderer extends BossRenderer<Suzugama> {
    private static final int HOT = 0xFF7A1E;
    private static final int WHITE_HOT = 0xFFD680;
    private static final double FLOOR = 0.07;

    public SuzugamaRenderer(EntityRendererProvider.Context context) {
        super(context, new SuzugamaModel(context.bakeLayer(SuzugamaModel.LAYER)), 1.1F, 1.0F, s -> "suzugama_" + s.cracks, SuzugamaModel::glow);
    }

    @Override
    public void submit(BossRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        float t = state.actionTicks;
        if (state.deathTime > 0) {
            return;
        }
        switch (state.action) {
            case Suzugama.TOLL -> collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
                Quads quads = new Quads(pose, buffer);
                ring(quads, t - Suzugama.TOLL_HIT);
                if (state.phase2) {
                    ring(quads, t - Suzugama.TOLL_AGAIN);
                }
            });
            case Suzugama.BLAST -> collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(),
                (pose, buffer) -> wedge(new Quads(pose, buffer), state.facing, t));
            case Suzugama.RUSH -> collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(),
                (pose, buffer) -> lane(new Quads(pose, buffer), state.facing, t));
            default -> {
            }
        }
    }

    /** As high as it has to be jumped, with a scorched trail behind it. */
    private static void ring(Quads quads, float age) {
        float r = 1.0F + age * Suzugama.RING_SPEED;
        if (age < 0 || r > Suzugama.RING_MAX) {
            return;
        }
        float a = 0.85F * (1.0F - 0.6F * r / Suzugama.RING_MAX);
        int bright = Quads.argb(a, WHITE_HOT);
        int none = Quads.argb(0, HOT);
        for (int i = 0; i < 64; i++) {
            Vec3 d = at(i * Mth.TWO_PI / 64);
            Vec3 e = at((i + 1) * Mth.TWO_PI / 64);
            float high = 0.55F + 0.12F * Mth.sin(i * 2.4F + age * 0.8F);
            quads.quad(d.scale(r).add(0, FLOOR, 0), e.scale(r).add(0, FLOOR, 0), e.scale(r + 0.15).add(0, high, 0), d.scale(r + 0.15).add(0, high, 0), bright, none);
            quads.quad(d.scale(r).add(0, FLOOR, 0), e.scale(r).add(0, FLOOR, 0),
                e.scale(Math.max(0, r - 1.8)).add(0, FLOOR, 0), d.scale(Math.max(0, r - 1.8)).add(0, FLOOR, 0), Quads.argb(a * 0.8F, HOT), none);
        }
    }

    /** Fills from his feet outwards; full means now. */
    private static void wedge(Quads quads, float yaw, float t) {
        float a = hold(t, 2, 14, Suzugama.BLAST_END - 4, Suzugama.BLAST_END + 6);
        float full = ramp(t, 4, Suzugama.BLAST_START);
        float half = (float) Math.acos(Suzugama.BLAST_COS);
        float far = Suzugama.BLAST_REACH;
        float locked = ramp(t, Suzugama.BLAST_LOCK - 1, Suzugama.BLAST_LOCK + 1);
        for (int i = 0; i < 14; i++) {
            Vec3 d = at(yaw * Mth.DEG_TO_RAD + Mth.lerp(i / 14.0F, -half, half));
            Vec3 e = at(yaw * Mth.DEG_TO_RAD + Mth.lerp((i + 1) / 14.0F, -half, half));
            strip(quads, d, e, 0.8, far, Quads.argb(0.1F * a, HOT), Quads.argb(0.22F * a, HOT));
            strip(quads, d, e, 0.8, 0.8 + (far - 0.8) * full, Quads.argb(0.12F * a, HOT), Quads.argb((0.45F + 0.25F * locked) * a, HOT));
            strip(quads, d, e, far - 0.18, far, Quads.argb(0.6F * a, WHITE_HOT), Quads.argb(0.6F * a, WHITE_HOT));
        }
        for (float side : new float[] {-half, half}) {
            Vec3 d = at(yaw * Mth.DEG_TO_RAD + side);
            quads.line(d.scale(0.8).add(0, FLOOR, 0), d.scale(far).add(0, FLOOR, 0), 0.14, Quads.argb(0.2F * a, WHITE_HOT), Quads.argb(0.6F * a, WHITE_HOT));
        }
    }

    /** Arrows run ahead of him along the way he is going to take. */
    private static void lane(Quads quads, float yaw, float t) {
        float a = hold(t, 2, 10, Suzugama.RUSH_START, Suzugama.RUSH_START + 5);
        if (a <= 0) {
            return;
        }
        Vec3 ahead = at(yaw * Mth.DEG_TO_RAD);
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
        for (int i = 0; i < 9; i++) {
            float run = i * 2.0F + (t * 0.35F) % 2.0F;
            float fade = a * (1.0F - run / 18.0F) * 0.6F;
            Vec3 tip = ahead.scale(run + 2.2).add(0, FLOOR, 0);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 end = ahead.scale(run + 1.2).add(side.scale(s * 1.4)).add(0, FLOOR, 0);
                quads.quad(tip, end, end.add(ahead.scale(0.45)), tip.add(ahead.scale(0.45)), Quads.argb(0, HOT), Quads.argb(fade, HOT));
            }
        }
    }

    private static void strip(Quads quads, Vec3 d, Vec3 e, double from, double to, int inner, int outer) {
        quads.quad(d.scale(from).add(0, FLOOR, 0), e.scale(from).add(0, FLOOR, 0), e.scale(to).add(0, FLOOR, 0), d.scale(to).add(0, FLOOR, 0), inner, outer);
    }

    /** Direction of a yaw in radians. */
    private static Vec3 at(float yaw) {
        return new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
    }

    @Override
    protected AABB getBoundingBoxForCulling(Suzugama entity) {
        return super.getBoundingBoxForCulling(entity).inflate(Suzugama.RING_MAX, 1, Suzugama.RING_MAX);
    }
}
