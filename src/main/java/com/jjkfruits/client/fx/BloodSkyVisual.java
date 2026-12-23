package com.jjkfruits.client.fx;

import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.network.DomainStatePayload;
import com.jjkfruits.network.DomainStatePayload.Phase;
import com.jjkfruits.sukuna.domain.MalevolentShrineDomain;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The sky over Malevolent Shrine (shaders/core/blood_sky), with red haze and red light on the world below. The dome is
 * drawn right after the solid terrain on whatever is still empty: this also works in dimensions without a sky, and
 * hidden pixels cost nothing. Inside the closed shrine it is a sphere in front of the shell instead.
 */
final class BloodSkyVisual {
    private static final String ID = Sorcerer.SUKUNA.key();

    private static final int RINGS = 12;
    private static final int SEGMENTS = 24;
    /** The shell's blocks reach this far into a closed shrine. */
    private static final float SHELL_DEPTH = 2.4F;
    /** Blocks over which the red fades out at the edge of an open shrine. */
    private static final float EDGE = 40.0F;
    private static final float FADE_TICKS = 30.0F;
    private static final float PULSE_RISE = 2.0F;
    private static final float PULSE_TICKS = 20.0F;
    /** How long the slashes of one beat stay in the sky. */
    private static final float SLASH_TICKS = 9.0F;
    /** Height of the black sun over the floor of an open and of a closed shrine. */
    private static final double SUN_HEIGHT = 110.0;
    private static final double SUN_HEIGHT_CLOSED = 14.0;

    /** Same as HAZE in blood_sky.fsh. */
    private static final Vector3fc FOG = new Vector3f(0.50F, 0.050F, 0.030F);
    private static final Vector3fc PULSE_FOG = new Vector3f(0.95F, 0.09F, 0.05F);
    private static final float FOG_END = 240.0F;
    private static final float FOG_END_CLOSED = 50.0F;
    /** What is left of white light. */
    private static final Vector3fc LIGHT = new Vector3f(1.0F, 0.48F, 0.44F);
    /** The least light anywhere, so that nights and caves glow red as well. */
    private static final Vector3fc GLOW = new Vector3f(0.26F, 0.045F, 0.04F);
    /** For the plain sky under or instead of the dome. */
    private static final int SKY_COLOR = 0xFF3A0408;

    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
        .withLocation(JJKFruits.id("pipeline/blood_sky"))
        .withVertexShader(JJKFruits.id("core/blood_sky"))
        .withFragmentShader(JJKFruits.id("core/blood_sky"))
        .withVertexFormat(DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS)
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
        .build();
    private static final RenderType TYPE = RenderType.create("jjkfruits_blood_sky", RenderSetup.builder(PIPELINE).createRenderSetup());

    private static final ContextKey<Red> RED = new ContextKey<>(JJKFruits.id("blood_sky"));

    /** The shrine the camera is under. {@code strength} and {@code pulse}: 0..1. */
    private record Red(DomainStatePayload domain, float age, float strength, float pulse) {
    }

