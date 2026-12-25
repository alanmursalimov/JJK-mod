package com.jjkfruits.summons;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.summons.entity.DivineDog;
import com.jjkfruits.summons.entity.Mahoraga;
import com.jjkfruits.summons.entity.Rika;
import com.jjkfruits.summons.entity.SummonBase;
import com.jjkfruits.summons.entity.TransfiguredHuman;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Server-side bookkeeping of live summons (owner -> summons) plus the implementation of the public
 * {@link Summons} API. Summons end when their owner logs out, dies, changes dimension or leaves them so far behind that
 * their chunk is no longer loaded, except the untamed ritual Mahoraga: that one ends when it is defeated (then it
 * belongs to its summoner) or when its time is up.
 */
public final class SummonManager {
    private static final int MAX_TRANSFIGURED = 8;
    /** owner -> live summons (server thread only). */
    private static final Map<UUID, List<SummonBase>> BY_OWNER = new HashMap<>();
    /** Summons whose chunk went out of range. The game never drops or saves them, it only hides them: they go on the next tick. */
    private static final List<SummonBase> LEFT_BEHIND = new ArrayList<>();
    /** Summoners whose Mahoraga was defeated while they were offline: tamed on their next login. */
    private static final java.util.Set<UUID> PENDING_TAME = new java.util.HashSet<>();

    private SummonManager() {
    }

