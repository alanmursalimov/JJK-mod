package com.jjkfruits.chars.hakari;

import com.jjkfruits.JJKFruits;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Sound events of Hakari. The domain theme is played by the client as a looping stream (see HakariDomainFx);
 * the audio file itself is not shipped: drop your own at assets/jjkfruits/sounds/hakari/tucca_donka.ogg.
 */
public final class HakariSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, JJKFruits.MOD_ID);

    public static final Identifier THEME_ID = JJKFruits.id("hakari_domain_theme");
    public static final DeferredHolder<SoundEvent, SoundEvent> THEME = SOUNDS.register("hakari_domain_theme",
        () -> SoundEvent.createVariableRangeEvent(THEME_ID));

    private HakariSounds() {
    }
}
