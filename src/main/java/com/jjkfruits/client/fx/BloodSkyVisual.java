package com.jjkfruits.client.fx;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.boss.Duelist;
import com.jjkfruits.boss.Nui;
import com.jjkfruits.boss.Role;
import com.jjkfruits.boss.TalkingBoss;
import com.jjkfruits.boss.client.RedWeb;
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
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Skies that replace the real one, with their own haze and light on the world below: Malevolent Shrine
 * (shaders/core/blood_sky), the domains of the two story bosses (furnace_sky, sewn_sky) and those of the archive's
 * strongest enemies (tale_sky, one KIND each). The dome is drawn right
 * after the solid terrain on whatever is still empty: this also works in dimensions without a sky, and hidden pixels
 * cost nothing. Inside the closed shrine it is a sphere in front of the shell instead.
 *
 * <p>Several skies lie on top of each other: the boss whose domain opened last covers the other one, the shrine covers
 * both. When the one on top fades, whatever is below shows again.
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
    private static final float FOG_END_CLOSED = 50.0F;

    /** A boss's domain reaches this far; not farther than bosses are sent to players with a short view distance. */
    private static final float BOSS_RADIUS = 80.0F;
    private static final float BOSS_EDGE = 30.0F;
    /** Ticks after its death at which a boss's domain begins to fade, and how long that takes. */
    private static final float DEATH_START = 20.0F;
    private static final float DEATH_FADE = 60.0F;

    private static final Look BLOOD = Look.of("blood_sky", new Vector3f(0.50F, 0.050F, 0.030F), new Vector3f(0.95F, 0.09F, 0.05F), 240.0F,
        new Vector3f(1.0F, 0.48F, 0.44F), new Vector3f(1.0F), new Vector3f(0.26F, 0.045F, 0.04F), 0xFF3A0408, null);
    private static final Look FURNACE = Look.of("furnace_sky", new Vector3f(0.46F, 0.150F, 0.045F), new Vector3f(0.80F, 0.28F, 0.08F), 200.0F,
        new Vector3f(1.0F, 0.62F, 0.40F), new Vector3f(1.0F, 0.80F, 0.60F), new Vector3f(0.25F, 0.10F, 0.04F), 0xFF2A0F06, ParticleTypes.ASH);
    /** Nui waits under the street, where only haze and lamps can change: so both are stronger than in the others. */
    private static final Look SEWN = Look.of("sewn_sky", new Vector3f(0.56F, 0.45F, 0.50F), new Vector3f(0.56F, 0.45F, 0.50F), 110.0F,
        new Vector3f(0.98F, 0.84F, 0.90F), new Vector3f(0.96F, 0.68F, 0.76F), new Vector3f(0.20F, 0.15F, 0.18F), 0xFF8F7380, ParticleTypes.WHITE_ASH);

    /** Phase two of these; for everybody else in the archive the sky stays as it is. */
    private static final Map<Role, Look> TALES = Map.of(
        Role.TALLOW, tale(0, 0.44F, 0.24F, 0.09F, 0xFF2A1408, ParticleTypes.ASH),
        Role.MOTH_MOTHER, tale(1, 0.23F, 0.17F, 0.29F, 0xFF1C1730, ParticleTypes.WHITE_ASH),
        Role.GLASS, tale(2, 0.42F, 0.50F, 0.58F, 0xFF41586C, null),
        Role.RAILMAN, tale(3, 0.09F, 0.12F, 0.26F, 0xFF0A0F24, null),
        Role.RIME, tale(4, 0.58F, 0.72F, 0.82F, 0xFF8FB8D0, ParticleTypes.SNOWFLAKE),
        Role.PAPER_EATER, tale(5, 0.36F, 0.29F, 0.20F, 0xFF1A130E, ParticleTypes.WHITE_ASH),
        Role.HOLLOW_KING, tale(6, 0.17F, 0.07F, 0.25F, 0xFF10061C, ParticleTypes.ASH));

    private static final ContextKey<List<Sky>> SKIES = new ContextKey<>(JJKFruits.id("blood_sky"));

    /** Domains of bosses in this level, the one that opened first in front. */
    private static final List<BossDomain> BOSSES = new ArrayList<>();
    private static @Nullable ClientLevel level;

    /**
     * @param fog same as HAZE in the shader
     * @param light what is left of white daylight, {@code lamps}: of the light of lamps
     * @param glow the least light anywhere, so that nights and caves glow as well
     * @param skyColor for the plain sky under or instead of the dome
     * @param dust drifts through the air
     */
    private record Look(RenderPipeline pipeline, RenderType type, Vector3fc fog, Vector3fc pulseFog, float fogEnd, Vector3fc light, Vector3fc lamps,
            Vector3fc glow, int skyColor, @Nullable ParticleOptions dust) {
        static Look of(String shader, Vector3fc fog, Vector3fc pulseFog, float fogEnd, Vector3fc light, Vector3fc lamps, Vector3fc glow, int skyColor,
                @Nullable ParticleOptions dust) {
            return of(shader, 0, fog, pulseFog, fogEnd, light, lamps, glow, skyColor, dust);
        }

        /** @param kind the KIND of a shader that knows several skies */
        static Look of(String shader, int kind, Vector3fc fog, Vector3fc pulseFog, float fogEnd, Vector3fc light, Vector3fc lamps, Vector3fc glow, int skyColor,
                @Nullable ParticleOptions dust) {
            String name = kind == 0 ? shader : shader + "_" + kind;
            RenderPipeline pipeline = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                .withLocation(JJKFruits.id("pipeline/" + name))
                .withVertexShader(JJKFruits.id("core/blood_sky"))
                .withFragmentShader(JJKFruits.id("core/" + shader))
                .withShaderDefine("KIND", kind)
                .withVertexFormat(DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
                .build();
            RenderType type = RenderType.create("jjkfruits_" + name, RenderSetup.builder(pipeline).createRenderSetup());
            return new Look(pipeline, type, fog, pulseFog, fogEnd, light, lamps, glow, skyColor, dust);
        }
    }

    /** Haze and light follow from one colour; r, g, b are HAZE in the shader. */
    private static Look tale(int kind, float r, float g, float b, int skyColor, @Nullable ParticleOptions dust) {
        Vector3f fog = new Vector3f(r, g, b);
        float most = Math.max(r, Math.max(g, b));
        Vector3f tint = new Vector3f(fog).div(most).lerp(new Vector3f(1.0F), 0.45F);
        return Look.of("tale_sky", kind, fog, new Vector3f(fog).mul(1.4F), 200.0F, new Vector3f(tint).mul(0.95F), new Vector3f(tint).lerp(new Vector3f(1.0F), 0.4F),
            new Vector3f(fog).mul(0.22F / most), skyColor, dust);
    }

    /**
     * One sky over the camera. {@code strength} and {@code pulse}: 0..1. {@code shell}: radius of the sphere, 0 = the
     * whole sky. {@code slash}: age of the shrine's slashes, 1 = none.
     */
    private record Sky(Look look, Vec3 center, float shell, float strength, float pulse, float slash, int seed, @Nullable RedWeb web, float time) {
    }

    /** What this client remembers of a boss in its second phase, so that its sky neither jumps with it nor vanishes with it. */
    private static final class BossDomain {
        final TalkingBoss boss;
        final Vec3 center;
        /** It opens in front of our eyes, or fades in now for someone who comes later. */
        final long since;
        long goneAt = -1;
        @Nullable RedWeb web;

        BossDomain(TalkingBoss boss, long now) {
            this.boss = boss;
            this.center = boss.position();
            this.since = Math.max(boss.domainSince(), now);
        }
    }

    private BloodSkyVisual() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener(RegisterRenderPipelinesEvent.class, e -> {
            List.of(BLOOD, FURNACE, SEWN).forEach(look -> e.registerPipeline(look.pipeline));
            TALES.values().forEach(look -> e.registerPipeline(look.pipeline));
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(ViewportEvent.RenderFog.class, BloodSkyVisual::fog);
        NeoForge.EVENT_BUS.addListener(ExtractLevelRenderStateEvent.class, BloodSkyVisual::extract);
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.AfterOpaqueBlocks.class, BloodSkyVisual::draw);
        NeoForge.EVENT_BUS.addListener(SubmitCustomGeometryEvent.class, BloodSkyVisual::drawWebs);
    }

    /** Keeps {@link #BOSSES}, and lets ash or lint drift around the camera. */
    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (level != mc.level) {
            level = mc.level;
            BOSSES.clear();
        }
        if (level == null || mc.isPaused()) {
            return;
        }
        long now = level.getGameTime();
        for (Entity e : level.entitiesForRendering()) {
            if (e instanceof TalkingBoss boss && boss.isPhase2() && look(boss) != null && BOSSES.stream().noneMatch(d -> d.boss == boss)) {
                BOSSES.add(new BossDomain(boss, now));
                BOSSES.sort(Comparator.comparingLong(d -> d.boss.domainSince()));
            }
        }
        for (BossDomain d : BOSSES) {
            if (d.goneAt < 0 && d.boss.isRemoved()) {
                d.goneAt = now;
            }
        }
        BOSSES.removeIf(d -> d.goneAt >= 0 && now - d.goneAt > FADE_TICKS);

        Vec3 camera = mc.gameRenderer.getMainCamera().position();
        List<Sky> skies = skies(camera, 0.0F);
        Sky top = skies.isEmpty() ? null : skies.getLast();
        if (top != null && top.look.dust != null) {
            RandomSource r = level.getRandom();
            for (int i = 0; i < 6 * top.strength; i++) {
                level.addParticle(top.look.dust, camera.x + (r.nextDouble() - 0.5) * 24, camera.y + (r.nextDouble() - 0.3) * 10,
                    camera.z + (r.nextDouble() - 0.5) * 24, 0, 0, 0);
            }
        }
    }

    /** All skies over the camera, the one on top last. */
    private static List<Sky> skies(Vec3 camera, float partial) {
        Sky shrine = null;
        for (DomainStatePayload d : DomainVisuals.active()) {
            float inside = d.radius() - (float) camera.distanceTo(d.center());
            if (inside <= 0.0F) {
                continue;
            }
            Sky sky = d.visual().equals(ID) ? shrine(d, inside, partial) : null;
            if (d.barrier()) {
                return sky == null ? List.of() : List.of(sky); // a barrier shuts out whatever is open around it
            }
            if (sky != null && (shrine == null || sky.strength > shrine.strength)) {
                shrine = sky;
            }
        }
        List<Sky> skies = new ArrayList<>();
        for (BossDomain d : BOSSES) {
            Sky sky = d.boss.level() == Minecraft.getInstance().level ? boss(d, camera, partial) : null;
            if (sky != null) {
                skies.add(sky);
            }
        }
        if (shrine != null) {
            skies.add(shrine);
        }
        return skies;
    }

    private static @Nullable Sky shrine(DomainStatePayload d, float inside, float partial) {
        float age = DomainVisuals.age(d, Minecraft.getInstance().level, partial);
        float strength;
        float pulse = 0.0F;
        if (d.phase() == Phase.OPEN) {
            pulse = pulse(age);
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
        if (strength <= 0.0F) {
            return null;
        }
        // the slashes follow the domain's own rhythm, which starts when a closed shrine is built
        float clock = d.barrier() ? age : age - Domain.BUILD_TICKS;
        int beat = Mth.floor(clock / MalevolentShrineDomain.BEAT);
        float slash = 1.0F;
        if (d.phase() == Phase.OPEN && clock >= 0.0F && !FxConfig.reducedFlashes()
            && beat % (MalevolentShrineDomain.CYCLE / MalevolentShrineDomain.BEAT) < MalevolentShrineDomain.BEATS) {
            slash = Math.min(1.0F, clock % MalevolentShrineDomain.BEAT / SLASH_TICKS);
        }
        return new Sky(BLOOD, d.center(), d.barrier() ? d.radius() - SHELL_DEPTH : 0.0F, strength, pulse, slash, d.id() * 37 + beat & Short.MAX_VALUE, null, age);
    }

    private static @Nullable Look look(TalkingBoss boss) {
        return boss instanceof Duelist duelist ? TALES.get(duelist.role()) : boss instanceof Nui ? SEWN : FURNACE;
    }

    private static @Nullable Sky boss(BossDomain d, Vec3 camera, float partial) {
        TalkingBoss boss = d.boss;
        long now = boss.level().getGameTime();
        float age = now - d.since + partial;
        float inside = BOSS_RADIUS - (float) camera.distanceTo(d.center);
        Look look = look(boss);
        if (age <= 0.0F || inside <= 0.0F || look == null) {
            return null;
        }
        boolean nui = boss instanceof Nui;
        // his furnace flares up, her patches are sewn on one by one
        float opening = nui || d.since != boss.domainSince() ? 0.0F : pulse(age);
        float strength = Math.max(opening, smooth(age / FADE_TICKS)) * smooth(inside / BOSS_EDGE);
        if (boss.deathTime > 0) {
            strength *= 1.0F - smooth((boss.deathTime + partial - DEATH_START) / DEATH_FADE);
        }
        if (d.goneAt >= 0) {
            strength *= 1.0F - smooth((now - d.goneAt + partial) / FADE_TICKS);
        }
        if (strength <= 0.0F) {
            return null;
        }
        if (nui && d.web == null) {
            d.web = new RedWeb(boss.level(), d.center, boss.getUUID().getLeastSignificantBits());
        }
        float pulse = FxConfig.reducedFlashes() ? 0.0F : Math.max(opening, boss.domainPulse(partial));
        return new Sky(look, d.center, 0.0F, strength, pulse, 1.0F, boss.getId() * 37 & Short.MAX_VALUE, d.web, age);
    }

    /** The flash of an opening domain. */
    private static float pulse(float age) {
        return FxConfig.reducedFlashes() ? 0.0F : Mth.clamp(Math.min(age / PULSE_RISE, (PULSE_TICKS - age) / (PULSE_TICKS - PULSE_RISE)), 0.0F, 1.0F);
    }

    private static float smooth(float t) {
        return (float) Mth.smoothstep(Mth.clamp(t, 0.0F, 1.0F));
    }

    /** Only the fog of open air: water, lava, blindness and darkness keep their own. */
    private static void fog(ViewportEvent.RenderFog event) {
        if (!(event.getEnvironment() instanceof AtmosphericFogEnvironment)) {
            return;
        }
        FogData fog = event.getFogData();
        Vector3f color = new Vector3f(fog.color.x, fog.color.y, fog.color.z);
        float start = fog.environmentalStart;
        float end = fog.environmentalEnd;
        for (Sky sky : skies(event.getCamera().position(), (float) event.getPartialTick())) {
            color.lerp(new Vector3f(sky.look.fog).lerp(sky.look.pulseFog, sky.pulse), sky.strength);
            end = Mth.lerp(sky.strength, end, sky.shell > 0.0F ? FOG_END_CLOSED : sky.look.fogEnd);
            start = Mth.lerp(sky.strength, start, 0.0F);
        }
        fog.color.set(color.x, color.y, color.z, fog.color.w);
        fog.environmentalEnd = Math.min(fog.environmentalEnd, end);
        fog.environmentalStart = Math.min(fog.environmentalStart, start);
    }

    private static void extract(ExtractLevelRenderStateEvent event) {
        List<Sky> skies = skies(event.getCamera().position(), event.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        if (skies.isEmpty()) {
            return;
        }
        LevelRenderState state = event.getRenderState();
        SkyRenderState sky = state.skyRenderState;
        Vector3f daylight = new Vector3f(1.0F);
        Vector3f lamps = new Vector3f(1.0F);
        Vector3f glow = new Vector3f();
        float open = 1.0F; // how much of the real sky is left
        for (Sky s : skies) {
            daylight.lerp(s.look.light, s.strength);
            lamps.lerp(s.look.lamps, s.strength);
            glow.lerp(s.look.glow, s.strength);
            sky.skyColor = ARGB.srgbLerp(s.strength, sky.skyColor, s.look.skyColor);
            open *= 1.0F - s.strength;
        }
        LightmapRenderState light = Minecraft.getInstance().gameRenderer.getGameRenderState().lightmapRenderState;
        if (light.needsUpdate) { // otherwise these are last frame's values, already coloured
            light.skyLightColor = new Vector3f(light.skyLightColor).mul(daylight);
            light.blockLightTint = new Vector3f(light.blockLightTint).mul(lamps);
            light.nightVisionColor = new Vector3f(light.nightVisionColor).mul(daylight);
            light.ambientColor = new Vector3f(light.ambientColor).mul(daylight).max(glow);
        }
        state.cloudColor = ARGB.multiplyAlpha(state.cloudColor, open);
        sky.sunriseAndSunsetColor = ARGB.multiplyAlpha(sky.sunriseAndSunsetColor, open);
        sky.rainBrightness *= open; // the opacity of sun and moon
        sky.starBrightness *= open;
        state.setRenderData(SKIES, skies);
    }

    private static void draw(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        List<Sky> skies = event.getLevelRenderState().getRenderData(SKIES);
        CameraRenderState camera = event.getLevelRenderState().cameraRenderState;
        if (skies == null || FxConfig.simpleVisuals() || camera.fogType != FogType.NONE || camera.entityRenderState.doesMobEffectBlockSky) {
            return;
        }
        int first = skies.size() - 1;
        while (first > 0 && skies.get(first).strength < 1.0F) {
            first--;
        }
        for (Sky sky : skies.subList(first, skies.size())) { // whatever lies below a complete sky cannot be seen
            dome(sky, camera.pos);
        }
    }

    private static void dome(Sky sky, Vec3 camera) {
        boolean closed = sky.shell > 0.0F;
        Vec3 middle = sky.center.subtract(camera);
        double sun = closed ? SUN_HEIGHT_CLOSED : SUN_HEIGHT;
        double height = Math.max(sun + middle.y, sun * 0.4); // it stays overhead for someone flying above it
        float u = (float) (-middle.x / height);
        float v = (float) (-middle.z / height);

        int r = (int) (sky.strength * 255.0F);
        int g = (int) (sky.slash * 255.0F);
        int b = (int) (sky.pulse * 255.0F);
        Vec3 center = closed ? middle : Vec3.ZERO;
        float radius = closed ? sky.shell : 100.0F;
        RenderType type = sky.look.type;
        BufferBuilder buffer = Tesselator.getInstance().begin(type.mode(), type.format());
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
                        .setUv2(sky.seed, 0);
                }
            }
        }
        type.draw(buffer.buildOrThrow());
    }

    private static void drawWebs(SubmitCustomGeometryEvent event) {
        List<Sky> skies = event.getLevelRenderState().getRenderData(SKIES);
        if (skies == null) {
            return;
        }
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        for (Sky sky : skies) {
            if (sky.web != null) {
                event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), RenderTypes.debugQuads(),
                    (pose, buffer) -> sky.web.draw(pose, buffer, camera, sky.strength, sky.pulse, sky.time));
            }
        }
    }
}
