package com.jjkfruits.story;

import com.jjkfruits.JJKFruits;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> client: somebody says a line; shown as a subtitle. Colour is that of the speaker's name (0xRRGGBB). */
public record SpeechPayload(Component speaker, Component line, int color) implements CustomPacketPayload {
    public static final Type<SpeechPayload> TYPE = new Type<>(JJKFruits.id("speech"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SpeechPayload> CODEC = StreamCodec.composite(
        ComponentSerialization.STREAM_CODEC, SpeechPayload::speaker,
        ComponentSerialization.STREAM_CODEC, SpeechPayload::line,
        ByteBufCodecs.INT, SpeechPayload::color,
        SpeechPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
