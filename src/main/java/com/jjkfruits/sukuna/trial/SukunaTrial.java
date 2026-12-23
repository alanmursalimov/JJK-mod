package com.jjkfruits.sukuna.trial;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.FruitRegistry;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.relic.RelicItem;
import com.jjkfruits.sukuna.SukunaFX;
import com.jjkfruits.sukuna.SukunaRegistry;
import com.jjkfruits.sukuna.SukunaTasks;
import com.jjkfruits.sukuna.boss.FingerStrength;
import com.jjkfruits.sukuna.boss.SukunaShadow;
import com.jjkfruits.sukuna.domain.ShrineBuilder;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The trial "in your head": every finger relic sends the player into their own arena in the mindscape dimension,
 * where the king waits, a bit stronger each time. Meanwhile he walks in the player's place and destroys what he
 * finds. Win: the finger is taken in; the last one gives Sukuna's power. Lose: the lethal hit is cancelled, the
 * player is sent back unharmed and can face the same finger again. The inventory is never touched.
 */
public final class SukunaTrial {
    public static final ResourceKey<Level> MINDSCAPE = ResourceKey.create(Registries.DIMENSION, JJKFruits.id("mindscape"));
    public static final int ARENA_SPACING = 1024;
    public static final int ARENA_Y = 80;
    public static final int ARENA_RADIUS = 22;
    public static final int BOSS_SPAWN_TICK = 40;
    public static final int WIN_DELAY = 60;
    /** Ten minutes: nobody can keep him rampaging outside for ever. */
    private static final int MAX_AGE = 20 * 600;

    /** One running trial (server memory only). */
    public static final class Trial {
        public final UUID ownerId;
        public final int arena;
        /** Which finger this fight is about, 1 to {@link FingerStrength#FINGERS}. */
        public final int finger;
        /** He who walks in the player's place, in {@link #from}. */
        final SukunaShadow rampager;
        final ServerLevel from;
        /** A lost fight gives this back, so it is no way to heal. */
        final float healthBefore;
        private final Vec3 center;
        private final Vec3 spawn;
        @Nullable UUID bossId;
        int age;
        int wonAt = -1;
        boolean ending;

        Trial(int arena, int finger, SukunaShadow rampager, ServerPlayer player) {
            this.ownerId = player.getUUID();
            this.arena = arena;
            this.finger = finger;
            this.rampager = rampager;
            this.from = player.level();
            this.healthBefore = player.getHealth();
            this.center = new Vec3(arena * ARENA_SPACING + 0.5, ARENA_Y, 0.5);
            this.spawn = this.center.add(0, 0, 17);
        }

        public Vec3 center() {
            return this.center;
        }

        public @Nullable ServerPlayer owner(MinecraftServer server) {
            return server.getPlayerList().getPlayer(this.ownerId);
        }
    }

    private static final Map<UUID, Trial> ACTIVE = new HashMap<>();
    /** Players currently being moved by the trial itself (cross-dimension travel is otherwise blocked). */
    private static final Set<UUID> MOVING = new HashSet<>();

