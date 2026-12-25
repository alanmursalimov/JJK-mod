package com.jjkfruits.chars.inumaki;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.sukuna.boss.SukunaShadow;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The voice. A command is said out loud (chat, a big title, a layered deep distorted voice), travels out as expanding
 * rings of sound with cursed glyphs in them, and hits every living thing in an 80 degree cone in front of Inumaki for
 * 30 blocks. While sneaking the voice goes out in all directions instead (360 degrees, 14 blocks). It builds throat strain.
 */
final class InumakiVoice {
    static final double RANGE = 30.0;
    /** Half of the 80 degree cone. */
    static final double HALF_CONE_DEG = 40.0;
    static final double COS_HALF_CONE = Math.cos(Math.toRadians(HALF_CONE_DEG));
    /** Sneaking: every direction, this radius. */
    static final double AROUND_RANGE = 14.0;
    /** Player var: throat strain, 0-100. */
    static final String STRAIN = "inumaki.strain";
    /** Player var: game time until which Inumaki cannot speak (after a cough of blood). */
    static final String MUTE_UNTIL = "inumaki.mute_until";
    static final int MUTE_TICKS = 20 * 20;
    static final int STRAIN_MAX = 100;
    /** Strain eases by this much per second. */
    static final double RECOVERY_PER_SECOND = 2.0;
    /** Throat syrup (a honey bottle) clears this much strain. */
    static final double SYRUP_RELIEF = 50.0;

    static final int VOICE_PURPLE = 0xA060FF;
    static final int VOICE_DARK = 0x1A0A2A;

    private InumakiVoice() {
    }

    /** Players and bosses: higher strain cost, and half the effect strength. */
    static boolean isPlayerOrBoss(LivingEntity e) {
        return e instanceof Player || e instanceof EnderDragon || e instanceof WitherBoss || e instanceof Warden || e instanceof SukunaShadow
            || e instanceof com.jjkfruits.curse.CurseBase curse && curse.grade() == com.jjkfruits.curse.CurseGrade.SPECIAL;
    }

    /** Every entity of the type in the voice's reach (cone ahead, or all around), except the speaker. */
    static <T extends Entity> List<T> area(ServerPlayer speaker, boolean around, Class<T> type, Predicate<T> filter) {
        Vec3 eye = speaker.getEyePosition();
        Vec3 look = speaker.getLookAngle().normalize();
        double reach = around ? AROUND_RANGE : RANGE;
        List<T> out = new ArrayList<>();
        for (T e : speaker.level().getEntitiesOfClass(type, new AABB(eye, eye).inflate(reach),
                t -> t != speaker && !t.isRemoved() && !t.isSpectator() && filter.test(t))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > reach || dist < 1.0E-3) {
                continue;
            }
            if (around || to.scale(1.0 / dist).dot(look) >= COS_HALF_CONE) {
                out.add(e);
            }
        }
        return out;
    }

    static List<LivingEntity> victims(ServerPlayer speaker, boolean around) {
        return area(speaker, around, LivingEntity.class, LivingEntity::isAlive);
    }

    /**
     * Says the line: chat in Inumaki's colour, a big title for the caster and every player hit, the layered voice, the
     * rings of sound, screen flash and shake for hit players.
     */
    static void speak(ServerPlayer speaker, String line, List<LivingEntity> victims, boolean around) {
        ServerLevel level = (ServerLevel) speaker.level();
        int color = Sorcerer.INUMAKI.color;
        Component text = Component.translatable("speech.jjkfruits.inumaki." + line);
        Vec3 mouth = speaker.getEyePosition().add(speaker.getLookAngle().scale(0.4)).add(0, -0.2, 0);
        Component chat = Component.literal("<Inumaki> ").withColor(color).append(text.copy().withColor(color));
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(mouth) < 80.0 * 80.0) {
                p.sendSystemMessage(chat);
            }
        }
        Component big = text.copy().withColor(0xC9B8FF);
        showTitle(speaker, big);
        for (LivingEntity v : victims) {
            if (v instanceof ServerPlayer sp) {
                showTitle(sp, big);
                FX.flash(sp, 0x7A3CFF, 0.6F, 12);
                FX.shake(sp, 0.9F, 16);
                level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.PLAYERS, 0.7F, 1.3F);
            }
        }
        FX.shake(speaker, 0.3F, 8);
        FX.shakeAround(level, mouth, 20, 0.35F, 8);

        // The voice: two horns a hair apart (a beating, distorted tone) over a deep voice and a thud.
        level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value(), SoundSource.PLAYERS, 3.0F, 0.5F);
        level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(3).value(), SoundSource.PLAYERS, 2.5F, 0.53F);
        FX.sound(level, mouth, ModSounds.VOICE_LOW, 2.5F, 0.6F);
        FX.sound(level, mouth, ModSounds.BURST, 1.0F, 0.7F);
        if (around) { // everyone this far away hears it
            Vfx.wave(level, speaker.position(), (float) AROUND_RANGE, color, 12);
        }

        FX.burst(level, ParticleTypes.ENCHANT, mouth.add(speaker.getLookAngle().scale(0.8)), 20, 0.5, 0.6);
        FX.burst(level, ParticleTypes.END_ROD, mouth.add(speaker.getLookAngle().scale(1.2)), 8, 0.3, 0.1);
        InumakiTasks.add(new InumakiTasks.Wave(level, mouth, speaker.getLookAngle(), around));
    }

    private static void showTitle(ServerPlayer p, Component text) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(2, 24, 10));
        p.connection.send(new ClientboundSetTitleTextPacket(text));
    }

    /** Marks one victim: cursed glyphs and dark energy burst around the body. */
    static void mark(ServerLevel level, LivingEntity v) {
        Vec3 c = v.position().add(0, v.getBbHeight() * 0.5, 0);
        FX.burst(level, ParticleTypes.ENCHANT, c, 26, Math.max(0.5, v.getBbWidth() * 0.6), 0.5);
        Vfx.burst(level, c, Math.max(1.2F, v.getBbHeight() * 0.8F), Sorcerer.INUMAKI.color, 10);
    }

    /** Adds throat strain. At 100 Inumaki coughs blood (6 damage) and cannot speak for 20 seconds. */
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
            speaker.sendOverlayMessage(Component.translatable("message.jjkfruits.inumaki.cough").withColor(0xFF4040));
        } else {
            speaker.sendOverlayMessage(strainBar(strain));
        }
        data.setVar(STRAIN, strain);
    }

    /** "Throat strain [||||||....] 60%": the bar goes from his colour to gold to red. */
    static Component strainBar(double strain) {
        int cells = 20;
        int filled = (int) Math.round(strain / STRAIN_MAX * cells);
        int color = strain >= 75 ? 0xFF4040 : strain >= 45 ? 0xFFC040 : Sorcerer.INUMAKI.color;
        StringBuilder bar = new StringBuilder();
        for (int i = 0; i < cells; i++) {
            bar.append(i < filled ? '|' : '.');
        }
        return Component.translatable("message.jjkfruits.inumaki.strain", bar.toString(), (int) strain).withColor(color);
    }
}
