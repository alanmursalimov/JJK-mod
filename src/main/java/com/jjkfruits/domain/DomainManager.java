package com.jjkfruits.domain;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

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
     * Try to open a domain. A caster standing inside someone else's domain causes a domain clash: both collapse.
     * Domains may not overlap otherwise, and a caster can only hold one domain.
     */
    public static Result open(Domain domain) {
        LivingEntity caster = domain.caster();
        for (Domain d : ACTIVE) {
            if (d.casterId.equals(domain.casterId)) {
                return Result.ALREADY_OPEN;
            }
        }
        for (Domain d : new ArrayList<>(ACTIVE)) {
            if (d.level != domain.level) {
                continue;
            }
            if (caster != null && d.influences(caster.position())) {
                clash(d, domain);
                return Result.CLASH;
            }
            if (d.overlaps(domain.centerVec, domain.physicalRadius())) {
                return Result.TOO_CLOSE;
            }
        }
        ACTIVE.add(domain);
        domain.open();
        return Result.OPENED;
    }

    private static void clash(Domain existing, Domain incoming) {
        ServerLevel level = existing.level;
        Vec3 c = existing.centerVec.add(0, 2, 0);
        existing.close();
        ACTIVE.remove(existing);
        FX.explode(level, FX.dust(existing.owner.color, 3.0F), c, 120, 1.2);
        FX.explode(level, FX.dust(incoming.owner.color, 3.0F), c, 120, 1.2);
        FX.burst(level, net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFFFFF), c, 3, 1.0, 0);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 3.0F, 0.5F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 0.7F);
        FX.shakeAround(level, c, 48, 1.0F, 20);
        FX.flashAround(level, c, 48, 0xFFFFFF, 0.8F, 12);
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceTo(c) < existing.radius + 24) {
                p.sendSystemMessage(Component.translatable("message.jjkfruits.domain_clash").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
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
