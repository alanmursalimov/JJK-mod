package com.jjkfruits.chars.mori;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server -> client: draw this piece of ink. {@code entity} is who it happens to, {@code master} who writes (-1 = nobody),
 * {@code curses} the entity types on the scrolls involved.
 */
public record InkFxPayload(Kind kind, int entity, int master, Vec3 pos, Vec3 dir, List<Identifier> curses) implements CustomPacketPayload {
    public enum Kind { SEAL, BREAK, RELEASE, RECALL, STROKE, ROOT, GATHER, TIDE }

    public static final Type<InkFxPayload> TYPE = new Type<>(JJKFruits.id("ink_fx"));
    public static final StreamCodec<ByteBuf, InkFxPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT.map(i -> Kind.values()[i], Kind::ordinal), InkFxPayload::kind,
        ByteBufCodecs.VAR_INT, InkFxPayload::entity,
        ByteBufCodecs.VAR_INT, InkFxPayload::master,
        Vec3.STREAM_CODEC, InkFxPayload::pos,
        Vec3.STREAM_CODEC, InkFxPayload::dir,
        Identifier.STREAM_CODEC.apply(ByteBufCodecs.list(Scrolls.MAX)), InkFxPayload::curses,
        InkFxPayload::new);

    private static final double RANGE = 80.0;

    static void send(ServerLevel level, Kind kind, @Nullable Entity entity, @Nullable Entity master, Vec3 pos, Vec3 dir, List<Identifier> curses) {
        PacketDistributor.sendToPlayersNear(level, null, pos.x, pos.y, pos.z, RANGE,
            new InkFxPayload(kind, entity == null ? -1 : entity.getId(), master == null ? -1 : master.getId(), pos, dir, curses));
    }

    @Override
    public Type<InkFxPayload> type() {
        return TYPE;
    }
}
