package com.jjkfruits.network;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.start.StoryActions;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: a button on the start screen or in the guide book. Every action is checked in {@link StoryActions}. */
public record StoryActionPayload(String action, String arg) implements CustomPacketPayload {
    public static final Type<StoryActionPayload> TYPE = new Type<>(JJKFruits.id("story_action"));
    public static final StreamCodec<ByteBuf, StoryActionPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.stringUtf8(32), StoryActionPayload::action,
        ByteBufCodecs.stringUtf8(64), StoryActionPayload::arg,
        StoryActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StoryActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            StoryActions.handle(player, payload.action(), payload.arg());
        }
    }
}
