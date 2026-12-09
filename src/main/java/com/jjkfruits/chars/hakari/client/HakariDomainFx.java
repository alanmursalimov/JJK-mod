package com.jjkfruits.chars.hakari.client;

import com.jjkfruits.chars.hakari.HakariDomainPayload;
import com.jjkfruits.chars.hakari.HakariSounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * Client side of Idle Death Gamble: while inside the domain the theme loops (the pachinko machines themselves are
 * entities, see BingoMachineRenderer). The server keeps sending {@link HakariDomainPayload}; silence for 1.5 s counts
 * as "left", and the song fades out.
 */
final class HakariDomainFx {
    /** Ticks of silence before the song fades (long enough that a quick retry keeps it playing). */
    private static final int KEEP_ALIVE = 50;
    private static final int JACKPOT_TICKS = 140;
    private static final int JACKPOT_FADE_TICKS = 60;

    private static int mode = HakariDomainPayload.OFF;
    private static int timeout;
    private static int jackpotLeft;
    private static ThemeSound music;
    private static boolean musicTried;

    private HakariDomainFx() {
    }

    static void receive(HakariDomainPayload p) {
        switch (p.mode()) {
            case HakariDomainPayload.OFF -> {
                mode = HakariDomainPayload.OFF;
                timeout = 0;
                jackpotLeft = 0;
                // the server also sends a stop-sound packet; stop our own instance right away as well
                if (music != null) {
                    Minecraft.getInstance().getSoundManager().stop(music);
                    music = null;
                }
            }
            case HakariDomainPayload.JACKPOT -> {
                mode = HakariDomainPayload.JACKPOT;
                jackpotLeft = JACKPOT_TICKS;
            }
            default -> {
                if (mode != HakariDomainPayload.JACKPOT) {
                    mode = p.mode();
                    timeout = KEEP_ALIVE;
                }
            }
        }
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            mode = HakariDomainPayload.OFF;
            music = null;
            musicTried = false;
            return;
        }
        if (mode == HakariDomainPayload.JACKPOT) {
            if (--jackpotLeft <= 0) {
                mode = HakariDomainPayload.OFF;
            }
        } else if (mode != HakariDomainPayload.OFF && --timeout <= 0) {
            mode = HakariDomainPayload.OFF;
        }
        boolean active = mode != HakariDomainPayload.OFF;

        if (active) {
            if (music == null && !musicTried) {
                musicTried = true;
                // silence the vanilla background music so the two songs do not overlap
                mc.getSoundManager().stop(null, SoundSource.MUSIC);
                music = new ThemeSound();
                mc.getSoundManager().play(music);
            }
            if (mode == HakariDomainPayload.JACKPOT && jackpotLeft <= JACKPOT_FADE_TICKS && music != null) {
                music.fadeOut();
            }
        } else {
            if (music != null) {
                music.fadeOut();
                music = null;
            }
            musicTried = false;
        }
    }

    // ---- music ----------------------------------------------------------------------------------------------

    /** The looping, streamed domain theme: plays at full volume wherever the player is, fades in and out. */
    private static final class ThemeSound extends AbstractTickableSoundInstance {
        private boolean fading;
        private boolean started;

        ThemeSound() {
            super(HakariSounds.THEME.get(), SoundSource.MUSIC, RandomSource.create());
            this.looping = true;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.volume = 0.05F;
        }

        void fadeOut() {
            this.fading = true;
        }

        @Override
        public void tick() {
            if (this.fading) {
                this.volume -= 1.0F / JACKPOT_FADE_TICKS; // about 3 s from full volume
                if (this.volume <= 0.0F) {
                    this.volume = 0.0F;
                    stop();
                }
            } else if (!this.started) {
                this.volume = Math.min(1.0F, this.volume + 0.1F);
                this.started = this.volume >= 1.0F;
            }
        }
    }
}
