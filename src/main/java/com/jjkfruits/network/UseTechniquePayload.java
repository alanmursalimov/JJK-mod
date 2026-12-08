package com.jjkfruits.network;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: use the technique with this id (also used for toggles and domains). */
public record UseTechniquePayload(String techniqueId) implements CustomPacketPayload {
    public static final Type<UseTechniquePayload> TYPE = new Type<>(JJKFruits.id("use_technique"));
    public static final StreamCodec<ByteBuf, UseTechniquePayload> CODEC =
        ByteBufCodecs.stringUtf8(64).map(UseTechniquePayload::new, UseTechniquePayload::techniqueId);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UseTechniquePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Technique t = Techniques.get(payload.techniqueId());
            if (t != null) {
                CursedPowers.tryUse(player, t);
            }
        }
    }
}
