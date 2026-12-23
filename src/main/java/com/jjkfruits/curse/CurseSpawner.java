package com.jjkfruits.curse;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.world.SiteKeeper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.EventHooks;

/** Sends curses after sorcerers at night in the overworld and in Shibuya, a few at a time. */
public final class CurseSpawner {
    private static final int INTERVAL = 100;
    private static final int NEAR_CAP = 4;
    private static final double NEAR = 64.0;
    private static final int CAP_PER_SORCERER = 12;
    private static final int MIN_DIST = 24;
    private static final int MAX_DIST = 44;
    /** Someone who has no curse around yet gets one close by, so that the first meeting comes soon. */
    private static final int FIRST_MAX_DIST = 30;
    private static final int TRIES = 12;
    private static final int GRADE_THREE_ONE_IN = 5;

    private CurseSpawner() {
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % INTERVAL != 0) {
            return;
        }
        if (!server.overworld().isDarkOutside()) { // the story dimension keeps the same time
            return;
        }
        List<ServerPlayer> sorcerers = server.getPlayerList().getPlayers().stream().filter(p -> CursedData.get(p).isSorcerer()).toList();
        if (sorcerers.isEmpty()) {
            return;
        }
        List<CurseBase> here = new ArrayList<>();
        int total = 0;
        for (ServerLevel l : server.getAllLevels()) {
            List<? extends CurseBase> found = l.getEntities(EntityTypeTest.forClass(CurseBase.class), CurseBase::isAlive);
            total += found.size();
            here.addAll(found);
        }
        for (ServerPlayer p : sorcerers) {
            if (total >= CAP_PER_SORCERER * sorcerers.size()) {
                return;
            }
            ServerLevel level = p.level();
            // isSpawningMonsters covers peaceful difficulty and the spawn_mobs / spawn_monsters game rules.
            if (level != server.overworld() && !SiteKeeper.isArena(level, p.blockPosition()) || !level.isSpawningMonsters() || !p.isAlive() || p.isSpectator()) {
                continue;
            }
            long near = here.stream().filter(c -> c.level() == level && c.distanceToSqr(p) < NEAR * NEAR).count();
            if (near >= NEAR_CAP) {
                continue;
            }
            CurseBase curse = spawnNear(level, p, near == 0 ? FIRST_MAX_DIST : MAX_DIST);
            if (curse != null) {
                here.add(curse);
                total++;
            }
        }
    }

    private static EntityType<? extends CurseBase> pick(RandomSource random) {
        if (random.nextInt(GRADE_THREE_ONE_IN) == 0) {
            return CurseContent.LAMPWICK.get();
        }
        return random.nextBoolean() ? CurseContent.MUMBLER.get() : CurseContent.STAIRLING.get();
    }

    private static @Nullable CurseBase spawnNear(ServerLevel level, ServerPlayer player, int maxDist) {
        RandomSource random = level.getRandom();
        EntityType<? extends CurseBase> type = pick(random);
        for (int i = 0; i < TRIES; i++) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            double dist = Mth.lerp(random.nextDouble(), MIN_DIST + 1, maxDist - 1);
            int x = Mth.floor(player.getX() + Mth.cos(angle) * dist);
            int z = Mth.floor(player.getZ() + Mth.sin(angle) * dist);
            if (!level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
                continue;
            }
            BlockPos pos = ground(level, type, x, player.getBlockY(), z);
            if (pos == null || !level.isPositionEntityTicking(pos) || level.getNearestPlayer(x + 0.5, pos.getY(), z + 0.5, MIN_DIST, false) != null
                || pos.distToCenterSqr(player.position()) > maxDist * maxDist) {
                continue;
            }
            CurseBase curse = type.create(level, EntitySpawnReason.NATURAL);
            if (curse == null) {
                return null;
            }
            curse.snapTo(x + 0.5, pos.getY(), z + 0.5, random.nextFloat() * 360.0F, 0.0F);
            if (!level.noCollision(curse) || !level.isUnobstructed(curse)) {
                continue;
            }
            EventHooks.finalizeMobSpawn(curse, level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.NATURAL, null);
            return level.tryAddFreshEntityWithPassengers(curse) && curse.isAddedToLevel() ? curse : null;
        }
        return null;
    }

    /** Dark, solid ground in this column: near the player's own height first (caves, cellars), else the surface. */
    private static @Nullable BlockPos ground(ServerLevel level, EntityType<?> type, int x, int y, int z) {
        for (int i = 0; i <= 16; i++) {
            BlockPos pos = new BlockPos(x, y + (i % 2 == 0 ? i / 2 : -(i / 2) - 1), z);
            if (fits(level, type, pos)) {
                return pos;
            }
        }
        BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        return fits(level, type, top) ? top : null;
    }

    private static boolean fits(ServerLevel level, EntityType<?> type, BlockPos pos) {
        boolean city = SiteKeeper.isArena(level, pos); // never quite dark there
        return !level.isOutsideBuildHeight(pos) && SpawnPlacementTypes.ON_GROUND.isSpawnPositionOk(level, pos, type)
            && level.getBrightness(LightLayer.BLOCK, pos) <= (city ? 9 : 0) && level.getMaxLocalRawBrightness(pos) <= (city ? 9 : 7);
    }
}
