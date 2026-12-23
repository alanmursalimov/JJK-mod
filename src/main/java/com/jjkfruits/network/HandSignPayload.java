package com.jjkfruits.network;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.Sorcerer;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server -> client: this entity forms the hand sign of a character's domain for {@code ticks} ticks from now.
 * 0 ticks: the sign was broken off. Only for looks.
 */
public record HandSignPayload(int entityId, Sorcerer sign, int ticks) implements CustomPacketPayload {
    public static final Type<HandSignPayload> TYPE = new Type<>(JJKFruits.id("hand_sign"));
    public static final StreamCodec<FriendlyByteBuf, HandSignPayload> CODEC = CustomPacketPayload.codec(
        (p, buf) -> {
            buf.writeVarInt(p.entityId);
            buf.writeEnum(p.sign);
            buf.writeVarInt(p.ticks);
        },
        buf -> new HandSignPayload(buf.readVarInt(), buf.readEnum(Sorcerer.class), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
