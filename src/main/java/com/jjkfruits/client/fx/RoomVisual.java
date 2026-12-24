package com.jjkfruits.client.fx;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.network.DomainStatePayload;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The inside of a closed domain, painted by its own fragment shader (shaders/core, with include/domain.glsl). A sphere
 * just inside the invisible shell carries the picture, and a disc on the floor shows the same room under everyone's
 * feet. Both are opaque: the build is a growing sphere, the collapse cuts holes, so nothing has to be sorted.
 */
final class RoomVisual {
    /** Unlimited Void, the only room without blocks of its own to fall back on. */
    static final String VOID = "endless_depth";
    /** Domain.visualId -> fragment shader. */
    private static final Map<String, String> SHADERS = Map.of(VOID, "endless_depth", "hakari", "gamble_hall", "higuruma", "high_court", "jogo", "iron_mountain",
        "megumi", "shadow_garden", "yuta", "mutual_love", "mahito", "living_hall");

    private static final int RINGS = 24;
    private static final int SEGMENTS = 48;
    /** The sphere sits this far inside the domain's radius: in front of the terrain, around the edge of the floor. */
    private static final float INSET = 0.9F;
    /** Height of the disc over the floor blocks. */
    private static final float FLOOR_LIFT = 0.02F;
    /** Ticks after the build until the light has fully come up. */
    private static final float FADE_TICKS = 24.0F;
    private static final float BUILD_STRENGTH = 0.35F;

    private static final Map<String, RenderPipeline> PIPELINES = new HashMap<>();
    private static final Map<String, RenderType> TYPES = new HashMap<>();
    static {
        SHADERS.forEach((visual, shader) -> {
            RenderPipeline pipeline = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                .withLocation(JJKFruits.id("pipeline/" + shader))
                .withVertexShader(JJKFruits.id("core/room"))
                .withFragmentShader(JJKFruits.id("core/" + shader))
                .withVertexFormat(DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS)
                .withDepthStencilState(DepthStencilState.DEFAULT)
                .withCull(false)
                .build();
            PIPELINES.put(visual, pipeline);
            TYPES.put(visual, RenderType.create("jjkfruits_" + shader, RenderSetup.builder(pipeline).bufferSize(1 << 18).createRenderSetup()));
        });
    }

    private static final ContextKey<List<Shown>> SHOWN = new ContextKey<>(JJKFruits.id("rooms"));

    /** Unit sphere, {@code (RINGS + 1) * (SEGMENTS + 1)} points from top to bottom. */
    private static final float[] SPHERE = sphere();

    /** One domain in this frame. {@code center} is relative to the camera. */
    private record Shown(RenderType type, Vec3 center, float radius, float strength, float collapse, boolean calm, int seed) {
    }

