package com.jjkfruits.chars.inumaki;

import java.util.ArrayList;
import java.util.List;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.sukuna.boss.SukunaShadow;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The voice: a command is said out loud (chat, title on the victims' screens, a megaphone sound), hits every living thing
 * in a 60 degree cone in front of Inumaki for 20 blocks, and builds throat strain.
 */
final class InumakiVoice {
    static final double RANGE = 20.0;
    /** Half of the 60 degree cone. */
    static final double COS_HALF_CONE = Math.cos(Math.toRadians(30.0));
    /** Player var: throat strain, 0-100. */
    static final String STRAIN = "inumaki.strain";
    /** Player var: game time until which Inumaki cannot speak (after a cough of blood). */
    static final String MUTE_UNTIL = "inumaki.mute_until";
    static final int MUTE_TICKS = 20 * 30;
    static final int STRAIN_MAX = 100;
    /** Throat syrup (a honey bottle) clears this much strain. */
    static final double SYRUP_RELIEF = 50.0;

    private InumakiVoice() {
    }

    /** Players and bosses: double strain cost, and half the effect duration. */
    static boolean isPlayerOrBoss(LivingEntity e) {
        return e instanceof Player || e instanceof EnderDragon || e instanceof WitherBoss || e instanceof Warden || e instanceof SukunaShadow;
    }

    /** Every living thing in the cone in front of the speaker, except the speaker. */
    static List<LivingEntity> cone(ServerPlayer speaker) {
        Vec3 eye = speaker.getEyePosition();
        Vec3 look = speaker.getLookAngle().normalize();
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : speaker.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, eye).inflate(RANGE),
                t -> t != speaker && t.isAlive() && !t.isSpectator())) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > RANGE || dist < 1.0E-3) {
                continue;
            }
            if (to.scale(1.0 / dist).dot(look) >= COS_HALF_CONE) {
                out.add(e);
            }
        }
        return out;
    }

    /** Says the line: broadcast in chat in Inumaki's colour, title on each victim's screen, a megaphone sound. */
    static void speak(ServerPlayer speaker, String line, List<LivingEntity> victims) {
        ServerLevel level = (ServerLevel) speaker.level();
        int color = Sorcerer.INUMAKI.color;
        Component text = Component.translatable("speech.jjkfruits.inumaki." + line);
        MinecraftServer server = level.getServer();
        server.getPlayerList().broadcastSystemMessage(
            Component.literal("<Inumaki> ").withColor(color).append(text.copy().withColor(color)), false);
        for (LivingEntity v : victims) {
            if (v instanceof ServerPlayer sp) {
                sp.connection.send(new ClientboundSetTitlesAnimationPacket(4, 30, 10));
                sp.connection.send(new ClientboundSetTitleTextPacket(text.copy().withColor(color)));
            }
        }
        Vec3 mouth = speaker.getEyePosition();
        level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value(), SoundSource.PLAYERS, 2.0F, 0.6F);
        FX.ring(level, FX.dust(color, 1.0F), mouth, speaker.getLookAngle(), 0.8, 14, 0.0);
        FX.burst(level, ParticleTypes.END_ROD, mouth.add(speaker.getLookAngle().scale(1.2)), 8, 0.3, 0.1);
    }

    /** Adds throat strain. At 100 Inumaki coughs blood (6 damage) and cannot speak for 30 seconds. */
    static void addStrain(ServerPlayer speaker, CursedData data, int amount) {
        double strain = Math.min(STRAIN_MAX, data.getVar(STRAIN, 0.0) + amount);
        if (strain >= STRAIN_MAX) {
            ServerLevel level = (ServerLevel) speaker.level();
            Vec3 mouth = speaker.getEyePosition();
            FX.burst(level, FX.dust(0x8B0000, 1.2F), mouth, 30, 0.3, 0.06);
            level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1.0F, 0.6F);
            speaker.hurtServer(level, speaker.damageSources().source(InumakiContent.COUGH), 6.0F);
            data.setVar(MUTE_UNTIL, (double) (level.getGameTime() + MUTE_TICKS));
            strain = 0.0;
            speaker.sendOverlayMessage(Component.translatable("message.jjkfruits.inumaki.cough").withColor(Sorcerer.INUMAKI.color));
        } else {
            speaker.sendOverlayMessage(Component.translatable("message.jjkfruits.inumaki.strain", (int) strain).withColor(Sorcerer.INUMAKI.color));
        }
        data.setVar(STRAIN, strain);
    }
}
