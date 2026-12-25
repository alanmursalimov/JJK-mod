package com.jjkfruits.story;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.boss.BossContent;
import com.jjkfruits.boss.Duelist;
import com.jjkfruits.boss.Role;
import com.jjkfruits.boss.TalkingBoss;
import com.jjkfruits.curse.CurseContent;
import com.jjkfruits.curse.CurseGrade;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.quest.Parties;
import com.jjkfruits.quest.Quest;
import com.jjkfruits.quest.QuestData;
import com.jjkfruits.quest.QuestEngine;
import com.jjkfruits.quest.Quests;
import com.jjkfruits.util.FX;
import com.jjkfruits.world.Site;
import com.jjkfruits.world.SiteTravel;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Plays the scenes of a {@link Tale}: people talk, something happens, people talk again, and everybody is taken to the next
 * scene. Players take part from the moment they enter through the guide book until they leave the place or die; friends on
 * the same scene play it together. At most one scene runs per site.
 */
public final class TaleRunner {
    private static final int EMPTY_TICKS = 100;
    /** Where the players appear, seen from the middle of the scene; they look north. */
    private static final Vec3 ENTRANCE = new Vec3(0, 0, 8);
    private static final int NAME = 0xC8B8D8;

    private enum Step { OPEN, PLAY, CLOSE }

    private static final class Run {
        final Quest quest;
        final Tale tale;
        final int index;
        final Tale.Scene scene;
        final Vec3 at;
        final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
        /** Curses, enemies and people to rescue. */
        final List<Mob> mobs = new ArrayList<>();
        /** Those who only talk. */
        final List<Duelist> cast = new ArrayList<>();
        final List<Duelist> allies = new ArrayList<>();
        /** Everybody who took part, also those who fell. */
        final Set<UUID> crew = new HashSet<>();
        final Set<UUID> sneaking = new HashSet<>();
        Step step = Step.OPEN;
        int ticks;
        int empty;
        int line;
        /** Of {@link #ticks}, when the next line is due. */
        int next = 40;
        int wave;
        int people;
        int saved;
        int spoken;
        /** Somebody it needs was unloaded, too far from the players: once more from the beginning. */
        boolean lost;

        Run(Quest quest, Tale tale, int index) {
            this.quest = quest;
            this.tale = tale;
            this.index = index;
            this.scene = tale.scenes().get(index);
            this.at = this.scene.site().spot(this.scene.spot());
        }

        boolean isFor(@Nullable Place p) {
            return p != null && p.quest == this.quest && p.index == this.index;
        }

        void step(Step step) {
            this.step = step;
            this.ticks = 0;
            this.line = 0;
            this.next = 20;
        }
    }

    /** Where in a tale a player is. */
    private record Place(Quest quest, Tale tale, int index) {
        Tale.Scene scene() {
            return this.tale.scenes().get(this.index);
        }
    }

    private static final Map<Site, Run> RUNNING = new EnumMap<>(Site.class);
    /** Players who entered their tale and are still there. */
    private static final Set<UUID> INSIDE = new HashSet<>();

    private TaleRunner() {
    }

    static boolean isRunning(Site site) {
        return RUNNING.containsKey(site);
    }

    /** Somebody is here for a tale: the main story does not start on top of it. */
    static boolean occupies(ServerLevel level, Site site) {
        return isRunning(site) || level.players().stream().anyMatch(p -> INSIDE.contains(p.getUUID()) && site.contains(p.getX(), p.getZ())
            && place(p) instanceof Place now && now.scene().site() == site);
    }

    /** They gave their tale up or went on a journey: it goes on only when they enter it again. */
    public static void left(UUID player) {
        INSIDE.remove(player);
    }

    static void clear() {
        RUNNING.clear();
        INSIDE.clear();
    }

    private static @Nullable Place place(ServerPlayer p) {
        QuestData data = QuestData.get(p);
        for (String id : data.active.keySet()) {
            Tale t = Tale.of(id);
            Quest q = Quests.get(id);
            for (int i = 0; t != null && q != null && i < t.scenes().size(); i++) {
                if (data.progress(q, i) == 0) {
                    return new Place(q, t, i);
                }
            }
        }
        return null;
    }

    // --- Coming in ---------------------------------------------------------------------------------------------------

