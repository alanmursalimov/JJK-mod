package com.jjkfruits.chars.mori;

import com.jjkfruits.JJKFruits;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> client: open the archive screen. Its contents are the synced {@link Scrolls}. */
public record OpenArchivePayload() implements CustomPacketPayload {
    public static final Type<OpenArchivePayload> TYPE = new Type<>(JJKFruits.id("open_archive"));
    public static final StreamCodec<ByteBuf, OpenArchivePayload> CODEC = StreamCodec.unit(new OpenArchivePayload());

    @Override
    public Type<OpenArchivePayload> type() {
        return TYPE;
    }
}
