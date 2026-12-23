package com.jjkfruits.story;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;

/** Lines spoken in the world. Text: speech.jjkfruits.&lt;key&gt;. */
public final class Speech {
    private Speech() {
    }

    /** Everyone within range reads it. */
    public static void say(Entity speaker, int color, String key, double range) {
        if (speaker.level() instanceof ServerLevel level) {
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(speaker) < range * range) {
                    whisper(p, speaker.getDisplayName(), color, key);
                }
            }
        }
    }

    /** Only this player hears it. */
    public static void whisper(ServerPlayer player, Component speaker, int color, String key) {
        PacketDistributor.sendToPlayer(player, new SpeechPayload(speaker, Component.translatable("speech.jjkfruits." + key), color));
    }
}