    /** Just started: whoever has a party member in the same tale joins them where they are; the others hear of it. */
    public static void begun(ServerPlayer player, Quest q, List<Integer> progress) {
        for (UUID id : Parties.get(player.level().getServer()).members(player.getUUID())) {
            ServerPlayer friend = player.level().getServer().getPlayerList().getPlayer(id);
            if (friend == null || friend == player) {
                continue;
            }
            List<Integer> theirs = QuestData.get(friend).active.get(q.id());
            if (theirs != null) {
                for (int i = 0; i < progress.size() && i < theirs.size(); i++) {
                    progress.set(i, Math.max(progress.get(i), theirs.get(i)));
                }
            } else {
                friend.sendSystemMessage(Component.translatable("message.jjkfruits.tale_friend", player.getDisplayName(), q.title()).withStyle(ChatFormatting.AQUA));
            }
        }
    }

    /** The guide book's button: to the current scene of the running tale. */
    public static void enter(ServerPlayer player) {
        Place now = place(player);
        if (now == null || !SiteTravel.ready(player)) {
            return;
        }
        Site site = now.scene().site();
        Run run = RUNNING.get(site);
        if (Missions.hasMission(site) || run != null && !run.isFor(now)) {
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.tale_busy").withStyle(ChatFormatting.GRAY));
        } else if (player.level().getDifficulty() == Difficulty.PEACEFUL) {
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.mission_peaceful").withStyle(ChatFormatting.RED));
        } else {
            bring(player, now);
        }
    }

    private static void bring(ServerPlayer player, Place to) {
        ServerLevel level = player.level().getServer().getLevel(Site.LEVEL);
        if (level == null) {
            return;
        }
        Vec3 at = to.scene().site().spot(to.scene().spot()).add(ENTRANCE);
        INSIDE.add(player.getUUID());
        SiteTravel.place(player, to.scene().site(), level.hasChunkAt(net.minecraft.core.BlockPos.containing(at)) ? Missions.free(level, player, at, 1.5) : at, 180.0F);
    }

    // --- Running -----------------------------------------------------------------------------------------------------

    static void tick(ServerLevel level, Site site) {
        if (level.getGameTime() % 20 == 0) {
            // Whoever left the place, by whatever way, is no longer part of it.
            INSIDE.removeIf(id -> {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
                return p == null || p.isAlive() && p.level().dimension() != Site.LEVEL;
            });
        }
        Run run = RUNNING.get(site);
        if (run == null) {
            if (level.getGameTime() % 10 == 0 && !Missions.hasMission(site)) {
                for (ServerPlayer p : level.players()) {
                    Place now = INSIDE.contains(p.getUUID()) && p.isAlive() && site.contains(p.getX(), p.getZ()) ? place(p) : null;
                    if (now != null && now.scene().site() == site) {
                        RUNNING.put(site, new Run(now.quest, now.tale, now.index));
                        return;
                    }
                }
            }
            return;
        }
        List<ServerPlayer> team = level.players().stream().filter(p -> INSIDE.contains(p.getUUID()) && p.isAlive() && !p.isSpectator()
            && site.contains(p.getX(), p.getZ()) && run.isFor(place(p))).toList();
        run.empty = team.isEmpty() ? run.empty + 1 : 0;
        if (run.empty > EMPTY_TICKS) {
            // Nobody is left to win it, but whoever already did gets it.
            if (run.step == Step.CLOSE) {
                credit(level, run);
            }
            end(level, site, run);
            return;
        }
        if (team.isEmpty()) {
            return;
        }
        if (run.ticks++ == 0 && run.step == Step.OPEN) {
            begin(level, run, team);
        }
        team.forEach(p -> run.crew.add(p.getUUID()));
        if (run.ticks % 20 == 0) {
            keepBar(run, team);
        }
        switch (run.step) {
            case OPEN -> {
                if (talk(run, team, run.scene.open())) {
                    run.step(run.scene.type() == Tale.Type.TALK ? Step.CLOSE : Step.PLAY);
                    if (run.step == Step.PLAY) {
                        run.mobs.forEach(m -> start(m, team.size()));
                        run.allies.forEach(TalkingBoss::startFight);
                    }
                }
            }
            case PLAY -> {
                if (run.ticks % 40 == 0) {
                    keepAllies(level, run, team);
                }
                float done = play(level, run, team);
                if (run.lost) {
                    end(level, site, run);
                    team.forEach(p -> bring(p, place(p)));
                    return;
                }
                remark(run, team, done);
                if (done >= 1.0F) {
                    if (run.scene.type() != Tale.Type.BOSS) { // bosses die in their own time
                        vanish(level, run.mobs);
                    }
                    run.bar.removeAllPlayers();
                    level.playSound(null, team.getFirst().blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.0F, 1.2F);
                    run.step(Step.CLOSE);
                }
            }
            case CLOSE -> {
                if (talk(run, team, run.scene.close())) {
                    for (ServerPlayer p : team) { // a closed domain would pull them back out of the next scene
                        Domain d = DomainManager.trappingDomain(p);
                        if (d != null) {
                            DomainManager.release(d, false);
                            run.line = run.scene.close().size();
                            run.next = run.ticks + 10;
                            return;
                        }
                    }
                    credit(level, run);
                    end(level, site, run);
                    team.forEach(p -> onward(p, run));
                }
            }
        }
    }

