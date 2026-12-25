package com.jjkfruits.chars.mahito;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** Mahito's techniques (Idle Transfiguration). Registration order = cycle order. */
public final class MahitoTechniques {
    /** The primed touch lasts 5 s. */
    public static final int TOUCH_TICKS = 20 * 5;
    /** Instant Spirit Body of Distorted Killing lasts 30 s. */
    public static final int TRUE_FORM_TICKS = 20 * 30;

    private MahitoTechniques() {
    }

    public static void init() {
        // Idle Transfiguration: prime your hand; the next hit reshapes the victim's soul.
        Techniques.register(new Technique("idle_transfiguration", Sorcerer.MAHITO) {
            @Override
            public float cost(ServerPlayer p, CursedData d) {
                return 150.0F;
            }

            @Override
            public int cooldown(ServerPlayer p, CursedData d) {
                return 20 * 4;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                long now = player.level().getGameTime();
                data.setVar(MahitoKeys.TOUCH_UNTIL, now + TOUCH_TICKS);
                ServerLevel level = (ServerLevel) player.level();
                Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(1.1)).add(0, -0.4, 0);
                Vfx.orb(level, hand, Vec3.ZERO, 0.22F, Sorcerer.MAHITO.color, 12);
                FX.burst(level, ParticleTypes.SCULK_SOUL, player.position().add(0, 1.2, 0), 8, 0.4, 0.05);
                FX.sound(level, hand, ModSounds.SOUL, 0.9F, 1.4F);
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.touch_primed").withStyle(ChatFormatting.DARK_GRAY));
                return true;
            }
        });

        // Body Repel / Self transfiguration: blade arms (toggle). Drains cursed energy while on.
        Techniques.register(new Technique("self_transfiguration", Sorcerer.MAHITO) {
            @Override
            public float cost(ServerPlayer p, CursedData d) {
                return 200.0F;
            }

            @Override
            public boolean isToggle() {
                return true;
            }

            @Override
            public boolean isToggledOn(CursedData data) {
                return data.getVar(MahitoKeys.BLADE, 0) > 0;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                boolean on = !isToggledOn(data);
                data.setVar(MahitoKeys.BLADE, on ? 1 : 0);
                CursedPowers.refresh(player);
                ServerLevel level = (ServerLevel) player.level();
                FX.burst(level, ParticleTypes.CRIMSON_SPORE, player.position().add(0, 1, 0), 20, 0.6, 0.1);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, on ? 0.6F : 1.2F);
                player.sendOverlayMessage(Component.translatable(on ? "message.jjkfruits.blade_on" : "message.jjkfruits.blade_off").withStyle(ChatFormatting.DARK_RED));
                return true;
            }
        });

        // Polymorphic Soul Isomer: a ball of compressed transfigured souls that bursts into four fragments.
        Techniques.register(new Technique("polymorphic_soul_isomer", Sorcerer.MAHITO) {
            @Override
            public float cost(ServerPlayer p, CursedData d) {
                return 180.0F;
            }

            @Override
            public int cooldown(ServerPlayer p, CursedData d) {
                return 20 * 3;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                Vec3 look = player.getLookAngle();
                Vec3 start = player.getEyePosition().add(look.scale(0.8));
                MahitoTasks.add(new MahitoTasks.SoulIsomerTask(player, start, look));
                return true;
            }
        });

        // Instant Spirit Body of Distorted Killing: the true form. Stronger for 30 s, heals from every hit taken.
        Techniques.register(new Technique("distorted_killing", Sorcerer.MAHITO) {
            @Override
            public float cost(ServerPlayer p, CursedData d) {
                return 500.0F;
            }

            @Override
            public int cooldown(ServerPlayer p, CursedData d) {
                return 20 * 60 * 8;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, TRUE_FORM_TICKS, 2, false, true, true));
                player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, TRUE_FORM_TICKS, 2, false, true, true));
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, TRUE_FORM_TICKS, 1, false, true, true));
                data.setVar(MahitoKeys.TRUE_UNTIL, player.level().getGameTime() + TRUE_FORM_TICKS);
                ServerLevel level = (ServerLevel) player.level();
                FX.explode(level, FX.dust(0x6E4A4A, 2.0F), player.position().add(0, 1, 0), 90, 0.9);
                FX.sphere(level, FX.dust(0xC8A088, 1.2F), player.position().add(0, 1, 0), 2.2, 90, false);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_EMERGE, SoundSource.PLAYERS, 1.2F, 0.7F);
                player.sendSystemMessage(Component.translatable("message.jjkfruits.mahito_true_form").withStyle(ChatFormatting.DARK_RED));
                return true;
            }
        });

        // Domain: Self-Embodiment of Perfection (cast with V).
        Techniques.register(new Technique("self_embodiment_of_perfection", Sorcerer.MAHITO) {
            @Override
            public float cost(ServerPlayer p, CursedData d) {
                return 600.0F;
            }

            @Override
            public int cooldown(ServerPlayer p, CursedData d) {
                return 20 * 60;
            }

            @Override
            public boolean isDomain() {
                return true;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                return FleshDomain.cast(player);
            }
        });
    }
}