    public static void init(IEventBus gameBus) {
        gameBus.addListener(EntityJoinLevelEvent.class, SummonManager::onJoin);
        gameBus.addListener(EntityLeaveLevelEvent.class, SummonManager::onLeave);
        gameBus.addListener(ServerTickEvent.Post.class, e -> {
            if (!LEFT_BEHIND.isEmpty()) {
                List<SummonBase> left = new ArrayList<>(LEFT_BEHIND);
                LEFT_BEHIND.clear();
                left.forEach(SummonBase::dismiss);
            }
        });
        gameBus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                dismissAll(p);
            }
        });
        gameBus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && PENDING_TAME.remove(p.getUUID())) {
                applyTamed(p);
            }
        });
        gameBus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                dismissAll(p);
            }
        });
        gameBus.addListener(EventPriority.LOWEST, LivingDeathEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                dismissAll(p);
            }
        });
        gameBus.addListener(ServerStartingEvent.class, e -> {
            BY_OWNER.clear();
            LEFT_BEHIND.clear();
        });
        gameBus.addListener(ServerStoppingEvent.class, e -> {
            for (SummonBase s : new ArrayList<>(allSummons())) {
                if (!isRitualMahoraga(s)) {
                    s.discard(); // the untamed Mahoraga is saved with the world instead
                }
            }
            BY_OWNER.clear();
        });
        gameBus.addListener(LivingDamageEvent.Pre.class, Mahoraga::onDamage);
        // Mahoraga's adapted sword is meant to cut through Infinity; if the shared tag does not list its damage type, undo the block.
        gameBus.addListener(EventPriority.LOWEST, true, LivingIncomingDamageEvent.class, e -> {
            if (e.isCanceled() && e.getEntity() instanceof ServerPlayer p && Mahoraga.isMahoragaDamage(e.getSource())
                && e.getSource().is(SummonEntities.MAHORAGA_ADAPTED) && CursedData.get(p).hasPowers(com.jjkfruits.core.Sorcerer.GOJO) && CursedData.get(p).infinity) {
                e.setCanceled(false);
            }
        });
    }

    // ---- tracking ------------------------------------------------------------------------------------------------

    private static List<SummonBase> allSummons() {
        List<SummonBase> out = new ArrayList<>();
        BY_OWNER.values().forEach(out::addAll);
        return out;
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof SummonBase s)) {
            return;
        }
        UUID owner = s.getOwnerId();
        if (owner == null) {
            return;
        }
        List<SummonBase> list = BY_OWNER.computeIfAbsent(owner, k -> new ArrayList<>());
        list.removeIf(SummonBase::isRemoved); // a ritual Mahoraga that was unloaded comes back as a new object
        if (!list.contains(s)) {
            list.add(s);
        }
    }

    private static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof SummonBase s) || s.getOwnerId() == null) {
            return;
        }
        if (!s.isRemoved()) { // only out of range
            if (isRitualMahoraga(s)) {
                return; // it waits there, and its ritual still runs
            }
            LEFT_BEHIND.add(s); // not now: the game is walking through the entities of this chunk
        }
        List<SummonBase> list = BY_OWNER.get(s.getOwnerId());
        if (list != null) {
            list.remove(s);
            if (list.isEmpty()) {
                BY_OWNER.remove(s.getOwnerId());
            }
        }
    }

    /** Live summons of one kind that belong to the owner. */
    public static List<SummonBase> of(UUID owner, SummonKind kind) {
        List<SummonBase> out = new ArrayList<>();
        for (SummonBase s : BY_OWNER.getOrDefault(owner, List.of())) {
            if (s.kind() == kind && s.isAlive() && !s.isRemoved()) {
                out.add(s);
            }
        }
        return out;
    }

    // ---- API ----------------------------------------------------------------------------------------------------

    public static boolean isActive(ServerPlayer owner, SummonKind kind) {
        return !of(owner.getUUID(), kind).isEmpty();
    }

    /** The untamed ritual Mahoraga cannot be sent back: it has to be defeated or its time has to run out. */
    private static boolean isRitualMahoraga(SummonBase s) {
        return s instanceof Mahoraga m && !m.isTamed();
    }

    /** Mahoraga was defeated: its summoner has tamed it (no cooldown to call it from now on). */
    public static void mahoragaTamed(net.minecraft.server.MinecraftServer server, UUID owner) {
        ServerPlayer p = server.getPlayerList().getPlayer(owner);
        if (p == null) {
            PENDING_TAME.add(owner);
            return;
        }
        applyTamed(p);
    }

    private static void applyTamed(ServerPlayer p) {
        CursedData data = CursedData.get(p);
        data.cooldowns.remove("mahoraga_ritual");
        data.setVar(Mahoraga.TAMED_VAR, 1.0);
        data.removeVar(Mahoraga.RITUAL_VAR);
        data.markDirty();
    }

    public static void dismiss(ServerPlayer owner, SummonKind kind) {
        for (SummonBase s : new ArrayList<>(BY_OWNER.getOrDefault(owner.getUUID(), List.of()))) {
            if (s.kind() == kind && !isRitualMahoraga(s)) {
                s.dismiss();
            }
        }
    }

    public static void dismissAll(ServerPlayer owner) {
        for (SummonBase s : new ArrayList<>(BY_OWNER.getOrDefault(owner.getUUID(), List.of()))) {
            if (isRitualMahoraga(s)) {
                continue;
            }
            s.dismiss();
        }
    }

    public static boolean summon(ServerPlayer owner, SummonKind kind) {
        if (owner.isSpectator() || !owner.isAlive() || !(owner.level() instanceof ServerLevel level)) {
            return false;
        }
        if (kind != SummonKind.TRANSFIGURED_HUMAN && isActive(owner, kind)) {
            return false;
        }
        switch (kind) {
            case DIVINE_DOGS -> {
                DivineDog white = place(owner, level, SummonEntities.DIVINE_DOG.get(), 2.6, -0.9);
                DivineDog black = place(owner, level, SummonEntities.DIVINE_DOG.get(), 2.6, 0.9);
                if (white == null || black == null) {
                    return false;
                }
                white.setVariant(0);
                black.setVariant(1);
                add(level, white);
                add(level, black);
            }
            case NUE -> {
                SummonBase e = place(owner, level, SummonEntities.NUE.get(), 3.0, 0.0);
                if (e == null) {
                    return false;
                }
                e.setPos(e.getX(), e.getY() + 1.5, e.getZ());
                add(level, e);
            }
            case TOAD -> {
                SummonBase e = place(owner, level, SummonEntities.TOAD.get(), 2.0, 1.2);
                if (e == null) {
                    return false;
                }
                add(level, e);
            }
            case MAX_ELEPHANT -> {
                SummonBase e = place(owner, level, SummonEntities.MAX_ELEPHANT.get(), 4.0, 0.0);
                if (e == null) {
                    return false;
                }
                add(level, e);
            }
            case ROUND_DEER -> {
                SummonBase e = place(owner, level, SummonEntities.ROUND_DEER.get(), 2.2, -1.2);
                if (e == null) {
                    return false;
                }
                add(level, e);
            }
            case MAHORAGA -> {
                boolean tamed = CursedData.get(owner).getVar(Mahoraga.TAMED_VAR, 0.0) == 1.0;
                Mahoraga e = place(owner, level, SummonEntities.MAHORAGA_ENTITY.get(), tamed ? 3.0 : 6.0, tamed ? 1.5 : 0.0);
                if (e == null) {
                    return false;
                }
                if (tamed) {
                    e.makeTamedSummon();
                    e.setYRot(owner.getYRot());
                    add(level, e);
                    break;
                }
                e.setYRot(owner.getYRot() + 180.0F);
                add(level, e);
            }
            case RIKA, RIKA_FULL -> {
                Rika r = place(owner, level, SummonEntities.RIKA.get(), 2.6, 1.6);
                if (r == null) {
                    return false;
                }
                if (kind == SummonKind.RIKA_FULL) {
                    r.setFull();
                }
                r.setPos(r.getX(), r.getY() + 1.0, r.getZ());
                add(level, r);
            }
            case TRANSFIGURED_HUMAN -> {
                return false; // made through transfigure()
            }
            default -> {
                return false;
            }
        }
        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, kind == SummonKind.MAHORAGA ? 0.8F : 0.4F, 0.6F);
        return true;
    }

    /** Idle Transfiguration: the victim becomes a transfigured human fighting for the owner. */
    public static boolean transfigure(ServerPlayer owner, LivingEntity victim) {
        if (!(owner.level() instanceof ServerLevel level) || !(victim instanceof Mob) || victim instanceof Player || victim instanceof SummonBase
            || !victim.isAlive() || victim.level() != level || victim.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES)) {
            return false;
        }
        if (of(owner.getUUID(), SummonKind.TRANSFIGURED_HUMAN).size() >= MAX_TRANSFIGURED) {
            return false;
        }
        TransfiguredHuman human = SummonEntities.TRANSFIGURED_HUMAN.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (human == null) {
            return false;
        }
        human.setOwner(owner);
        human.snapTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0.0F);
        human.shapeAfter(victim);
        Vec3 c = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
        FX.burst(level, FX.dust(0x6B4A5A, 1.6F), c, 40, victim.getBbWidth() * 0.6, 0.06);
        FX.burst(level, ParticleTypes.SOUL, c, 8, 0.4, 0.05);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 1.4F, 0.5F);
        victim.discard();
        level.addFreshEntity(human);
        return true;
    }

    // ---- spawning ---------------------------------------------------------------------------------------------

    private static void add(ServerLevel level, SummonBase s) {
        level.addFreshEntity(s);
        Vec3 c = s.position().add(0, s.getBbHeight() * 0.5, 0);
        FX.burst(level, FX.dust(0x0A0A0A, 1.6F), c, 30, Math.max(0.4, s.getBbWidth() * 0.5), 0.05);
        FX.burst(level, ParticleTypes.LARGE_SMOKE, c, 10, Math.max(0.4, s.getBbWidth() * 0.5), 0.03);
    }

    /** Create a summon next to the owner (ahead by {@code forward}, sideways by {@code side}); null if it cannot be created. */
    private static <T extends SummonBase> T place(ServerPlayer owner, ServerLevel level, EntityType<T> type, double forward, double side) {
        T e = type.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (e == null) {
            return null;
        }
        e.setOwner(owner);
        Vec3 look = Vec3.directionFromRotation(0, owner.getYRot());
        Vec3 right = new Vec3(-look.z, 0, look.x);
        Vec3 base = owner.position().add(look.scale(forward)).add(right.scale(-side));
        Vec3 spot = base;
        boolean found = false;
        for (int attempt = 0; attempt < 10 && !found; attempt++) {
            double shrink = attempt < 5 ? 1.0 - attempt * 0.2 : 0.0;
            Vec3 p = attempt < 5 ? owner.position().add(look.scale(forward * shrink)).add(right.scale(-side * shrink))
                : owner.position().add((level.getRandom().nextDouble() - 0.5) * 5.0, 0, (level.getRandom().nextDouble() - 0.5) * 5.0);
            for (int dy = 0; dy <= 2 && !found; dy++) {
                Vec3 q = p.add(0, dy, 0);
                e.snapTo(q.x, q.y, q.z, owner.getYRot() + 180.0F, 0.0F);
                if (level.noCollision(e)) {
                    spot = q;
                    found = true;
                }
            }
        }
        e.snapTo(spot.x, spot.y, spot.z, owner.getYRot() + 180.0F, 0.0F);
        return e;
    }
}
