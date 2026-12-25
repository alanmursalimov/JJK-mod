package com.jjkfruits.client.fx;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.SplittableRandom;

import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.network.VfxPayload;
import com.jjkfruits.network.VfxPayload.Kind;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Draws the effects of {@link com.jjkfruits.util.Vfx}. Things with a body (arrow, insect, ...) are in {@link VfxBodies}, and
 * other classes can add what hangs on a player, see {@link Source}. This class lays out ribbons, discs and ground tiles; what they
 * look like is painted by one shader (shaders/core/vfx), so everything alive is a single draw call. Simple visuals: the
 * same shapes as plain coloured triangles without the shader.
 */
public final class VfxRenderer {
    private static final int MAX_ALIVE = 128;
    private static final int MAX_TICKS = 400;
    /** How often lightning takes a new path. */
    private static final int BOLT_TICKS = 2;
    /** The halo of an orb reaches this many times its radius (also in the shader). */
    private static final float HALO = 2.6F;
    private static final int ROUND = 48;
    private static final int ARC_STEPS = 28;
    private static final double ARC_HALF_ANGLE = Math.toRadians(78.0);
    /** Warnings lie on the top of every block; above this many tiles they get coarser. */
    private static final int MAX_TILES = 1200;
    private static final Vec3[] CORNERS = corners();

    /** What the shader paints. The order is the same as in vfx.fsh. */
    enum Look {
        ARC, CUT, BEAM, BOLT, ORB, TAIL, BURST, WAVE, SPRAY, MARK, LANE, FENCE, RIM, FLARE, FLAME, SOLID
    }

    // premultiplied: the shader decides how much an effect glows and how much it covers
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
        .withLocation(JJKFruits.id("pipeline/vfx"))
        .withVertexShader(JJKFruits.id("core/vfx"))
        .withFragmentShader(JJKFruits.id("core/vfx"))
        .withVertexFormat(DefaultVertexFormat.ENTITY, VertexFormat.Mode.QUADS)
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
        .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
        .withCull(false)
        .build();
    private static final RenderPipeline PLAIN_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
        .withLocation(JJKFruits.id("pipeline/vfx_plain"))
        .withVertexShader(Identifier.withDefaultNamespace("core/position_color"))
        .withFragmentShader(Identifier.withDefaultNamespace("core/position_color"))
        .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
        .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
        .withCull(false)
        .build();
    private static final RenderType TYPE = RenderType.create("jjkfruits_vfx", RenderSetup.builder(PIPELINE).bufferSize(1 << 17).createRenderSetup());
    private static final RenderType PLAIN_TYPE = RenderType.create("jjkfruits_vfx_plain", RenderSetup.builder(PLAIN_PIPELINE).bufferSize(1 << 16).createRenderSetup());

    private static final ContextKey<Frame> FRAME = new ContextKey<>(JJKFruits.id("vfx"));

    /** One square of a warning on top of the ground. */
    record Tile(int x, int z, int width, double y) {
    }

    /** An effect that is being drawn. */
    static final class Live {
        final VfxPayload p;
        final int seed;
        /** When it arrived, in ticks of {@link #clock}. */
        final long born;
        /** Orbs that go on from an earlier one: when that one began, how big it was and how far away from here. */
        long since;
        float sizeBefore;
        Vec3 wayBefore;
        Vec3 lag = Vec3.ZERO;
        /** Steel only: how bright the place is. */
        float light = 1.0F;
        /** Warnings only: where the ground is. */
        List<Tile> tiles = List.of();
        List<Vec3[]> fences = List.of();

        Live(VfxPayload p, int seed, long born) {
            this.p = p;
            this.seed = seed;
            this.born = born;
            this.since = born;
            this.sizeBefore = p.size();
            this.wayBefore = p.to();
        }

        /** Where it flies, without a jump when it was steered. */
        Vec3 way(float age) {
            return this.wayBefore.lerp(this.p.to(), Math.min(1.0F, age));
        }

        Vec3 orbAt(double age) {
            return this.p.at().add(this.p.to().scale(age)).add(this.lag.scale(Math.max(0.0, 1.0 - age / 3.0)));
        }

