package com.jjkfruits.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.JJKFruits;
import com.mojang.serialization.Codec;

import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Who quests with whom. Saved with the world, so a party survives relogs and restarts. */
public final class Parties extends SavedData {
    public static final int MAX_SIZE = 4;
    /** Party members this close (same dimension) share quest progress. */
    public static final double SHARE_RANGE = 64.0;
    private static final long INVITE_TICKS = 20 * 60;

    private static final Codec<Parties> CODEC = UUIDUtil.CODEC.listOf().listOf()
        .xmap(Parties::new, p -> p.parties.stream().map(List::copyOf).toList()).fieldOf("parties").codec();
    public static final SavedDataType<Parties> TYPE = new SavedDataType<>(JJKFruits.id("parties"), Parties::new, CODEC);

    private record Invite(UUID from, long until) {
    }

    private final List<List<UUID>> parties = new ArrayList<>();
    /** Invited player -> invite. Not saved. */
    private final Map<UUID, Invite> invites = new HashMap<>();

    public Parties() {
    }

    private Parties(List<List<UUID>> saved) {
        saved.forEach(p -> this.parties.add(new ArrayList<>(p)));
    }

    public static Parties get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** The player's party including the player; just the player when alone. */
    public List<UUID> members(UUID player) {
        for (List<UUID> p : this.parties) {
            if (p.contains(player)) {
                return List.copyOf(p);
            }
        }
        return List.of(player);
    }

    /** Online party members near enough to share progress, the player first. */
    public static List<ServerPlayer> near(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        List<ServerPlayer> out = new ArrayList<>();
        out.add(player);
        for (UUID id : get(server).members(player.getUUID())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && p != player && p.level() == player.level() && p.distanceToSqr(player) <= SHARE_RANGE * SHARE_RANGE) {
                out.add(p);
            }
        }
        return out;
    }

    /** Returns false when the party is full or the target already has a party. */
    public boolean invite(ServerPlayer from, ServerPlayer to) {
        if (from == to || members(from.getUUID()).size() >= MAX_SIZE || members(to.getUUID()).size() > 1) {
            return false;
        }
        this.invites.put(to.getUUID(), new Invite(from.getUUID(), from.level().getGameTime() + INVITE_TICKS));
        return true;
    }

    public boolean accept(ServerPlayer player) {
        Invite inv = this.invites.remove(player.getUUID());
        if (inv == null || inv.until < player.level().getGameTime() || members(player.getUUID()).size() > 1
            || members(inv.from).size() >= MAX_SIZE) {
            return false;
        }
        for (List<UUID> p : this.parties) {
            if (p.contains(inv.from)) {
                p.add(player.getUUID());
                setDirty();
                return true;
            }
        }
        this.parties.add(new ArrayList<>(List.of(inv.from, player.getUUID())));
        setDirty();
        return true;
    }

    public boolean leave(UUID player) {
        for (List<UUID> p : this.parties) {
            if (p.remove(player)) {
                if (p.size() < 2) {
                    this.parties.remove(p);
                }
                setDirty();
                return true;
            }
        }
        return false;
    }
}
