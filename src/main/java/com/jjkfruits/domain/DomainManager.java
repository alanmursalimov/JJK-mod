package com.jjkfruits.domain;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.network.DomainStatePayload;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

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
        bus.addListener(DomainManager::onLogin);
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> resendStates(e.getEntity()));
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> resendStates(e.getEntity()));
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            ACTIVE.forEach(d -> d.informed.remove(e.getEntity().getUUID()));
            // Before the player is saved: closing may move them to safe ground.
            List.copyOf(ACTIVE).stream().filter(d -> d.caster() == e.getEntity()).forEach(Domain::close);
        });
        DomainSnapshots.registerGameEvents(bus);
        HandSign.registerGameEvents(bus);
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
     * overlap otherwise, and a caster can only hold one domain: casting the domain of another character (a player
     * with several fruits) over their own open one makes the two clash by rank, the newer one winning a tie.
     * Returns OPENED when the new domain opened (also after winning a clash), CLASH when it lost or tied,
     * ALREADY_OPEN when the caster's domain of the same character is open.
     */
    public static Result open(Domain domain) {
        LivingEntity caster = domain.caster();
        Domain own = null;
        for (Domain d : ACTIVE) {
            if (d.casterId.equals(domain.casterId) && !d.isClosed()) {
                own = d;
                break;
            }
        }
        if (own != null && own.isCollapsing()) {
            // already crumbling: finish it now so the new domain can take its place
            own.close();
            ACTIVE.remove(own);
            own = null;
        }
        if (own != null) {
            if (own.owner == domain.owner) {
                return Result.ALREADY_OPEN;
            }
            // A sorcerer with several techniques casts a second domain over the first: the two clash by rank (the
            // higher one survives, equal ranks: the newer replaces the older). First make sure the new one has room.
            for (Domain d : ACTIVE) {
                if (d == own || d.level != domain.level || d.isClosed() || d.isCollapsing()) {
                    continue;
                }
                if (caster != null && d.influences(caster.position())) {
                    continue; // a clash with that domain, handled below
                }
                if (d.overlaps(domain.centerVec, domain.physicalRadius())) {
                    return Result.TOO_CLOSE;
                }
            }
            if (perfection(domain) < perfection(own)) {
                clash(own, domain, own);
                return Result.CLASH;
            }
            // the replaced domain's own closing burnout must not hit the sorcerer now standing in the new one
            com.jjkfruits.core.CursedData data = caster instanceof ServerPlayer sp ? com.jjkfruits.core.CursedData.get(sp) : null;
            Long burnout = data == null ? null : data.cooldowns.get(com.jjkfruits.core.CursedPowers.BURNOUT);
            clash(own, domain, domain);
            if (caster instanceof ServerPlayer sp) { // closing the old one may have moved them away from the new centre
                sp.teleportTo(domain.centerVec.x, domain.centerVec.y, domain.centerVec.z);
            }
            if (data != null) {
                if (burnout == null) {
                    data.cooldowns.remove(com.jjkfruits.core.CursedPowers.BURNOUT);
                } else {
                    data.cooldowns.put(com.jjkfruits.core.CursedPowers.BURNOUT, burnout);
                }
                data.markDirty();
            }
        }
        boolean wonClash = false;
        for (Domain d : new ArrayList<>(ACTIVE)) {
            if (d.level != domain.level || d.isClosed()) {
                continue;
            }
            if (d.isCollapsing()) {
                // a crumbling domain in the way finishes collapsing at once
                if (caster != null && d.influences(caster.position()) || d.overlaps(domain.centerVec, domain.physicalRadius())) {
                    d.close();
                    ACTIVE.remove(d);
                }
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
            FX.explode(level, FX.dust(existing.owner.color, 3.0F), c, 50, 1.2);
            FX.explode(level, FX.dust(incoming.owner.color, 3.0F), c, 50, 1.2);
            Vfx.burst(level, c, 6.0F, existing.owner.color, 12);
            Vfx.burst(level, c, 5.0F, incoming.owner.color, 14);
            level.playSound(null, c.x, c.y, c.z, ModSounds.DOMAIN_BREAK, SoundSource.PLAYERS, 3.0F, 0.8F);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 0.7F);
            FX.flashAround(level, c, 48, 0xFFFFFF, 0.8F, 12);
        } else {
            Domain loser = winner == existing ? incoming : existing;
            // the loser's barrier shards fly out, the winner's energy swallows them
            FX.explode(level, FX.dust(loser.owner.color, 2.5F), c, 160, 1.6);
            FX.burst(level, ParticleTypes.CRIT, c, 60, 1.5, 0.6);
            FX.implode(level, FX.dust(winner.owner.color, 2.0F), c, 6.0, 120);
            FX.sphere(level, FX.dust(winner.owner.color, 1.8F), c, 3.0, 90, false);
            level.playSound(null, c.x, c.y, c.z, ModSounds.DOMAIN_BREAK, SoundSource.PLAYERS, 3.0F, 0.9F);
            Vfx.burst(level, c, 6.0F, winner.owner.color, 12);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.6F, 0.8F);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 2.0F, 0.6F);
            FX.flashAround(level, c, 48, winner.owner.color, 0.7F, 14);
        }
        boolean selfClash = existing.casterId.equals(incoming.casterId);
        Component msg = winner == null
            ? Component.translatable("message.jjkfruits.domain_clash").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
            : Component.translatable(selfClash ? "message.jjkfruits.domain_self_clash" : "message.jjkfruits.domain_clash_won",
                winner.displayName().copy().withColor(winner.owner.color),
                (winner == existing ? incoming : existing).displayName().copy().withColor((winner == existing ? incoming : existing).owner.color))
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceTo(c) < existing.radius + 24) {
                p.sendSystemMessage(msg);
            }
        }
        if (winner != null && selfClash) {
            if (existing.caster() instanceof ServerPlayer sp) {
                int rNew = perfection(incoming);
                int rOld = perfection(existing);
                Component newName = incoming.displayName().copy().withColor(incoming.owner.color);
                Component oldName = existing.displayName().copy().withColor(existing.owner.color);
                Component overlay;
                if (winner == existing) {
                    overlay = Component.translatable("message.jjkfruits.domain_swap_lost", newName, rNew, oldName, rOld).withStyle(ChatFormatting.RED);
                } else if (rNew == rOld) {
                    overlay = Component.translatable("message.jjkfruits.domain_swap_equal", newName, oldName, rNew).withColor(incoming.owner.color);
                } else {
                    overlay = Component.translatable("message.jjkfruits.domain_swap_won", newName, rNew, oldName, rOld).withColor(incoming.owner.color);
                }
                sp.sendOverlayMessage(overlay);
            }
        } else if (winner != null) {
            Domain loser = winner == existing ? incoming : existing;
            if (winner.caster() instanceof ServerPlayer wp) {
                wp.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_clash_you_won", perfection(winner), perfection(loser)).withColor(winner.owner.color));
            }
            if (loser.caster() instanceof ServerPlayer lp) {
                lp.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_clash_you_lost", perfection(loser), perfection(winner)).withStyle(ChatFormatting.RED));
            }
        }
    }

    /**
     * Release a domain: it crumbles over {@link Domain#COLLAPSE_TICKS} (blocks go back from the outside in) with a
     * burst of its colour, then closes. {@code byCaster}: the caster dismissed it (domain key), otherwise it simply
     * ran out. Returns false when it was already closed or collapsing.
     */
    public static boolean release(Domain d, boolean byCaster) {
        if (d.isClosed() || d.isCollapsing()) {
            return false;
        }
        ServerLevel level = d.level;
        int color = d.owner.color;
        double r = d.physicalRadius();
        Vec3 base = d.centerVec;
        Vec3 mid = base.add(0, d.hasBarrier() ? Math.min(r * 0.5, 6.0) : 2.0, 0);
        // the barrier cracks all over and its shards rain inward
        FX.sphere(level, FX.dust(color, 2.6F), base, Math.max(r - 1.0, 2.0), byCaster ? 520 : 320, false);
        FX.sphere(level, FX.dust(0xFFFFFF, 1.4F), base, Math.max(r - 1.0, 2.0), byCaster ? 160 : 80, false);
        FX.implode(level, FX.dust(color, 1.8F), mid, Math.max(r * 0.8, 3.0), byCaster ? 140 : 80);
        FX.ring(level, FX.dust(color, 2.2F), base.add(0, 0.3, 0), Math.max(r - 1.5, 2.0), 90);
        FX.burst(level, ParticleTypes.END_ROD, mid, 40, r * 0.3, 0.05);
        FX.sound(level, mid, ModSounds.DOMAIN_BREAK, 3.0F, 1.0F);
        Vfx.wave(level, base, (float) Math.min(r, 18.0) + 2.0F, color, 16);
        if (byCaster) {
            level.playSound(null, mid.x, mid.y, mid.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 3.0F, 0.5F);
            FX.flashAround(level, mid, r + 16, color, 0.45F, 10);
            FX.shakeAround(level, mid, r + 16, 0.4F, 10);
            Component name = d.displayName().copy().withColor(color);
            if (d.caster() instanceof ServerPlayer cp) {
                cp.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_released", name).withColor(color));
            }
            d.forEachVictim(e -> {
                if (e instanceof ServerPlayer p) {
                    p.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_collapses", name).withStyle(ChatFormatting.GRAY));
                }
            });
        }
        d.collapse();
        return true;
    }

    /** Synced CursedData var: ordinal of the {@link Sorcerer} whose domain this player has open (absent: none). */
    public static final String OPEN_VAR = "domain.open_owner";

    /** Keep {@link #OPEN_VAR} up to date for player casters (the client's domain key reads it). */
    static void trackOpen(Domain d, boolean open) {
        ServerPlayer p = d.level.getServer().getPlayerList().getPlayer(d.casterId);
        if (p == null) {
            return;
        }
        com.jjkfruits.core.CursedData data = com.jjkfruits.core.CursedData.get(p);
        if (open) {
            data.setVar(OPEN_VAR, d.owner.ordinal());
        } else if ((int) data.getVar(OPEN_VAR, -1) == d.owner.ordinal()) {
            data.removeVar(OPEN_VAR);
        }
    }

    /** The character whose domain this player has open, from synced data (works on the client too). */
    public static @Nullable Sorcerer openDomainOwner(com.jjkfruits.core.CursedData data) {
        int o = (int) data.getVar(OPEN_VAR, -1);
        Sorcerer[] all = Sorcerer.values();
        return o >= 0 && o < all.length ? all[o] : null;
    }

    public static List<Domain> active() {
        return ACTIVE;
    }

    /** The domain the entity is trapped in, if any (a crumbling domain no longer holds anyone). */
    public static @Nullable Domain trappingDomain(Entity e) {
        for (Domain d : ACTIVE) {
            if (d.level == e.level() && !d.isClosed() && !d.isCollapsing() && d.isTrapped(e)) {
                return d;
            }
        }
        return null;
    }

    public static @Nullable Domain domainOf(LivingEntity caster) {
        for (Domain d : ACTIVE) {
            if (d.isCaster(caster) && !d.isClosed()) {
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
        return d != null && !d.isCaster(e) && !d.isCollapsing() && d.isParalyzed(e);
    }

    /** Blocks in or on any open domain, and the academy, may not be changed by techniques, players or explosions. */
    public static boolean isProtected(Level level, BlockPos pos) {
        for (Domain d : ACTIVE) {
            if (d.level == level && d.protects(pos)) {
                return true;
            }
        }
        return com.jjkfruits.world.SiteKeeper.isProtected(level, pos);
    }

    /** Used by {@link DomainBlock} to remove leftover barrier blocks (for example after a crash). */
    public static boolean isOwnedBlock(Level level, BlockPos pos) {
        for (Domain d : ACTIVE) {
            if (d.level == level && d.ownsBlock(pos)) {
                return true;
            }
        }
        return DomainSnapshots.isLeftover(level, pos);
    }

    /** Teleport target allowed? Trapped entities must stay in; nobody else may enter. */
    public static boolean canTeleport(Entity e, Vec3 target) {
        Domain trap = trappingDomain(e);
        if (trap != null && trap.hasBarrier()) {
            return trap.contains(target);
        }
        return domainAt(e.level(), target) == null;
    }

    // ---- client visuals -------------------------------------------------------------------------------------

    /** Players this close to a domain's centre get its state. */
    private static final double STATE_RANGE = 256.0;

    /** Tell the clients about a new phase: everyone near, and everyone who already knows the domain. */
    static void broadcastState(Domain d) {
        DomainStatePayload state = d.state();
        boolean closed = state.phase() == DomainStatePayload.Phase.CLOSED;
        for (ServerPlayer p : d.level.players()) {
            if (d.informed.contains(p.getUUID()) || !closed && inStateRange(d, p)) {
                sendState(d, p, state);
            }
        }
    }

    private static boolean inStateRange(Domain d, ServerPlayer p) {
        return d.distanceTo(p.position()) < STATE_RANGE;
    }

    private static void sendState(Domain d, ServerPlayer p, DomainStatePayload state) {
        if (p.connection != null && p.connection.hasChannel(DomainStatePayload.TYPE)) {
            PacketDistributor.sendToPlayer(p, state);
            d.informed.add(p.getUUID());
        }
    }

    /** Players who came near since the last phase change. */
    private static void informNewcomers() {
        for (Domain d : ACTIVE) {
            for (ServerPlayer p : d.level.players()) {
                if (!d.informed.contains(p.getUUID()) && inStateRange(d, p)) {
                    sendState(d, p, d.state());
                }
            }
        }
    }

    /** The client starts with an empty level (login, other dimension, respawn): send everything again. */
    private static void resendStates(Player player) {
        ACTIVE.forEach(d -> d.informed.remove(player.getUUID()));
        informNewcomers();
    }

    // ---- events ---------------------------------------------------------------------------------------------

    private static void onServerTick(ServerTickEvent.Post event) {
        for (Domain d : new ArrayList<>(ACTIVE)) {
            d.tick();
            if (d.isClosed()) {
                ACTIVE.remove(d);
            }
        }
        if (event.getServer().getTickCount() % 20 == 0) {
            informNewcomers();
        }
        DomainSnapshots.tick(event.getServer());
    }

    /** A domain closed while its caster was offline (logout) leaves a stale {@link #OPEN_VAR}: clear it. */
    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && domainOf(p) == null) {
            com.jjkfruits.core.CursedData.get(p).removeVar(OPEN_VAR);
        }
        resendStates(event.getEntity());
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        for (Domain d : new ArrayList<>(ACTIVE)) {
            d.close();
        }
        ACTIVE.clear();
        DomainSnapshots.serverStopping();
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
