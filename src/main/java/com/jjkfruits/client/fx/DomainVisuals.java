package com.jjkfruits.client.fx;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.VoidShellBlock;
import com.jjkfruits.network.DomainStatePayload;
import com.jjkfruits.network.DomainStatePayload.Phase;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The domains this client knows about, as told by the server. Each look reads its domains from here every frame. */
public final class DomainVisuals {
    /** Give up on a collapsing domain if the server never said that it closed. */
    private static final int COLLAPSE_TIMEOUT = 60;

    private static final Map<Integer, DomainStatePayload> ACTIVE = new HashMap<>();
    /** How many ticks a collapsing domain had been open. */
    private static final Map<Integer, Long> OPEN_FOR = new HashMap<>();
    /** The level the domains belong to: a new one starts empty. */
    private static ClientLevel level;

    private DomainVisuals() {
    }

    /** The one call for all domain effects: client config, network, looks. */
    public static void init(IEventBus modBus, ModContainer container) {
        FxConfig.register(container);
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, e -> e.register(DomainStatePayload.TYPE, (p, ctx) -> receive(p)));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        RoomVisual.init(modBus);
        BloodSkyVisual.init(modBus);
        ShrineCutsVisual.init(modBus);
        VfxRenderer.init(modBus);
        BattleMusic.init();
    }

    /** Every known domain in the current level. */
    public static Collection<DomainStatePayload> active() {
        return level == Minecraft.getInstance().level ? Collections.unmodifiableCollection(ACTIVE.values()) : Collections.emptyList();
    }

    /** Ticks since the current phase of the domain started. */
    public static float age(DomainStatePayload d, ClientLevel in, float partialTick) {
        return Math.max(0.0F, in.getGameTime() - d.since() + partialTick);
    }

    /** A long time if this client never saw it open. */
    static long openFor(DomainStatePayload collapsing) {
        return OPEN_FOR.getOrDefault(collapsing.id(), Long.MAX_VALUE);
    }

    private static void receive(DomainStatePayload p) {
        dropOldLevel();
        if (p.phase() == Phase.CLOSED) {
            ACTIVE.remove(p.id());
            OPEN_FOR.remove(p.id());
        } else {
            DomainStatePayload old = ACTIVE.put(p.id(), p);
            if (old != null && old.phase() == Phase.OPEN && p.phase() == Phase.COLLAPSE) {
                OPEN_FOR.put(p.id(), p.since() - old.since());
            }
        }
    }

    private static void dropOldLevel() {
        ClientLevel now = Minecraft.getInstance().level;
        if (level != now) {
            level = now;
            ACTIVE.clear();
            OPEN_FOR.clear();
        }
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        dropOldLevel();
        boolean simple = FxConfig.simpleVisuals();
        if (VoidShellBlock.hidden == simple) {
            VoidShellBlock.hidden = !simple;
            if (level != null) {
                mc.levelRenderer.allChanged(); // the shell blocks are part of the chunk meshes
            }
        }
        if (level == null || mc.isPaused()) {
            return;
        }
        ACTIVE.values().removeIf(d -> d.phase() == Phase.COLLAPSE && age(d, level, 0.0F) > Domain.COLLAPSE_TICKS + COLLAPSE_TIMEOUT);
        if (simple) {
            for (DomainStatePayload d : ACTIVE.values()) {
                if (d.visual().equals(RoomVisual.VOID) && d.phase() != Phase.COLLAPSE) {
                    simpleDepth(d);
                }
            }
        }
    }

    /** Stand-in for the room of Unlimited Void: drifting lights and a slowly turning wheel of dust overhead. */
    private static void simpleDepth(DomainStatePayload d) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < 6; i++) {
            Vec3 at = d.center().add((r.nextDouble() * 2 - 1) * d.radius() * 0.8, r.nextDouble() * d.radius() * 0.7, (r.nextDouble() * 2 - 1) * d.radius() * 0.8);
            add(i % 2 == 0 ? ParticleTypes.END_ROD : new DustParticleOptions(0xDDEEFF, 0.6F), at);
        }
        float age = age(d, level, 0.0F);
        for (int arm = 0; arm < 3; arm++) {
            for (int k = 0; k < 4; k++) {
                double rr = 1.5 + k * 2.2 + age % 7 * 0.1;
                double a = age * 0.04 + arm * (Math.PI * 2 / 3) + rr * 0.35;
                add(new DustParticleOptions(k % 2 == 0 ? 0x9ED8FF : 0xE0C8FF, 1.2F),
                    d.center().add(Math.cos(a) * rr, 10 + Math.sin(age * 0.05) * 0.5, Math.sin(a) * rr));
            }
        }
    }

    private static void add(ParticleOptions particle, Vec3 at) {
        level.addParticle(particle, at.x, at.y, at.z, 0, 0, 0);
    }
}
