package com.jjkfruits.chars.choso;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Choso's passives: blood regeneration out of combat, Poison immunity, Blood Edge hits and the Red Scale drain. */
public final class ChosoEvents {
    /** Game ticks without combat before the body starts regenerating (5 s). */
    static final int CALM_TICKS = 100;
    /** Player var: game time until which Choso counts as in combat. */
    static final String CALM_VAR = "choso.calm_until";
    /** Blood Edge adds this much damage to the first melee hit. */
    static final float EDGE_BONUS = 10.0F;

    private ChosoEvents() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(PlayerTickEvent.Post.class, ChosoEvents::onPlayerTick);
        bus.addListener(LivingIncomingDamageEvent.class, ChosoEvents::onIncomingDamage);
        bus.addListener(MobEffectEvent.Applicable.class, ChosoEvents::onEffect);
        CursedPowers.addRefreshHook((player, data) -> {
            if (!data.has(Sorcerer.CHOSO)) {
                data.removeVar(ChosoTechniques.SCALE_VAR);
                data.removeVar(ChosoTechniques.EDGE_VAR);
            }
        });
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.has(Sorcerer.CHOSO)) {
            return;
        }
        long now = player.level().getGameTime();
        // Regeneration: 1 health every 2 seconds while Choso is not in combat.
        if (player.tickCount % 40 == 0 && now >= data.getVar(CALM_VAR, 0.0) && player.getHealth() < player.getMaxHealth()) {
            player.heal(1.0F);
        }
        if (data.getVar(ChosoTechniques.SCALE_VAR, 0.0) > 0.5) {
            if (player.tickCount % 10 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 30, 1, false, true, true));
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 30, 1, false, true, true));
                player.addEffect(new MobEffectInstance(MobEffects.HASTE, 30, 1, false, true, true));
            }
            if (player.tickCount % 60 == 0) {
                if (player.getHealth() - 1.0F < ChosoBlood.MIN_HEALTH && !player.isCreative()) {
                    data.setVar(ChosoTechniques.SCALE_VAR, 0.0);
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.choso.scale_off").withStyle(ChatFormatting.DARK_RED));
                } else {
                    ChosoBlood.spend(player, 1.0F);
                }
            }
        }
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer hurt && CursedData.get(hurt).has(Sorcerer.CHOSO)) {
            markCombat(hurt);
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker) || event.getSource().getDirectEntity() != attacker
            || !event.getSource().is(DamageTypes.PLAYER_ATTACK)) {
            return;
        }
        CursedData data = CursedData.get(attacker);
        if (!data.has(Sorcerer.CHOSO)) {
            return;
        }
        markCombat(attacker);
        long now = attacker.level().getGameTime();
        if (data.getVar(ChosoTechniques.EDGE_VAR, 0.0) <= now) {
            return;
        }
        data.setVar(ChosoTechniques.EDGE_VAR, 0.0);
        event.setAmount(event.getAmount() + EDGE_BONUS);
        LivingEntity target = event.getEntity();
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
        ServerLevel level = (ServerLevel) attacker.level();
        FX.burst(level, FX.dust(ChosoTasks.BRIGHT_RED, 1.2F), target.position().add(0, target.getBbHeight() * 0.5, 0), 20, 0.4, 0.2);
    }

    private static void onEffect(MobEffectEvent.Applicable event) {
        if (event.getEntity() instanceof Player player && CursedData.get(player).has(Sorcerer.CHOSO)
            && event.getEffectInstance().getEffect().value() == MobEffects.POISON.value()) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    private static void markCombat(ServerPlayer player) {
        CursedData.get(player).setVar(CALM_VAR, (double) (player.level().getGameTime() + CALM_TICKS));
    }
}
