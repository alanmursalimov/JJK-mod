package com.jjkfruits.chars.toji;

import com.jjkfruits.JJKFruits;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;

/** Toji's own damage types (data/jjkfruits/damage_type/toji_*.json). */
public final class TojiKeys {
    public static final ResourceKey<DamageType> INVERTED_SPEAR = key("toji_inverted_spear");
    public static final ResourceKey<DamageType> PLAYFUL_CLOUD = key("toji_playful_cloud");
    public static final ResourceKey<DamageType> DASH = key("toji_dash");

    private TojiKeys() {
    }

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, JJKFruits.id(name));
    }
}
