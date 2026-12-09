package com.jjkfruits.chars.todo;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Boogie Woogie: Mark. Todo marks one entity and can then swap with it at the press of a key.
 * Server-side state only: player UUID -> marked entity UUID. Cleared on logout, death, server stop and when the
 * marked entity dies or has been gone for a while.
 */
final class TodoMark {
    /** A marked entity that cannot be found anywhere (unloaded chunk, despawned) loses its mark after 30 seconds. */
    private static final int LOST_TICKS = 20 * 30;
    /** Marker particles and checks run every this many ticks. */
    private static final int PERIOD = 3;
    /** Length of the swap streak drawn out of each end when the two places are far apart. */
    private static final double STREAK = 24.0;

    private static final Map<UUID, Mark> MARKS = new HashMap<>();

    private static final class Mark {
        final UUID target;
        int lostTicks;

        Mark(UUID target) {
            this.target = target;
        }
    }

    private TodoMark() {
    }

    static void set(ServerPlayer player, Entity target) {
        MARKS.put(player.getUUID(), new Mark(target.getUUID()));
    }

    /** Removes the player's mark. Returns whether there was one. */
    static boolean clear(UUID player) {
        return MARKS.remove(player) != null;
    }

    static void clearAll() {
        MARKS.clear();
    }

    /** The target died (or the owner did): drop every mark that points at this entity. */
    static void onEntityDied(Entity dead) {
        UUID id = dead.getUUID();
        MARKS.remove(id);
        MARKS.values().removeIf(m -> m.target.equals(id));
    }

    /** Swaps the player with the entity they marked. Returns true when the swap happened. */
    static boolean swap(ServerPlayer player) {
        Mark mark = MARKS.get(player.getUUID());
        if (mark == null) {
            fail(player, "message.jjkfruits.todo.mark_none");
            return false;
        }
        ServerLevel level = (ServerLevel) player.level();
        Entity target = level.getEntityInAnyDimension(mark.target);
        if (target == null || !target.isAlive()) {
            MARKS.remove(player.getUUID());
            fail(player, "message.jjkfruits.todo.mark_lost");
            return false;
        }
        if (target.level() != level) {
            fail(player, "message.jjkfruits.todo.mark_dimension");
            return false;
        }
        if (target.isPassenger() || target.isVehicle() || player.isPassenger() || player.isVehicle()) {
            fail(player, "message.jjkfruits.todo.riding");
            return false;
        }
        if (!DomainManager.canTeleport(player, target.position()) || !DomainManager.canTeleport(target, player.position())) {
            fail(player, "message.jjkfruits.todo.mark_blocked");
            return false;
        }
        Vec3 playerPos = player.position();
        Vec3 targetPos = target.position();
        TodoClap.clap(player);
        TodoClap.swap(player, target);
        // streak between the two places (only a short piece out of each end when they are far apart) and a flash at each end
        Vec3 from = playerPos.add(0, 1, 0);
        Vec3 to = targetPos.add(0, 1, 0);
        double dist = from.distanceTo(to);
        if (dist <= STREAK * 2) {
            FX.line(level, FX.dust(FX.WHITE, 1.0F), from, to, 1.0);
        } else {
            Vec3 dir = to.subtract(from).scale(1.0 / dist);
            FX.line(level, FX.dust(FX.WHITE, 1.0F), from, from.add(dir.scale(STREAK)), 1.0);
            FX.line(level, FX.dust(FX.WHITE, 1.0F), to, to.subtract(dir.scale(STREAK)), 1.0);
        }
        for (Entity e : new Entity[] {player, target}) {
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
            FX.burst(level, FX.dust(FX.WHITE, 1.4F), c, 20, 0.3, 0.05);
            FX.burst(level, ParticleTypes.END_ROD, c, 6, 0.25, 0.08);
        }
        return true;
    }

    private static void fail(ServerPlayer player, String key) {
        player.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }

    /** Every tick: draw the marker above each marked entity (only the marking Todo sees it) and drop dead marks. */
    static void tick(MinecraftServer server, long now) {
        if (MARKS.isEmpty() || now % PERIOD != 0) {
            return;
        }
        Iterator<Map.Entry<UUID, Mark>> it = MARKS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Mark> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) {
                continue;
            }
            Mark mark = e.getValue();
            ServerLevel level = (ServerLevel) player.level();
            Entity target = level.getEntityInAnyDimension(mark.target);
            if (target == null) {
                mark.lostTicks += PERIOD;
                if (mark.lostTicks >= LOST_TICKS) {
                    it.remove();
                    fail(player, "message.jjkfruits.todo.mark_lost");
                }
                continue;
            }
            mark.lostTicks = 0;
            if (!target.isAlive()) {
                it.remove();
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.todo.mark_expired", target.getDisplayName())
                    .withStyle(ChatFormatting.GRAY));
                continue;
            }
            // keep the marked target's chunk loaded (like a flying ender pearl) so the swap works at any distance
            if (target.level() instanceof ServerLevel targetLevel) {
                ServerPlayer.placeEnderPearlTicket(targetLevel, target.chunkPosition());
            }
            if (target.level() == level) {
                drawMarker(player, level, target, now);
            }
        }
    }

    /** A spinning ring of white above the head and a sparkle in the middle, seen only by the marking player. */
    private static void drawMarker(ServerPlayer player, ServerLevel level, Entity target, long now) {
        double top = target.getY() + target.getBbHeight() + 0.45;
        double spin = now * 0.35;
        for (int i = 0; i < 3; i++) {
            double a = spin + i * (Math.PI * 2.0 / 3.0);
            level.sendParticles(player, FX.dust(FX.WHITE, 1.0F), true, true,
                target.getX() + Math.cos(a) * 0.35, top, target.getZ() + Math.sin(a) * 0.35, 1, 0, 0, 0, 0);
        }
        level.sendParticles(player, ParticleTypes.END_ROD, true, true, target.getX(), top + 0.1, target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
    }
}
