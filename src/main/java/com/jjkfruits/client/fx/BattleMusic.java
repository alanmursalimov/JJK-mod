package com.jjkfruits.client.fx;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.boss.Duelist;
import com.jjkfruits.boss.Role;
import com.jjkfruits.boss.TalkingBoss;
import com.jjkfruits.chars.hakari.HakariSounds;
import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.world.Site;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Chooses the music once a second from what is going on around the player, and fades from one piece to the next. */
public final class BattleMusic {
    private static final int CHECK = 20;
    private static final float FADE = 1.0F / 40;
    /** A fight may be out of sight this long (a boss that teleports, the pause between two waves) before its music ends. */
    private static final int LINGER = 160;
    /** One round of a quiet piece, all are about this long; then a pause. */
    private static final int ROUND = 96 * 20;
    private static final int PAUSE = 60 * 20;

    private static final double BOSS_RANGE = 48;
    private static final double CURSE_RANGE = 32;
    private static final double TALK_RANGE = 24;

    /** From weak to strong: a stronger piece takes over at once, a weaker one waits for {@link #LINGER}. */
    private enum Theme {
        ACADEMY(ModSounds.MUSIC_ACADEMY), NIGHT(ModSounds.MUSIC_NIGHT), SORROW(ModSounds.MUSIC_SORROW),
        BATTLE(ModSounds.MUSIC_BATTLE), BOSS(ModSounds.MUSIC_BOSS), KING(ModSounds.MUSIC_KING);

        final DeferredHolder<SoundEvent, SoundEvent> sound;

        Theme(DeferredHolder<SoundEvent, SoundEvent> sound) {
            this.sound = sound;
        }

        /** Plays now and then instead of all the time. */
        boolean quiet() {
            return this == ACADEMY || this == NIGHT;
        }
    }

    private static final Map<Theme, Track> TRACKS = new EnumMap<>(Theme.class);
    private static @Nullable ClientLevel level;
    private static @Nullable Theme fight;
    private static int fightSeen;
    /** The quiet piece of this place, and the ticks left of its round (above 0) or of the pause after it (below 0). */
    private static @Nullable Theme place;
    private static int round;
    private static @Nullable SoundInstance hakari;

    private BattleMusic() {
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(SelectMusicEvent.class, e -> {
            if (!TRACKS.isEmpty() || level != null && level.dimension() == Site.LEVEL) {
                e.setMusic(null); // stops the game's own music
            }
        });
        NeoForge.EVENT_BUS.addListener(PlaySoundEvent.class, e -> {
            if (e.getSound() != null && e.getSound().getIdentifier().equals(HakariSounds.THEME_ID)) {
                hakari = e.getSound();
            }
        });
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (level != mc.level) {
            level = mc.level;
            TRACKS.values().forEach(mc.getSoundManager()::stop);
            TRACKS.clear();
            fight = null;
            place = null;
        }
        LocalPlayer player = mc.player;
        if (level == null || player == null || mc.isPaused()) {
            return;
        }
        if (level.getGameTime() % CHECK == 0 || level.tickRateManager().isFrozen() && player.tickCount % CHECK == 0) {
            play(mc, choose(mc, level, player));
        }
    }

    private static @Nullable Theme choose(Minecraft mc, ClientLevel in, LocalPlayer player) {
        List<CurseBase> near = in.getEntitiesOfClass(CurseBase.class, player.getBoundingBox().inflate(BOSS_RANGE), CurseBase::isAlive);
        Theme seen = null;
        boolean talk = false;
        for (CurseBase c : near) {
            double distance = c.distanceTo(player);
            Theme t = null;
            if (c instanceof TalkingBoss boss) {
                if (boss.isFighting() && distance < BOSS_RANGE) {
                    t = boss instanceof Duelist d && (d.role() == Role.HOLLOW_KING || d.role() == Role.PAPER_EATER) ? Theme.KING : Theme.BOSS;
                }
                talk |= boss instanceof Duelist && boss.isWaiting() && distance < TALK_RANGE;
            } else if (c.isStaged() && !c.isBound() && distance < CURSE_RANGE) {
                t = Theme.BATTLE;
            }
            if (t != null && (seen == null || t.compareTo(seen) > 0)) {
                seen = t;
            }
        }
        if (seen != null && (fight == null || seen.compareTo(fight) >= 0)) {
            fight = seen;
            fightSeen = 0;
        } else if (fight != null && (fightSeen += CHECK) >= LINGER) {
            fight = seen;
            fightSeen = 0;
        }
        if (hakari != null) {
            if (mc.getSoundManager().isActive(hakari)) {
                return null;
            }
            hakari = null;
        }
        if (fight != null) {
            round = Math.min(round, -PAUSE / 2); // let the ears rest after it
            return fight;
        }
        return talk ? Theme.SORROW : quiet(in, player);
    }

    private static @Nullable Theme quiet(ClientLevel in, LocalPlayer player) {
        Theme here = in.dimension() != Site.LEVEL ? null : Site.at(in, player.blockPosition()) == Site.CAMPUS ? Theme.ACADEMY : Theme.NIGHT;
        if (here != place) {
            place = here;
            round = -5 * CHECK;
        }
        if (here == null) {
            return null;
        }
        if (round > 0) {
            round -= CHECK;
            if (round <= 0) {
                round = -PAUSE - in.getRandom().nextInt(PAUSE);
            }
        } else {
            round += CHECK;
            if (round >= 0) {
                round = ROUND;
            }
        }
        return round > 0 ? here : null;
    }

    private static void play(Minecraft mc, @Nullable Theme wanted) {
        // finished, or stopped by somebody else (/stopsound, a changed sound device): the wanted one starts again
        TRACKS.values().removeIf(t -> t.isStopped() || !mc.getSoundManager().isActive(t));
        TRACKS.forEach((theme, track) -> track.on = theme == wanted);
        if (wanted != null && !TRACKS.containsKey(wanted)) {
            Track track = new Track(wanted.sound.get(), wanted.quiet() ? 0.8F : 1.0F);
            TRACKS.put(wanted, track);
            mc.getSoundManager().play(track);
        }
    }

    /** One looping, streamed piece, heard the same everywhere. */
    private static final class Track extends AbstractTickableSoundInstance {
        private final float full;
        private boolean on = true;

        Track(SoundEvent sound, float full) {
            super(sound, SoundSource.MUSIC, RandomSource.create());
            this.full = full;
            this.looping = true;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.volume = 0.01F;
        }

        @Override
        public void tick() {
            this.volume = Mth.approach(this.volume, this.on ? this.full : 0.0F, FADE);
            if (this.volume <= 0.0F) {
                this.stop();
            }
        }
    }
}
