package com.jjkfruits.network;

import com.jjkfruits.JJKFruits;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> client: show the start screen (sent again until the player has chosen). */
public record OpenStartPayload() implements CustomPacketPayload {
    public static final Type<OpenStartPayload> TYPE = new Type<>(JJKFruits.id("open_start"));
    public static final StreamCodec<ByteBuf, OpenStartPayload> CODEC = StreamCodec.unit(new OpenStartPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
