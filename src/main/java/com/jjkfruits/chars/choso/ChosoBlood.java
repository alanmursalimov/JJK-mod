package com.jjkfruits.chars.choso;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Choso's blood is his health. Every blood technique is paid in hearts straight from the body (no armour, no
 * knockback, no invulnerability frames). A technique is refused when it would leave fewer than two hearts.
 */
final class ChosoBlood {
    /** Two hearts: the lowest health Choso can bleed down to. */
    static final float MIN_HEALTH = 4.0F;

    private ChosoBlood() {
    }

    static boolean canSpend(ServerPlayer player, float hp) {
        return player.isCreative() || player.getHealth() - hp >= MIN_HEALTH;
    }

    static void refuse(ServerPlayer player) {
        player.sendOverlayMessage(Component.translatable("message.jjkfruits.choso.no_blood").withStyle(ChatFormatting.DARK_RED));
    }

    /** Pays {@code hp} from the body and drips a little blood. The caller checks {@link #canSpend} first. */
    static void spend(ServerPlayer player, float hp) {
        if (!player.isCreative()) {
            player.setHealth(Math.max(MIN_HEALTH, player.getHealth() - hp));
        }
        ServerLevel level = (ServerLevel) player.level();
        Vec3 chest = player.position().add(0, 1.0, 0);
        FX.burst(level, FX.dust(0x8B0010, 0.9F), chest, 8, 0.3, 0.05);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 0.6F, 0.7F);
    }

    static void setVar(ServerPlayer player, String key, double value) {
        CursedData.get(player).setVar(key, value);
    }
}
