package com.jjkfruits.core;

import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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

    /**
     * Cursed Energy Infusion: a toggle. Cursed energy flows through the held weapon: +60% and +4 melee damage, 40 CE
     * per hit and a small drain while on. See {@link CursedInfusion}.
     */
    public static final Technique CURSED_ENERGY_INFUSION = Techniques.register(new Technique("cursed_energy_infusion", Sorcerer.SHARED) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 50.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 20;
        }

        @Override
        public boolean isToggle() {
            return true;
        }

        @Override
        public boolean isToggledOn(CursedData data) {
            return CursedInfusion.isOn(data);
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            boolean on = !CursedInfusion.isOn(data);
            CursedInfusion.set(player, data, on);
            ServerLevel level = (ServerLevel) player.level();
            if (on) {
                int color = CursedInfusion.color(data);
                FX.burst(level, FX.dust(color, 0x0B0B2E, 1.2F), player.position().add(0, 1, 0), 30, 0.4, 0.04);
                FX.burst(level, ParticleTypes.SOUL_FIRE_FLAME, player.position().add(0, 1, 0), 12, 0.35, 0.03);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.5F, 0.6F);
                player.sendOverlayMessage(Component.translatable(CursedInfusion.holdsWeapon(player)
                    ? "message.jjkfruits.infusion_on" : "message.jjkfruits.infusion_on_no_weapon").withColor(color));
            } else {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.4F);
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.infusion_off").withStyle(net.minecraft.ChatFormatting.GRAY));
            }
            return true;
        }
    });

    private SharedTechniques() {
    }

    /**
     * Whether the player has cursed energy at all: any fruit but Toji's (Heavenly Restriction), or a borrowed power
     * (Hakari's jackpot). The shared techniques (Reverse Cursed Technique, Infusion) need this.
     */
    public static boolean hasCursedEnergy(CursedData data) {
        if (!data.isSorcerer()) {
            return false;
        }
        if (!data.hasAny() && data.borrowed().isEmpty()) {
            return true; // a new sorcerer: energy, but no technique of their own yet
        }
        for (Sorcerer s : data.owned()) {
            if (s != Sorcerer.TOJI) {
                return true;
            }
        }
        for (Sorcerer s : data.borrowed()) {
            if (s != Sorcerer.TOJI) {
                return true;
            }
        }
        return false;
    }

    public static void init() {
    }
}
