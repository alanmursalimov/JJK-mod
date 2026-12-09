package com.jjkfruits.chars.hakari;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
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
        // Jackpot: Hakari borrows Gojo's whole Limitless (techniques, Infinity, Float, Six Eyes, Unlimited Void)
        // and Sukuna's Fuga. Read on both sides from the synced flag.
        Techniques.addPowerGrant((data, s) -> s == Sorcerer.GOJO && jackpotFlag(data));
        Techniques.addGrant((data, t) -> FUGA_ID.equals(t.id) && jackpotFlag(data));

        // Idle Death Gamble: a retry after a miss is free (the cooldown is cleared by the domain itself).
        CursedPowers.addCostModifier((player, t) -> HakariTechniques.IDLE_DEATH_GAMBLE.id.equals(t.id)
            && IdleDeathGamble.retryPending(player, CursedData.get(player)) ? 0.0 : 1.0);
        // Inside the open hall nobody acts: Hakari too (the domain key still dismisses it, that is checked first).
        CursedPowers.addUseBlocker((player, t) -> IdleDeathGamble.holding(player) != null
            ? Component.translatable("message.jjkfruits.hakari_frozen").withStyle(ChatFormatting.GRAY) : null);
        bus.addListener(EventPriority.HIGH, LivingIncomingDamageEvent.class, HakariEvents::onFrozenDamage);
        bus.addListener(AttackEntityEvent.class, e -> {
            // server only: the domain list belongs to the server thread
            if (e.getEntity() instanceof ServerPlayer p && IdleDeathGamble.holding(p) != null) {
                e.setCanceled(true);
            }
        });
        bus.addListener(PlayerInteractEvent.RightClickItem.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && IdleDeathGamble.holding(p) != null) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.FAIL);
            }
        });
        // arrows, tridents, snowballs, fireballs ... shot by anyone held in the hall never appear
        bus.addListener(EntityJoinLevelEvent.class, e -> {
            if (!e.loadedFromDisk() && !e.getLevel().isClientSide() && e.getEntity() instanceof Projectile proj
                    && proj.getOwner() instanceof net.minecraft.world.entity.LivingEntity owner && IdleDeathGamble.holding(owner) != null) {
                e.setCanceled(true);
            }
        });
    }

    /** Inside the open hall nobody can hurt anybody (and nobody held there can hurt anything). */
    private static void onFrozenDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        if (IdleDeathGamble.holding(event.getEntity()) != null || attacker != null && IdleDeathGamble.holding(attacker) != null) {
            event.setCanceled(true);
        }
    }

    /** A free retry that was not used in time: the streak ends and the rest of the normal cooldown applies. */
    private static void checkRetryWindow(ServerPlayer player, CursedData data) {
        if (data.getVar(IdleDeathGamble.ATTEMPTS_VAR, 0.0) <= 0.0) {
            return;
        }
        long now = player.level().getGameTime();
        // a retry that is still open or collapsing settles the streak itself when it closes
        if (data.getVar(IdleDeathGamble.RETRY_UNTIL_VAR, -1.0) > now
                || com.jjkfruits.domain.DomainManager.domainOf(player) instanceof IdleDeathGamble) {
            return;
        }
        data.removeVar(IdleDeathGamble.ATTEMPTS_VAR);
        data.removeVar(IdleDeathGamble.RETRY_UNTIL_VAR);
        data.setCooldown(HakariTechniques.IDLE_DEATH_GAMBLE.id, now, HakariTechniques.DOMAIN_COOLDOWN - IdleDeathGamble.RETRY_WINDOW);
        data.markDirty();
        if (data.has(Sorcerer.HAKARI)) {
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.hakari_streak_over").withStyle(ChatFormatting.GRAY));
        }
    }

    private static final String FUGA_ID = "fuga";

    /** Synced flag: the jackpot runs (only Hakari's own fruit can start one). */
    public static boolean jackpotFlag(CursedData data) {
        return data.has(Sorcerer.HAKARI) && data.getVar(IdleDeathGamble.JACKPOT_FLAG, 0.0) > 0.0;
    }

    /** The big message when the borrowed powers arrive (title for Hakari, plus a chat line). */
    static void announceBorrowed(ServerPlayer player, CursedData data) {
        boolean limitless = !data.has(Sorcerer.GOJO);
        boolean fuga = !data.has(Sorcerer.SUKUNA);
        if (!limitless && !fuga) {
            return;
        }
        String key = limitless && fuga ? "message.jjkfruits.jackpot_borrowed" : limitless ? "message.jjkfruits.jackpot_borrowed_limitless" : "message.jjkfruits.jackpot_borrowed_fuga";
        Component msg = Component.translatable(key).withColor(HakariTechniques.gold()).withStyle(ChatFormatting.BOLD);
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(0, 70, 20));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(msg));
        player.sendSystemMessage(msg);
        player.sendSystemMessage(Component.translatable("message.jjkfruits.jackpot_borrowed_hint").withStyle(ChatFormatting.AQUA));
        ServerLevel level = (ServerLevel) player.level();
        Vec3 c = player.position().add(0, 1, 0);
        FX.sphere(level, FX.dust(0x3FA9FF, 1.2F), c, 1.8, 70, false);
        FX.burst(level, FX.dust(0xFF6A20, 1.2F), c, 30, 0.6, 0.08);
        level.playSound(null, c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS, 1.5F, 1.4F);
    }

    /** The jackpot ended: borrowed toggles go off (Infinity, Float, Blue) and a borrowed domain collapses. */
    private static void endJackpot(ServerPlayer player, CursedData data) {
        data.removeVar(IdleDeathGamble.JACKPOT_VAR);
        data.removeVar(IdleDeathGamble.JACKPOT_FLAG);
        if (!data.has(Sorcerer.GOJO)) {
            com.jjkfruits.domain.Domain own = com.jjkfruits.domain.DomainManager.domainOf(player);
            if (own != null && own.owner == Sorcerer.GOJO) {
                own.close();
            }
        }
        CursedPowers.refresh(player);
        CursedPowers.sync(player);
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
        if (player.tickCount % 10 == 0) {
            checkRetryWindow(player, data);
        }
        double end = data.getVar(IdleDeathGamble.JACKPOT_VAR, -1.0);
        if (end < 0) {
            if (data.getVar(IdleDeathGamble.JACKPOT_FLAG, 0.0) > 0.0) {
                endJackpot(player, data); // stray flag (should not happen)
            }
            return;
        }
        long now = player.level().getGameTime();
        if (!data.has(Sorcerer.HAKARI) || now >= end) {
            boolean hakari = data.has(Sorcerer.HAKARI);
            endJackpot(player, data);
            if (hakari) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.hakari_jackpot_over").withStyle(ChatFormatting.GRAY));
            }
            return;
        }
        data.setVar(IdleDeathGamble.JACKPOT_FLAG, 1.0); // no-op unless the flag is missing (older saves)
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
