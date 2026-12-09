package com.jjkfruits.chars.higuruma;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.gojo.Aim;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Hiromi Higuruma's techniques: Deadly Sentencing (domain), Gavel, Gavel Growth. */
public final class HigurumaTechniques {
    private static final int WOOD = 0x6B4A2A;
    private static final double GAVEL_RANGE = 10.0;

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

    /**
     * Giant gavel smash on the entity you look at (range 10), or on the looked-at block / the point at maximum range
     * when there is no entity: 16 damage and a hard push down to the main target, 10 to everything else within 2.5
     * blocks of the impact. With nothing there it still shatters the ground with dust, debris and a shockwave.
     */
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
            Aim aim = Aim.of(player, GAVEL_RANGE);
            LivingEntity target = aim.entity;
            ServerLevel level = (ServerLevel) player.level();
            Vec3 hit;
            if (target != null) {
                hit = target.position().add(0, target.getBbHeight() * 0.8, 0);
            } else if (aim.hitSomething) {
                hit = aim.pulledBack(player, 0.3);
            } else {
                hit = aim.pos;
            }
            Vec3 ground = target != null ? target.position().add(0, 0.2, 0) : hit.add(0, 0.2, 0);
            FX.explode(level, FX.dust(WOOD, 1.6F), hit, 70, 0.9);
            FX.burst(level, ParticleTypes.CRIT, hit, 30, 0.6, 0.3);
            FX.burst(level, ParticleTypes.CLOUD, ground, 20, 0.8, 0.05);
            FX.ring(level, FX.dust(0xD8B070, 1.4F), ground, 1.6, 20);
            FX.ring(level, FX.dust(WOOD, 1.2F), ground, 2.6, 30);
            BlockPos below = BlockPos.containing(ground.add(0, -0.4, 0));
            BlockState state = level.getBlockState(below);
            if (!state.isAir()) {
                FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, state), ground, 40, 0.9, 0.2);
            }
            FX.shakeAround(level, ground, 20, 0.6F, 8);
            level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 2.0F, 0.5F);
            level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.5F, 0.8F);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(ground, ground).inflate(2.5, 2.5, 2.5),
                    e -> e.isAlive() && e != player && !e.isSpectator())) {
                boolean main = e == target;
                if (!main && e.position().distanceTo(ground) > 2.8) {
                    continue;
                }
                e.hurtServer(level, CursedPowers.damage(level, CursedPowers.CURSED_TECHNIQUE, player), main ? 16.0F : 10.0F);
                e.setDeltaMovement(0, main ? -1.6 : -0.8, 0);
                e.hurtMarked = true;
            }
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
