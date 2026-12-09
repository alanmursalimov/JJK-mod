package com.jjkfruits.chars.kashimo;

import com.jjkfruits.core.CursedData;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Hajime Kashimo's techniques (Mythical Beast Amber). Registration order = cycle order. */
public final class KashimoTechniques {
    /** Amber lasts 60 seconds. */
    public static final int AMBER_TICKS = 20 * 60;
    /** Cooldown after Amber ends: 20 minutes. */
    public static final int AMBER_COOLDOWN = 20 * 60 * 20;
    /** Data key holding the game time when Amber ends (0 when inactive). */
    public static final String AMBER_END = "kashimo.amber_end";

    private static final float STRIKE_DAMAGE = 14.0F;
    private static final float CHAIN_DAMAGE = 10.0F;
    private static final int CHAIN_HOPS = 4;
    private static final double RANGE = 30.0;

    /**
     * Lightning Strike: a bolt on the entity you look at; with no target it strikes the looked-at block (or the ground
     * under the point at 30 blocks) and hits everything within 3 blocks. Kashimo is never hurt by his own lightning.
     */
    public static final Technique STRIKE = Techniques.register(new Technique("lightning_strike", Sorcerer.KASHIMO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 200.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 60;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            ServerLevel level = (ServerLevel) player.level();
            LivingEntity target = KashimoLightning.aimEntity(player, RANGE);
            if (target != null) {
                KashimoLightning.strike(level, player, target, STRIKE_DAMAGE);
            } else {
                // No target: the bolt hits the looked-at block (or the ground under the point at maximum range).
                KashimoLightning.strikeAt(level, player, KashimoLightning.aimPoint(player, RANGE), STRIKE_DAMAGE);
            }
            return true;
        }
    });

    /**
     * Chain Lightning: an electric arc from the hand to the target that jumps to up to four more enemies. With no
     * target the arc runs into the looked-at block or the air at maximum range (and catches anything near that point).
     */
    public static final Technique CHAIN = Techniques.register(new Technique("chain_lightning", Sorcerer.KASHIMO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 350.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 100;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            ServerLevel level = (ServerLevel) player.level();
            Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(0.8)).add(0, -0.35, 0);
            LivingEntity target = KashimoLightning.aimEntity(player, RANGE);
            if (target == null) {
                // No target: the arc runs to the looked-at block / the point at maximum range. Anything within
                // 5 blocks of that point is caught by it and the chain continues from there.
                Vec3 at = Aim.of(player, RANGE).pos;
                target = KashimoLightning.nextHop(level, player, at, 5.0, java.util.Set.of());
                if (target == null) {
                    KashimoLightning.arcToPoint(level, hand, at, KashimoLightning.hitsBlock(player, RANGE));
                    return true;
                }
            }
            KashimoLightning.chain(level, player, target, hand, CHAIN_DAMAGE, CHAIN_HOPS);
            return true;
        }
    });

    /**
     * Mythical Beast Amber: for 60 seconds Kashimo becomes lightning (Speed III, Jump Boost, Resistance II, a blue
     * electric aura, dashes when he jumps in the air, and his attacks call lightning). When it ends his body breaks.
     * Sneak to confirm: without sneaking it only shows the warning.
     */
    public static final Technique AMBER = Techniques.register(new Technique("mythical_beast_amber", Sorcerer.KASHIMO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 2500.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 0; // the 20-minute cooldown starts when Amber ends (see KashimoEvents)
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            long now = player.level().getGameTime();
            if (data.getVar(AMBER_END, 0.0) > now) {
                return false;
            }
            if (!player.isShiftKeyDown()) {
                player.sendSystemMessage(Component.translatable("message.jjkfruits.kashimo.amber_warning").withStyle(ChatFormatting.YELLOW));
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.kashimo.amber_confirm").withStyle(ChatFormatting.YELLOW));
                return false;
            }
            if (onCooldownAfterAmber(data, now)) {
                return false;
            }
            data.setVar(AMBER_END, now + AMBER_TICKS);
            data.markDirty();
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, AMBER_TICKS, 2, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, AMBER_TICKS, 2, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, AMBER_TICKS, 1, false, true));
            ServerLevel level = (ServerLevel) player.level();
            Vec3 c = player.position().add(0, 1, 0);
            FX.explode(level, FX.dust(0x6FD8FF, 2.0F), c, 90, 0.8);
            FX.burst(level, ParticleTypes.ELECTRIC_SPARK, c, 60, 0.8, 0.4);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 2.0F, 0.8F);
            FX.flash(player, 0x6FD8FF, 0.6F, 25);
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.kashimo.amber_on").withColor(0x6FD8FF));
            return true;
        }
    });

    private KashimoTechniques() {
    }

    /** Touch the class so the techniques register (in cycle order). */
    public static void init() {
    }

    static boolean onCooldownAfterAmber(CursedData data, long now) {
        return data.onCooldown(AMBER.id, now);
    }
}
