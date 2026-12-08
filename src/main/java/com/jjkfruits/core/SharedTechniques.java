package com.jjkfruits.core;

import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Techniques every sorcerer has. */
public final class SharedTechniques {
    /** Reverse Cursed Technique: positive energy heals the body completely and clears harmful effects. */
    public static final Technique REVERSE_CURSED_TECHNIQUE = Techniques.register(new Technique("reverse_cursed_technique", Sorcerer.SHARED) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 250.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 20 * 15;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            if (player.getHealth() >= player.getMaxHealth() && player.getActiveEffects().stream().noneMatch(e -> e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)) {
                return false;
            }
            player.setHealth(player.getMaxHealth());
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1, false, false, true));
            player.getActiveEffects().stream()
                .filter(e -> e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                .map(MobEffectInstance::getEffect).toList()
                .forEach(player::removeEffect);
            player.clearFire();
            ServerLevel level = (ServerLevel) player.level();
            FX.sphere(level, FX.dust(0xFFFFFF, 1.0F), player.position().add(0, 1, 0), 1.2, 50, false);
            FX.burst(level, ParticleTypes.HAPPY_VILLAGER, player.position().add(0, 1, 0), 15, 0.5, 0.0);
            FX.burst(level, ParticleTypes.END_ROD, player.position().add(0, 1, 0), 20, 0.4, 0.05);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.6F);
            return true;
        }
    });

    private SharedTechniques() {
    }

    public static void init() {
    }
}
