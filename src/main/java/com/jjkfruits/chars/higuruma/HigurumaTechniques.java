package com.jjkfruits.chars.higuruma;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.gojo.Aim;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Hiromi Higuruma's techniques: Deadly Sentencing (domain), Gavel, Gavel Growth. */
public final class HigurumaTechniques {
    private static final int WOOD = 0x6B4A2A;

    public static final Technique DEADLY_SENTENCING = Techniques.register(new Technique("deadly_sentencing", Sorcerer.HIGURUMA) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 800.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 100;
        }

        @Override
        public boolean isDomain() {
            return true;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            return DeadlySentencing.cast(player);
        }
    });

    /** Giant gavel smash on the entity you look at (range 6): 16 damage and a hard push down. */
    public static final Technique GAVEL = Techniques.register(new Technique("gavel", Sorcerer.HIGURUMA) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 120.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 3;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            LivingEntity target = Aim.of(player, 6).entity;
            if (target == null) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.higuruma_no_target").withStyle(ChatFormatting.GRAY));
                return false;
            }
            ServerLevel level = (ServerLevel) player.level();
            Vec3 hit = target.position().add(0, target.getBbHeight() * 0.8, 0);
            FX.explode(level, FX.dust(WOOD, 1.6F), hit, 70, 0.9);
            FX.burst(level, ParticleTypes.CRIT, hit, 30, 0.6, 0.3);
            FX.burst(level, ParticleTypes.CLOUD, target.position().add(0, 0.2, 0), 20, 0.8, 0.05);
            level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 2.0F, 0.5F);
            level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.5F, 0.8F);
            target.hurtServer(level, CursedPowers.damage(level, CursedPowers.CURSED_TECHNIQUE, player), 16.0F);
            target.setDeltaMovement(0, -1.6, 0);
            target.hurtMarked = true;
            return true;
        }
    });

    /** For 10 s the gavel grows: +2 melee reach and +6 melee damage. */
    public static final Technique GAVEL_GROWTH = Techniques.register(new Technique("gavel_growth", Sorcerer.HIGURUMA) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 250.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 30;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            HigurumaEvents.startGrowth(player);
            ServerLevel level = (ServerLevel) player.level();
            FX.explode(level, FX.dust(WOOD, 1.4F), player.position().add(0, 1, 0), 60, 0.7);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 1.2F, 0.6F);
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.higuruma_growth").withStyle(ChatFormatting.GOLD));
            return true;
        }
    });

    private HigurumaTechniques() {
    }

    static void init() {
    }
}
