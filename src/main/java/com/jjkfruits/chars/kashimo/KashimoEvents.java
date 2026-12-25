package com.jjkfruits.chars.kashimo;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Kashimo's passive (charge on melee), Amber's aura, dash and body break, and Amber melee lightning. */
public final class KashimoEvents {
    /** Amber dash: minimum ticks between two dashes. */
    private static final long DASH_GAP = 20;
    /** Amber melee: lightning damage on each hit. */
    private static final float AMBER_MELEE_BOLT = 8.0F;
    /** Players whose jump key was down last tick (edge detection for dashes). */
    private static final Set<UUID> JUMP_HELD = new HashSet<>();

    private KashimoEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener(PlayerTickEvent.Post.class, KashimoEvents::onPlayerTick);
        bus.addListener(LivingIncomingDamageEvent.class, KashimoEvents::onIncomingDamage);
    }

    /** A melee hit charges the target; in Amber it also calls lightning down on it. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) {
            return;
        }
        DamageSource src = event.getSource();
        if (!src.is(DamageTypeTags.IS_PLAYER_ATTACK) || src.getDirectEntity() != attacker) {
            return;
        }
        if (!CursedData.get(attacker).has(Sorcerer.KASHIMO) || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (target == attacker) {
            return;
        }
        target.addTag(KashimoLightning.CHARGED);
        if (isAmber(CursedData.get(attacker), attacker.level().getGameTime()) && attacker.level() instanceof ServerLevel level) {
            KashimoLightning.showBolt(level, target.position());
            target.hurtServer(level, com.jjkfruits.core.CursedPowers.damage(level, KashimoLightning.LIGHTNING, attacker), AMBER_MELEE_BOLT);
            target.removeTag(KashimoLightning.CHARGED);
        }
    }

    private static boolean isAmber(CursedData data, long now) {
        return data.getVar(KashimoTechniques.AMBER_END, 0.0) > now;
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        boolean jumpNow = player.getLastClientInput().jump();
        boolean jumpWas = JUMP_HELD.contains(player.getUUID());
        if (jumpNow) {
            JUMP_HELD.add(player.getUUID());
        } else {
            JUMP_HELD.remove(player.getUUID());
        }
        CursedData data = CursedData.get(player);
        if (!data.has(Sorcerer.KASHIMO) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        double end = data.getVar(KashimoTechniques.AMBER_END, 0.0);
        if (end <= 0) {
            return;
        }
        if (!player.isAlive()) {
            data.setVar(KashimoTechniques.AMBER_END, 0.0);
            data.markDirty();
            return;
        }
        if (end > now) {
            aura(level, player, now);
            if (jumpNow && !jumpWas && !player.onGround()) {
                dash(level, player, data, now);
            }
            return;
        }
        endAmber(level, player, data, now);
    }

    private static void aura(ServerLevel level, ServerPlayer player, long now) {
        Vec3 c = player.position().add(0, player.getBbHeight() / 2, 0);
        if (now % 2 == 0 && player.onGround()) { // in the air the whole body is lightning, see client/fx/AmberLightning
            FX.ring(level, FX.dust(0x6FD8FF, 0.9F), c, 0.9, 10);
        }
        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, c, 3, 0.7, 0.2);
        if (now % 20 == 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.4F, 1.8F);
        }
    }

    /** Flight-like dash: a burst along the look direction, once every {@link #DASH_GAP} ticks. */
    private static void dash(ServerLevel level, ServerPlayer player, CursedData data, long now) {
        if (now - (long) data.getVar("kashimo.dash_at", -1000.0) < DASH_GAP) {
            return;
        }
        data.setVar("kashimo.dash_at", now);
        Vec3 look = player.getLookAngle().normalize();
        player.setDeltaMovement(look.scale(1.6).add(0, 0.25, 0));
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        player.fallDistance = 0;
        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, player.position().add(0, 1, 0), 30, 0.6, 0.5);
        FX.line(level, ParticleTypes.ELECTRIC_SPARK, player.position().add(0, 1, 0), player.position().add(0, 1, 0).subtract(look.scale(2.5)), 0.3);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.8F, 1.9F);
    }

    /** Amber ends: the body breaks. Weakness III, Slowness III, Mining Fatigue for 60 s, energy empty, 20 min cooldown. */
    private static void endAmber(ServerLevel level, ServerPlayer player, CursedData data, long now) {
        data.setVar(KashimoTechniques.AMBER_END, 0.0);
        data.energy = 0.0F;
        data.setCooldown(KashimoTechniques.AMBER.id, now, KashimoTechniques.AMBER_COOLDOWN);
        data.markDirty();
        player.removeEffect(MobEffects.SPEED);
        player.removeEffect(MobEffects.JUMP_BOOST);
        player.removeEffect(MobEffects.RESISTANCE);
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 2, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 1200, 2, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 1200, 2, false, true));
        Vec3 c = player.position().add(0, 1, 0);
        FX.burst(level, ParticleTypes.SMOKE, c, 40, 0.5, 0.1);
        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, c, 20, 0.5, 0.2);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1.5F, 0.6F);
        player.sendSystemMessage(Component.translatable("message.jjkfruits.kashimo.amber_over"));
    }
}
