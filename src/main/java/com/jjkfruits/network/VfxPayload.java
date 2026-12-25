package com.jjkfruits.network;

import com.jjkfruits.JJKFruits;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server -> client: one drawn effect, see {@link com.jjkfruits.util.Vfx}. {@code to}: the other end relative to
 * {@code at}; for everything that flies its motion per tick, for ARC yaw, pitch and roll in degrees, for SHUTTER the way
 * from the middle to one of the two shutters, for BOW where it aims. {@code size}: radius, width or scale.
 */
public record VfxPayload(Kind kind, Vec3 at, Vec3 to, float size, int color, int ticks) implements CustomPacketPayload {
    public enum Kind {
        ARC, CUT, BEAM, BOLT, ORB, WAVE, BURST, MARK, LANE, ARROW, BOW, SHUTTER, INSECT, DISK;

        /** Moves on by itself; sent again close by, the one that is already there lives on. */
        public boolean flies() {
            return this == ORB || this == ARROW || this == INSECT || this == DISK;
        }

        /** Warnings tell the player where a blow will land: they are drawn whatever the settings say. */
        public boolean isWarning() {
            return this == MARK || this == LANE;
        }
    }

    public static final Type<VfxPayload> TYPE = new Type<>(JJKFruits.id("vfx"));
    public static final StreamCodec<FriendlyByteBuf, VfxPayload> CODEC = CustomPacketPayload.codec(
        (p, buf) -> {
            buf.writeEnum(p.kind);
            buf.writeDouble(p.at.x);
            buf.writeDouble(p.at.y);
            buf.writeDouble(p.at.z);
            buf.writeFloat((float) p.to.x);
            buf.writeFloat((float) p.to.y);
            buf.writeFloat((float) p.to.z);
            buf.writeFloat(p.size);
            buf.writeMedium(p.color);
            buf.writeVarInt(p.ticks);
        },
        buf -> new VfxPayload(buf.readEnum(Kind.class), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
            new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()), buf.readFloat(), buf.readUnsignedMedium(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
