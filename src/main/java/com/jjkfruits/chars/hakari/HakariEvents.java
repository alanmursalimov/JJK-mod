package com.jjkfruits.chars.hakari;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Game-bus logic for Hakari: the jackpot (free techniques, full energy, Regeneration V, lethal hits heal). */
final class HakariEvents {
    private HakariEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> HakariTechniques.tickProjectiles());
        bus.addListener(PlayerTickEvent.Post.class, HakariEvents::onPlayerTick);
        bus.addListener(EventPriority.HIGH, LivingIncomingDamageEvent.class, HakariEvents::onIncomingDamage);
        // Jackpot: every technique is free (all cost factors are multiplied, so 0 wins).
        CursedPowers.addCostModifier((player, t) -> jackpotActive(player) ? 0.0 : 1.0);
    }

    /** Whether this player has a running jackpot (only Hakari's own fruit can start one). */
    public static boolean jackpotActive(ServerPlayer player) {
        CursedData data = CursedData.get(player);
        return data.has(Sorcerer.HAKARI) && data.getVar(IdleDeathGamble.JACKPOT_VAR, -1.0) > player.level().getGameTime();
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) {
            return;
        }
        CursedData data = CursedData.get(player);
        double end = data.getVar(IdleDeathGamble.JACKPOT_VAR, -1.0);
        if (end < 0) {
            return;
        }
        long now = player.level().getGameTime();
        if (!data.has(Sorcerer.HAKARI) || now >= end) {
            data.removeVar(IdleDeathGamble.JACKPOT_VAR);
            if (data.has(Sorcerer.HAKARI)) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.hakari_jackpot_over").withStyle(ChatFormatting.GRAY));
            }
            return;
        }
        // energy stays full and Regeneration V runs the whole time
        data.energy = data.maxEnergy();
        data.markDirty();
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 4, false, false, true));
        if (player.tickCount % 20 == 0) {
            int secs = (int) Math.ceil((end - now) / 20.0);
            player.sendOverlayMessage(Component.literal("JACKPOT " + (secs / 60) + ":" + String.format("%02d", secs % 60))
                .withColor(HakariTechniques.gold()));
        }
    }

    /** A hit that would kill a jackpot holder heals them to full instead. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || !jackpotActive(player)) {
            return;
        }
        if (event.getAmount() < player.getHealth()) {
            return;
        }
        event.setCanceled(true);
        player.setHealth(player.getMaxHealth());
        ServerLevel level = (ServerLevel) player.level();
        Vec3 c = player.position().add(0, 1, 0);
        FX.burst(level, FX.dust(HakariTechniques.gold(), 1.5F), c, 40, 0.6, 0.1);
        FX.flash(player, HakariTechniques.gold(), 0.6F, 20);
        level.playSound(null, c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.TOTEM_USE, net.minecraft.sounds.SoundSource.PLAYERS, 1.2F, 1.4F);
    }
}
