package com.jjkfruits.chars.mori.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.mori.InkFxPayload;
import com.jjkfruits.chars.mori.InkFxPayload.Kind;
import com.jjkfruits.chars.mori.InkPath;
import com.jjkfruits.chars.mori.MoriTasks;
import com.jjkfruits.client.fx.FxConfig;
import com.jjkfruits.curse.CurseBase;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/** The ink effects running on this client: started by the server's {@link InkFxPayload}, drawn by {@link InkScenes}. */
final class InkFx {
    private static final ContextKey<InkMesh> KEY = new ContextKey<>(JJKFruits.id("ink_mesh"));
    /** Ink and paper stay readable at night. */
    private static final int MIN_LIGHT = 7;

    /** What the ink does to a curse's body this frame. {@code marks}: how much writing covers it. */
    record OnBody(float marks, float press, float size, Vec3 dir) {
    }

    private static final class Fx {
        final InkFxPayload p;
        final ClientLevel level;
        final InkScenes.Body body;
        /** Curses on the scrolls that circle the caster or look out of the wave. */
        final List<InkScenes.Body> scrolls = new ArrayList<>();
        List<Vec3> path = List.of();
        List<List<Vec3>> lanes = List.of();
        /** Where things fly to when the caster is out of sight. */
        Vec3 hand;
        int age;
        int broken = -1;

        Fx(InkFxPayload p, ClientLevel level) {
            this.p = p;
            this.level = level;
            this.body = p.curses().size() == 1 ? body(p.pos(), p.curses().getFirst()) : new InkScenes.Body(p.pos(), 1, 1, null);
            this.hand = p.pos().add(0, 1.2, 0);
            if (p.kind() == Kind.STROKE) {
                this.path = InkPath.trace(level, p.pos(), p.dir(), MoriTasks.STROKE_LENGTH);
            } else if (p.kind() == Kind.TIDE) {
                this.lanes = MoriTasks.lanes(level, p.pos(), p.dir());
            }
            if (p.kind() == Kind.TIDE || p.kind() == Kind.GATHER) {
                p.curses().forEach(c -> this.scrolls.add(body(p.pos(), c)));
            }
        }

        private static InkScenes.Body body(Vec3 at, Identifier curse) {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(curse);
            return new InkScenes.Body(at, type.getWidth(), type.getHeight(), InkPortrait.of(curse));
        }

        int end() {
            return switch (this.p.kind()) {
                case SEAL -> this.broken >= 0 ? this.broken + 7 : InkScenes.SEAL_END;
                case RELEASE -> InkScenes.RELEASE_END;
                case RECALL -> InkScenes.RECALL_END;
                case STROKE -> this.path.size() < 2 ? 0 : InkScenes.STROKE_END;
                case ROOT -> MoriTasks.ROOT_TICKS + 3;
                case GATHER -> MoriTasks.GATHER_TICKS + 1;
                case TIDE -> InkScenes.TIDE_END;
                case BREAK -> 0;
            };
        }
    }

    private static final List<Fx> RUNNING = new ArrayList<>();

    private InkFx() {
    }

