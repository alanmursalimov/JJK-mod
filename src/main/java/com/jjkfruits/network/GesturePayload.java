package com.jjkfruits.network;

import com.jjkfruits.JJKFruits;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server -> client: this entity moves its arms for a technique for {@code ticks} ticks from now, with the light that belongs
 * to it at the hands. 0 ticks: it was broken off. Only for looks.
 */
public record GesturePayload(int entityId, Gesture gesture, int ticks) implements CustomPacketPayload {
    public enum Gesture {
        /** One finger up, Red and Blue circle above it and become Purple, then the arm comes down to where he looks. */
        PURPLE,
        /** A bow of fire is drawn between the hands. */
        FLAME_BOW,
        /** The arm swings out from the other shoulder and lets go of a disk. */
        DISK_THROW
    }

    /** When Red and Blue meet, when the arm starts to come down and when it is there: shares of the time. */
    public static final float PURPLE_MEET = 0.58F;
    public static final float PURPLE_DOWN = 0.70F;
    public static final float PURPLE_AIMED = 0.90F;

    public static final Type<GesturePayload> TYPE = new Type<>(JJKFruits.id("gesture"));
    public static final StreamCodec<FriendlyByteBuf, GesturePayload> CODEC = CustomPacketPayload.codec(
        (p, buf) -> {
            buf.writeVarInt(p.entityId);
            buf.writeEnum(p.gesture);
            buf.writeVarInt(p.ticks);
        },
        buf -> new GesturePayload(buf.readVarInt(), buf.readEnum(Gesture.class), buf.readVarInt()));

    /** To everybody who sees the entity, and to the player himself. */
    public static void send(LivingEntity who, Gesture gesture, int ticks) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(who, new GesturePayload(who.getId(), gesture, ticks));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
