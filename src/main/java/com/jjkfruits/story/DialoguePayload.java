package com.jjkfruits.story;

import java.util.List;

import com.jjkfruits.JJKFruits;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server -> client: show this part of a conversation, or end it when {@code talk} is empty. The line is the text
 * talk.jjkfruits.&lt;talk&gt; and every reply reply.jjkfruits.&lt;reply&gt;. The answer is the story action "say" with the reply's id.
 *
 * @param speaker entity id, for the portrait
 */
public record DialoguePayload(int speaker, Component name, int color, String talk, List<String> replies) implements CustomPacketPayload {
    public static final Type<DialoguePayload> TYPE = new Type<>(JJKFruits.id("dialogue"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DialoguePayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, DialoguePayload::speaker,
        ComponentSerialization.STREAM_CODEC, DialoguePayload::name,
        ByteBufCodecs.INT, DialoguePayload::color,
        ByteBufCodecs.STRING_UTF8, DialoguePayload::talk,
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), DialoguePayload::replies,
        DialoguePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
