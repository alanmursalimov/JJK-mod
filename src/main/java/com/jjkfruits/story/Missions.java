package com.jjkfruits.story;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.boss.BossContent;
import com.jjkfruits.boss.TalkingBoss;
import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.curse.CurseContent;
import com.jjkfruits.curse.CurseGrade;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.domain.HandSign;
import com.jjkfruits.quest.Quest;
import com.jjkfruits.quest.QuestData;
import com.jjkfruits.quest.QuestEngine;
import com.jjkfruits.quest.Quests;
import com.jjkfruits.util.FX;
import com.jjkfruits.world.Site;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The staged parts of the story. At most one runs per site; everybody near it who has the quest takes part and gets the
 * credit, whoever started it. Which stage runs follows from the saved quest progress, so a mission that was lost, or cut
 * off by a restart, goes on with the first unfinished objective.
 */
public final class Missions {
    /** Players this close to the middle take part. */
    private static final double RANGE = 110.0;
    /** The mission is lost when nobody took part for this long. */
    private static final int EMPTY_TICKS = 20 * 30;
    private static final int REST_TICKS = 20 * 20;
    private static final int HOLD_TICKS = 20 * 100;
    private static final double HOLD_RADIUS = 34.0;
    /** A waiting boss loses patience. */
    private static final int WAIT_TICKS = 20 * 60;
    private static final int VOICE = 0xE8C6D0;
    private static final String STITCHED = "stitched";

    static final Vec3 RING = spot(Site.CAMPUS, 119.5, 37, 28.5);
    public static final Vec3 CROSSING = spot(Site.SHIBUYA, 100.5, 25, 100.5);
    public static final Vec3 HALL = spot(Site.SHIBUYA, 118.5, 15, 129.5);
    static final Vec3[] HIDING = {
        spot(Site.SHIBUYA, 60.5, 25, 100.5), spot(Site.SHIBUYA, 98.5, 25, 48.5), spot(Site.SHIBUYA, 146.5, 25, 99.5),
        spot(Site.SHIBUYA, 98.5, 25, 158.5), spot(Site.SHIBUYA, 138.5, 25, 136.5)
    };

    /** One stage: an objective of a quest and what must happen for it. */
    enum Stage {
        EXAM("exam", Site.CAMPUS, RING, 24.0),
        RESCUE("rescue", Site.SHIBUYA, CROSSING, RANGE),
        HOLD("hold", Site.SHIBUYA, CROSSING, HOLD_RADIUS),
        SUZUGAMA("beat_suzugama", Site.SHIBUYA, CROSSING, HOLD_RADIUS),
        NUI("beat_nui", Site.SHIBUYA, HALL, 26.0),
        REMADE("beat_remade", Site.SHIBUYA, CROSSING, HOLD_RADIUS);

        final String objective;
        final Site site;
        final Vec3 middle;
        /** Coming this close starts it. */
        final double trigger;

        Stage(String objective, Site site, Vec3 middle, double trigger) {
            this.objective = objective;
            this.site = site;
            this.middle = middle;
            this.trigger = trigger;
        }

        boolean near(ServerPlayer p) {
            double reach = this == NUI ? 5.0 : 1000.0; // the hall lies below the plaza
            return p.position().subtract(this.middle).horizontalDistance() < this.trigger && Math.abs(p.getY() - this.middle.y) < reach;
        }
    }

    private static final class Mission {
        final Stage stage;
        final ServerBossEvent bar = new ServerBossEvent(java.util.UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
        final List<Mob> mobs = new ArrayList<>();
        int ticks;
        int empty;
        int wave;
        int held;
        boolean fighting;

        Mission(Stage stage) {
            this.stage = stage;
        }
    }

    private static final Map<Site, Mission> RUNNING = new EnumMap<>(Site.class);
    private static final Map<Site, Integer> REST = new EnumMap<>(Site.class);

    private Missions() {
    }

    private static Vec3 spot(Site site, double x, double y, double z) {
        return new Vec3(site.x0 + x, Site.BASE_Y + y, z);
    }