    private RoomVisual() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener(RegisterRenderPipelinesEvent.class, e -> PIPELINES.values().forEach(e::registerPipeline));
        NeoForge.EVENT_BUS.addListener(ExtractLevelRenderStateEvent.class, RoomVisual::extract);
        NeoForge.EVENT_BUS.addListener(SubmitCustomGeometryEvent.class, RoomVisual::submit);
    }

    private static void extract(ExtractLevelRenderStateEvent event) {
        if (FxConfig.simpleVisuals()) {
            return;
        }
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().position();
        List<Shown> shown = new ArrayList<>();
        for (DomainStatePayload d : DomainVisuals.active()) {
            RenderType type = TYPES.get(d.visual());
            if (type == null || !d.barrier() || !event.getFrustum().isVisible(AABB.ofSize(d.center(), d.radius() * 2, d.radius() * 2, d.radius() * 2))) {
                continue;
            }
            float age = DomainVisuals.age(d, event.getLevel(), partial);
            float radius = d.radius() - INSET;
            float strength = 1.0F;
            float collapse = 0.0F;
            switch (d.phase()) {
                case BUILD -> {
                    // the blocks are placed at an even rate from the centre outward, so the volume grows evenly
                    float t = Math.min(1.0F, (age + 1.0F) / Domain.BUILD_TICKS);
                    radius *= (float) Math.cbrt(t);
                    strength = BUILD_STRENGTH * t;
                }
                case OPEN -> strength = Mth.lerp((float) Mth.smoothstep(Math.min(1.0F, age / FADE_TICKS)), BUILD_STRENGTH, 1.0F);
                case COLLAPSE -> collapse = Math.min(1.0F, age / Domain.COLLAPSE_TICKS);
                case CLOSED -> {
                    continue;
                }
            }
            shown.add(new Shown(type, d.center().subtract(camera), radius, strength, collapse, FxConfig.reducedFlashes(), d.id() * 37 % 1000));
        }
        if (!shown.isEmpty()) {
            event.getRenderState().setRenderData(SHOWN, shown);
        }
    }

    private static void submit(SubmitCustomGeometryEvent event) {
        List<Shown> shown = event.getLevelRenderState().getRenderData(SHOWN);
        if (shown != null) {
            for (Shown s : shown) {
                event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), s.type, (pose, buffer) -> draw(s, pose, buffer));
            }
        }
    }

    private static void draw(Shown s, PoseStack.Pose pose, VertexConsumer buffer) {
        for (int i = 0; i < RINGS; i++) {
            for (int j = 0; j < SEGMENTS; j++) {
                spherePoint(s, pose, buffer, i, j);
                spherePoint(s, pose, buffer, i, j + 1);
                spherePoint(s, pose, buffer, i + 1, j + 1);
                spherePoint(s, pose, buffer, i + 1, j);
            }
        }
        for (int j = 0; j < SEGMENTS; j++) {
            point(s, pose, buffer, 0, FLOOR_LIFT, 0, 0);
            floorPoint(s, pose, buffer, j);
            floorPoint(s, pose, buffer, j + 1);
            point(s, pose, buffer, 0, FLOOR_LIFT, 0, 0);
        }
    }

    private static void spherePoint(Shown s, PoseStack.Pose pose, VertexConsumer buffer, int ring, int segment) {
        int k = (ring * (SEGMENTS + 1) + segment) * 3;
        point(s, pose, buffer, SPHERE[k] * s.radius, SPHERE[k + 1] * s.radius, SPHERE[k + 2] * s.radius, 255);
    }

    private static void floorPoint(Shown s, PoseStack.Pose pose, VertexConsumer buffer, int segment) {
        int k = (RINGS / 2 * (SEGMENTS + 1) + segment) * 3;
        point(s, pose, buffer, SPHERE[k] * s.radius, FLOOR_LIFT, SPHERE[k + 2] * s.radius, 0);
    }

    /**
     * A render type has no uniforms of its own, so every vertex carries the same values: colour = strength, collapse,
     * calm, sphere (255) or floor (0); UV0 and UV2.x = the camera relative to the centre (UV2 holds shorts, so the
     * height is in 1/256 blocks); UV2.y = seed.
     */
    private static void point(Shown s, PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, int surface) {
        Vec3 c = s.center;
        buffer.addVertex(pose, (float) c.x + x, (float) c.y + y, (float) c.z + z)
            .setColor((int) (s.strength * 255.0F), (int) (s.collapse * 255.0F), s.calm ? 255 : 0, surface)
            .setUv((float) -c.x, (float) -c.z)
            .setUv2((int) Mth.clamp(-c.y * 256.0, Short.MIN_VALUE, Short.MAX_VALUE), s.seed);
    }

    private static float[] sphere() {
        float[] points = new float[(RINGS + 1) * (SEGMENTS + 1) * 3];
        int k = 0;
        for (int i = 0; i <= RINGS; i++) {
            double down = Math.PI * i / RINGS;
            for (int j = 0; j <= SEGMENTS; j++) {
                double around = Math.PI * 2 * j / SEGMENTS;
                points[k++] = (float) (Math.sin(down) * Math.cos(around));
                points[k++] = (float) Math.cos(down);
                points[k++] = (float) (Math.sin(down) * Math.sin(around));
            }
        }
        return points;
    }
}