    private SukunaTrial() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, SukunaTrial::onServerTick);
        bus.addListener(EventPriority.LOWEST, LivingDamageEvent.Pre.class, SukunaTrial::onDamage);
        bus.addListener(EventPriority.HIGHEST, LivingDeathEvent.class, SukunaTrial::onDeath);
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, SukunaTrial::onLogin);
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, SukunaTrial::onLogout);
        bus.addListener(EntityTravelToDimensionEvent.class, SukunaTrial::onTravel);
        bus.addListener(BreakBlockEvent.class, SukunaTrial::onBreak);
        bus.addListener(BlockEvent.EntityPlaceEvent.class, SukunaTrial::onPlace);
        bus.addListener(ServerStoppingEvent.class, e -> {
            for (Trial trial : List.copyOf(ACTIVE.values())) {
                if (trial.wonAt >= 0 && trial.owner(e.getServer()) instanceof ServerPlayer winner) {
                    reward(winner, trial);
                }
            }
            // Saved TrialData brings everyone back on their next login.
            ACTIVE.clear();
            MOVING.clear();
        });
    }

    public static boolean inTrial(ServerPlayer player) {
        return ACTIVE.containsKey(player.getUUID());
    }

    public static @Nullable Trial trialFor(SukunaShadow boss) {
        for (Trial t : ACTIVE.values()) {
            if (boss.getUUID().equals(t.bossId) || boss == t.rampager) {
                return t;
            }
        }
        return null;
    }

    // ---- start ----------------------------------------------------------------------------------------------

    /** A finger was eaten: the king comes for the body. Also used to try again after a loss. Server side. */
    public static void begin(ServerPlayer player, int finger) {
        if (finger >= FingerStrength.FINGERS) {
            FruitRegistry.get(player.level().getServer()).reserve(Sorcerer.SUKUNA, player.getUUID());
        }
        // Start next tick: not in the middle of the item-use code.
        SukunaTasks.later(1, () -> {
            if (player.isAlive() && !player.isRemoved() && !player.hasDisconnected()) {
                start(player, finger);
            } else {
                release(player.level().getServer(), player.getUUID());
            }
        });
    }

    /** The trial ended without a winner: the power is open again (the player keeps the relics they ate). */
    private static void release(MinecraftServer server, UUID player) {
        FruitRegistry.get(server).release(Sorcerer.SUKUNA, player);
    }

    private static void start(ServerPlayer player, int finger) {
        MinecraftServer server = player.level().getServer();
        if (ACTIVE.containsKey(player.getUUID()) || player.level().dimension() == MINDSCAPE) {
            return;
        }
        ServerLevel mind = server.getLevel(MINDSCAPE);
        if (mind == null) {
            JJKFruits.LOGGER.error("Mindscape dimension missing: the relic trial can't start");
            release(server, player.getUUID());
            return;
        }
        player.stopRiding();
        int arena = 0;
        while (arenaUsed(arena)) {
            arena++;
        }
        ServerLevel from = player.level();
        SukunaShadow rampager = SukunaRegistry.SUKUNA_SHADOW.get().create(from, EntitySpawnReason.MOB_SUMMONED);
        rampager.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
        rampager.awaken(finger, true);
        Trial trial = new Trial(arena, finger, rampager, player);
        buildArena(mind, BlockPos.containing(trial.center));
        player.setData(SukunaRegistry.TRIAL.get(), new TrialData(true, player.level().dimension(), player.position(), player.getYRot(), player.getXRot()));
        ACTIVE.put(player.getUUID(), trial);

        FX.implode(from, FX.dust(SukunaFX.CURSED_RED, 1.5F), player.position().add(0, 1, 0), 2.0, 60);
        SukunaFX.sound(from, player.position(), SoundEvents.ELDER_GUARDIAN_CURSE, 1.0F, 0.6F);
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false, false));
        FX.flash(player, 0x000000, 1.0F, 30);
        move(player, mind, trial.spawn, 180.0F, 0.0F);
        player.setDeltaMovement(Vec3.ZERO);

        keepLoaded(from, rampager.position());
        from.addFreshEntity(rampager);
        for (ServerPlayer p : from.players()) {
            if (p.distanceTo(rampager) < 96) {
                p.sendSystemMessage(Component.translatable("message.jjkfruits.rampage", player.getDisplayName()).withStyle(ChatFormatting.DARK_RED));
            }
        }
    }

    /** Keeps the chunks around the rampage running for two seconds, although its player is gone. */
    public static void keepLoaded(ServerLevel level, Vec3 pos) {
        level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, ChunkPos.containing(BlockPos.containing(pos)), 4);
    }

    private static boolean arenaUsed(int arena) {
        for (Trial t : ACTIVE.values()) {
            if (t.arena == arena) {
                return true;
            }
        }
        return false;
    }

    private static void move(ServerPlayer player, ServerLevel level, Vec3 pos, float yRot, float xRot) {
        MOVING.add(player.getUUID());
        try {
            player.teleport(new TeleportTransition(level, pos, Vec3.ZERO, yRot, xRot, TeleportTransition.DO_NOTHING));
        } finally {
            MOVING.remove(player.getUUID());
        }
    }

    // ---- arena ----------------------------------------------------------------------------------------------

    private static void buildArena(ServerLevel level, BlockPos c) {
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        int r = ARENA_RADIUS;
        BlockState air = Blocks.AIR.defaultBlockState();
        // clear leftovers from earlier trials
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r - 3, -3, -r - 3), c.offset(r + 3, 24, r + 3))) {
            if (!level.getBlockState(p).isAir()) {
                level.setBlock(p, air, flags);
            }
        }
        // floor: dark tiles with red rings
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > r + 0.5) {
                    continue;
                }
                BlockState s;
                if (d > r - 1.0) {
                    s = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
                } else if (Math.abs(d - 9) < 0.5 || Math.abs(d - 15) < 0.5) {
                    s = Blocks.RED_NETHER_BRICKS.defaultBlockState();
                } else {
                    int h = Math.floorMod(dx * 73856093 ^ dz * 19349663, 7);
                    s = h == 0 ? Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState() : h < 3 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                }
                level.setBlock(c.offset(dx, -1, dz), s, flags);
                level.setBlock(c.offset(dx, -2, dz), Blocks.BLACKSTONE.defaultBlockState(), flags);
            }
        }
        // ring of pillars with lanterns
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            BlockPos base = c.offset((int) Math.round(Math.cos(a) * (r - 1)), 0, (int) Math.round(Math.sin(a) * (r - 1)));
            for (int y = 0; y < 5; y++) {
                level.setBlock(base.above(y), (y == 4 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState(), flags);
            }
            level.setBlock(base.above(5), Blocks.LANTERN.defaultBlockState(), flags);
        }
        // the shrine in the middle, its gate facing the player's spawn
        ShrineBuilder.build((p, s) -> level.setBlock(p, s, flags), c, Direction.SOUTH, true);
    }

    // ---- ticking ----------------------------------------------------------------------------------------------

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel mind = server.getLevel(MINDSCAPE);
        for (Trial trial : new ArrayList<>(ACTIVE.values())) {
            ServerPlayer player = trial.owner(server);
            if (player == null || mind == null || trial.ending) {
                continue;
            }
            trial.age++;
            if (player.level() != mind) {
                // left somehow (another mod, admin tools): undo the trial
                abort(player, trial, false);
                continue;
            }
            tickTrial(mind, player, trial);
        }
    }

    private static void tickTrial(ServerLevel mind, ServerPlayer player, Trial trial) {
        Vec3 c = trial.center;
        if (trial.age == 15) {
            title(player, Component.translatable("title.jjkfruits.mindscape").withStyle(ChatFormatting.DARK_RED),
                Component.translatable("subtitle.jjkfruits.mindscape").withStyle(ChatFormatting.GRAY), 10, 50, 20);
            SukunaFX.sound(mind, c, SoundEvents.AMBIENT_CAVE.value(), 2.0F, 0.5F);
        }
        if (trial.age < BOSS_SPAWN_TICK && trial.age > 15) {
            FX.implode(mind, FX.dust(0x0A0A0A, 1.5F), c.add(0, 1.2, 0), 3.0, 6);
        }
        if (trial.age == BOSS_SPAWN_TICK) {
            spawnBoss(mind, trial);
            title(player, Component.translatable("title.jjkfruits.boss").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                Component.translatable("subtitle.jjkfruits.finger", trial.finger, FingerStrength.FINGERS).withStyle(ChatFormatting.RED), 5, 40, 15);
        }
        if (trial.age > BOSS_SPAWN_TICK && trial.wonAt < 0 && trial.age % 20 == 0) {
            // boss lost (unloaded, removed by something): bring it back
            if (trial.bossId == null || !(mind.getEntity(trial.bossId) instanceof SukunaShadow s) || !s.isAlive()) {
                spawnBoss(mind, trial);
            }
        }
        // keep the player in the arena
        Vec3 p = player.position();
        boolean inDomain = com.jjkfruits.domain.DomainManager.trappingDomain(player) != null;
        double horiz = Math.sqrt((p.x - c.x) * (p.x - c.x) + (p.z - c.z) * (p.z - c.z));
        if (p.y < c.y - 8 || p.y > c.y + 40 || !inDomain && horiz > ARENA_RADIUS + 6) {
            move(player, mind, trial.spawn, 180.0F, 0.0F);
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
        }
        // ambience
        if (trial.age % 4 == 0) {
            {
                double a = mind.getRandom().nextDouble() * Math.PI * 2;
                double d = mind.getRandom().nextDouble() * ARENA_RADIUS;
                FX.point(mind, FX.dust(SukunaFX.DARK_RED, 1.5F), c.add(Math.cos(a) * d, 0.5 + mind.getRandom().nextDouble() * 6, Math.sin(a) * d));
            }
        }
        if (trial.wonAt >= 0 && trial.age - trial.wonAt >= WIN_DELAY) {
            win(player, trial);
        } else if (trial.wonAt < 0 && trial.age > MAX_AGE) {
            fail(player, trial);
        }
    }

    private static void spawnBoss(ServerLevel mind, Trial trial) {
        SukunaShadow boss = SukunaRegistry.SUKUNA_SHADOW.get().create(mind, EntitySpawnReason.MOB_SUMMONED);
        if (boss == null) {
            return;
        }
        Vec3 c = trial.center;
        boss.snapTo(c.x, c.y, c.z, 0.0F, 0.0F);
        boss.awaken(trial.finger, false);
        trial.bossId = boss.getUUID();
        mind.addFreshEntity(boss);
        SukunaFX.sound(mind, c, SoundEvents.WITHER_SPAWN, 0.8F, 0.7F);
    }

    public static void onBossKilled(SukunaShadow boss) {
        Trial trial = trialFor(boss);
        if (trial == null || boss == trial.rampager || trial.wonAt >= 0 || !(boss.level() instanceof ServerLevel level)) {
            return;
        }
        trial.wonAt = trial.age;
        ServerPlayer player = trial.owner(level.getServer());
        if (player != null) {
            title(player, Component.translatable("title.jjkfruits.victory").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                Component.translatable("subtitle.jjkfruits.victory").withStyle(ChatFormatting.GRAY), 10, 40, 10);
            SukunaFX.sound(level, player.position(), SoundEvents.TOTEM_USE, 1.0F, 0.5F);
        }
    }

    // ---- endings --------------------------------------------------------------------------------------------

    /** What a beaten king leaves behind. Also when the winner disconnects before the victory scene is over. */
    private static void reward(ServerPlayer player, Trial trial) {
        RelicItem.takenIn(player, trial.finger);
        if (trial.finger < FingerStrength.FINGERS) {
            return;
        }
        CursedData.get(player).tiers.put(Sorcerer.SUKUNA, 2); // the domain is a later quest
        CursedPowers.grant(player, Sorcerer.SUKUNA);
        com.jjkfruits.quest.Quest quest = com.jjkfruits.quest.Quests.get("sukuna_1");
        if (!com.jjkfruits.quest.QuestData.get(player).done.contains(quest.id())) {
            com.jjkfruits.quest.QuestEngine.finish(player, quest); // also when it was never started: the domain quest needs it
        }
    }

    private static void win(ServerPlayer player, Trial trial) {
        trial.ending = true;
        ServerLevel back = returnPlayer(player, trial);
        reward(player, trial);
        if (trial.finger < FingerStrength.FINGERS) {
            Vec3 at = player.position().add(0, 1.2, 0);
            FX.explode(back, FX.dust(SukunaFX.CURSED_RED, 2.0F), at, 60, 0.6);
            SukunaFX.sound(back, at, SoundEvents.WITHER_SPAWN, 0.8F, 0.8F);
            return;
        }
        player.setHealth(player.getMaxHealth());
        Vec3 c = player.position().add(0, 1.2, 0);
        FX.explode(back, FX.dust(SukunaFX.CURSED_RED, 3.0F), c, 200, 1.0);
        FX.explode(back, FX.dust(0x0A0A0A, 3.0F), c, 150, 0.7);
        FX.blackFlash(back, c);
        FX.ring(back, FX.dust(SukunaFX.CURSED_RED, 2.0F), player.position().add(0, 0.2, 0), 4.0, 60);
        SukunaFX.sound(back, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 2.0F, 0.6F);
        SukunaFX.sound(back, c, SoundEvents.WITHER_SPAWN, 1.2F, 0.5F);
        FX.shakeAround(back, c, 48, 1.2F, 30);
        FX.flashAround(back, c, 32, SukunaFX.CURSED_RED, 0.6F, 20);
        title(player, Component.translatable("title.jjkfruits.awakened").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
            Component.translatable("subtitle.jjkfruits.awakened").withStyle(ChatFormatting.RED), 10, 70, 20);
        back.getServer().getPlayerList().broadcastSystemMessage(
            Component.translatable("message.jjkfruits.sukuna_awakened", player.getDisplayName()).withStyle(ChatFormatting.DARK_RED), false);
    }

    /** The trial is lost: nobody dies, the relics stay eaten and the player can try again. */
    private static void fail(ServerPlayer player, Trial trial) {
        if (trial.ending) {
            return;
        }
        trial.ending = true;
        ServerLevel back = returnPlayer(player, trial);
        release(back.getServer(), player.getUUID());
        RelicItem.rest(player);
        FX.burst(back, FX.dust(SukunaFX.DARK_RED, 1.2F), player.position().add(0, 1, 0), 40, 0.6, 0.0);
        SukunaFX.sound(back, player.position(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 1.0F, 0.6F);
        title(player, Component.translatable("title.jjkfruits.rejected").withStyle(ChatFormatting.DARK_RED),
            Component.translatable("subtitle.jjkfruits.rejected").withStyle(ChatFormatting.GRAY), 10, 50, 20);
    }

    /** The power is taken away or freed by an operator: this fight is about nothing now. */
    public static void cancel(ServerPlayer player) {
        if (ACTIVE.get(player.getUUID()) instanceof Trial trial && !trial.ending) {
            abort(player, trial, true);
        }
    }

    /** Cancels the fight that has the power reserved, if there is one. */
    public static void cancelReserved(MinecraftServer server) {
        for (Trial trial : List.copyOf(ACTIVE.values())) {
            if (trial.finger >= FingerStrength.FINGERS && trial.owner(server) instanceof ServerPlayer player) {
                cancel(player);
            }
        }
    }

    /** Ended without a result (left the dimension, etc.): free the power. */
    private static void abort(ServerPlayer player, Trial trial, boolean teleport) {
        trial.ending = true;
        if (teleport) {
            returnPlayer(player, trial);
        } else {
            finish(player, trial);
            player.setData(SukunaRegistry.TRIAL.get(), TrialData.NONE);
        }
        release(player.level().getServer(), player.getUUID());
    }

    /** Remove the trial and its boss, restore the player's health, send them back. Returns the level they are in. */
    private static ServerLevel returnPlayer(ServerPlayer player, Trial trial) {
        finish(player, trial);
        TrialData data = player.getData(SukunaRegistry.TRIAL.get());
        player.setData(SukunaRegistry.TRIAL.get(), TrialData.NONE);
        return sendBack(player, data);
    }

    private static void finish(ServerPlayer player, Trial trial) {
        ACTIVE.remove(trial.ownerId);
        removeKings(player.level().getServer(), trial);
        player.setHealth(trial.wonAt >= 0 ? player.getMaxHealth() : trial.healthBefore);
        player.clearFire();
        player.resetFallDistance();
        player.getActiveEffects().stream()
            .filter(e -> e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
            .map(MobEffectInstance::getEffect).toList()
            .forEach(player::removeEffect);
    }

    private static void removeKings(MinecraftServer server, Trial trial) {
        ServerLevel mind = server.getLevel(MINDSCAPE);
        if (mind != null && trial.bossId != null && mind.getEntity(trial.bossId) instanceof SukunaShadow boss) {
            boss.discard();
        }
        if (!trial.rampager.isRemoved()) {
            FX.implode(trial.from, FX.dust(SukunaFX.CURSED_RED, 1.5F), trial.rampager.position().add(0, 1.2, 0), 2.5, 50);
            trial.rampager.discard();
        }
    }

    private static ServerLevel sendBack(ServerPlayer player, TrialData data) {
        MinecraftServer server = player.level().getServer();
        ServerLevel level = data.active() ? server.getLevel(data.returnLevel()) : null;
        Vec3 pos = data.returnPos();
        float yRot = data.yRot();
        float xRot = data.xRot();
        if (level == null || level.dimension() == MINDSCAPE) {
            level = server.overworld();
            pos = Vec3.atBottomCenterOf(level.getRespawnData().pos());
            yRot = 0.0F;
            xRot = 0.0F;
        }
        move(player, level, pos, yRot, xRot);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false)); // the ground may be gone by now
        return level;
    }

    private static void title(ServerPlayer p, Component title, Component sub, int in, int stay, int out) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
        p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
    }

    // ---- events ---------------------------------------------------------------------------------------------

    /** The lethal hit never lands: cancel it and lose the trial instead. */
    private static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Trial trial = ACTIVE.get(player.getUUID());
        if (trial == null) {
            return;
        }
        if (trial.ending || trial.wonAt >= 0) {
            event.setNewDamage(0.0F);
            return;
        }
        if (event.getNewDamage() >= player.getHealth() + player.getAbsorptionAmount()) {
            event.setNewDamage(0.0F);
            loseNextTick(player, trial);
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ACTIVE.get(player.getUUID()) instanceof Trial trial) {
            event.setCanceled(true);
            player.setHealth(1.0F);
            loseNextTick(player, trial);
        }
    }

    private static void loseNextTick(ServerPlayer player, Trial trial) {
        if (trial.ending) {
            return;
        }
        trial.ending = true; // stop ticking and block further damage
        player.invulnerableTime = 40;
        SukunaTasks.later(1, () -> {
            trial.ending = false;
            fail(player, trial);
        });
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Trial trial = ACTIVE.remove(player.getUUID());
            if (trial != null) {
                if (trial.wonAt >= 0) {
                    reward(player, trial);
                }
                release(player.level().getServer(), player.getUUID());
                removeKings(player.level().getServer(), trial);
            }
        }
    }

    /** A trial interrupted by logout or server stop: return the player and free the power. */
    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        TrialData data = player.getData(SukunaRegistry.TRIAL.get());
        if (data.active() && !ACTIVE.containsKey(player.getUUID())) {
            player.setData(SukunaRegistry.TRIAL.get(), TrialData.NONE);
            sendBack(player, data);
            release(player.level().getServer(), player.getUUID());
            if (RelicItem.pending(CursedData.get(player))) { // else they had already won
                player.sendSystemMessage(Component.translatable("message.jjkfruits.trial_interrupted").withStyle(ChatFormatting.GRAY));
            }
        } else if (!data.active() && player.level().dimension() == MINDSCAPE && !ACTIVE.containsKey(player.getUUID())) {
            sendBack(player, TrialData.NONE);
        }
    }

    private static void onTravel(EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ACTIVE.containsKey(player.getUUID()) && !MOVING.contains(player.getUUID())) {
            event.setCanceled(true);
        }
    }

    private static void onBreak(BreakBlockEvent event) {
        if (event.getLevel() instanceof Level level && level.dimension() == MINDSCAPE && !event.getPlayer().isCreative()) {
            event.setCanceled(true);
        }
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof Level level && level.dimension() == MINDSCAPE
            && !(event.getEntity() instanceof ServerPlayer p && p.isCreative())) {
            event.setCanceled(true);
        }
    }
}
