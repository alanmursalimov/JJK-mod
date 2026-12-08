package com.jjkfruits.core;

import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Standard "you ate a fruit" handling for the newer characters: grants the power and plays particles, sounds and
 * the title. Lang keys needed: title.jjkfruits.&lt;key&gt; and subtitle.jjkfruits.&lt;key&gt; (key = Sorcerer#key()).
 * Use as the fruit's onEaten: {@code (player, stack) -> FruitFanfare.eat(player, Sorcerer.TODO)}.
 */
public final class FruitFanfare {
    private FruitFanfare() {
    }

    public static void eat(ServerPlayer player, Sorcerer s) {
        CursedPowers.grant(player, s);
        ServerLevel level = (ServerLevel) player.level();
        Vec3 c = player.position().add(0, 1, 0);
        FX.explode(level, FX.dust(s.color, 2.5F), c, 120, 0.9);
        FX.sphere(level, FX.dust(s.color, 1.5F), c, 2.5, 120, false);
        FX.burst(level, ParticleTypes.END_ROD, c, 60, 0.6, 0.15);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.5F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8F, 1.2F);
        FX.flash(player, s.color, 0.7F, 30);
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.jjkfruits." + s.key()).withColor(s.color)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("subtitle.jjkfruits." + s.key()).withColor(0xDDDDDD)));
        player.sendSystemMessage(Component.translatable("message.jjkfruits.controls").withStyle(ChatFormatting.GRAY));
    }
}
