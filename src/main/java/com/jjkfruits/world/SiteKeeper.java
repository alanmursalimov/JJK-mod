package com.jjkfruits.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.jjkfruits.core.CursedEvents;
import com.jjkfruits.domain.DomainManager;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorStandItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.HangingEntityItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Looks after the {@link Site}s: what may be broken, noticing every change, and putting it all back from the blueprint.
 * Nobody can build here, so a rebuild never destroys anything a player made or stored.
 */
public final class SiteKeeper {
    /** Blocks placed per tick while a site is rebuilt. */
    private static final int BLOCKS_PER_TICK = 160;
    private static final int SECTIONS_PER_TICK = 6;
    /** Ticks without a hit on or by any player before a rebuild may go on. */
    private static final int QUIET_TICKS = 200;
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE;

    /** So long nobody moves off the last damaged sections: what is left waits for the next rebuild. */
    private static final int STUCK_TICKS = 20 * 60;

    /** Blocks an explosion hit this tick. They go after it is over, so they still give cover from it. */
    private static final List<BlockPos> BLASTED = new ArrayList<>();
    /** The change comes from the rebuild itself. */
    private static boolean placing;

    private SiteKeeper() {
    }

    static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> {
            ServerLevel level = e.getServer().getLevel(Site.LEVEL);
            if (level != null) {
                BLASTED.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS));
                tick(level);
            }
            BLASTED.clear();
        });
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, e -> {
            if (forbids(e.getEntity()) && e.getLevel().getBlockState(e.getPos()).getBlock() instanceof FlowerPotBlock) {
                e.setUseBlock(net.minecraft.util.TriState.FALSE); // else the plant goes straight into the inventory
            }
            Item item = e.getItemStack().getItem();
            if (forbids(e.getEntity()) && (item instanceof BlockItem || item instanceof BucketItem || item instanceof FlintAndSteelItem || item instanceof FireChargeItem
                || item instanceof ArmorStandItem || item instanceof HangingEntityItem)) {
                e.setUseItem(net.minecraft.util.TriState.FALSE);
            }
        });
        bus.addListener(PlayerInteractEvent.RightClickItem.class, e -> {
            // Not every BlockItem: carrots and berries are food.
            if (forbids(e.getEntity()) && (e.getItemStack().getItem() instanceof BucketItem || e.getItemStack().getItem() instanceof PlaceOnWaterBlockItem)) {
                e.setCanceled(true);
            }
        });
        // The city grows back, so its blocks are not loot.
        bus.addListener(BlockDropsEvent.class, e -> {
            if (Site.at(e.getLevel(), e.getPos()) != null) {
                e.setCanceled(true);
            }
        });
        bus.addListener(EventPriority.LOWEST, ExplosionEvent.Detonate.class, e -> {
            if (e.getLevel() instanceof ServerLevel level && level.dimension() == Site.LEVEL && e.getExplosion().getBlockInteraction() != Explosion.BlockInteraction.KEEP
                && e.getExplosion().getBlockInteraction() != Explosion.BlockInteraction.TRIGGER_BLOCK) {
                BLASTED.addAll(e.getAffectedBlocks());
                e.getAffectedBlocks().clear();
            }
        });
    }

    private static boolean forbids(Player player) {
        return player.level().dimension() == Site.LEVEL && !player.isCreative();
    }

    /** The academy stands, whatever happens. */
    public static boolean isProtected(Level level, BlockPos pos) {
        Site site = Site.at(level, pos);
        return site != null && site.safe;
    }

    /** Fights may tear this up even where mob griefing is off. */
    public static boolean isArena(Level level, BlockPos pos) {
        Site site = Site.at(level, pos);
        return site != null && !site.safe;
    }

    /** Every block change in the story dimension ends up here (mixin.LevelChunkMixin). */
    public static void changed(ServerLevel level, BlockPos pos, BlockState from, BlockState to) {
        Site site = placing ? null : Site.at(level, pos);
        // An opened door or a domain that puts everything back is no damage to the city.
        if (site != null && to != site.original(pos) && (site.safe || !from.is(to.getBlock()) && !DomainManager.isOwnedBlock(level, pos))) {
            SiteDamage.get(level).changed(site, SectionPos.asLong(pos), level.getGameTime());
        }
    }

    private static void tick(ServerLevel level) {
        SiteDamage damage = SiteDamage.get(level);
        if (damage.isDirty() && level.getGameTime() % 20 == 0) {
            level.getDataStorage().scheduleSave(); // chunks are saved within seconds: a crash must not forget their damage
        }
        for (Site site : Site.values()) {
            SiteDamage.Entry e = damage.of(site);
            if (e.sections.isEmpty() || level.getGameTime() - e.since < site.rebuildAfter || !quiet(level, site)) {
                continue;
            }
            if (!e.rebuilding) {
                e.rebuilding = true;
                // from the ground up
                List<Long> order = new ArrayList<>(e.sections);
                order.sort(Comparator.comparingInt(SectionPos::y));
                e.sections.clear();
                e.sections.addAll(order);
                tell(level, site, "message.jjkfruits.rebuild_start");
            }
            rebuild(level, site, e);
            damage.setDirty();
            if (e.sections.isEmpty() || e.stuck > STUCK_TICKS) {
                e.since = level.getGameTime();
                e.stuck = 0;
                e.rebuilding = false;
                tell(level, site, "message.jjkfruits.rebuild_done");
            }
        }
    }

    /**
     * Operators: rebuild as soon as it is quiet, or let the waiting time start again. Returns the number of damaged
     * sections. {@code now} goes through the whole site, so it also brings an old world up to a newer blueprint.
     */
    public static int setTimer(ServerLevel level, boolean now) {
        SiteDamage damage = SiteDamage.get(level);
        int sections = 0;
        for (Site site : Site.values()) {
            SiteDamage.Entry e = damage.of(site);
            sections += e.sections.size();
            e.since = level.getGameTime() - (now ? site.rebuildAfter : 0);
            e.rebuilding = false;
            for (int y = 0; now && y < site.canvas().sy; y += 16) {
                for (int x = 0; x < site.sizeX; x += 16) {
                    for (int z = 0; z < site.sizeZ; z += 16) {
                        e.sections.add(SectionPos.asLong(new BlockPos(site.x0 + x, Site.BASE_Y + y, z)));
                    }
                }
            }
        }
        damage.setDirty();
        return sections;
    }

    private static void tell(ServerLevel level, Site site, String key) {
        if (site.safe) {
            return; // small repairs all the time
        }
        for (ServerPlayer p : level.players()) {
            if (site.contains(p.getX(), p.getZ())) {
                p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    /** No domain is open there and nobody is fighting. */
    private static boolean quiet(ServerLevel level, Site site) {
        if (com.jjkfruits.story.Missions.isRunning(site) || DomainManager.active().stream().anyMatch(d -> d.level == level && site.contains(d.centerVec.x, d.centerVec.z))) {
            return false;
        }
        return level.players().stream().noneMatch(p -> site.contains(p.getX(), p.getZ()) && CursedEvents.fought(p, QUIET_TICKS));
    }

    private static void rebuild(ServerLevel level, Site site, SiteDamage.Entry e) {
        int budget = BLOCKS_PER_TICK;
        e.stuck++;
        for (long id : e.sections.stream().limit(SECTIONS_PER_TICK).toList()) {
            SectionPos section = SectionPos.of(id);
            if (!level.hasChunk(section.x(), section.z()) || !level.areEntitiesLoaded(section.chunk().pack())) {
                // Usually nobody is here: load it in the background, and this section stays in front until that is done.
                level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, section.chunk(), 2);
                e.stuck = 0;
                continue;
            }
            AABB box = AABB.encapsulatingFullBlocks(section.origin(), section.origin().offset(15, 15, 15)).inflate(1.0);
            if (!level.getEntitiesOfClass(LivingEntity.class, box, l -> l.isAlive() && !l.isSpectator() && !(l instanceof ArmorStand)).isEmpty()) {
                e.sections.addLast(id); // not on top of anyone: this one waits (addLast moves it)
                continue;
            }
            e.stuck = 0;
            budget = restore(level, site, section, budget);
            if (budget == 0) {
                return;
            }
            e.sections.remove(id);
        }
    }

    /** Puts blocks back until the budget is used up. Returns what is left of it: more than 0 means the section is whole. */
    private static int restore(ServerLevel level, Site site, SectionPos section, int budget) {
        BlockPos o = section.origin();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        placing = true;
        try {
            for (int i = 0; i < 4096; i++) {
                p.set(o.getX() + (i & 15), o.getY() + (i >> 8), o.getZ() + (i >> 4 & 15));
                BlockState want = site.original(p);
                if (level.getBlockState(p) == want) {
                    continue;
                }
                if (budget == 0) {
                    return 0;
                }
                level.setBlock(p, want, PLACE_FLAGS);
                if (budget-- % 24 == 0 && !want.isAir()) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, want), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.05);
                    level.playSound(null, p, want.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.7F, 0.8F);
                }
            }
            return Math.max(budget, 1); // whole, even if this used up the last of it
        } finally {
            placing = false;
        }
    }
}