    public static void register(IEventBus bus) {
        Talks.init();
        bus.addListener(LevelTickEvent.Post.class, e -> {
            if (e.getLevel() instanceof ServerLevel level && level.dimension() == Site.LEVEL) {
                for (Site site : Site.values()) {
                    TaleRunner.tick(level, site);
                    tick(level, site);
                }
            }
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            Dialogue.forget(e.getEntity().getUUID());
            TaleRunner.left(e.getEntity().getUUID());
        });
        bus.addListener(ServerStoppedEvent.class, e -> {
            RUNNING.clear();
            REST.clear();
            TaleRunner.clear();
        });
    }

    /** The city is not rebuilt under a running mission. */
    public static boolean isRunning(Site site) {
        return hasMission(site) || TaleRunner.isRunning(site);
    }

    static boolean hasMission(Site site) {
        return RUNNING.containsKey(site);
    }

    // --- Who takes part ----------------------------------------------------------------------------------------------

    /** This objective is open for the player: its quest runs and everything before it in the same quest is finished. */
    private static boolean open(ServerPlayer p, Stage stage) {
        QuestData data = QuestData.get(p);
        for (String id : data.active.keySet()) {
            Quest q = Quests.get(id);
            int i = 0;
            while (q != null && i < q.objectives().size() && data.progress(q, i) >= q.objectives().get(i).count()) {
                i++;
            }
            if (q != null && i < q.objectives().size() && q.objectives().get(i).key().equals(stage.objective)) {
                return true;
            }
        }
        return false;
    }

    private static List<ServerPlayer> team(ServerLevel level, Stage stage) {
        return team(level, stage, false);
    }

    private static List<ServerPlayer> team(ServerLevel level, Stage stage, boolean fallen) {
        return level.players().stream().filter(p -> (fallen || p.isAlive()) && !p.isSpectator() && stage.site.contains(p.getX(), p.getZ())
            && p.position().distanceTo(stage.middle) < RANGE && open(p, stage)).toList();
    }

    private static void credit(List<ServerPlayer> team, Stage stage) {
        team.forEach(p -> QuestEngine.progressSolo(p, stage.objective, 1));
    }

    // --- Running -----------------------------------------------------------------------------------------------------

    private static void tick(ServerLevel level, Site site) {
        Mission m = RUNNING.get(site);
        if (m == null) {
            if (TaleRunner.occupies(level, site)) {
                return; // one story at a time
            }
            int rest = REST.merge(site, -1, Integer::sum);
            if (rest <= 0 && level.getGameTime() % 20 == 0) {
                REST.put(site, 0);
                for (Stage stage : Stage.values()) {
                    // Daigo starts the exam; everything else starts on arrival.
                    if (stage.site == site && stage != Stage.EXAM && team(level, stage).stream().anyMatch(stage::near)) {
                        start(level, stage);
                        return;
                    }
                }
            }
            return;
        }
        // Whoever fell in the last moments of a boss still beat it.
        boolean beaten = m.fighting && m.mobs.stream().allMatch(LivingEntity::isDeadOrDying);
        List<ServerPlayer> team = team(level, m.stage, beaten);
        m.empty = team.isEmpty() ? m.empty + 1 : 0;
        if (m.empty > EMPTY_TICKS) {
            end(level, m, REST_TICKS);
            return;
        }
        if (level.getGameTime() % 100 == 0) {
            for (Stage other : Stage.values()) {
                if (other.site == site && other != m.stage) {
                    team(level, other).stream().filter(other::near)
                        .forEach(p -> p.sendOverlayMessage(Component.translatable("message.jjkfruits.mission_wait").withStyle(ChatFormatting.GRAY)));
                }
            }
        }
        if (m.ticks % 20 == 0) {
            for (ServerPlayer p : List.copyOf(m.bar.getPlayers())) {
                if (!team.contains(p)) {
                    m.bar.removePlayer(p);
                }
            }
            if (m.stage.ordinal() < Stage.SUZUGAMA.ordinal()) { // bosses bring their own bar
                team.forEach(m.bar::addPlayer);
            }
        }
        if (team.isEmpty()) {
            return;
        }
        m.ticks++;
        boolean won = switch (m.stage) {
            case EXAM -> exam(level, m, team);
            case RESCUE -> rescue(level, m, team);
            case HOLD -> hold(level, m, team);
            case SUZUGAMA, NUI, REMADE -> boss(level, m, team);
        };
        if (won) {
            end(level, m, m.stage == Stage.RESCUE || m.stage == Stage.HOLD ? 60 : REST_TICKS);
            if (m.stage != Stage.RESCUE) { // counted one by one
                credit(team, m.stage);
            }
            if (m.stage == Stage.REMADE) {
                team.forEach(Missions::ending);
            }
        }
    }

