package com.jjkfruits.world;

import java.util.Arrays;
import java.util.Comparator;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedEvents;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.domain.HandSign;
import com.jjkfruits.quest.QuestData;
import com.jjkfruits.story.TaleRunner;
import com.jjkfruits.quest.Quests;
import com.jjkfruits.registry.ModAttachments;
import com.jjkfruits.sukuna.trial.SukunaTrial;
import com.jjkfruits.sukuna.trial.TrialData;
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
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Journeys to the sites, by guide book or in a story, and back to where the player came from. */
public final class SiteTravel {
    /** Nobody slips out of a fight. */
    private static final int FIGHT_TICKS = 100;

    private SiteTravel() {
    }

    static void register(IEventBus bus) {
        bus.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 10 == 0 && p.level().dimension() == Site.LEVEL && !p.isSpectator()) {
                keepInside(p);
            }
        });
    }

    /** {@code where}: a site's name in lower case, or "home". Checks everything: the client only asks. */
    public static void travel(ServerPlayer player, String where) {
        boolean away = player.level().dimension() == Site.LEVEL;
        if (where.equals("home")) {
            if (away && ready(player)) {
                goHome(player);
            }
            return;
        }
        for (Site site : Site.values()) {
            if (site.name().toLowerCase(java.util.Locale.ROOT).equals(where)) {
                if (!CursedData.get(player).isSorcerer() || site != Site.CAMPUS && !QuestData.get(player).done.contains(Quests.AWAKENING)) {
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.travel_locked").withStyle(ChatFormatting.GRAY));
                } else if (ready(player)) {
                    TaleRunner.left(player.getUUID());
                    place(player, site, site.arrival(), site.arrivalYaw());
                }
                return;
            }
        }
    }

    /**
     * Brings a player from any dimension to a point (world coordinates) of a site, and remembers the way back. Checks
     * nothing: ask {@link #ready} first, or the way back may lead into a domain or the mindscape.
     */
    public static void place(ServerPlayer player, Site site, Vec3 at, float yaw) {
        ServerLevel level = player.level().getServer().getLevel(Site.LEVEL);
        if (level == null) {
            return;
        }
        if (player.level() != level) {
            player.setData(ModAttachments.CAME_FROM.get(),
                new TrialData(true, player.level().dimension(), player.position(), player.getYRot(), player.getXRot()));
        }
        arrive(player, level, at, yaw);
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false)); // there may be a hole right now
    }

    /** May this player leave now? If not, they are told so. */
    public static boolean ready(ServerPlayer p) {
        boolean ok = !SukunaTrial.inTrial(p) && DomainManager.trappingDomain(p) == null && !DomainManager.isParalyzed(p) && !HandSign.isForming(p)
            && !CursedEvents.fought(p, FIGHT_TICKS);
        if (!ok) {
            p.sendOverlayMessage(Component.translatable("message.jjkfruits.travel_not_now").withStyle(ChatFormatting.GRAY));
        }
        return ok;
    }

    private static void goHome(ServerPlayer player) {
        TrialData from = player.getData(ModAttachments.CAME_FROM.get());
        ServerLevel level = from.active() ? player.level().getServer().getLevel(from.returnLevel()) : null;
        if (level == null) {
            level = player.level().getServer().overworld();
            arrive(player, level, Vec3.atBottomCenterOf(level.getRespawnData().pos()), 0.0F);
        } else {
            arrive(player, level, from.returnPos(), from.yRot());
        }
    }

    private static void arrive(ServerPlayer player, ServerLevel level, Vec3 pos, float yaw) {
        FX.burst(player.level(), ParticleTypes.SOUL_FIRE_FLAME, player.position().add(0, 1, 0), 30, 0.5, 0.05);
        player.stopRiding();
        player.teleport(new TeleportTransition(level, pos, Vec3.ZERO, yaw, 0.0F, TeleportTransition.DO_NOTHING));
        player.resetFallDistance();
        FX.flash(player, 0x000000, 1.0F, 20);
        level.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 0.6F);
    }

    /** Beyond the edge there is nothing, and a wall may be rebuilt around someone who was offline: back to the entrance. */
    private static void keepInside(ServerPlayer p) {
        Site site = Site.at(p.level(), p.getX(), p.getZ());
        boolean walled = p.isInWall() && DomainManager.trappingDomain(p) == null;
        if (site != null && p.getY() > Site.BASE_Y - 8 && !walled) {
            return;
        }
        Site near = Arrays.stream(Site.values()).min(Comparator.comparingDouble(s -> s.distance(p.getX(), p.getZ()))).orElseThrow();
        Vec3 to = near.arrival();
        p.stopRiding();
        p.teleportTo(to.x, to.y, to.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.sendOverlayMessage(Component.translatable("message.jjkfruits.veil").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
