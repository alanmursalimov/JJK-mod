package com.jjkfruits.client.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.network.DomainStatePayload;
import com.jjkfruits.network.DomainStatePayload.Phase;
import com.jjkfruits.sukuna.domain.MalevolentShrineDomain;
import com.jjkfruits.sukuna.domain.ShrineBuilder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Malevolent Shrine cuts the ground: on every beat thin slashes race over the terrain, up and down its blocks, and leave
 * a trace that glows out before the next beat. They start together with the slashes in the sky ({@link BloodSkyVisual}).
 * Where they run depends only on the domain and the beat, so everybody sees the same ones; each client lays out those
 * near its camera once per beat.
 */
final class ShrineCutsVisual {
    private static final String ID = Sorcerer.SUKUNA.key();

    /** Each square of this size around the shrine gets one cut per beat. */
    private static final int CELL = 14;
    private static final int CELL_CLOSED = 9;
    /** Cuts whose middle is further away from the camera than this are left out. */
    private static final double VIEW = 48.0;
    /** The slashes of one beat start within this many ticks, as in the sky. */
    private static final float START_TICKS = 3.0F;
    private static final float RUN_TICKS = 3.0F;
    /** With the two above it has to fit into a beat. */
    private static final float TRACE_TICKS = 13.0F;
    /** How long the white line in the middle of the red trace lasts. */
    private static final float FLASH_TICKS = 6.0F;

    private static final float LIFT = 0.03F;
    /** Higher edges (cliffs, tree trunks) interrupt a cut. */
    private static final float MAX_EDGE = 3.5F;
    private static final int MAX_DROP = 24;
    private static final float CORE = 0.045F;
    private static final float GLOW = 0.24F;
    private static final int WHITE = 0xFFFFF0EA;
    private static final int RED = 0xFFFF2A1A;
    private static final Heightmap.Types SURFACE = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;

    // like lightning, but it does not hide water and glass behind it and can be seen from both sides
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
        .withLocation(JJKFruits.id("pipeline/shrine_cuts"))
        .withVertexShader(Identifier.withDefaultNamespace("core/rendertype_lightning"))
        .withFragmentShader(Identifier.withDefaultNamespace("core/rendertype_lightning"))
        .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
        .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
        .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
        .withCull(false)
        .build();
    private static final RenderType TYPE = RenderType.create("jjkfruits_shrine_cuts", RenderSetup.builder(PIPELINE).createRenderSetup());

    private static final ContextKey<Shown> SHOWN = new ContextKey<>(JJKFruits.id("shrine_cuts"));

    /**
     * A straight bit of a cut on top of one block or on the side of one. Points are relative to the shrine;
     * {@code from} and {@code to}: 0..1 along the whole cut; {@code sideX, sideZ}: the direction of its width.
     */
    private record Piece(Vec3 a, Vec3 b, float from, float to, float sideX, float sideZ) {
    }

    /** @param start ticks after the beat */
    private record Cut(float start, List<Piece> pieces) {
    }

    private record Beat(int domain, int number, List<Cut> cuts) {
    }

    /** @param shrine relative to the camera; @param age ticks since the beat */
    private record Shown(Beat beat, Vec3 shrine, float age, boolean calm) {
    }

    /** The last beat laid out on the terrain. */
    private static @Nullable Beat laid;

