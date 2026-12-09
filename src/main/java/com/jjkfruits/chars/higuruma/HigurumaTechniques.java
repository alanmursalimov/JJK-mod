package com.jjkfruits.chars.higuruma;

import org.jspecify.annotations.Nullable;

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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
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
     * when there is no entity. The gavel appears in Higuruma's hand (if he does not carry it yet) and a giant copy of
     * it rears up over the target and slams down; when it lands: 16 damage and a hard push down to the main target,
     * 10 to everything else within 2.5 blocks of the impact. With nothing there it still shatters the ground with
     * dust, debris and a shockwave.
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
                hit = target.position();
            } else if (aim.hitSomething) {
                hit = aim.pulledBack(player, 0.3);
            } else {
                hit = aim.pos;
            }
            if (target == null) {
                // the giant gavel comes down on the floor under the aimed point (up to 8 blocks below)
                BlockPos p = BlockPos.containing(hit);
                for (int i = 0; i < 8; i++) {
                    if (!level.getBlockState(p.below()).isAir()) {
                        hit = new Vec3(hit.x, p.getY(), hit.z);
                        break;
                    }
                    p = p.below();
                }
            }
            HigurumaEvents.summonGavel(player);
            GavelSmash smash = HigurumaContent.GAVEL_SMASH.get().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (smash == null) {
                gavelImpact(level, player, target, hit);
                return true;
            }
            double dx = hit.x - player.getX();
            double dz = hit.z - player.getZ();
            float yaw = dx * dx + dz * dz < 1.0E-4 ? player.getYRot() : (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            smash.snapTo(hit.x, hit.y, hit.z, yaw, 0.0F);
            smash.owner = player;
            smash.target = target;
            level.addFreshEntity(smash);
            // it rears up: a puff of wood dust where it appears and a heavy whoosh
            FX.burst(level, FX.dust(WOOD, 1.6F), hit.add(0, 3.0, 0), 30, 1.0, 0.05);
            level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 2.0F, 0.5F);
            level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.8F, 0.5F);
            return true;
        }
    });

    /**
     * The giant gavel lands at {@code at} (the ground under the target when it was cast; it follows the target if it
     * moved a little since).
     */
    static void gavelImpact(ServerLevel level, ServerPlayer player, @Nullable LivingEntity target, Vec3 at) {
        if (target != null && (!target.isAlive() || target.level() != level || target.position().distanceTo(at) > 4.0)) {
            target = null;
        }
        Vec3 ground = (target != null ? target.position() : at).add(0, 0.2, 0);
        Vec3 hit = target != null ? target.position().add(0, target.getBbHeight() * 0.8, 0) : ground.add(0, 0.6, 0);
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
        level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.PLAYERS, 1.5F, 0.6F);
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
    }

    /** For 10 s the gavel grows (it is summoned into his hand and visibly swells): +2 melee reach and +6 melee damage. */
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
            HigurumaEvents.summonGavel(player);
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
