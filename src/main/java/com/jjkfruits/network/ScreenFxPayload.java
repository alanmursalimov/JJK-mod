package com.jjkfruits.network;

import com.jjkfruits.JJKFruits;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> client: a full-screen flash or a camera shake. */
public record ScreenFxPayload(int kind, int color, float strength, int ticks) implements CustomPacketPayload {
    public static final int FLASH = 0;
    public static final int SHAKE = 1;

    public static final Type<ScreenFxPayload> TYPE = new Type<>(JJKFruits.id("screen_fx"));
    public static final StreamCodec<ByteBuf, ScreenFxPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, ScreenFxPayload::kind,
        ByteBufCodecs.INT, ScreenFxPayload::color,
        ByteBufCodecs.FLOAT, ScreenFxPayload::strength,
        ByteBufCodecs.VAR_INT, ScreenFxPayload::ticks,
        ScreenFxPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