        float orbSize(float age) {
            return Mth.lerp(Math.min(1.0F, age), this.sizeBefore, this.p.size());
        }
    }

    record Shown(Live live, float age, float sinceAge) {
    }

    /** Everything to draw in one frame. */
    record Frame(List<Shown> shown, Vec3 camera, Vec3 left, Vec3 up, boolean calm, boolean plain) {
    }

    /** Adds effects that exist only for one frame, for example light at a player's hand that has to move with the hand. */
    interface Source {
        void add(List<Shown> shown, Camera camera, float partial);
    }

    private static final List<Source> SOURCES = new ArrayList<>();
    private static final List<Live> ALIVE = new ArrayList<>();
    private static @Nullable ClientLevel level;
    private static long clock;
    private static int counter;

    private VfxRenderer() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener(RegisterRenderPipelinesEvent.class, e -> {
            e.registerPipeline(PIPELINE);
            e.registerPipeline(PLAIN_PIPELINE);
        });
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, e -> e.register(VfxPayload.TYPE, (p, ctx) -> receive(p)));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(ExtractLevelRenderStateEvent.class, VfxRenderer::extract);
        NeoForge.EVENT_BUS.addListener(SubmitCustomGeometryEvent.class, VfxRenderer::submit);
    }

    static void addSource(Source source) {
        SOURCES.add(source);
    }

    /**
     * One effect for one frame, see {@link Source}.
     *
     * @param age   ticks into its life; for lightning also when it changes its path
     * @param since ticks since it appeared
     */
    static Shown still(Kind kind, Vec3 at, Vec3 to, float size, int color, int seed, float age, int ticks, float since) {
        return new Shown(new Live(new VfxPayload(kind, at, to, size, color, ticks), seed, 0), age, since);
    }

    // ---- what is alive --------------------------------------------------------------------------------------

    private static void tick() {
        dropOldLevel();
        if (level != null && !Minecraft.getInstance().isPaused()) {
            clock++;
            ALIVE.removeIf(l -> clock - l.born >= l.p.ticks());
        }
    }

    private static void dropOldLevel() {
        ClientLevel now = Minecraft.getInstance().level;
        if (level != now) {
            level = now;
            ALIVE.clear();
        }
    }

    /** From the server, or from a client class that adds an effect of its own. */
    static void receive(VfxPayload p) {
        dropOldLevel();
        if (level == null || p.ticks() <= 0) {
            return;
        }
        if (p.ticks() > MAX_TICKS) {
            p = new VfxPayload(p.kind(), p.at(), p.to(), p.size(), p.color(), MAX_TICKS);
        }
        Live live = create(level, p, clock);
        if (p.kind().flies()) {
            goOn(live);
        }
        if (ALIVE.size() >= MAX_ALIVE) {
            dropOldest();
        }
        ALIVE.add(live);
    }

    /** @param in where to look for the ground; null: flat */
    static Live create(@Nullable ClientLevel in, VfxPayload p, long now) {
        Live live = new Live(p, counter++ * 7919 % 32749, now);
        if (p.kind() == Kind.MARK) {
            layMark(in, live);
        } else if (p.kind() == Kind.LANE) {
            layLane(in, live);
        } else if (p.kind() == Kind.SHUTTER && in != null) {
            live.light = 0.3F + 0.7F * in.getMaxLocalRawBrightness(BlockPos.containing(p.at())) / 15.0F;
        }
        return live;
    }

    /** A flying thing sent again near the one that is already there takes its place without a jump or a new beginning. */
    private static void goOn(Live live) {
        VfxPayload p = live.p;
        for (Iterator<Live> it = ALIVE.iterator(); it.hasNext();) {
            Live old = it.next();
            if (old.p.kind() != p.kind() || old.p.color() != p.color()
                || old.born == clock && !old.p.to().closerThan(p.to(), 0.3 + 0.2 * p.to().length())) { // a volley from one hand
                continue;
            }
            Vec3 at = old.orbAt(clock - old.born);
            if (at.closerThan(p.at(), p.size() + 0.5)) {
                live.since = old.since;
                live.sizeBefore = old.p.size();
                live.wayBefore = old.p.to();
                live.lag = at.subtract(p.at());
                it.remove();
                return;
            }
        }
    }

    /** Warnings are the last thing to go. */
    private static void dropOldest() {
        for (int i = 0; i < ALIVE.size(); i++) {
            if (!ALIVE.get(i).p.kind().isWarning()) {
                ALIVE.remove(i);
                return;
            }
        }
        ALIVE.removeFirst();
    }

    private static void extract(ExtractLevelRenderStateEvent event) {
        if (event.getLevel() != level) {
            return;
        }
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        List<Shown> shown = new ArrayList<>(ALIVE.size());
        for (Live l : ALIVE) {
            float age = clock - l.born + partial;
            if (age < l.p.ticks() && event.getFrustum().isVisible(box(l, age))) {
                shown.add(new Shown(l, age, clock - l.since + partial));
            }
        }
        for (Source source : SOURCES) {
            source.add(shown, event.getCamera(), partial);
        }
        if (!shown.isEmpty()) {
            // warnings lie under everything else
            shown.sort((a, b) -> Boolean.compare(b.live.p.kind().isWarning(), a.live.p.kind().isWarning()));
            event.getRenderState().setRenderData(FRAME, new Frame(shown, event.getCamera().position(), vec(event.getCamera().leftVector()),
                vec(event.getCamera().upVector()), FxConfig.reducedFlashes(), FxConfig.simpleVisuals()));
        }
    }

    private static AABB box(Live l, float age) {
        VfxPayload p = l.p;
        return switch (p.kind()) {
            case CUT, BEAM, BOLT, LANE -> new AABB(p.at(), p.at().add(p.to())).inflate(2.5 * p.size() + 1.5);
            case ORB -> new AABB(l.orbAt(age), l.orbAt(age - 4.0F)).inflate(HALO * p.size() + 0.5);
            case ARROW, INSECT, DISK -> new AABB(l.orbAt(age), l.orbAt(age - 4.0F)).inflate(2.0 * p.size() + 1.0);
            case SHUTTER -> new AABB(p.at(), p.at()).inflate(4.5 * p.size());
            default -> new AABB(p.at(), p.at()).inflate(1.1 * p.size() + 1.0);
        };
    }

    // ---- the ground under a warning -------------------------------------------------------------------------

    private static void layMark(@Nullable ClientLevel in, Live live) {
        Vec3 c = live.p.at();
        double r = live.p.size();
        int step = step(Math.PI * r * r);
        List<Tile> tiles = new ArrayList<>();
        for (int x = Mth.floor(c.x - r); x <= c.x + r; x += step) {
            for (int z = Mth.floor(c.z - r); z <= c.z + r; z += step) {
                double dx = Mth.clamp(c.x, x, x + step) - c.x;
                double dz = Mth.clamp(c.z, z, z + step) - c.z;
                if (dx * dx + dz * dz < r * r) {
                    addTile(in, tiles, x, z, step, c.y);
                }
            }
        }
        Vec3[] around = new Vec3[ROUND + 1];
        for (int i = 0; i <= ROUND; i++) {
            double a = Math.PI * 2 * i / ROUND;
            around[i] = onGround(in, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r);
        }
        live.tiles = tiles;
        live.fences = List.<Vec3[]>of(around);
    }

    private static void layLane(@Nullable ClientLevel in, Live live) {
        Vec3 a = live.p.at();
        Vec3 way = live.p.to();
        double length = Math.max(0.01, way.horizontalDistance());
        double half = live.p.size() / 2.0;
        double dx = way.x / length;
        double dz = way.z / length;
        int step = step(length * live.p.size());
        AABB box = new AABB(a, a.add(way)).inflate(half, 0.0, half);
        List<Tile> tiles = new ArrayList<>();
        for (int x = Mth.floor(box.minX); x <= box.maxX; x += step) {
            for (int z = Mth.floor(box.minZ); z <= box.maxZ; z += step) {
                double mx = x + step / 2.0 - a.x;
                double mz = z + step / 2.0 - a.z;
                double along = mx * dx + mz * dz;
                double corner = step * 0.71;
                if (along > -corner && along < length + corner && Math.abs(mz * dx - mx * dz) < half + corner) {
                    addTile(in, tiles, x, z, step, a.y + way.y * Mth.clamp(along / length, 0.0, 1.0));
                }
            }
        }
        int n = Mth.clamp(Mth.ceil(length), 1, 64);
        Vec3[] left = new Vec3[n + 1];
        Vec3[] right = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            Vec3 p = a.add(way.scale((double) i / n));
            left[i] = onGround(in, p.x - dz * half, p.y, p.z + dx * half);
            right[i] = onGround(in, p.x + dz * half, p.y, p.z - dx * half);
        }
        live.tiles = tiles;
        live.fences = List.of(left, right);
    }

    private static int step(double area) {
        return Math.max(1, Mth.ceil(Math.sqrt(area / MAX_TILES)));
    }

    private static void addTile(@Nullable ClientLevel in, List<Tile> tiles, int x, int z, int width, double y) {
        double top = top(in, x + width / 2, y, z + width / 2);
        if (!Double.isNaN(top)) {
            tiles.add(new Tile(x, z, width, top));
        }
    }

    private static Vec3 onGround(@Nullable ClientLevel in, double x, double y, double z) {
        double top = top(in, Mth.floor(x), y, Mth.floor(z));
        return new Vec3(x, Double.isNaN(top) ? y : top, z);
    }

    /** Where one stands in this column near the height y; NaN inside a wall; y itself over a hole. */
    private static double top(@Nullable ClientLevel in, int x, double y, int z) {
        if (in == null) {
            return y;
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, Mth.floor(y + 0.01), z);
        VoxelShape shape = in.getBlockState(p).getCollisionShape(in, p);
        if (shape.isEmpty()) {
            for (int i = 0; i < 4 && shape.isEmpty(); i++) {
                p.move(Direction.DOWN);
                shape = in.getBlockState(p).getCollisionShape(in, p);
            }
            return shape.isEmpty() ? y : p.getY() + shape.max(Direction.Axis.Y);
        }
        for (int i = 0; i < 4; i++) {
            double top = p.getY() + shape.max(Direction.Axis.Y);
            p.move(Direction.UP);
            shape = in.getBlockState(p).getCollisionShape(in, p);
            if (shape.isEmpty()) {
                return top;
            }
        }
        return Double.NaN;
    }

    // ---- drawing --------------------------------------------------------------------------------------------

    private static void submit(SubmitCustomGeometryEvent event) {
        Frame f = event.getLevelRenderState().getRenderData(FRAME);
        if (f != null) {
            event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), f.plain ? PLAIN_TYPE : TYPE, (pose, buffer) -> draw(f, pose, buffer));
        }
    }

    static void draw(Frame f, PoseStack.Pose pose, VertexConsumer buffer) {
        for (Shown s : f.shown) {
            Pen pen = new Pen(f, s, pose, buffer);
            VfxPayload p = s.live.p;
            Vec3 at = p.at().subtract(f.camera);
            switch (p.kind()) {
                case ARC -> arc(pen, at, p);
                case CUT -> {
                    pen.look = Look.CUT;
                    pen.ribbon(line(at, p.to(), 12), 1.0F, 0.13 + 0.012 * p.to().length());
                }
                case BEAM -> beam(pen, at, p);
                case BOLT -> bolt(pen, at, p, s);
                case ORB -> orb(pen, s);
                case WAVE -> wave(pen, at, p);
                case BURST -> {
                    pen.look = Look.BURST;
                    pen.alpha *= f.calm && p.size() > 2.0F ? 0.4F : 1.0F;
                    pen.disc(at, p.size() * 1.08F, 1.08F);
                }
                case MARK, LANE -> warning(pen, p, s.live);
                case ARROW -> VfxBodies.arrow(pen, s);
                case BOW -> VfxBodies.bow(pen, at, p);
                case SHUTTER -> VfxBodies.shutter(pen, at, s);
                case INSECT -> VfxBodies.insect(pen, s);
                case DISK -> VfxBodies.disk(pen, s);
            }
        }
    }

    private static void arc(Pen pen, Vec3 at, VfxPayload p) {
        float yaw = (float) p.to().x;
        float pitch = (float) p.to().y;
        double roll = Math.toRadians(p.to().z);
        Vec3 forward = Vec3.directionFromRotation(pitch, yaw);
        Vec3 right = Vec3.directionFromRotation(0.0F, yaw + 90.0F);
        Vec3 side = right.scale(Math.cos(roll)).subtract(right.cross(forward).scale(Math.sin(roll)));
        Vec3[] inner = new Vec3[ARC_STEPS + 1];
        Vec3[] outer = new Vec3[ARC_STEPS + 1];
        Vec3[] rim = new Vec3[ARC_STEPS + 1];
        for (int i = 0; i <= ARC_STEPS; i++) {
            double a = ARC_HALF_ANGLE * (2.0 * i / ARC_STEPS - 1.0);
            Vec3 out = forward.scale(Math.cos(a)).add(side.scale(Math.sin(a)));
            inner[i] = at.add(out.scale(p.size() * 0.45));
            outer[i] = at.add(out.scale(p.size()));
            rim[i] = at.add(out.scale(p.size() * 0.96));
        }
        pen.look = Look.ARC;
        pen.strip(inner, outer, 1.0F);
        // seen from its own plane the crescent has no width: this line always has
        pen.look = Look.RIM;
        pen.ribbon(rim, 1.0F, 0.06 + 0.035 * p.size());
    }

    private static void beam(Pen pen, Vec3 at, VfxPayload p) {
        float length = (float) p.to().length();
        if (pen.f.calm && p.size() > 0.5F) {
            pen.alpha *= 0.5F; // a wide ray fills the view of the one who fires it
        }
        pen.look = Look.BEAM;
        pen.size = length;
        pen.ribbon(line(at, p.to(), Mth.clamp(Mth.ceil(length / 2.0F), 4, 32)), length, p.size() * (pen.f.plain ? 1.2 : 2.4)); // plain: no glow around it
        pen.look = Look.FLARE;
        float alpha = pen.alpha * (1.0F - Mth.square(pen.t));
        if (pen.t > 0.12F) {
            pen.alpha = alpha;
            pen.disc(at.add(p.to()), p.size() * 1.5F * HALO, HALO);
        }
        pen.alpha = alpha * (float) Mth.clamp((at.length() - 1.5) / 3.0, 0.0, 1.0); // not into the eyes of the one who fires
        pen.disc(at, p.size() * HALO, HALO);
    }

    private static void bolt(Pen pen, Vec3 at, VfxPayload p, Shown s) {
        int path = pen.f.calm ? 0 : (int) (s.age / BOLT_TICKS);
        SplittableRandom r = new SplittableRandom(s.live.seed * 31L + path);
        double length = p.to().length();
        int n = Mth.clamp(Mth.ceil(length / 0.7), 6, 26);
        double jag = Mth.clamp(length * 0.05, 0.12, 0.9);
        double width = 0.20 + 0.011 * length;
        pen.look = Look.BOLT;
        pen.alpha *= pen.f.calm ? 0.6F : 0.75F + 0.25F * (float) r.nextDouble();
        Vec3[] main = jagged(r, at, p.to(), n, jag, true);
        pen.ribbon(main, 1.0F, width);
        for (int b = 0; b < 3; b++) {
            int from = 1 + r.nextInt(n - 1);
            Vec3 way = p.to().scale((0.14 + 0.18 * r.nextDouble()) * (1.0 - 0.5 * from / n))
                .add(random(r).scale(length * 0.13));
            pen.ribbon(jagged(r, main[from], way, 5, jag * 0.55, false), 1.0F, width * 0.6);
        }
    }

    private static Vec3[] jagged(SplittableRandom r, Vec3 from, Vec3 way, int n, double jag, boolean bothEnds) {
        Vec3[] points = new Vec3[n + 1];
        Vec3 bend = random(r).scale(jag * 1.6);
        for (int i = 0; i <= n; i++) {
            double t = (double) i / n;
            double free = i == 0 || bothEnds && i == n ? 0.0 : 1.0;
            points[i] = from.add(way.scale(t)).add(random(r).scale(jag * free)).add(bend.scale(Math.sin(t * Math.PI)));
        }
        return points;
    }

    private static Vec3 random(SplittableRandom r) {
        return new Vec3(r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 1);
    }

    private static void orb(Pen pen, Shown s) {
        Vec3 at = s.live.orbAt(s.age).subtract(pen.f.camera);
        float size = s.live.orbSize(s.age);
        pen.alpha *= Math.min(1.0F, s.sinceAge / 2.0F);
        Vec3 way = s.live.p.to();
        double speed = way.length();
        if (speed > 0.15) {
            double trail = Math.min(Math.min(s.sinceAge, 5.0F) * speed, 12.0 * size);
            pen.look = Look.TAIL;
            pen.ribbon(line(at, way.scale(-trail / speed), 8), 1.0F, size * 0.95);
        }
        pen.look = Look.ORB;
        pen.disc(at, size * HALO, HALO);
    }

    private static void wave(Pen pen, Vec3 at, VfxPayload p) {
        float out = p.size() * (1.0F - Mth.square(1.0F - pen.t));
        float in = Math.max(0.0F, out - 0.6F - 0.30F * p.size() * (1.0F - 0.5F * pen.t));
        double high = Math.min(1.8, 0.35 + 0.14 * p.size()) * Mth.sin(Mth.PI * Math.min(1.0F, 0.2F + 0.8F * pen.t));
        Vec3[] inner = new Vec3[ROUND + 1];
        Vec3[] outer = new Vec3[ROUND + 1];
        Vec3[] top = new Vec3[ROUND + 1];
        for (int i = 0; i <= ROUND; i++) {
            double a = Math.PI * 2 * i / ROUND;
            double x = Math.cos(a);
            double z = Math.sin(a);
            inner[i] = at.add(x * in, 0.07, z * in);
            outer[i] = at.add(x * out, 0.07, z * out);
            top[i] = at.add(x * (out + high * 0.35), high, z * (out + high * 0.35));
        }
        float around = Mth.TWO_PI * p.size();
        pen.look = Look.WAVE;
        pen.strip(inner, outer, around);
        pen.look = Look.SPRAY;
        pen.strip(outer, top, around);
    }

    private static void warning(Pen pen, VfxPayload p, Live live) {
        boolean lane = p.kind() == Kind.LANE;
        double length = Math.max(0.01, p.to().horizontalDistance());
        double dx = lane ? p.to().x / length : 1.0;
        double dz = lane ? p.to().z / length : 0.0;
        pen.alpha = Math.min(1.0F, 0.4F + pen.t * p.ticks() * 0.3F); // there at once and until the blow
        pen.look = lane ? Look.LANE : Look.MARK;
        pen.size = lane ? p.size() / 2.0F : p.size();
        if (lane) {
            pen.seed = (int) Math.min(Short.MAX_VALUE, length * 64.0);
        }
        Vec3 c = pen.f.camera;
        for (Tile tile : live.tiles) {
            double x = tile.x - c.x;
            double z = tile.z - c.z;
            pen.tile(x, tile.y - c.y, z, tile.width, tile.x - p.at().x, tile.z - p.at().z, dx, dz, length);
        }
        pen.look = Look.FENCE;
        for (Vec3[] fence : live.fences) {
            Vec3[] low = new Vec3[fence.length];
            Vec3[] high = new Vec3[fence.length];
            for (int i = 0; i < fence.length; i++) {
                low[i] = fence[i].subtract(c);
                high[i] = low[i].add(0.0, 0.8, 0.0);
            }
            pen.strip(low, high, 1.0F);
        }
    }

    static Vec3[] line(Vec3 from, Vec3 way, int n) {
        Vec3[] points = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            points[i] = from.add(way.scale((double) i / n));
        }
        return points;
    }

    private static Vec3 vec(Vector3fc v) {
        return new Vec3(v.x(), v.y(), v.z());
    }

    /** An octagon around the unit circle. */
    private static Vec3[] corners() {
        Vec3[] c = new Vec3[9];
        for (int i = 0; i <= 8; i++) {
            double a = Math.PI / 4 * i;
            c[i] = new Vec3(Math.cos(a), Math.sin(a), 0.0).scale(1.0 / Math.cos(Math.PI / 8));
        }
        return c;
    }

    /**
     * Writes the vertices of one effect. All points are relative to the camera. A render type has no uniforms of its own,
     * so every vertex carries the same values: UV1 = look and seed, UV2 = progress * 32767 and size * 64, normal.x = calm.
     */
    static final class Pen {
        final Frame f;
        final PoseStack.Pose pose;
        final VertexConsumer buffer;
        int color;
        final float t;
        Look look = Look.CUT;
        float alpha;
        float size;
        int seed;

        Pen(Frame f, Shown s, PoseStack.Pose pose, VertexConsumer buffer) {
            this.f = f;
            this.pose = pose;
            this.buffer = buffer;
            this.color = s.live.p.color();
            this.t = Mth.clamp(s.age / s.live.p.ticks(), 0.0F, 1.0F);
            this.alpha = 1.0F - (float) Mth.smoothstep(Mth.clamp(this.t * 3.0F - 2.0F, 0.0F, 1.0F));
            this.size = s.live.p.size();
            this.seed = s.live.seed;
        }

        void vertex(Vec3 p, float u, float v, float light) {
            this.vertex(p.x, p.y, p.z, u, v, light);
        }

        void vertex(double x, double y, double z, float u, float v, float light) {
            VertexConsumer b = this.buffer.addVertex(this.pose, (float) x, (float) y, (float) z);
            if (this.f.plain) {
                float white = switch (this.look) {
                    case WAVE, SPRAY, MARK, LANE, FENCE, SOLID -> 0.0F;
                    default -> 0.5F * light;
                };
                b.setColor(ARGB.color(Math.min(1.0F, this.alpha * light), ARGB.srgbLerp(white, 0xFF000000 | this.color, -1)));
                return;
            }
            b.setColor(ARGB.color(Math.min(1.0F, this.alpha * light), this.color)).setUv(u, v).setUv1(this.look.ordinal(), this.seed)
                .setUv2((int) (this.t * Short.MAX_VALUE), (int) Math.min(Short.MAX_VALUE, this.size * 64.0F))
                .setNormal(this.f.calm ? 1.0F : 0.0F, 0.0F, 0.0F);
        }

        /** A ribbon that turns to the camera; u runs from 0 to {@code uEnd}. */
        void ribbon(Vec3[] points, float uEnd, double half) {
            int n = points.length;
            Vec3[] a = new Vec3[n];
            Vec3[] b = new Vec3[n];
            for (int i = 0; i < n; i++) {
                Vec3 p = points[i];
                Vec3 side = points[Math.min(n - 1, i + 1)].subtract(points[Math.max(0, i - 1)]).normalize().cross(p);
                double distance = p.length();
                side = side.lengthSqr() < 1.0E-6 ? this.f.left : side.normalize();
                side = side.scale(half * Math.max(1.0, distance / 30.0)); // still a line from far away
                a[i] = p.subtract(side);
                b[i] = p.add(side);
            }
            this.strip(a, b, uEnd);
        }

        /** The band between two lines; v runs from -1 at a to 1 at b. */
        void strip(Vec3[] a, Vec3[] b, float uEnd) {
            int n = a.length - 1;
            for (int i = 0; i < n; i++) {
                float u0 = uEnd * i / n;
                float u1 = uEnd * (i + 1) / n;
                Vec3 m0 = a[i].lerp(b[i], 0.5);
                Vec3 m1 = a[i + 1].lerp(b[i + 1], 0.5);
                float e0 = this.near(m0) * this.taper((float) i / n);
                float e1 = this.near(m1) * this.taper((float) (i + 1) / n);
                for (int side = -1; side <= 1; side += 2) {
                    Vec3[] o = side < 0 ? a : b;
                    float edge = this.plainAt(side);
                    float middle = this.plainAt(0);
                    this.vertex(m0, u0, 0.0F, e0 * middle);
                    this.vertex(m1, u1, 0.0F, e1 * middle);
                    this.vertex(o[i + 1], u1, side, e1 * edge);
                    this.vertex(o[i], u0, side, e0 * edge);
                }
            }
        }

        /** Without the shader the vertices have to bring the shape along. */
        private float plainAt(int v) {
            if (!this.f.plain) {
                return 1.0F;
            }
            return switch (this.look) {
                case ARC, WAVE -> 0.35F * (v + 1);
                case SPRAY, FENCE -> 0.25F * (1 - v);
                case SOLID -> 1.0F;
                default -> v == 0 ? 0.9F : 0.0F;
            };
        }

        private float taper(float along) {
            return switch (this.look) {
                case ARC, RIM, CUT -> this.f.plain ? Mth.sin(along * Mth.PI) : 1.0F;
                case TAIL, FLAME -> this.f.plain ? 1.0F - along : 1.0F;
                default -> 1.0F;
            };
        }

        /** Nothing sticks to the lens. */
        float near(Vec3 p) {
            return this.look == Look.FENCE ? 1.0F : (float) Mth.clamp((p.length() - 0.25) / 0.9, 0.0, 1.0);
        }

        /** A picture that turns to the camera; at its edge uv has the length {@code uvEdge}. */
        void disc(Vec3 at, float radius, float uvEdge) {
            double distance = at.length();
            float body = radius / uvEdge;
            float light = Mth.clamp((float) (distance / body - 0.2) / 0.9F, 0.2F, 1.0F); // from inside only a shimmer
            // a little towards the camera, so that the ground does not cut through the ball
            double shift = Math.min(body * 0.8, distance * 0.5);
            double scale = distance < 0.01 ? 1.0 : (distance - shift) / distance;
            Vec3 c = at.scale(scale);
            double r = radius * scale;
            if (this.f.plain) {
                r *= this.look == Look.BURST ? 0.3 + 0.7 * this.t : 0.6;
            }
            float middle = this.f.plain ? 0.9F * light : light;
            float edge = this.f.plain ? 0.0F : light;
            for (int i = 0; i < 8; i += 2) {
                this.vertex(c, 0.0F, 0.0F, middle);
                for (int k = 0; k <= 2; k++) {
                    Vec3 o = CORNERS[i + k];
                    this.vertex(c.subtract(this.f.left.scale(o.x * r)).add(this.f.up.scale(o.y * r)), (float) o.x * uvEdge, (float) o.y * uvEdge, edge);
                }
            }
        }

        /** One square of a warning; px, pz: its corner seen from the start of the warning. */
        void tile(double x, double y, double z, int width, double px, double pz, double dx, double dz, double length) {
            float light = 1.0F;
            if (this.f.plain) {
                double mx = px + width / 2.0;
                double mz = pz + width / 2.0;
                double along = mx * dx + mz * dz;
                boolean lane = this.look == Look.LANE;
                boolean inside = lane ? along > 0 && along < length && Math.abs(mz * dx - mx * dz) < this.size : mx * mx + mz * mz < this.size * this.size;
                boolean full = lane ? along < length * this.t : mx * mx + mz * mz < Mth.square(this.size * this.t);
                if (!inside) {
                    return;
                }
                light = full ? 0.65F : 0.28F;
            }
            for (int i = 0; i < 4; i++) {
                int ox = i == 1 || i == 2 ? width : 0;
                int oz = i >= 2 ? width : 0;
                double ax = px + ox;
                double az = pz + oz;
                double lift = 0.03 + 0.0015 * Math.sqrt(Mth.square(x + ox) + y * y + Mth.square(z + oz)); // depth gets coarser with the distance
                this.vertex(x + ox, y + lift, z + oz, (float) (ax * dx + az * dz), (float) (az * dx - ax * dz), light);
            }
        }
    }
}
