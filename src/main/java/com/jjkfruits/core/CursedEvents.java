package com.jjkfruits.core;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Game-bus events shared by both characters. */
public final class CursedEvents {
    /** Energy regenerated per tick (full bar in 25 seconds). */
    public static final float REGEN_PER_TICK = 3.0F;
    public static final float BLACK_FLASH_CHANCE = 0.07F;

    private CursedEvents() {
    }

    public static void registerGameEvents(IEventBus bus) {
        bus.addListener(CursedEvents::onPlayerTick);
        bus.addListener(CursedEvents::onLogin);
        bus.addListener(CursedEvents::onRespawn);
        bus.addListener(CursedEvents::onChangeDimension);
        bus.addListener(CursedEvents::onBlackFlash);
        CursedInfusion.register(bus);
        bus.addListener(LivingDamageEvent.Post.class, e -> {
            if (e.getSource().getEntity() instanceof LivingEntity attacker && attacker != e.getEntity()) {
                markFight(attacker);
                markFight(e.getEntity());
            }
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> LAST_FIGHT.remove(e.getEntity().getUUID()));
    }

    /** Server tick at which a player last hurt someone or was hurt by someone, with whatever weapon or technique. */
    private static final Map<UUID, Integer> LAST_FIGHT = new HashMap<>();

    private static void markFight(LivingEntity e) {
        if (e instanceof ServerPlayer p) {
            LAST_FIGHT.put(p.getUUID(), p.level().getServer().getTickCount());
        }
    }

    public static boolean fought(ServerPlayer p, int ticks) {
        Integer last = LAST_FIGHT.get(p.getUUID());
        int now = p.level().getServer().getTickCount();
        return last != null && last <= now && now - last < ticks; // a later tick is from an earlier world
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.isSorcerer()) {
            if (data.consumeDirty()) {
                CursedPowers.sync(player);
            }
            return;
        }
        if (player.isAlive() && !data.onCooldown(CursedPowers.EXHAUSTED, player.level().getGameTime())) {
            // Whoever chose the dawn is carried by it.
            data.addEnergy(com.jjkfruits.quest.QuestData.get(player).done.contains("finale_dawn") ? REGEN_PER_TICK * 1.4F : REGEN_PER_TICK);
        }
        // Sync at most every 4 ticks (energy changes every tick).
        if (player.tickCount % 4 == 0 && data.consumeDirty()) {
            CursedPowers.sync(player);
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            reconcile(player);
            com.jjkfruits.start.StoryActions.beginStory(player);
            CursedPowers.refresh(player);
            CursedPowers.sync(player);
        }
    }

    /**
     * Powers against the world record: a power nobody is recorded for is claimed again, a power that was freed and
     * taken by someone else while this player was away is lost.
     */
    private static void reconcile(ServerPlayer player) {
        if (!JJKConfig.EXCLUSIVE_POWERS.get()) {
            return;
        }
        FruitRegistry reg = FruitRegistry.get(player.level().getServer());
        for (Sorcerer s : CursedData.get(player).owned()) {
            java.util.UUID owner = reg.owner(s);
            if (owner == null) {
                reg.setOwner(s, player.getUUID());
            } else if (!owner.equals(player.getUUID())) {
                RemovePowersCommand.removePower(player, s);
                player.sendSystemMessage(Component.translatable("message.jjkfruits.power_lost", CursedPowers.powerName(s)).withStyle(ChatFormatting.GRAY));
            }
        }
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CursedData data = CursedData.get(player);
            data.energy = data.maxEnergy();
            data.infinity = false;
            data.floating = false;
            data.blueActive = false;
            CursedPowers.refresh(player);
            CursedPowers.sync(player);
        }
    }

    private static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CursedPowers.refresh(player);
            CursedPowers.sync(player);
        }
    }

    /** Black Flash: any sorcerer's melee hit has a small chance to land a Black Flash (x2.5 damage, energy back). */
    private static void onBlackFlash(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker) || event.getSource().getDirectEntity() != attacker) {
            return;
        }
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK) || !CursedPowers.isSorcerer(attacker)) {
            return;
        }
        if (attacker.getRandom().nextFloat() >= BLACK_FLASH_CHANCE) {
            return;
        }
        LivingEntity target = event.getEntity();
        event.setAmount(event.getAmount() * 2.5F);
        CursedData.get(attacker).addEnergy(150.0F);
        ServerLevel level = (ServerLevel) attacker.level();
        FX.blackFlash(level, target.position().add(0, target.getBbHeight() * 0.6, 0));
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.0F, 1.6F);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.2F, 0.6F);
        attacker.sendOverlayMessage(Component.translatable("message.jjkfruits.black_flash").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
    }
}
