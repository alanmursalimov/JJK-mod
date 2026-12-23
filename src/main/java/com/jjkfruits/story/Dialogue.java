package com.jjkfruits.story;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;

/** Conversations. The server knows where everyone is in theirs; clients only show it and send back a reply's id. */
public final class Dialogue {
    private static final double REACH = 8.0;

    /** @param next the line after this reply, or null to end the conversation */
    public record Reply(String id, @Nullable String next, Predicate<ServerPlayer> shown, Consumer<ServerPlayer> then) {
        public Reply(String id, @Nullable String next) {
            this(id, next, p -> true, p -> { });
        }

        public Reply when(Predicate<ServerPlayer> condition) {
            return new Reply(this.id, this.next, condition, this.then);
        }

        public Reply then(Consumer<ServerPlayer> effect) {
            return new Reply(this.id, this.next, this.shown, effect);
        }
    }

    private record Session(Entity speaker, int color, List<Reply> offered) {
    }

    private static final Map<String, List<Reply>> LINES = new HashMap<>();
    private static final Map<UUID, Session> OPEN = new HashMap<>();

    private Dialogue() {
    }

    public static void line(String id, Reply... replies) {
        if (LINES.put(id, List.of(replies)) != null) {
            throw new IllegalStateException("Two lines are called " + id);
        }
    }

    static Map<String, List<Reply>> lines() {
        return LINES;
    }

    public static void open(ServerPlayer player, Entity speaker, int color, String line) {
        List<Reply> offered = new ArrayList<>();
        for (Reply r : LINES.getOrDefault(line, List.of())) {
            if (r.shown.test(player)) {
                offered.add(r);
            }
        }
        OPEN.put(player.getUUID(), new Session(speaker, color, offered));
        PacketDistributor.sendToPlayer(player, new DialoguePayload(speaker.getId(), speaker.getDisplayName(), color, line, offered.stream().map(Reply::id).toList()));
    }

    /** A reply was clicked; an empty one means the player walked away. */
    public static void reply(ServerPlayer player, String id) {
        Session s = OPEN.remove(player.getUUID());
        if (id.isEmpty()) {
            return;
        }
        if (s == null) { // a window that outlived its conversation
            close(player);
            return;
        }
        for (Reply r : s.offered) {
            if (r.id.equals(id) && r.shown.test(player) && s.speaker.isAlive() && s.speaker.level() == player.level() && player.distanceToSqr(s.speaker) < REACH * REACH) {
                r.then.accept(player);
                if (r.next != null) {
                    open(player, s.speaker, s.color, r.next);
                    return;
                }
                break;
            }
        }
        close(player);
    }

    private static void close(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new DialoguePayload(0, Component.empty(), 0, "", List.of()));
    }

    static void forget(UUID player) {
        OPEN.remove(player);
    }
}
