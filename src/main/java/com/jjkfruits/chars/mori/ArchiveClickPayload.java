package com.jjkfruits.chars.mori;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedPowers;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: a click in the archive. It can only touch the sender's own scrolls; releasing is a normal technique use. */
public record ArchiveClickPayload(Action action, int scroll) implements CustomPacketPayload {
    public enum Action { SELECT, RELEASE, RECALL, RECALL_ALL, DISCARD }

    public static final Type<ArchiveClickPayload> TYPE = new Type<>(JJKFruits.id("archive_click"));
    public static final StreamCodec<ByteBuf, ArchiveClickPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT.map(i -> Action.values()[i], Action::ordinal), ArchiveClickPayload::action,
        ByteBufCodecs.VAR_INT, ArchiveClickPayload::scroll,
        ArchiveClickPayload::new);

    @Override
    public Type<ArchiveClickPayload> type() {
        return TYPE;
    }

    static void handle(ArchiveClickPayload click, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) {
            return;
        }
        Scrolls scrolls = Scrolls.get(player);
        Scroll s = scrolls.byId(click.scroll);
        if (click.action == Action.RECALL_ALL) {
            scrolls.recallAll(player);
        } else if (s != null) {
            switch (click.action) {
                case SELECT -> scrolls.select(player, s.id);
                case RELEASE -> {
                    if (!s.isOut()) {
                        scrolls.select(player, s.id);
                        boolean sneaking = player.isShiftKeyDown();
                        player.setShiftKeyDown(false); // sneaking would call everything back
                        CursedPowers.tryUse(player, MoriTechniques.RELEASE);
                        player.setShiftKeyDown(sneaking);
                    }
                }
                case RECALL -> scrolls.recall(player, s);
                default -> scrolls.remove(player, s);
            }
        }
    }
}
