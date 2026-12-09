package com.jjkfruits.chars.hakari;

import com.jjkfruits.JJKFruits;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server -> client: the player is (or is no longer) inside Idle Death Gamble. The server repeats the message every
 * half second while the domain is open; the client treats silence for 1.5 s as "left".
 */
public record HakariDomainPayload(int mode) implements CustomPacketPayload {
    /** Left the domain / it closed: the song stops. */
    public static final int OFF = 0;
    /** Inside the open domain. */
    public static final int ON = 1;
    /** Inside, and a slot spin is running. */
    public static final int ROLL = 2;
    /** Jackpot (the dance): the song plays on a little and then fades out on its own. */
    public static final int JACKPOT = 3;

    public static final Type<HakariDomainPayload> TYPE = new Type<>(JJKFruits.id("hakari_domain"));
    public static final StreamCodec<ByteBuf, HakariDomainPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, HakariDomainPayload::mode,
        HakariDomainPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void send(ServerPlayer player, int mode) {
        if (player.connection != null && player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(player, new HakariDomainPayload(mode));
        }
    }
}