    /** Only now it is clear how many have come. */
    private static void start(Mob m, int players) {
        if (m instanceof TalkingBoss b) {
            b.growFor(players);
            b.startFight();
        }
    }

    private static void begin(ServerLevel level, Run run, List<ServerPlayer> team) {
        for (ServerPlayer p : team) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 45, 15));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(run.scene.goal())));
            p.connection.send(new ClientboundSetTitleTextPacket(run.index == 0 ? run.quest.title() : Component.empty()));
            if (run.index == 0) {
                p.sendOverlayMessage(Component.translatable("message.jjkfruits.tale_skip").withStyle(ChatFormatting.GRAY));
            }
        }
        List<Role> cast = run.scene.cast();
        for (int i = 0; i < cast.size(); i++) {
            run.cast.add(actor(level, cast.get(i), run.at.add((i - (cast.size() - 1) / 2.0) * 2.6, 0, 1.5), 0.0F));
        }
        List<Role> foes = run.scene.foes();
        for (int i = 0; i < foes.size(); i++) {
            Duelist foe = create(level, foes.get(i));
            if (foes.size() > 1) { // together as strong as one and a third
                foe.weaken(0.65);
            }
            foe.prepare(1, run.scene.strong());
            put(level, foe, run.at.add((i - (foes.size() - 1) / 2.0) * 3.5, 0, -5), 0.0F);
            run.mobs.add(foe);
        }
        keepAllies(level, run, team);
    }

    private static Duelist create(ServerLevel level, Role role) {
        Duelist d = BossContent.DUELIST.get().create(level, EntitySpawnReason.EVENT);
        d.setRole(role);
        return d;
    }

    private static Duelist actor(ServerLevel level, Role role, Vec3 at, float yaw) {
        Duelist d = create(level, role);
        d.prepare(1, false);
        put(level, d, at, yaw);
        return d;
    }

    private static void put(ServerLevel level, Duelist d, Vec3 at, float yaw) {
        Vec3 spot = Missions.free(level, d, at, 0);
        d.snapTo(spot.x, spot.y, spot.z, yaw, 0.0F);
        d.setYBodyRot(yaw);
        d.setYHeadRot(yaw);
        level.addFreshEntity(d);
    }

    /** They belong to a player; when that one is gone, they come back with another. */
    private static void keepAllies(ServerLevel level, Run run, List<ServerPlayer> team) {
        List<Role> roles = run.scene.allies();
        run.allies.removeIf(d -> !d.isAlive());
        for (int i = 0; i < roles.size(); i++) {
            if (Duelist.among(run.allies, roles.get(i)) == null) {
                ServerPlayer master = team.get(i % team.size());
                Duelist d = create(level, roles.get(i));
                d.prepare(1, false);
                d.setMercy(true); // a friend has no second phase
                d.bindTo(master);
                put(level, d, run.step == Step.OPEN ? run.at.add(i == 0 ? -3 : 3, 0, 4.5) : master.position(), 180.0F);
                if (run.step != Step.OPEN) {
                    d.startFight();
                }
                run.allies.add(d);
            }
        }
    }

    // --- Talking -----------------------------------------------------------------------------------------------------

    /** One line after the other; true when all are said. Sneaking skips the wait. */
    private static boolean talk(Run run, List<ServerPlayer> team, List<List<String>> lines) {
        boolean skip = false;
        for (ServerPlayer p : team) {
            if (!p.isShiftKeyDown()) {
                run.sneaking.remove(p.getUUID());
            } else if (run.sneaking.add(p.getUUID())) {
                skip = true;
            }
        }
        if (skip && run.line > 0 || run.ticks >= run.next) {
            if (run.line == lines.size()) {
                return true;
            }
            List<String> line = lines.get(run.line++);
            say(run, team, line);
            run.next = run.ticks + 40 + Math.round(line.get(1).length() * 1.05F);
        }
        return false;
    }

    private static void say(Run run, List<ServerPlayer> team, List<String> line) {
        String who = line.get(0);
        Component name = Component.empty();
        Component words = Component.literal(line.get(1));
        int color = NAME;
        if (who.startsWith("@")) {
            name = Component.literal(who.substring(1));
        } else if (who.isEmpty()) {
            words = words.copy().withStyle(ChatFormatting.ITALIC);
        } else {
            Role role = Role.of(who);
            name = Component.translatable("role.jjkfruits." + who);
            color = role.color;
            List<LivingEntity> there = new ArrayList<>(run.cast);
            there.addAll(run.allies);
            there.addAll(run.mobs);
            Duelist speaker = Duelist.among(there, role);
            if (speaker != null) {
                speaker.talk();
            }
        }
        for (ServerPlayer p : team) {
            PacketDistributor.sendToPlayer(p, new SpeechPayload(name, words, color));
        }
    }

    /** What somebody shouts in the middle of it, spread evenly over the scene. */
    private static void remark(Run run, List<ServerPlayer> team, float done) {
        List<List<String>> during = run.scene.during();
        if (run.spoken < during.size() && done >= (run.spoken + 1.0F) / (during.size() + 1) && done < 1.0F) {
            say(run, team, during.get(run.spoken++));
        }
    }

    // --- What happens ------------------------------------------------------------------------------------------------

    /** One tick; returns how much is done, 1 = won. */
    private static float play(ServerLevel level, Run run, List<ServerPlayer> team) {
        return switch (run.scene.type()) {
            case TALK -> 1.0F;
            case FIGHT -> fight(level, run, team);
            case BOSS -> boss(level, run);
            case SURVIVE -> survive(level, run, team);
            case RESCUE -> rescue(level, run);
        };
    }

    /** Under a roof there is less room. */
    private static double room(Run run) {
        return switch (run.scene.spot()) {
            case "gym", "cellar", "theatre", "hall", "tomb" -> 9.0;
            default -> 14.0;
        };
    }

    private static void curse(ServerLevel level, Run run, CurseGrade grade) {
        Mob mob = Missions.place(level, CurseContent.random(grade, level.getRandom()), run.at, room(run));
        if (mob != null) {
            run.mobs.add(mob);
        }
    }

    private static boolean unloaded(Mob m) {
        return m.getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK;
    }

    private static float fight(ServerLevel level, Run run, List<ServerPlayer> team) {
        run.lost = run.mobs.stream().anyMatch(TaleRunner::unloaded);
        run.mobs.removeIf(m -> !m.isAlive());
        int waves = run.scene.waves().size();
        if (run.mobs.isEmpty() && run.ticks >= run.next) {
            if (run.wave == waves) {
                return 1.0F;
            }
            List<String> wave = run.scene.waves().get(run.wave++);
            for (String grade : wave) {
                curse(level, run, switch (grade) {
                    case "1" -> CurseGrade.ONE;
                    case "2" -> CurseGrade.TWO;
                    case "3" -> CurseGrade.THREE;
                    default -> CurseGrade.FOUR;
                });
            }
            for (int i = 0; i < (team.size() - 1) * 2; i++) {
                curse(level, run, run.wave == 1 ? CurseGrade.FOUR : CurseGrade.THREE);
            }
        }
        if (!run.mobs.isEmpty()) {
            run.next = run.ticks + 40; // a breath between two waves
        }
        show(run, Component.translatable("mission.jjkfruits.wave", run.wave, waves), (run.wave - 1.0F) / waves);
        return Mth.clamp((run.wave - 0.5F) / waves, 0.0F, 0.99F);
    }

    private static float boss(ServerLevel level, Run run) {
        float left = 0;
        for (Mob m : run.mobs) {
            if (m.isRemoved() && !m.isDeadOrDying()) { // gone without a fight: from the beginning
                run.lost = true;
                return 0;
            }
            left += m.isDeadOrDying() ? 0 : m.getHealth() / m.getMaxHealth();
        }
        return run.mobs.stream().allMatch(LivingEntity::isDeadOrDying) ? 1.0F : Math.min(0.99F, 1.0F - left / run.mobs.size());
    }

    private static float survive(ServerLevel level, Run run, List<ServerPlayer> team) {
        int all = run.scene.seconds() * 20;
        int left = Math.max(0, all - run.ticks);
        run.mobs.removeIf(m -> !m.isAlive());
        if (run.ticks % 80 == 1) {
            int percent = run.ticks * 100 / all;
            for (int i = 0; i < 1 + team.size() && run.mobs.size() < 4 + 3 * team.size(); i++) {
                curse(level, run, Missions.pick(level.getRandom(), percent));
            }
        }
        if (run.ticks == all * 2 / 3) {
            curse(level, run, CurseGrade.TWO);
        }
        show(run, Component.translatable("mission.jjkfruits.survive", left / 1200, String.format("%02d", left / 20 % 60)), run.ticks / (float) all);
        return Math.min(1.0F, run.ticks / (float) all);
    }

    private static float rescue(ServerLevel level, Run run) {
        int all = run.scene.count();
        if (run.ticks == 1) {
            for (int i = 0; i < all; i++) {
                Vec3 at = run.at.add(new Vec3(0, 0, room(run)).yRot(Mth.TWO_PI * i / all));
                if (Missions.place(level, PeopleContent.STORY_PERSON.get(), at, 4) instanceof StoryPerson person) {
                    person.setWho(Person.CIVILIAN);
                    person.setGlowingTag(true);
                    run.mobs.add(person);
                    run.people++;
                }
                curse(level, run, i % 2 == 0 ? CurseGrade.FOUR : CurseGrade.THREE);
            }
        }
        run.lost = run.people == 0 || run.mobs.stream().anyMatch(m -> m instanceof StoryPerson && m.isRemoved());
        int left = run.people - run.saved;
        float done = run.lost ? 0.0F : run.saved / (float) run.people;
        show(run, Component.translatable("mission.jjkfruits.rescue", left), done);
        return done;
    }

    /** A civilian was right-clicked: true when it belongs to a tale. */
    static boolean rescued(StoryPerson person) {
        for (Run run : RUNNING.values()) {
            if (run.step == Step.PLAY && run.mobs.remove(person)) {
                Speech.say(person, person.who().color, "civilian." + (1 + run.saved++ % 5), 24);
                if (person.level() instanceof ServerLevel level) {
                    FX.burst(level, ParticleTypes.END_ROD, person.position().add(0, 1, 0), 30, 0.4, 0.08);
                    level.playSound(null, person.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.6F, 1.5F);
                }
                person.discard();
                return true;
            }
        }
        return false;
    }

    // --- The end of a scene ------------------------------------------------------------------------------------------

    private static void credit(ServerLevel level, Run run) {
        for (UUID id : run.crew) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null && run.isFor(place(p))) {
                QuestEngine.progressSolo(p, run.tale.objective(run.index), 1);
            }
        }
        run.crew.clear();
    }

    /** To the next scene, or out of the book. */
    private static void onward(ServerPlayer p, Run run) {
        Place next = place(p);
        if (next != null && next.quest == run.quest) {
            Site site = next.scene().site();
            if (Missions.hasMission(site) || RUNNING.containsKey(site) && !RUNNING.get(site).isFor(next)) {
                INSIDE.remove(p.getUUID());
                p.sendSystemMessage(Component.translatable("message.jjkfruits.tale_busy").withStyle(ChatFormatting.GRAY));
            } else {
                bring(p, next);
            }
            return;
        }
        INSIDE.remove(p.getUUID());
        SiteTravel.place(p, Site.CAMPUS, Site.CAMPUS.arrival(), Site.CAMPUS.arrivalYaw());
        p.connection.send(new ClientboundSetTitlesAnimationPacket(20, 80, 30));
        p.connection.send(new ClientboundSetSubtitleTextPacket(run.quest.title()));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.jjkfruits.tale_end")));
        p.sendSystemMessage(Component.literal(run.tale.after()).withStyle(ChatFormatting.YELLOW));
    }

    private static void vanish(ServerLevel level, List<? extends Mob> mobs) {
        for (Mob mob : mobs) {
            if (mob.isAlive()) {
                FX.burst(level, ParticleTypes.SMOKE, mob.position().add(0, 1, 0), 16, 0.4, 0.02);
                mob.discard();
            }
        }
        mobs.clear();
    }

    private static void end(ServerLevel level, Site site, Run run) {
        vanish(level, run.mobs);
        vanish(level, run.cast);
        vanish(level, run.allies);
        run.bar.removeAllPlayers();
        RUNNING.remove(site);
        if (run.empty > 0) {
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
                if (run.isFor(place(p))) {
                    p.sendSystemMessage(Component.translatable("message.jjkfruits.tale_lost").withStyle(ChatFormatting.GRAY));
                }
            }
        }
    }

    private static void keepBar(Run run, List<ServerPlayer> team) {
        for (ServerPlayer p : List.copyOf(run.bar.getPlayers())) {
            if (!team.contains(p)) {
                run.bar.removePlayer(p);
            }
        }
        if (run.step == Step.PLAY && run.scene.type() != Tale.Type.BOSS) { // bosses bring their own
            team.forEach(run.bar::addPlayer);
        }
    }

    private static void show(Run run, Component text, float progress) {
        if (run.ticks % 10 == 1) {
            run.bar.setName(text);
            run.bar.setProgress(Mth.clamp(progress, 0.0F, 1.0F));
        }
    }
}
