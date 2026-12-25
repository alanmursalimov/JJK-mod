package com.jjkfruits.registry;

import com.jjkfruits.JJKFruits;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's own sounds and music (assets/jjkfruits/sounds.json). All of them are made by tools/audio, nothing is recorded. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, JJKFruits.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> SLASH = sound("slash");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLASH_BIG = sound("slash_big");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHOOSH = sound("whoosh");
    public static final DeferredHolder<SoundEvent, SoundEvent> IMPACT = sound("impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> IMPACT_HEAVY = sound("impact_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLACK_FLASH = sound("black_flash");
    /** Two seconds of rising power. */
    public static final DeferredHolder<SoundEvent, SoundEvent> CHARGE = sound("charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> BURST = sound("burst");
    public static final DeferredHolder<SoundEvent, SoundEvent> BEAM = sound("beam");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLUE = sound("blue");
    public static final DeferredHolder<SoundEvent, SoundEvent> RED = sound("red");
    public static final DeferredHolder<SoundEvent, SoundEvent> PURPLE = sound("purple");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE = sound("fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> THUNDER = sound("thunder");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOOD = sound("blood");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHADOW = sound("shadow");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE = sound("ice");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLAP = sound("clap");
    public static final DeferredHolder<SoundEvent, SoundEvent> SOUL = sound("soul");
    public static final DeferredHolder<SoundEvent, SoundEvent> TELEPORT = sound("teleport");
    public static final DeferredHolder<SoundEvent, SoundEvent> SIGN = sound("sign");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOMAIN_OPEN = sound("domain_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOMAIN_BREAK = sound("domain_break");
    public static final DeferredHolder<SoundEvent, SoundEvent> VOICE_LOW = sound("voice_low");
    public static final DeferredHolder<SoundEvent, SoundEvent> VOICE_HIGH = sound("voice_high");

    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_ACADEMY = sound("music.academy");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_NIGHT = sound("music.night");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_BATTLE = sound("music.battle");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_BOSS = sound("music.boss");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_KING = sound("music.king");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_SORROW = sound("music.sorrow");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(JJKFruits.id(name)));
    }
}