    private ShrineCutsVisual() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener(RegisterRenderPipelinesEvent.class, e -> e.registerPipeline(PIPELINE));
        NeoForge.EVENT_BUS.addListener(ExtractLevelRenderStateEvent.class, ShrineCutsVisual::extract);
        NeoForge.EVENT_BUS.addListener(SubmitCustomGeometryEvent.class, ShrineCutsVisual::submit);
    }

    private static @Nullable DomainStatePayload find(Vec3 camera) {
        DomainStatePayload nearest = null;
        double most = -VIEW; // the ground of an open shrine can be seen from outside
        for (DomainStatePayload d : DomainVisuals.active()) {
            double inside = d.radius() - camera.distanceTo(d.center());
            boolean cuts = d.visual().equals(ID) && d.phase() == Phase.OPEN;
            if (d.barrier()) {
                if (inside > 0.0) {
                    return cuts ? d : null; // a barrier shuts out whatever is open around it
                }
            } else if (cuts && inside > most) {
                nearest = d;
                most = inside;
            }
        }
        return nearest;
    }

    private static void extract(ExtractLevelRenderStateEvent event) {
        Vec3 camera = event.getCamera().position();
        DomainStatePayload d = FxConfig.simpleVisuals() ? null : find(camera);
        if (d == null) {
            laid = null;
            return;
        }
        // the same clock as in BloodSkyVisual: the rhythm starts when a closed shrine is built
        float clock = DomainVisuals.age(d, event.getLevel(), event.getDeltaTracker().getGameTimeDeltaPartialTick(false))
            - (d.barrier() ? 0 : Domain.BUILD_TICKS);
        int beat = Mth.floor(clock / MalevolentShrineDomain.BEAT);
        if (clock < 0.0F || beat % (MalevolentShrineDomain.CYCLE / MalevolentShrineDomain.BEAT) >= MalevolentShrineDomain.BEATS) {
            return;
        }
        if (laid == null || laid.domain != d.id() || laid.number != beat) {
            laid = new Beat(d.id(), beat, layOut(event.getLevel(), d, beat, camera));
        }
        event.getRenderState().setRenderData(SHOWN,
            new Shown(laid, d.center().subtract(camera), clock % MalevolentShrineDomain.BEAT, FxConfig.reducedFlashes()));
    }

    // ---- where the cuts run ---------------------------------------------------------------------------------

    private static List<Cut> layOut(ClientLevel level, DomainStatePayload d, int beat, Vec3 camera) {
        List<Cut> cuts = new ArrayList<>();
        int cell = d.barrier() ? CELL_CLOSED : CELL;
        double camX = camera.x - d.center().x;
        double camZ = camera.z - d.center().z;
        boolean covered = level.getHeight(SURFACE, Mth.floor(camera.x), Mth.floor(camera.z)) > camera.y + 1.0;
        for (int cx = Mth.floor((camX - VIEW) / cell); cx <= Mth.floor((camX + VIEW) / cell); cx++) {
            for (int cz = Mth.floor((camZ - VIEW) / cell); cz <= Mth.floor((camZ + VIEW) / cell); cz++) {
                SplittableRandom r = new SplittableRandom(BlockPos.asLong(cx, beat, cz) ^ d.id() * 0x9E3779B97F4A7C15L);
                double x = (cx + r.nextDouble()) * cell;
                double z = (cz + r.nextDouble()) * cell;
                double angle = r.nextDouble() * Math.PI * 2;
                double length = cell * (0.9 + 0.9 * r.nextDouble());
                float start = (float) r.nextDouble() * START_TICKS;
                if (Mth.lengthSquared(x - camX, z - camZ) > VIEW * VIEW || Mth.lengthSquared(x, z) > Mth.square(d.radius() + length)) {
                    continue;
                }
                double dx = Math.cos(angle);
                double dz = Math.sin(angle);
                List<Piece> pieces = follow(level, d, x - dx * length / 2, z - dz * length / 2, dx, dz, length, camera.y, covered);
                if (!pieces.isEmpty()) {
                    cuts.add(new Cut(start, pieces));
                }
            }
        }
        return cuts;
    }

    /** Walks along the line from block column to block column and lays the cut over their tops and sides. */
    private static List<Piece> follow(ClientLevel level, DomainStatePayload d, double x0, double z0, double dx, double dz, double length,
        double cameraY, boolean covered) {
        List<Piece> pieces = new ArrayList<>();
        Vec3 c = d.center();
        int bx = Mth.floor(c.x + x0);
        int bz = Mth.floor(c.z + z0);
        double at = 0.0;
        float before = Float.NaN;
        boolean alongX = false; // which way the last step went
        while (at < length) {
            double toX = dx == 0.0 ? length : ((dx > 0 ? bx + 1 : bx) - c.x - x0) / dx;
            double toZ = dz == 0.0 ? length : ((dz > 0 ? bz + 1 : bz) - c.z - z0) / dz;
            double end = Math.min(length, Math.max(at, Math.min(toX, toZ)));
            double mid = (at + end) / 2;
            float ground = ground(level, d, bx, bz, x0 + dx * mid, z0 + dz * mid, cameraY, covered);
            float from = (float) (at / length);
            double x = x0 + dx * at;
            double z = z0 + dz * at;
            float edge = Math.abs(ground - before);
            if (edge > 0.01F && edge <= MAX_EDGE) { // false for NaN
                double out = LIFT * (ground > before ? -1 : 1); // in front of the lower side
                double wx = alongX ? x + Math.signum(dx) * out : x;
                double wz = alongX ? z : z + Math.signum(dz) * out;
                pieces.add(new Piece(new Vec3(wx, before, wz), new Vec3(wx, ground, wz), from, from, alongX ? 0 : 1, alongX ? 1 : 0));
            }
            if (!Float.isNaN(ground)) {
                pieces.add(new Piece(new Vec3(x, ground, z), new Vec3(x0 + dx * end, ground, z0 + dz * end), from, (float) (end / length),
                    (float) -dz, (float) dx));
            }
            before = ground;
            at = end;
            alongX = toX < toZ;
            if (alongX) {
                bx += dx > 0 ? 1 : -1;
            } else {
                bz += dz > 0 ? 1 : -1;
            }
        }
        return pieces;
    }

    /** Height of the ground over the shrine's floor, or NaN where nothing is cut. */
    private static float ground(ClientLevel level, DomainStatePayload d, int x, int z, double dx, double dz, double cameraY, boolean covered) {
        if (ShrineBuilder.onPlatform(dx, dz)) {
            return Float.NaN; // the safe zone
        }
        int floor = Mth.floor(d.center().y);
        int y;
        if (d.barrier() || Math.max(Math.abs(dx), Math.abs(dz)) <= MalevolentShrineDomain.OPEN_FOOTPRINT + 0.5) {
            y = floor + 2; // under the roof of the shrine
        } else {
            y = level.getHeight(SURFACE, x, z);
            if (covered) { // in a cave, in the Nether, in a house: the ground around the viewer instead of the surface above
                y = Math.min(y, Mth.floor(cameraY) + 3);
            }
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        BlockState on = level.getBlockState(p);
        if (SURFACE.isOpaque().test(on)) {
            return Float.NaN; // inside rock
        }
        BlockState under = level.getBlockState(p.move(Direction.DOWN));
        for (int i = 0; !SURFACE.isOpaque().test(under); i++) {
            if (i == MAX_DROP) {
                return Float.NaN;
            }
            on = under;
            under = level.getBlockState(p.move(Direction.DOWN));
        }
        VoxelShape shape = under.getShape(level, p);
        double top = p.getY() + (shape.isEmpty() ? 1.0 : shape.max(Direction.Axis.Y)); // empty: water
        if (on.is(Blocks.SNOW)) {
            top = p.getY() + 1 + on.getShape(level, p.above()).max(Direction.Axis.Y);
        }
        double height = top - d.center().y;
        double reach = d.barrier() ? d.radius() - 1.5 : d.radius();
        return dx * dx + height * height + dz * dz < reach * reach ? (float) height + LIFT : Float.NaN;
    }

    // ---- drawing --------------------------------------------------------------------------------------------

    private static void submit(SubmitCustomGeometryEvent event) {
        Shown s = event.getLevelRenderState().getRenderData(SHOWN);
        if (s != null && !s.beat.cuts.isEmpty()) {
            event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), TYPE, (pose, buffer) -> {
                for (Cut cut : s.beat.cuts) {
                    for (Piece piece : cut.pieces) {
                        draw(s, s.age - cut.start, piece, pose, buffer);
                    }
                }
            });
        }
    }

    private static void draw(Shown s, float age, Piece p, PoseStack.Pose pose, VertexConsumer buffer) {
        float head = s.calm ? 1.0F : age / RUN_TICKS;
        if (age <= 0.0F || p.from > head) {
            return;
        }
        float to = Math.min(p.to, head);
        Vec3 a = p.a.add(s.shrine);
        Vec3 b = (to < p.to ? p.a.lerp(p.b, (to - p.from) / (p.to - p.from)) : p.b).add(s.shrine);
        ribbon(s, age, p, a, b, to, GLOW, RED, 0.55F, TRACE_TICKS, pose, buffer);
        if (!s.calm) {
            ribbon(s, age, p, a, b, to, CORE, WHITE, 1.0F, FLASH_TICKS, pose, buffer);
        }
    }

    /** Two quads that are bright along the middle and fade out to both sides. */
    private static void ribbon(Shown s, float age, Piece p, Vec3 a, Vec3 b, float to, float width, int color, float alpha,
        float ticks, PoseStack.Pose pose, VertexConsumer buffer) {
        int colorA = ARGB.color(alpha * light(s, age, p.from, ticks), color);
        int colorB = ARGB.color(alpha * light(s, age, to, ticks), color);
        if ((colorA | colorB) >>> 24 == 0) {
            return; // burnt out
        }
        double widthA = width * width(p.from) * Math.max(1.0, a.length() / 30.0); // still a line from far away
        double widthB = width * width(to) * Math.max(1.0, b.length() / 30.0);
        for (int side = -1; side <= 1; side += 2) {
            vertex(pose, buffer, a, p, 0.0, colorA);
            vertex(pose, buffer, b, p, 0.0, colorB);
            vertex(pose, buffer, b, p, widthB * side, colorB & 0xFFFFFF);
            vertex(pose, buffer, a, p, widthA * side, colorA & 0xFFFFFF);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Piece p, double out, int color) {
        buffer.addVertex(pose, (float) (at.x + p.sideX * out), (float) at.y, (float) (at.z + p.sideZ * out)).setColor(color);
    }

    /** Pointed at both ends. */
    private static float width(float along) {
        return 1.0F - Mth.square(2.0F * along - 1.0F);
    }

    /** How bright this point of a cut still is. Calm: the whole line swells and fades instead of racing. */
    private static float light(Shown s, float age, float along, float ticks) {
        if (s.calm) {
            float t = Math.min(1.0F, age / (RUN_TICKS + TRACE_TICKS));
            return 0.4F * Mth.sin(t * Mth.PI);
        }
        return Mth.square(Math.max(0.0F, 1.0F - (age - along * RUN_TICKS) / ticks));
    }
}