    static void receive(InkFxPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (Fx fx : RUNNING) {
            if (p.kind() == Kind.BREAK && fx.p.kind() == Kind.SEAL && fx.p.entity() == p.entity() && fx.broken < 0) {
                fx.broken = fx.age;
            }
        }
        // the wave takes over from its own wind-up
        RUNNING.removeIf(fx -> p.kind() == Kind.TIDE && fx.p.kind() == Kind.GATHER && fx.p.master() == p.master());
        if (p.kind() != Kind.BREAK) {
            RUNNING.add(new Fx(p, level));
        }
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            return;
        }
        RUNNING.removeIf(fx -> {
            Entity on = fx.p.kind() == Kind.ROOT || fx.p.kind() == Kind.GATHER ? fx.level.getEntity(fx.p.entity()) : null;
            boolean left = (fx.p.kind() == Kind.ROOT || fx.p.kind() == Kind.GATHER) && (on == null || !on.isAlive());
            return ++fx.age >= fx.end() || left || fx.level != mc.level;
        });
        if (!FxConfig.simpleVisuals()) {
            RUNNING.forEach(InkFx::drops);
        }
    }

    /** Loose drops where the ink moves fast. */
    private static void drops(Fx fx) {
        RandomSource r = fx.level.getRandom();
        if (fx.p.kind() == Kind.TIDE && fx.age < MoriTasks.TIDE_LENGTH) {
            for (List<Vec3> lane : fx.lanes) {
                int i = (int) ((fx.age + 2) / InkPath.STEP);
                if (i < lane.size() && r.nextInt(2) == 0) {
                    Vec3 at = lane.get(i);
                    fx.level.addParticle(ParticleTypes.SQUID_INK, at.x, at.y + r.nextDouble() * 4, at.z,
                        fx.p.dir().x * 0.4 + r.nextGaussian() * 0.06, 0.12 + r.nextDouble() * 0.15, fx.p.dir().z * 0.4 + r.nextGaussian() * 0.06);
                }
            }
        } else if (fx.p.kind() == Kind.SEAL && fx.age == 27 || fx.p.kind() == Kind.RELEASE && fx.age == 8) {
            for (int i = 0; i < 14; i++) {
                Vec3 at = fx.p.kind() == Kind.SEAL ? fx.body.middle() : fx.p.pos().add(0, 0.2, 0);
                fx.level.addParticle(ParticleTypes.SQUID_INK, at.x, at.y, at.z, r.nextGaussian() * 0.12, 0.1 + r.nextDouble() * 0.1, r.nextGaussian() * 0.12);
            }
        }
    }

    /** Null for a body the ink does not touch. */
    static @Nullable OnBody on(LivingEntity e, float partialTick) {
        if (!(e instanceof CurseBase curse)) {
            return null;
        }
        for (Fx fx : RUNNING) {
            if (fx.p.entity() == e.getId() && fx.level == e.level()) {
                float t = fx.age + partialTick;
                if (fx.p.kind() == Kind.SEAL && fx.broken < 0) {
                    return new OnBody(InkScenes.ramp(t, 4, 16), InkScenes.sealPress(t), 1, fx.p.dir());
                }
                if (fx.p.kind() == Kind.RELEASE) {
                    return new OnBody(1, 0, Math.max(0.001F, InkScenes.releaseBody(t)), fx.p.dir());
                }
            }
        }
        return curse.isBound() ? new OnBody(1, 0, 1, Vec3.ZERO) : null;
    }

    static void extract(ExtractLevelRenderStateEvent event) {
        if (RUNNING.isEmpty()) {
            return;
        }
        float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        InkMesh mesh = new InkMesh(event.getCamera().position());
        for (Fx fx : RUNNING) {
            if (fx.level == event.getLevel()) {
                draw(mesh, fx, partial);
            }
        }
        event.getRenderState().setRenderData(KEY, mesh);
    }

    static void submit(SubmitCustomGeometryEvent event) {
        InkMesh mesh = event.getLevelRenderState().getRenderData(KEY);
        if (mesh != null) {
            mesh.submit(event.getPoseStack(), event.getSubmitNodeCollector());
        }
    }

    private static void draw(InkMesh mesh, Fx fx, float partial) {
        InkFxPayload p = fx.p;
        float t = fx.age + partial;
        if (fx.level.getEntity(p.master()) instanceof LivingEntity master) {
            fx.hand = master.getPosition(partial).add(0, master.getBbHeight() * 0.62, 0);
        }
        Vec3 near = p.kind() == Kind.TIDE ? p.pos().add(p.dir().scale(Math.min(t, MoriTasks.TIDE_LENGTH))) : p.pos();
        int light = LevelRenderer.getLightCoords(fx.level, BlockPos.containing(near.add(0, 1, 0)));
        mesh.light = LightCoordsUtil.withBlock(light, Math.max(MIN_LIGHT, LightCoordsUtil.block(light)));
        switch (p.kind()) {
            case SEAL -> InkScenes.seal(mesh, fx.body, fx.hand, facing(p.dir()), t, fx.broken < 0 ? -1 : t - fx.broken);
            case RELEASE -> InkScenes.release(mesh, fx.body, fx.hand, facing(p.dir()), t);
            case RECALL -> InkScenes.recall(mesh, fx.body, fx.hand, facing(p.dir()), t);
            case STROKE -> {
                if (fx.path.size() > 1) { // the ground may not be loaded here
                    InkScenes.stroke(mesh, fx.path, p.dir(), t);
                }
            }
            case ROOT -> {
                Entity e = fx.level.getEntity(p.entity());
                if (e != null) {
                    InkScenes.root(mesh, e.getPosition(partial), e.getBbWidth(), e.getBbHeight(), t);
                }
            }
            case GATHER -> {
                Entity e = fx.level.getEntity(p.entity());
                if (e != null) {
                    InkScenes.gather(mesh, e.getPosition(partial), Vec3.directionFromRotation(0, e.getViewYRot(partial)), t, fx.scrolls);
                }
            }
            case TIDE -> InkScenes.tide(mesh, fx.lanes, p.dir(), t, fx.scrolls, FxConfig.simpleVisuals());
            case BREAK -> {
            }
        }
    }

    /** The caster can stand exactly above or below the curse. */
    private static Vec3 facing(Vec3 dir) {
        return dir.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : dir;
    }
}