    private BloodSkyVisual() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener(RegisterRenderPipelinesEvent.class, e -> e.registerPipeline(PIPELINE));
        NeoForge.EVENT_BUS.addListener(ViewportEvent.RenderFog.class, BloodSkyVisual::fog);
        NeoForge.EVENT_BUS.addListener(ExtractLevelRenderStateEvent.class, BloodSkyVisual::extract);
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.AfterOpaqueBlocks.class, BloodSkyVisual::draw);
    }

    private static @Nullable Red find(Vec3 camera, float partial) {
        Red strongest = null;
        for (DomainStatePayload d : DomainVisuals.active()) {
            float inside = d.radius() - (float) camera.distanceTo(d.center());
            if (inside <= 0.0F) {
                continue;
            }
            Red red = d.visual().equals(ID) ? red(d, inside, partial) : null;
            if (d.barrier()) {
                return red; // a barrier shuts out whatever is open around it
            }
            if (red != null && (strongest == null || red.strength > strongest.strength)) {
                strongest = red;
            }
        }
        return strongest;
    }

    private static @Nullable Red red(DomainStatePayload d, float inside, float partial) {
        float age = DomainVisuals.age(d, Minecraft.getInstance().level, partial);
        float strength;
        float pulse = 0.0F;
        if (d.phase() == Phase.OPEN) {
            if (!FxConfig.reducedFlashes()) {
                pulse = Mth.clamp(Math.min(age / PULSE_RISE, (PULSE_TICKS - age) / (PULSE_TICKS - PULSE_RISE)), 0.0F, 1.0F);
            }
            strength = Math.max(pulse, smooth(age / FADE_TICKS));
        } else if (d.phase() == Phase.COLLAPSE) {
            // no brighter than it had become: a shrine released at once must not flash
            strength = (1.0F - smooth(age / Domain.COLLAPSE_TICKS)) * smooth((float) DomainVisuals.openFor(d) / FADE_TICKS);
        } else {
            return null;
        }
        if (!d.barrier()) {
            strength *= smooth(inside / EDGE);
        }
        return strength <= 0.0F ? null : new Red(d, age, strength, pulse);
    }

    private static float smooth(float t) {
        return (float) Mth.smoothstep(Mth.clamp(t, 0.0F, 1.0F));
    }

    /** Only the fog of open air: water, lava, blindness and darkness keep their own. */
    private static void fog(ViewportEvent.RenderFog event) {
        if (!(event.getEnvironment() instanceof AtmosphericFogEnvironment)) {
            return;
        }
        Red red = find(event.getCamera().position(), (float) event.getPartialTick());
        if (red == null) {
            return;
        }
        FogData fog = event.getFogData();
        Vector3f color = new Vector3f(fog.color.x, fog.color.y, fog.color.z).lerp(new Vector3f(FOG).lerp(PULSE_FOG, red.pulse), red.strength);
        fog.color.set(color.x, color.y, color.z, fog.color.w);
        float end = red.domain.barrier() ? FOG_END_CLOSED : FOG_END;
        fog.environmentalEnd = Math.min(fog.environmentalEnd, Mth.lerp(red.strength, fog.environmentalEnd, end));
        fog.environmentalStart = Math.min(fog.environmentalStart, Mth.lerp(red.strength, fog.environmentalStart, 0.0F));
    }

    private static void extract(ExtractLevelRenderStateEvent event) {
        Red red = find(event.getCamera().position(), event.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        if (red == null) {
            return;
        }
        float strength = red.strength;
        LightmapRenderState light = Minecraft.getInstance().gameRenderer.getGameRenderState().lightmapRenderState;
        if (light.needsUpdate) { // otherwise these are last frame's values, already red
            light.skyLightColor = tint(light.skyLightColor, strength);
            light.nightVisionColor = tint(light.nightVisionColor, strength);
            light.ambientColor = tint(light.ambientColor, strength).max(new Vector3f(GLOW).mul(strength));
        }

        LevelRenderState state = event.getRenderState();
        state.cloudColor = ARGB.multiplyAlpha(state.cloudColor, 1.0F - strength);
        SkyRenderState sky = state.skyRenderState;
        sky.skyColor = ARGB.srgbLerp(strength, sky.skyColor, SKY_COLOR);
        sky.sunriseAndSunsetColor = ARGB.multiplyAlpha(sky.sunriseAndSunsetColor, 1.0F - strength);
        sky.rainBrightness *= 1.0F - strength; // the opacity of sun and moon
        sky.starBrightness *= 1.0F - strength;

        CameraRenderState camera = state.cameraRenderState;
        if (!FxConfig.simpleVisuals() && camera.fogType == FogType.NONE && !camera.entityRenderState.doesMobEffectBlockSky) {
            state.setRenderData(RED, red);
        }
    }

    private static Vector3f tint(Vector3fc color, float strength) {
        return new Vector3f(color).lerp(new Vector3f(color).mul(LIGHT), strength);
    }

    private static void draw(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        Red red = event.getLevelRenderState().getRenderData(RED);
        if (red == null) {
            return;
        }
        boolean closed = red.domain.barrier();
        Vec3 shrine = red.domain.center().subtract(event.getLevelRenderState().cameraRenderState.pos);
        double sun = closed ? SUN_HEIGHT_CLOSED : SUN_HEIGHT;
        double height = Math.max(sun + shrine.y, sun * 0.4); // it stays overhead for someone flying above it
        float u = (float) (-shrine.x / height);
        float v = (float) (-shrine.z / height);

        // the slashes follow the domain's own rhythm, which starts when a closed shrine is built
        float clock = closed ? red.age : red.age - Domain.BUILD_TICKS;
        int beat = Mth.floor(clock / MalevolentShrineDomain.BEAT);
        float slash = 1.0F;
        if (red.domain.phase() == Phase.OPEN && clock >= 0.0F && !FxConfig.reducedFlashes()
            && beat % (MalevolentShrineDomain.CYCLE / MalevolentShrineDomain.BEAT) < MalevolentShrineDomain.BEATS) {
            slash = Math.min(1.0F, clock % MalevolentShrineDomain.BEAT / SLASH_TICKS);
        }

        int r = (int) (red.strength * 255.0F);
        int g = (int) (slash * 255.0F);
        int b = (int) (red.pulse * 255.0F);
        int seed = red.domain.id() * 37 + beat & Short.MAX_VALUE;
        Vec3 center = closed ? shrine : Vec3.ZERO;
        float radius = closed ? red.domain.radius() - SHELL_DEPTH : 100.0F;
        BufferBuilder buffer = Tesselator.getInstance().begin(TYPE.mode(), TYPE.format());
        for (int i = 0; i < RINGS; i++) {
            for (int j = 0; j < SEGMENTS; j++) {
                // facing inward: someone pressed against the shell must not look at the sphere from outside
                for (int corner = 0; corner < 4; corner++) {
                    double down = Math.PI * (i + (corner == 1 || corner == 2 ? 1 : 0)) / RINGS;
                    double around = Math.PI * 2 * (j + corner / 2) / SEGMENTS;
                    buffer.addVertex((float) (center.x + Math.sin(down) * Math.cos(around) * radius), (float) (center.y + Math.cos(down) * radius),
                            (float) (center.z + Math.sin(down) * Math.sin(around) * radius))
                        .setColor(r, g, b, closed ? 255 : 0) // a render type has no uniforms of its own
                        .setUv(u, v)
                        .setUv2(seed, 0);
                }
            }
        }
        TYPE.draw(buffer.buildOrThrow());
    }
}
