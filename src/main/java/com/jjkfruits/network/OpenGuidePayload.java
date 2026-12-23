package com.jjkfruits.network;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.jjkfruits.JJKFruits;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server -> client: open (or refresh) the guide book.
 *
 * @param holders power key ({@code Sorcerer#key()}) -> name of the player who holds it; missing = free
 * @param party   names of the player's party members, the player included
 */
public record OpenGuidePayload(Map<String, String> holders, List<String> party) implements CustomPacketPayload {
    public static final Type<OpenGuidePayload> TYPE = new Type<>(JJKFruits.id("open_guide"));
    public static final StreamCodec<ByteBuf, OpenGuidePayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8), p -> new HashMap<>(p.holders),
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), OpenGuidePayload::party,
        OpenGuidePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
