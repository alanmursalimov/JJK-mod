package com.jjkfruits.chars.mahito;

import com.jjkfruits.JJKFruits;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

/** Mahito's own damage type (data/jjkfruits/damage_type/mahito_soul.json): hits the soul, ignores armor. */
public final class MahitoKeys {
    public static final ResourceKey<DamageType> SOUL = ResourceKey.create(Registries.DAMAGE_TYPE, JJKFruits.id("mahito_soul"));
    /**
     * Self-Embodiment of Perfection: the body bursting after its soul was reshaped (data/jjkfruits/damage_type/
     * mahito_burst.json). Unlike {@link #SOUL} armor and Protection reduce it; it bypasses shields.
     */
    public static final ResourceKey<DamageType> BURST = ResourceKey.create(Registries.DAMAGE_TYPE, JJKFruits.id("mahito_burst"));

    /** Persistent player variables (CursedData vars). */
    public static final String TOUCH_UNTIL = "mahito.touch_until";
    public static final String BLADE = "mahito.blade";
    public static final String TRUE_UNTIL = "mahito.true_until";

    private MahitoKeys() {
    }
}
