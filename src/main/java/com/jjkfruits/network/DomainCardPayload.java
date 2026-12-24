package com.jjkfruits.network;

import com.jjkfruits.JJKFruits;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> client: a domain opens nearby, show its name. */
public record DomainCardPayload(Component name, int color) implements CustomPacketPayload {
    public static final Type<DomainCardPayload> TYPE = new Type<>(JJKFruits.id("domain_card"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DomainCardPayload> CODEC = StreamCodec.composite(
        ComponentSerialization.TRUSTED_STREAM_CODEC, DomainCardPayload::name,
        ByteBufCodecs.INT, DomainCardPayload::color,
        DomainCardPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
