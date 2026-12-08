package com.jjkfruits.sukuna.network;

import com.jjkfruits.JJKFruits;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server -> client: show a chant line (translation key) big in the middle of the screen. */
public record SukunaChantPayload(String key, int color, int ticks) implements CustomPacketPayload {
    public static final Type<SukunaChantPayload> TYPE = new Type<>(JJKFruits.id("sukuna_chant"));
    public static final StreamCodec<ByteBuf, SukunaChantPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.stringUtf8(128), SukunaChantPayload::key,
        ByteBufCodecs.INT, SukunaChantPayload::color,
        ByteBufCodecs.VAR_INT, SukunaChantPayload::ticks,
        SukunaChantPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Send to every player within {@code radius} of {@code pos}. */
    public static void sendAround(ServerLevel level, Vec3 pos, double radius, String key, int color, int ticks) {
        SukunaChantPayload p = new SukunaChantPayload(key, color, ticks);
        for (ServerPlayer sp : level.players()) {
            if (sp.position().distanceTo(pos) <= radius) {
                PacketDistributor.sendToPlayer(sp, p);
            }
        }
    }
}
