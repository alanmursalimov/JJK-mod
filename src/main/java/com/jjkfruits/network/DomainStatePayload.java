package com.jjkfruits.network;

import com.jjkfruits.JJKFruits;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server -> client: a domain opened, finished building, started to collapse or closed. Only for looks: the client
 * never decides anything from it.
 *
 * @param id       number of the domain, unique while the server runs
 * @param visual   which look to draw (Domain.visualId)
 * @param casterId entity id of the caster, -1 if it is not in the level
 * @param center   centre of the sphere (the caster's feet when it was cast)
 * @param barrier  closed domain with a shell; false: open domain
 * @param since    game time at which the phase started
 */
public record DomainStatePayload(int id, String visual, int casterId, Vec3 center, float radius, boolean barrier, Phase phase, long since, int color)
    implements CustomPacketPayload {

    public enum Phase { BUILD, OPEN, COLLAPSE, CLOSED }

    public static final Type<DomainStatePayload> TYPE = new Type<>(JJKFruits.id("domain_state"));
    public static final StreamCodec<FriendlyByteBuf, DomainStatePayload> CODEC = CustomPacketPayload.codec(DomainStatePayload::write, DomainStatePayload::new);

    private DomainStatePayload(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readUtf(64), buf.readInt(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readFloat(),
            buf.readBoolean(), buf.readEnum(Phase.class), buf.readVarLong(), buf.readInt());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.id);
        buf.writeUtf(this.visual, 64);
        buf.writeInt(this.casterId);
        buf.writeDouble(this.center.x);
        buf.writeDouble(this.center.y);
        buf.writeDouble(this.center.z);
        buf.writeFloat(this.radius);
        buf.writeBoolean(this.barrier);
        buf.writeEnum(this.phase);
        buf.writeVarLong(this.since);
        buf.writeInt(this.color);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
