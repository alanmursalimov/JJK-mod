package com.jjkfruits.domain;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Keeps track of open domains and enforces their rules. Server side only. */
public final class DomainManager {
    public enum Result { OPENED, CLASH, TOO_CLOSE, ALREADY_OPEN }

    private static final List<Domain> ACTIVE = new ArrayList<>();

    private DomainManager() {
    }

    public static void registerGameEvents(IEventBus bus) {
        bus.addListener(DomainManager::onServerTick);
        bus.addListener(DomainManager::onServerStopping);
        bus.addListener(EventPriority.HIGH, DomainManager::onRightClickItem);
        bus.addListener(DomainManager::onRightClickBlock);
        bus.addListener(DomainManager::onLeftClickBlock);
        bus.addListener(DomainManager::onEntityInteract);
        bus.addListener(DomainManager::onAttack);
        bus.addListener(DomainManager::onPearl);
        bus.addListener(DomainManager::onItemTeleport);
        bus.addListener(DomainManager::onBreak);
        bus.addListener(DomainManager::onPlace);
        bus.addListener(DomainManager::onExplosion);
    }

    /**
     * Domain perfection ranking, by the domain's owner (a borrowed domain keeps its owner's rank, so Hakari casting
     * Unlimited Void during his jackpot clashes at rank 9). Higher wins a clash; equal ranks both shatter.
     */
    public static int perfection(Sorcerer owner) {
        return switch (owner) {
            case SUKUNA -> 10;   // Malevolent Shrine
            case GOJO -> 10;     // Unlimited Void (equal to the Shrine: a clash between them shatters both)
            case MAHITO -> 8;    // Self-Embodiment of Perfection
            case YUTA -> 7;      // Authentic Mutual Love
            case JOGO -> 6;      // Coffin of the Iron Mountain
            case HAKARI -> 5;    // Idle Death Gamble
            case HIGURUMA -> 5;  // Deadly Sentencing
            case MEGUMI -> 3;    // Chimera Shadow Garden (incomplete)
            default -> 4;
        };
    }

    public static int perfection(Domain domain) {
        return perfection(domain.owner);
    }

    /**
     * Try to open a domain. A caster standing inside someone else's domain causes a domain clash: the more perfect
     * domain (see {@link #perfection}) survives and the other shatters; equal domains both shatter. Domains may not
     * overlap otherwise, and a caster can only hold one domain.
     * Returns OPENED when the new domain opened (also after winning a clash), CLASH when it lost or tied.
     */
    public static Result open(Domain domain) {
        LivingEntity caster = domain.caster();
        for (Domain d : ACTIVE) {
            if (d.casterId.equals(domain.casterId)) {
                return Result.ALREADY_OPEN;
            }
        }
        boolean wonClash = false;
        for (Domain d : new ArrayList<>(ACTIVE)) {
            if (d.level != domain.level || d.isClosed()) {
                continue;
            }
            if (caster != null && d.influences(caster.position())) {
                int mine = perfection(domain);
                int theirs = perfection(d);
                if (mine > theirs) {
                    clash(d, domain, domain);
                    wonClash = true;
                    continue;
                }
                clash(d, domain, mine == theirs ? null : d);
                return Result.CLASH;
            }
            if (d.overlaps(domain.centerVec, domain.physicalRadius())) {
                return wonClash ? Result.CLASH : Result.TOO_CLOSE;
            }
        }
        ACTIVE.add(domain);
        domain.open();
        return Result.OPENED;
    }

