package com.jjkfruits.quest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedInfusion;
import com.jjkfruits.core.SharedTechniques;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.curse.CurseGrade;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Turns what happens in the world into quest progress ({@link QuestEngine#progress} keys). */
public final class QuestTrackers {
    private static final int FLAWLESS_TICKS = 20 * 30;
    private static final int SILENT_TICKS = 20 * 60 * 5;
    private static final int NIGHT_TICKS = 20 * 60 * 5;

    /** Short-lived facts about an online player. Lost on relog, which only delays a quest. */
    private static final class Memory {
        /** Both start at login, so relogging is no shortcut for the flawless and silent trials. */
        long lastHurt;
        long lastChat;
        int nightSeconds;
        final Set<UUID> questioned = new HashSet<>();

        Memory(long now) {
            this.lastHurt = now;
            this.lastChat = now;
        }
    }

    private static final Map<UUID, Memory> MEMORY = new HashMap<>();

    private QuestTrackers() {
    }

    private static Memory memory(ServerPlayer p) {
        return MEMORY.computeIfAbsent(p.getUUID(), k -> new Memory(p.level().getGameTime()));
    }

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, LivingDeathEvent.class, QuestTrackers::onDeath);
        bus.addListener(LivingDamageEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && e.getHealthDamage() > 0) {
                memory(p).lastHurt = p.level().getGameTime();
            }
        });
        bus.addListener(ServerChatEvent.class, e -> memory(e.getPlayer()).lastChat = e.getPlayer().level().getGameTime());
        bus.addListener(EventPriority.LOWEST, AnimalTameEvent.class, e -> {
            if (e.getTamer() instanceof ServerPlayer p) {
                QuestEngine.progress(p, "tame", 1);
            }
        });
        bus.addListener(LivingConversionEvent.Post.class, QuestTrackers::onConversion);
        bus.addListener(PlayerInteractEvent.EntityInteract.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof AbstractVillager v
                && QuestData.get(p).active.containsKey("higuruma_1") && memory(p).questioned.add(v.getUUID())) {
                QuestEngine.progress(p, "question", 1);
            }
        });
        bus.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                tick(p);
            }
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> MEMORY.remove(e.getEntity().getUUID()));
        bus.addListener(ServerStoppedEvent.class, e -> MEMORY.clear());
    }

    /** Called by CursedPowers after a technique really happened. */
    public static void onTechnique(ServerPlayer player, Technique t) {
        if (t.owner != Sorcerer.SHARED) {
            QuestEngine.progressSolo(player, "use_" + t.owner.key(), 1);
        }
    }

    /** Killed, or sealed by an Ink Archivist. */
    public static void exorcised(ServerPlayer p, CurseBase curse) {
        QuestEngine.progress(p, "kill_curse", 1);
        if (curse.grade().atLeast(CurseGrade.THREE)) {
            QuestEngine.progress(p, "kill_curse_g3", 1);
        }
    }

    /** A kill by a bound curse is its master's. */
    private static @Nullable Entity killer(LivingDeathEvent event) {
        Entity by = event.getSource().getEntity();
        return by instanceof CurseBase c && c.isBound() ? c.master() : by;
    }

    private static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead instanceof Enemy) || !(killer(event) instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) {
            return;
        }
        Memory m = memory(p);
        long now = level.getGameTime();
        CursedData cursed = CursedData.get(p);
        if (dead instanceof AbstractIllager) {
            QuestEngine.progress(p, "kill_illager", 1);
        }
        if (dead instanceof CurseBase curse) {
            exorcised(p, curse);
        }
        if (now - m.lastHurt >= FLAWLESS_TICKS) {
            QuestEngine.progress(p, "kill_flawless", 1);
        }
        if (now - m.lastChat >= SILENT_TICKS) {
            QuestEngine.progress(p, "kill_silent", 1);
        }
        if (level.isDarkOutside()) {
            QuestEngine.progress(p, "kill_night", 1);
        }
        long time = level.getOverworldClockTime() % 24000L;
        if (time >= 12000L && time < 15000L) {
            QuestEngine.progress(p, "kill_evening", 1);
        }
        if (level.isRaining()) {
            QuestEngine.progress(p, "kill_rain", 1);
        }
        if (p.isOnFire()) {
            QuestEngine.progress(p, "kill_burning", 1);
        }
        if (p.getHealth() <= p.getMaxHealth() * 0.35F) {
            QuestEngine.progress(p, "kill_wounded", 1);
        }
        boolean melee = event.getSource().getDirectEntity() == p;
        if (melee && !SharedTechniques.hasCursedEnergy(cursed)) {
            // Heavenly Restriction alone has no energy to infuse: plain hits count for both
            QuestEngine.progress(p, "kill_infused", 1);
            QuestEngine.progress(p, "kill_plain", 1);
        } else if (melee && CursedInfusion.isOn(cursed)) {
            QuestEngine.progress(p, "kill_infused", 1);
        } else if (melee) {
            QuestEngine.progress(p, "kill_plain", 1);
        }
        if (Parties.near(p).size() > 1 || !level.getEntitiesOfClass(TamableAnimal.class, p.getBoundingBox().inflate(16), a -> a.isAlive() && a.isOwnedBy(p)).isEmpty()) {
            QuestEngine.progress(p, "kill_together", 1);
        }
    }

    private static void onConversion(LivingConversionEvent.Post event) {
        if (event.getOutcome() instanceof AbstractVillager v && v.level() instanceof ServerLevel level) {
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, v.getBoundingBox().inflate(24))) {
                QuestEngine.progressSolo(p, "cure_villager", 1);
            }
        }
    }

    private static void tick(ServerPlayer p) {
        if (p.tickCount % 20 == 0 && p.isAlive() && !p.isSpectator() && p.level() instanceof ServerLevel level && !QuestData.get(p).active.isEmpty()) {
            if (!CursedData.get(p).owned().isEmpty()) {
                QuestEngine.progressSolo(p, "power", 1);
            }
            if (p.isShiftKeyDown() && p.getDeltaMovement().horizontalDistanceSqr() < 1.0E-4) {
                QuestEngine.progressSolo(p, "meditate", 1);
            }
            if (!level.getEntitiesOfClass(CurseBase.class, p.getBoundingBox().inflate(16), c -> c.isAlive() && p.hasLineOfSight(c)).isEmpty()) {
                QuestEngine.progressSolo(p, "see_curse", 1);
            }
            Memory m = memory(p);
            if (level.isDarkOutside()) {
                if (++m.nightSeconds * 20 >= NIGHT_TICKS) {
                    m.nightSeconds = 0;
                    QuestEngine.progressSolo(p, "survive_night", 1);
                }
                if (!level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16),
                        e -> e.isAlive() && (e instanceof AbstractVillager || e instanceof TamableAnimal t && t.isOwnedBy(p))).isEmpty()) {
                    QuestEngine.progressSolo(p, "guard", 1);
                }
            }
        }
        QuestEngine.syncIfDirty(p);
    }
}