    private static void start(ServerLevel level, Stage stage) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            team(level, stage).forEach(p -> p.sendOverlayMessage(Component.translatable("message.jjkfruits.mission_peaceful").withStyle(ChatFormatting.RED)));
            return;
        }
        Mission m = new Mission(stage);
        RUNNING.put(stage.site, m);
        List<ServerPlayer> team = team(level, stage);
        for (ServerPlayer p : team) {
            level.playSound(null, p.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.0F, 0.6F);
        }
        switch (stage) {
            case RESCUE -> {
                radio(team, Person.SETSU, "nightfall.start");
                for (Vec3 at : HIDING) {
                    Mob person = place(level, PeopleContent.STORY_PERSON.get(), at, 5);
                    if (person instanceof StoryPerson civilian) {
                        civilian.setWho(Person.CIVILIAN);
                        civilian.setGlowingTag(true); // to find them from across the city
                        m.mobs.add(civilian);
                        for (int i = 0; i < 2; i++) {
                            addCurse(level, m, i == 0 ? CurseGrade.FOUR : pick(level.getRandom(), 40), at, 10);
                        }
                    }
                }
            }
            case HOLD -> radio(team, Person.DAIGO, "nightfall.hold");
            case SUZUGAMA -> {
                radio(team, Person.MIO, "nightfall.bell");
                addBoss(level, m, BossContent.SUZUGAMA.get(), team.size(), false);
            }
            case NUI -> addBoss(level, m, BossContent.NUI.get(), team.size(), false);
            case REMADE -> {
                boolean crown = team.stream().anyMatch(p -> QuestData.get(p).active.containsKey(Quests.CROWN));
                radio(team, Person.SETSU, crown ? "finale.crown" : "finale.dawn");
                addBoss(level, m, BossContent.NUI.get(), team.size(), true);
                addBoss(level, m, BossContent.SUZUGAMA.get(), team.size(), true);
            }
            default -> radio(team, Person.DAIGO, "exam.start");
        }
    }

    private static void end(ServerLevel level, Mission m, int rest) {
        for (Mob mob : m.mobs) {
            if (mob.isAlive()) {
                FX.burst(level, ParticleTypes.SMOKE, mob.position().add(0, 1, 0), 16, 0.4, 0.02);
                mob.discard();
            }
        }
        m.bar.removeAllPlayers();
        if (m.empty > 0) {
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
                if (open(p, m.stage)) {
                    p.sendSystemMessage(Component.translatable("message.jjkfruits.mission_lost").withStyle(ChatFormatting.GRAY));
                }
            }
        }
        RUNNING.remove(m.stage.site);
        REST.put(m.stage.site, rest);
    }

    private static boolean alive(Mission m) {
        m.mobs.removeIf(mob -> !mob.isAlive());
        return !m.mobs.isEmpty();
    }

    /** Three waves in the sparring ring. */
    private static boolean exam(ServerLevel level, Mission m, List<ServerPlayer> team) {
        boolean busy = alive(m);
        if (busy || m.ticks < 60) {
            show(m, Component.translatable("mission.jjkfruits.exam", m.wave, 3), m.wave / 3.0F);
            return false;
        }
        if (m.wave == 3) {
            radio(team, Person.DAIGO, "exam.passed");
            return true;
        }
        m.wave++;
        radio(team, Person.DAIGO, "exam.wave" + m.wave);
        int more = team.size() - 1;
        CurseGrade[] wave = switch (m.wave) {
            case 1 -> new CurseGrade[] {CurseGrade.FOUR, CurseGrade.FOUR, CurseGrade.FOUR};
            case 2 -> new CurseGrade[] {CurseGrade.FOUR, CurseGrade.FOUR, CurseGrade.THREE};
            default -> new CurseGrade[] {CurseGrade.TWO};
        };
        for (CurseGrade g : wave) {
            addCurse(level, m, g, RING, 9);
        }
        for (int i = 0; i < more * 2; i++) {
            addCurse(level, m, m.wave == 1 ? CurseGrade.FOUR : CurseGrade.THREE, RING, 9);
        }
        return false;
    }

    private static boolean rescue(ServerLevel level, Mission m, List<ServerPlayer> team) {
        long left = m.mobs.stream().filter(mob -> mob instanceof StoryPerson && mob.isAlive()).count();
        show(m, Component.translatable("mission.jjkfruits.rescue", left), 1.0F - left / (float) HIDING.length);
        return left == 0;
    }

    /** Time only counts while somebody stands on the crossing. */
    private static boolean hold(ServerLevel level, Mission m, List<ServerPlayer> team) {
        boolean counted = team.stream().anyMatch(m.stage::near);
        if (counted) {
            m.held++;
        }
        int left = (HOLD_TICKS - m.held) / 20;
        show(m, Component.translatable("mission.jjkfruits.hold", left / 60, String.format("%02d", left % 60)), m.held / (float) HOLD_TICKS);
        if (m.ticks % 80 == 1) {
            alive(m);
            int percent = m.held * 100 / HOLD_TICKS;
            for (int i = 0; i < 1 + team.size() && m.mobs.size() < 4 + 3 * team.size(); i++) {
                addCurse(level, m, pick(level.getRandom(), percent), CROSSING, 24);
            }
        }
        if (counted && m.held == HOLD_TICKS / 2) {
            radio(team, Person.DAIGO, "nightfall.half");
            addCurse(level, m, CurseGrade.TWO, CROSSING, 20);
        }
        if (counted && m.held == HOLD_TICKS * 3 / 4) {
            radio(team, Person.SETSU, "nightfall.veil");
            addCurse(level, m, CurseGrade.ONE, CROSSING, 20);
        }
        return m.held >= HOLD_TICKS;
    }

    private static boolean boss(ServerLevel level, Mission m, List<ServerPlayer> team) {
        List<TalkingBoss> bosses = m.mobs.stream().filter(TalkingBoss.class::isInstance).map(TalkingBoss.class::cast).toList();
        if (!m.fighting) {
            if (m.stage == Stage.NUI) {
                // She talks first: the nearest of the team, within talking distance, answers for everybody.
                ServerPlayer close = team.stream().filter(p -> p.distanceToSqr(bosses.getFirst()) < 49.0)
                    .min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(bosses.getFirst()))).orElse(null);
                if (m.wave == 0 && close != null) {
                    m.wave = m.ticks;
                    Dialogue.open(close, bosses.getFirst(), VOICE, "nui_meet");
                }
                if (m.wave > 0 && m.ticks - m.wave > WAIT_TICKS) {
                    ward(team);
                    fight(m);
                }
            } else {
                if (m.ticks % 70 == 20 && m.wave < 3) {
                    TalkingBoss speaker = bosses.get(m.wave % bosses.size());
                    Speech.say(speaker, VOICE, (m.stage == Stage.REMADE ? "remade." : "suzugama.meet.") + ++m.wave, RANGE);
                }
                if (m.ticks > 230) {
                    fight(m);
                    pullStitches(m, team, bosses.getFirst());
                }
            }
        }
        if (bosses.stream().anyMatch(b -> b.isRemoved() && !b.isDeadOrDying())) {
            m.empty = 1;
            end(level, m, REST_TICKS); // gone without a fight: start again
            return false;
        }
        return bosses.stream().allMatch(LivingEntity::isDeadOrDying);
    }

    private static void fight(Mission m) {
        m.fighting = true;
        m.mobs.forEach(mob -> {
            if (mob instanceof TalkingBoss b) {
                b.startFight();
            }
        });
    }

    /** The price of the bargain. */
    private static void pullStitches(Mission m, List<ServerPlayer> team, TalkingBoss nui) {
        for (ServerPlayer p : team) {
            if (m.stage == Stage.REMADE && QuestData.get(p).done.contains(STITCHED)) {
                p.setHealth(Math.max(1.0F, p.getHealth() / 2));
                FX.flash(p, 0xB03048, 0.6F, 20);
                Speech.whisper(p, nui.getDisplayName(), VOICE, "remade.pull");
            }
        }
    }

    // --- Called by conversations -------------------------------------------------------------------------------------

    /** A player right-clicked one of the story's people. */
    public static void talkedTo(ServerPlayer player, StoryPerson person) {
        if (person.who() != Person.CIVILIAN) {
            Dialogue.open(player, person, person.who().color, Talks.first(player, person.who()));
            return;
        }
        if (TaleRunner.rescued(person)) {
            return;
        }
        Mission m = RUNNING.get(Site.SHIBUYA);
        if (m != null && m.stage == Stage.RESCUE && m.mobs.remove(person) && player.level() instanceof ServerLevel level) {
            Speech.say(person, person.who().color, "civilian." + (1 + m.mobs.stream().filter(StoryPerson.class::isInstance).count()), 24);
            FX.burst(level, ParticleTypes.END_ROD, person.position().add(0, 1, 0), 30, 0.4, 0.08);
            level.playSound(null, person.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.6F, 1.5F);
            person.discard();
            List<ServerPlayer> team = team(level, Stage.RESCUE);
            credit(team, Stage.RESCUE);
            if (!team.isEmpty() && team(level, Stage.RESCUE).isEmpty()) { // everybody has saved enough
                end(level, m, 60);
            }
        }
    }

    static void startExam(ServerPlayer player) {
        ServerLevel level = player.level();
        if (level.dimension() != Site.LEVEL || !open(player, Stage.EXAM)) {
            return;
        }
        if (TaleRunner.occupies(level, Site.CAMPUS)) {
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.tale_busy").withStyle(ChatFormatting.GRAY));
            return;
        }
        boolean running = RUNNING.containsKey(Site.CAMPUS);
        if (level.getDifficulty() != Difficulty.PEACEFUL) {
            // The ring is up the stairs: Daigo takes everybody along who is up for it, or this player into the running exam.
            for (ServerPlayer p : running ? List.of(player) : team(level, Stage.EXAM)) {
                if (p.position().distanceTo(RING) > 24 && !HandSign.isForming(p) && DomainManager.trappingDomain(p) == null) {
                    FX.flash(p, 0x000000, 1.0F, 20);
                    p.stopRiding();
                    p.teleportTo(RING.x, RING.y, RING.z + 4);
                    p.resetFallDistance();
                }
            }
        }
        if (!running) {
            start(level, Stage.EXAM);
        }
    }

    /** She has not lost her patience yet. */
    static boolean nuiWaits() {
        Mission m = RUNNING.get(Site.SHIBUYA);
        return m != null && m.stage == Stage.NUI && !m.fighting;
    }

    /** The answer to Nui. With the bargain she never takes off her mask, but her thread stays in the player. */
    static void answerNui(ServerPlayer player, boolean bargain) {
        Mission m = RUNNING.get(Site.SHIBUYA);
        if (!nuiWaits()) {
            return;
        }
        if (bargain) {
            QuestEngine.remember(player, STITCHED);
            m.mobs.forEach(mob -> ((TalkingBoss) mob).setMercy(true));
        }
        ward(team(player.level(), Stage.NUI));
        fight(m);
    }

    /** Setsu's ward for whoever did not keep the voice a secret. */
    private static void ward(List<ServerPlayer> team) {
        for (ServerPlayer p : team) {
            if (QuestData.get(p).done.contains(Talks.TOLD)) {
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 20 * 60 * 5, 2));
            }
        }
    }

    /** Her voice, long before anybody meets her. */
    public static void whisperAfter(ServerPlayer player, Quest q) {
        switch (q.id()) {
            case "first_exorcism", "steady_hands", "awakening", "first_power", "grading", "nightfall", "seamstress" ->
                Speech.whisper(player, Component.translatable("speech.jjkfruits.voice"), VOICE, "voice." + q.id());
            default -> {
            }
        }
    }

    private static void ending(ServerPlayer p) {
        String way = QuestData.get(p).done.contains(Quests.CROWN) ? "crown" : "dawn";
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(30, 120, 40));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.translatable("ending.jjkfruits." + way + ".text")));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.translatable("ending.jjkfruits." + way)));
        p.level().getServer().getPlayerList().broadcastSystemMessage(
            Component.translatable("ending.jjkfruits." + way + ".news", p.getDisplayName()).withStyle(way.equals("crown") ? ChatFormatting.DARK_RED : ChatFormatting.GOLD), false);
        p.sendSystemMessage(Component.translatable("ending.jjkfruits." + way + ".after").withStyle(ChatFormatting.YELLOW));
    }

    // --- Helpers -----------------------------------------------------------------------------------------------------

    /** Somebody who is not here speaks to the team. */
    private static void radio(List<ServerPlayer> team, Person who, String key) {
        team.forEach(p -> Speech.whisper(p, Component.translatable("person.jjkfruits." + who.name().toLowerCase(java.util.Locale.ROOT)), who.color, key));
    }

    private static void show(Mission m, Component text, float progress) {
        if (m.ticks % 10 == 0) {
            m.bar.setName(text);
            m.bar.setProgress(Mth.clamp(progress, 0.0F, 1.0F));
        }
    }

    /** Harder the higher {@code percent} is. */
    static CurseGrade pick(RandomSource random, int percent) {
        return random.nextInt(100) < 15 + percent / 2 ? CurseGrade.THREE : CurseGrade.FOUR;
    }

    private static void addCurse(ServerLevel level, Mission m, CurseGrade grade, Vec3 near, double spread) {
        if (place(level, CurseContent.random(grade, level.getRandom()), near, spread) instanceof CurseBase curse) {
            m.mobs.add(curse);
        }
    }

    private static void addBoss(ServerLevel level, Mission m, EntityType<? extends TalkingBoss> type, int players, boolean finale) {
        TalkingBoss boss = type.create(level, EntitySpawnReason.EVENT);
        Vec3 at = free(level, boss, m.stage.middle, m.mobs.isEmpty() ? 0 : 8);
        boss.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0F, 0.0F);
        boss.prepare(players, finale);
        m.mobs.add(boss);
        level.addFreshEntity(boss);
    }

    static @Nullable Mob place(ServerLevel level, EntityType<? extends Mob> type, Vec3 near, double spread) {
        Mob mob = type.create(level, EntitySpawnReason.EVENT);
        if (mob == null) {
            return null;
        }
        Vec3 at = free(level, mob, near, spread);
        mob.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0F, 0.0F);
        if (mob instanceof CurseBase curse) {
            curse.setStaged();
            if (level.getNearestPlayer(curse, 96.0) instanceof ServerPlayer p) {
                curse.setTarget(p);
            }
        }
        FX.burst(level, ParticleTypes.LARGE_SMOKE, at.add(0, 0.6, 0), 14, 0.4, 0.02);
        return level.addFreshEntity(mob) ? mob : null;
    }

    /** Free ground near a point, also in a city full of holes; the point itself when there is none. */
    static Vec3 free(ServerLevel level, Entity e, Vec3 near, double spread) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < 60; i++) {
            double r = spread * Math.sqrt(random.nextDouble()) + i * 0.1;
            float a = random.nextFloat() * Mth.TWO_PI;
            for (int dy = 0; dy < 12; dy++) {
                Vec3 at = new Vec3(near.x + Mth.cos(a) * r, near.y + (dy % 2 == 0 ? dy / 2 : -(dy / 2) - 1), near.z + Mth.sin(a) * r);
                AABB box = e.getDimensions(e.getPose()).makeBoundingBox(at);
                if (level.noCollision(e, box) && !level.containsAnyLiquid(box) && !level.noCollision(e, box.move(0, -0.6, 0).setMaxY(at.y - 0.01))
                    && level.getEntitiesOfClass(LivingEntity.class, box).isEmpty()) {
                    return at;
                }
            }
        }
        return near;
    }
}
