package com.jjkfruits.start;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.StartPath;
import com.jjkfruits.network.OpenStartPayload;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Holds a player who has not chosen a path yet: they stand still, can't act and can't be hurt or targeted, and the
 * start screen is (re)opened. The hold lives on the server, so closing the screen or a modified client changes nothing.
 */
public final class StartGate {
    private static final int RESEND_TICKS = 40;
    /** Where a held player stands. */
    private static final Map<UUID, Vec3> HELD = new HashMap<>();

    private StartGate() {
    }

    public static boolean holds(net.minecraft.world.entity.Entity e) {
        return e instanceof ServerPlayer p && CursedData.get(p).path() == StartPath.UNCHOSEN;
    }

    static void release(ServerPlayer player) {
        HELD.remove(player.getUUID());
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 60, 4, false, false));
    }

    public static void register(IEventBus bus) {
        bus.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && holds(p)) {
                tick(p);
            }
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> HELD.remove(e.getEntity().getUUID()));
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> HELD.remove(e.getEntity().getUUID()));
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> HELD.remove(e.getEntity().getUUID()));
        bus.addListener(ServerStoppedEvent.class, e -> HELD.clear());
        bus.addListener(EventPriority.HIGHEST, LivingIncomingDamageEvent.class, e -> cancelIf(holds(e.getEntity()) || holds(e.getSource().getEntity()), e));
        bus.addListener(LivingChangeTargetEvent.class, e -> {
            if (e.getNewAboutToBeSetTarget() != null && holds(e.getNewAboutToBeSetTarget())) {
                e.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.HIGHEST, AttackEntityEvent.class, e -> cancelIf(holds(e.getEntity()), e));
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.EntityInteract.class, e -> cancelIf(holds(e.getEntity()), e));
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.EntityInteractSpecific.class, e -> cancelIf(holds(e.getEntity()), e));
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.RightClickBlock.class, e -> cancelIf(holds(e.getEntity()), e));
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.RightClickItem.class, e -> cancelIf(holds(e.getEntity()), e));
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.LeftClickBlock.class, e -> cancelIf(holds(e.getEntity()), e));
    }

    private static void cancelIf(boolean held, ICancellableEvent event) {
        if (held) {
            event.setCanceled(true);
        }
    }

    private static void tick(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive()) {
            return;
        }
        if (p.isPassenger()) {
            p.stopRiding();
        }
        Vec3 at = HELD.computeIfAbsent(p.getUUID(), k -> p.position());
        // Only sideways and upwards: a player who logs in above the ground may land first.
        if (p.getY() < at.y) {
            at = new Vec3(at.x, p.getY(), at.z);
            HELD.put(p.getUUID(), at);
        }
        if (p.position().distanceToSqr(at) > 0.05) {
            p.teleportTo(at.x, at.y, at.z);
        }
        if (p.tickCount % RESEND_TICKS == 5) {
            PacketDistributor.sendToPlayer(p, new OpenStartPayload());
        }
    }
}