    /**
     * A clash between an open domain and one being cast inside it. {@code winner} is the domain that survives
     * (null: both shatter). The loser's barrier breaks with its colour, the winner's colour floods the spot.
     */
    private static void clash(Domain existing, Domain incoming, @Nullable Domain winner) {
        ServerLevel level = existing.level;
        Vec3 c = existing.centerVec.add(0, 2, 0);
        if (winner != existing) {
            existing.close();
            ACTIVE.remove(existing);
        }
        FX.burst(level, net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFF), c, 3, 1.0, 0);
        FX.shakeAround(level, c, 48, 1.0F, 20);
        if (winner == null) {
            FX.explode(level, FX.dust(existing.owner.color, 3.0F), c, 120, 1.2);
            FX.explode(level, FX.dust(incoming.owner.color, 3.0F), c, 120, 1.2);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 3.0F, 0.5F);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 0.7F);
            FX.flashAround(level, c, 48, 0xFFFFFF, 0.8F, 12);
        } else {
            Domain loser = winner == existing ? incoming : existing;
            // the loser's barrier shards fly out, the winner's energy swallows them
            FX.explode(level, FX.dust(loser.owner.color, 2.5F), c, 160, 1.6);
            FX.burst(level, ParticleTypes.CRIT, c, 60, 1.5, 0.6);
            FX.implode(level, FX.dust(winner.owner.color, 2.0F), c, 6.0, 120);
            FX.sphere(level, FX.dust(winner.owner.color, 1.8F), c, 3.0, 90, false);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 3.0F, 0.4F);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.6F, 0.8F);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 2.0F, 0.6F);
            FX.flashAround(level, c, 48, winner.owner.color, 0.7F, 14);
        }
        Component msg = winner == null
            ? Component.translatable("message.jjkfruits.domain_clash").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
            : Component.translatable("message.jjkfruits.domain_clash_won",
                winner.displayName().copy().withColor(winner.owner.color),
                (winner == existing ? incoming : existing).displayName().copy().withColor((winner == existing ? incoming : existing).owner.color))
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceTo(c) < existing.radius + 24) {
                p.sendSystemMessage(msg);
            }
        }
        if (winner != null) {
            Domain loser = winner == existing ? incoming : existing;
            if (winner.caster() instanceof ServerPlayer wp) {
                wp.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_clash_you_won", perfection(winner), perfection(loser)).withColor(winner.owner.color));
            }
            if (loser.caster() instanceof ServerPlayer lp) {
                lp.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_clash_you_lost", perfection(loser), perfection(winner)).withStyle(ChatFormatting.RED));
            }
        }
    }

    public static List<Domain> active() {
        return ACTIVE;
    }

    /** The domain the entity is trapped in, if any. */
    public static @Nullable Domain trappingDomain(Entity e) {
        for (Domain d : ACTIVE) {
            if (d.level == e.level() && d.isTrapped(e)) {
                return d;
            }
        }
        return null;
    }

    public static @Nullable Domain domainOf(LivingEntity caster) {
        for (Domain d : ACTIVE) {
            if (d.isCaster(caster)) {
                return d;
            }
        }
        return null;
    }

    public static @Nullable Domain domainAt(Level level, Vec3 pos) {
        for (Domain d : ACTIVE) {
            if (d.level == level && d.contains(pos)) {
                return d;
            }
        }
        return null;
    }

    public static boolean isParalyzed(LivingEntity e) {
        Domain d = trappingDomain(e);
        return d != null && !d.isCaster(e) && d.isParalyzed(e);
    }

    /** Blocks in or on any open domain may not be changed by techniques, players or explosions. */
    public static boolean isProtected(Level level, BlockPos pos) {
        for (Domain d : ACTIVE) {
            if (d.level == level && d.protects(pos)) {
                return true;
            }
        }
        return false;
    }

    /** Used by {@link DomainBlock} to remove leftover barrier blocks (for example after a crash). */
    public static boolean isOwnedBlock(Level level, BlockPos pos) {
        for (Domain d : ACTIVE) {
            if (d.level == level && d.ownsBlock(pos)) {
                return true;
            }
        }
        return false;
    }

    /** Teleport target allowed? Trapped entities must stay in; nobody else may enter. */
    public static boolean canTeleport(Entity e, Vec3 target) {
        Domain trap = trappingDomain(e);
        if (trap != null && trap.hasBarrier()) {
            return trap.contains(target);
        }
        return domainAt(e.level(), target) == null;
    }

    // ---- events ---------------------------------------------------------------------------------------------

    private static void onServerTick(ServerTickEvent.Post event) {
        for (Domain d : new ArrayList<>(ACTIVE)) {
            d.tick();
            if (d.isClosed()) {
                ACTIVE.remove(d);
            }
        }
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        for (Domain d : new ArrayList<>(ACTIVE)) {
            d.close();
        }
        ACTIVE.clear();
    }

    private static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Domain d = trappingDomain(player);
        if (d == null) {
            return;
        }
        if (d.onTrappedUseItem(player, event.getItemStack(), event.getHand())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (isParalyzed(player)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer p && isParalyzed(p)) {
            event.setCanceled(true);
        }
    }

    private static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer p && isParalyzed(p)) {
            event.setCanceled(true);
        }
    }

    private static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer p && isParalyzed(p)) {
            event.setCanceled(true);
        }
    }

    private static void onAttack(AttackEntityEvent event) {
        if (isParalyzed(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    private static void onPearl(EntityTeleportEvent.EnderPearl event) {
        if (!canTeleport(event.getEntity(), event.getTarget())) {
            event.setCanceled(true);
        }
    }

    private static void onItemTeleport(EntityTeleportEvent.ItemConsumption event) {
        if (!canTeleport(event.getEntity(), event.getTarget())) {
            event.setCanceled(true);
        }
    }

    private static void onBreak(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        if (event.getLevel() instanceof Level level && isProtected(level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof Level level && isProtected(level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    private static void onExplosion(ExplosionEvent.Detonate event) {
        Level level = event.getLevel();
        event.getAffectedBlocks().removeIf(p -> isProtected(level, p));
    }
}
