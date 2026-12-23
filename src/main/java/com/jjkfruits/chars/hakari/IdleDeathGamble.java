package com.jjkfruits.chars.hakari;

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
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Domain Expansion: Idle Death Gamble. A closed pachinko hall. Two lines of slot machines rush in beside Hakari and
 * the opponent, all turned to Hakari, and nobody inside can move, attack or shoot while the hall is open. Then
 * exactly two spins run, one second apart: three equal numbers (1 in 4 per spin) is the jackpot. On a jackpot
 * Hakari dances, the domain collapses and the jackpot starts (4 min 11 s of free techniques, full cursed energy and
 * automatic healing, see {@link HakariEvents}). Without one the domain collapses and Hakari may cast it again at
 * once, free and without cooldown, up to {@link #MAX_ATTEMPTS} attempts in a row; after the last miss the normal
 * domain cooldown starts.
 */
public final class IdleDeathGamble extends Domain {
    public static final int RADIUS = 14;
    /** Safety net only: the roll collapses the hall after a few seconds. */
    public static final int DURATION = 20 * 30;
    /** 4 min 11 s. */
    public static final int JACKPOT_TICKS = 5020;
    /** Saved in CursedData vars: game time when the jackpot ends. */
    public static final String JACKPOT_VAR = "hakari.jackpot_end";
    /** Saved and synced in CursedData vars: 1 while the jackpot runs (the client reads it for borrowed powers). */
    public static final String JACKPOT_FLAG = "hakari.jackpot";
    /** Synced CursedData var: game time when Hakari's jackpot dance ends (the client poses the player model). */
    public static final String DANCE_VAR = "hakari.dance_end";
    /** CursedData var: missed attempts in a row (1 or 2 while a free retry is pending). */
    public static final String ATTEMPTS_VAR = "hakari.attempts";
    /** CursedData var: game time until which the free retry may be used. */
    public static final String RETRY_UNTIL_VAR = "hakari.retry_until";
    public static final int MAX_ATTEMPTS = 3;
    /** How long a free retry stays available after a miss. */
    public static final int RETRY_WINDOW = 20 * 30;

    /** Dance length (also read by the client for the pose). */
    public static final int DANCE_TICKS = 60;
    static final int MACHINES_PER_SIDE = 5;
    /** Machines appear while the barrier is still growing. */
    private static final int RUSH_START = 4;
    private static final int RUSH_STAGGER = 2;
    private static final int RUSH_TICKS = 10;
    private static final int FIRST_SPIN = RUSH_START + RUSH_STAGGER * (MACHINES_PER_SIDE - 1) + RUSH_TICKS + 6;
    /** One spin: the reels stop one after another at 1/3, 2/3 and the end. */
    private static final int SPIN_TICKS = 36;
    /** The pause between the two spins (1 s). */
    private static final int PAUSE_TICKS = 20;
    private static final int MISS_TICKS = 24;
    private static final int SPINS = 2;

    private static final Identifier FREEZE_SPEED = JJKFruits.id("idle_death_gamble_freeze");
    private static final Identifier FREEZE_JUMP = JJKFruits.id("idle_death_gamble_freeze_jump");

    private enum Stage { RUSH, SPIN, PAUSE, DANCE, MISS, DONE }

    private enum Outcome { NONE, JACKPOT, MISS }

    /** 1..{@link #MAX_ATTEMPTS}. */
    private final int attempt;
    private Stage stage = Stage.RUSH;
    private int stageStart;
    private int spin;
    private final int[] shown = {7, 7, 7};
    private final int[] result = new int[3];
    private boolean riichi;
    private Outcome outcome = Outcome.NONE;
    private boolean paid;

    private final List<BingoMachine> machines = new ArrayList<>();
    private final List<Vec3[]> paths = new ArrayList<>();
    private final List<Integer> rushStarts = new ArrayList<>();
    private Vec3 hakariPos = Vec3.ZERO;

    /** Everyone held in place: where they stand. */
    private final Map<UUID, Vec3> lockedAt = new HashMap<>();

    /** Players the client effects (the song) were last sent to. */
    private final Set<UUID> listeners = new HashSet<>();
    private int lastMode = -1;

    private IdleDeathGamble(ServerLevel level, ServerPlayer caster, int attempt) {
        super(level, caster, Sorcerer.HAKARI, RADIUS, DURATION);
        this.attempt = attempt;
    }

    static boolean cast(ServerPlayer player) {
        CursedData data = CursedData.get(player);
        boolean retry = retryPending(player, data);
        if (!retry) {
            data.removeVar(ATTEMPTS_VAR); // stale streak
            data.removeVar(RETRY_UNTIL_VAR);
        }
        int attempt = retry ? (int) data.getVar(ATTEMPTS_VAR, 0.0) + 1 : 1;
        IdleDeathGamble domain = new IdleDeathGamble((ServerLevel) player.level(), player, Mth.clamp(attempt, 1, MAX_ATTEMPTS));
        DomainManager.Result r = DomainManager.open(domain);
        switch (r) {
            case OPENED, CLASH -> {
                return true;
            }
            case TOO_CLOSE -> player.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_too_close").withStyle(ChatFormatting.GRAY));
            case ALREADY_OPEN -> player.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_already").withStyle(ChatFormatting.GRAY));
        }
        return false;
    }

    /** A free retry after a miss is waiting (cast costs no energy, no cooldown). */
    static boolean retryPending(ServerPlayer player, CursedData data) {
        return data.has(Sorcerer.HAKARI) && data.getVar(ATTEMPTS_VAR, 0.0) > 0.0
            && data.getVar(RETRY_UNTIL_VAR, -1.0) > player.level().getGameTime();
    }

    /** The open hall that holds this entity frozen (everyone inside, Hakari too), or null. */
    static @Nullable IdleDeathGamble holding(Entity e) {
        return DomainManager.trappingDomain(e) instanceof IdleDeathGamble g ? g : null;
    }

    @Override
    public Component displayName() {
        return Component.translatable("domain.jjkfruits.idle_death_gamble");
    }

    @Override
    protected BlockState shellState(BlockPos pos) {
        return HakariContent.BARRIER.get().defaultBlockState();
    }

    @Override
    protected BlockState floorState(BlockPos pos) {
        return HakariContent.FLOOR.get().defaultBlockState();
    }

    /** Nobody can move, attack, use items or techniques inside (Hakari is held by {@link HakariEvents}). */
    @Override
    public boolean isParalyzed(LivingEntity entity) {
        return true;
    }

    @Override
    protected void onOpened() {
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 3.0F, 1.2F);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 3.0F, 0.9F);
        FX.flashAround(this.level, this.centerVec, this.radius + 20, HakariTechniques.gold(), 0.5F, 12);
        if (caster() instanceof ServerPlayer p) {
            p.sendOverlayMessage(Component.translatable("message.jjkfruits.hakari_attempt", this.attempt, MAX_ATTEMPTS).withColor(HakariTechniques.gold()));
        }
    }

    @Override
    protected void tickEffects() {
        // pachinko lights around the walls
        RandomSource r = this.level.getRandom();
        for (int i = 0; i < 4; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double y = r.nextDouble() * this.radius * 0.8;
            Vec3 p = this.centerVec.add(Math.cos(a) * (this.radius - 2), y, Math.sin(a) * (this.radius - 2));
            FX.point(this.level, FX.dust(i % 2 == 0 ? 0xFFD94A : 0x7CF0A0, 1.2F), p);
        }

        freezeEveryone();
        if (this.age == RUSH_START) {
            planMachines();
        }
        stepMachines();

        int t = this.age - this.stageStart;
        switch (this.stage) {
            case RUSH -> {
                if (this.age >= FIRST_SPIN) {
                    startSpin();
                }
            }
            case SPIN -> stepSpin(t);
            case PAUSE -> {
                if (t >= PAUSE_TICKS) {
                    this.spin++;
                    startSpin();
                }
            }
            case DANCE -> stepDance(t);
            case MISS -> {
                if (t >= MISS_TICKS) {
                    this.outcome = Outcome.MISS;
                    this.stage = Stage.DONE;
                    DomainManager.release(this, false);
                }
            }
            case DONE -> {
            }
        }

        forEachVictim(e -> {
            if (this.age % 20 == 0) {
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 60, 0, false, false, false));
            }
            FX.implode(this.level, FX.dust(HakariTechniques.gold(), 0.5F), e.getEyePosition(), 2.2, 2);
        });

        // the theme song for everyone inside (a spin that just began or ended is sent at once, otherwise twice a
        // second as a keep-alive)
        int mode = this.stage == Stage.SPIN ? HakariDomainPayload.ROLL : this.stage == Stage.DANCE ? HakariDomainPayload.JACKPOT : HakariDomainPayload.ON;
        if (!isClosed() && (mode != this.lastMode || this.age % 10 == 0)) {
            broadcast(mode);
        }
    }

    // ---- frozen hall ------------------------------------------------------------------------------------------

    /** Everyone trapped (Hakari too) stays where they stood: no walking, no jumping; falling is allowed. */
    private void freezeEveryone() {
        for (UUID id : this.trapped) {
            if (!(this.level.getEntity(id) instanceof LivingEntity e) || !e.isAlive()) {
                continue;
            }
            Vec3 lock = this.lockedAt.get(id);
            if (lock == null) {
                lock = e.position();
                this.lockedAt.put(id, lock);
                addModifier(e.getAttribute(Attributes.MOVEMENT_SPEED), FREEZE_SPEED);
                addModifier(e.getAttribute(Attributes.JUMP_STRENGTH), FREEZE_JUMP);
            }
            if (e instanceof com.jjkfruits.boss.TalkingBoss boss && boss.brokeFree()) {
                boss.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(FREEZE_SPEED);
                continue; // a special grade does not wait for the reels
            }
            double dx = e.getX() - lock.x;
            double dz = e.getZ() - lock.z;
            if (dx * dx + dz * dz > 0.01) {
                e.teleportTo(lock.x, e.getY(), lock.z);
            }
            e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
            e.hurtMarked = true;
        }
    }

    private static void addModifier(@Nullable AttributeInstance inst, Identifier id) {
        if (inst != null) {
            inst.addOrUpdateTransientModifier(new AttributeModifier(id, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private void unfreezeAll() {
        for (UUID id : this.lockedAt.keySet()) {
            Entity en = this.level.getEntity(id);
            if (en == null) {
                en = this.level.getServer().getPlayerList().getPlayer(id);
            }
            if (en instanceof LivingEntity e) {
                AttributeInstance s = e.getAttribute(Attributes.MOVEMENT_SPEED);
                if (s != null) {
                    s.removeModifier(FREEZE_SPEED);
                }
                AttributeInstance j = e.getAttribute(Attributes.JUMP_STRENGTH);
                if (j != null) {
                    j.removeModifier(FREEZE_JUMP);
                }
            }
        }
        this.lockedAt.clear();
    }

    // ---- the machines -----------------------------------------------------------------------------------------

    /**
     * Two lines of machines, one on Hakari's right and one on his left, running from just behind him to just past
     * the opponent. Each starts near the barrier and rushes inwards to its place beside the Hakari-opponent line.
     */
    private void planMachines() {
        LivingEntity caster = caster();
        if (caster == null) {
            return;
        }
        Vec3 h = caster.position();
        this.hakariPos = h;
        LivingEntity[] nearest = {null};
        double[] best = {Double.MAX_VALUE};
        forEachVictim(e -> {
            double d = e.distanceToSqr(caster);
            if (d < best[0]) {
                best[0] = d;
                nearest[0] = e;
            }
        });
        Vec3 f;
        double dist;
        if (nearest[0] != null && horizontal(nearest[0].position().subtract(h)).lengthSqr() > 1.0) {
            Vec3 toOpp = horizontal(nearest[0].position().subtract(h));
            dist = toOpp.length();
            f = toOpp.normalize();
        } else {
            f = horizontal(caster.getLookAngle());
            f = f.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : f.normalize();
            dist = 7.0;
        }
        Vec3 side = new Vec3(-f.z, 0, f.x);
        double near = -2.0;
        double far = Mth.clamp(dist, 4.0, 8.0) + 1.5;
        double lat = 3.2;
        double maxR = this.radius - 2.5;
        double y = this.center.getY();
        for (int i = 0; i < MACHINES_PER_SIDE; i++) {
            double along = Mth.lerp(i / (double) (MACHINES_PER_SIDE - 1), near, far);
            double startLat = Math.max(lat + 3.0, Math.sqrt(Math.max(0.0, maxR * maxR - along * along)));
            for (int s = -1; s <= 1; s += 2) {
                Vec3 base = this.centerVec.add(f.scale(along));
                Vec3 to = new Vec3(base.x + side.x * s * lat, y, base.z + side.z * s * lat);
                Vec3 from = new Vec3(base.x + side.x * s * startLat, y, base.z + side.z * s * startLat);
                this.paths.add(new Vec3[] {from, to});
                this.rushStarts.add(RUSH_START + i * RUSH_STAGGER);
                this.machines.add(null);
            }
        }
    }

    private static Vec3 horizontal(Vec3 v) {
        return new Vec3(v.x, 0, v.z);
    }

    private float yawToHakari(Vec3 from) {
        double dx = this.hakariPos.x - from.x;
        double dz = this.hakariPos.z - from.z;
        return (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
    }

    private void stepMachines() {
        for (int k = 0; k < this.paths.size(); k++) {
            int start = this.rushStarts.get(k);
            if (this.age < start) {
                continue;
            }
            Vec3[] path = this.paths.get(k);
            BingoMachine m = this.machines.get(k);
            if (m == null) {
                if (this.age != start) {
                    continue; // failed to spawn: skip it
                }
                m = HakariContent.BINGO_MACHINE.get().create(this.level, EntitySpawnReason.MOB_SUMMONED);
                if (m == null) {
                    continue;
                }
                m.domain = this;
                m.snapTo(path[0].x, path[0].y, path[0].z, yawToHakari(path[0]), 0.0F);
                m.setReels(this.shown[0], this.shown[1], this.shown[2], 0);
                this.level.addFreshEntity(m);
                this.machines.set(k, m);
                Vec3 c = path[0].add(0, 1.5, 0);
                FX.burst(this.level, FX.dust(HakariTechniques.gold(), 1.8F), c, 20, 0.6, 0.1);
                FX.burst(this.level, ParticleTypes.FIREWORK, c, 8, 0.4, 0.15);
                this.level.playSound(null, c.x, c.y, c.z, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 1.2F, 0.8F + k * 0.06F);
            }
            if (m.isRemoved()) {
                continue;
            }
            float k01 = Mth.clamp((this.age - start) / (float) RUSH_TICKS, 0.0F, 1.0F);
            float ease = 1.0F - (1.0F - k01) * (1.0F - k01) * (1.0F - k01);
            Vec3 p = path[0].lerp(path[1], ease);
            float yaw = yawToHakari(p);
            m.snapTo(p.x, p.y, p.z, yaw, 0.0F);
            m.setYHeadRot(yaw);
            if (k01 < 1.0F) {
                // a streak of lights behind the rushing machine
                FX.point(this.level, FX.dust(k % 2 == 0 ? 0xFF4FB8 : 0xFFD94A, 1.6F), p.add(0, 0.4 + this.level.getRandom().nextDouble() * 2.6, 0));
            } else if (this.age == start + RUSH_TICKS) {
                FX.burst(this.level, ParticleTypes.CLOUD, p.add(0, 0.2, 0), 8, 0.5, 0.05);
                this.level.playSound(null, p.x, p.y, p.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 1.2F, 0.7F);
            }
        }
    }

    private void forEachMachine(java.util.function.Consumer<BingoMachine> action) {
        for (BingoMachine m : this.machines) {
            if (m != null && !m.isRemoved()) {
                action.accept(m);
            }
        }
    }

    private void showReels(int spinBits) {
        forEachMachine(m -> m.setReels(this.shown[0], this.shown[1], this.shown[2], spinBits));
    }

    private void setMachinePhase(int phase) {
        forEachMachine(m -> m.setPhase(phase));
    }

    // ---- the roll ---------------------------------------------------------------------------------------------

    private void startSpin() {
        this.stage = Stage.SPIN;
        this.stageStart = this.age;
        RandomSource r = this.level.getRandom();
        boolean jackpot = r.nextInt(4) == 0;
        if (jackpot) {
            int n = 1 + r.nextInt(7);
            this.result[0] = n;
            this.result[1] = n;
            this.result[2] = n;
        } else {
            do {
                for (int i = 0; i < 3; i++) {
                    this.result[i] = 1 + r.nextInt(7);
                }
            } while (this.result[0] == this.result[1] && this.result[1] == this.result[2]);
        }
        // two equal numbers first sometimes: the riichi tease
        this.riichi = !jackpot && this.result[0] == this.result[1] && r.nextBoolean();
        setMachinePhase(BingoMachine.SPIN);
        showReels(7);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y + 1, this.centerVec.z, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.AMBIENT, 2.0F, 1.0F);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y + 1, this.centerVec.z, SoundEvents.PISTON_EXTEND, SoundSource.AMBIENT, 1.4F, 1.4F);
    }

    private Component spinLabel() {
        return Component.translatable("message.jjkfruits.hakari_spin", this.spin + 1, SPINS, this.attempt, MAX_ATTEMPTS);
    }

    private void stepSpin(int t) {
        RandomSource r = this.level.getRandom();
        int bits = 0;
        for (int i = 0; i < 3; i++) {
            int stopAt = (i + 1) * SPIN_TICKS / 3;
            if (t >= stopAt) {
                if (t == stopAt) {
                    this.level.playSound(null, this.centerVec.x, this.centerVec.y + 1, this.centerVec.z, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.AMBIENT, 2.0F, 0.8F + i * 0.1F);
                }
                this.shown[i] = this.result[i];
            } else {
                bits |= 1 << i;
                if (t % 2 == 0) {
                    this.shown[i] = 1 + r.nextInt(7);
                }
            }
        }
        showReels(bits);
        if (t % 3 == 0 && t < SPIN_TICKS) {
            this.level.playSound(null, this.centerVec.x, this.centerVec.y + 1, this.centerVec.z, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.AMBIENT, 1.4F, 0.6F + this.shown[0] * 0.1F);
        }
        if (t >= (2 * SPIN_TICKS) / 3 && this.riichi && t < SPIN_TICKS) {
            announce(Component.literal(reels()).withColor(0xFFD94A), Component.translatable("message.jjkfruits.hakari_riichi").withColor(0xFF6A4A));
        } else if (t % 2 == 0 && t < SPIN_TICKS) {
            announce(Component.literal(reels()).withColor(0xFFD94A), spinLabel().copy().withColor(0xFFF2B0));
        }
        if (t >= SPIN_TICKS) {
            finishSpin();
        }
    }

    private void finishSpin() {
        this.stageStart = this.age;
        boolean jackpot = this.result[0] == this.result[1] && this.result[1] == this.result[2];
        if (jackpot) {
            startDance();
            return;
        }
        this.level.playSound(null, this.centerVec.x, this.centerVec.y + 1, this.centerVec.z, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.AMBIENT, 1.6F, 0.7F);
        if (this.spin + 1 < SPINS) {
            this.stage = Stage.PAUSE;
            setMachinePhase(BingoMachine.IDLE);
            announce(Component.literal(reels()).withColor(0x9A9A9A), Component.translatable("message.jjkfruits.hakari_miss_again").withStyle(ChatFormatting.GRAY));
            return;
        }
        this.stage = Stage.MISS;
        setMachinePhase(BingoMachine.MISS);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y + 1, this.centerVec.z, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.AMBIENT, 1.6F, 0.6F);
        Component sub = this.attempt < MAX_ATTEMPTS
            ? Component.translatable("message.jjkfruits.hakari_miss_retry", this.attempt + 1, MAX_ATTEMPTS).withStyle(ChatFormatting.GRAY)
            : Component.translatable("message.jjkfruits.hakari_miss_out").withStyle(ChatFormatting.RED);
        announceLong(Component.translatable("message.jjkfruits.hakari_miss").withColor(0x9A9A9A), sub);
    }

    /** Jackpot: the machines go wild and Hakari dances; then the payout and the collapse. */
    private void startDance() {
        this.stage = Stage.DANCE;
        this.stageStart = this.age;
        setMachinePhase(BingoMachine.JACKPOT);
        announceLong(Component.translatable("message.jjkfruits.hakari_jackpot").withColor(HakariTechniques.gold()),
            Component.literal(reels()).withColor(0xFFF2B0));
        if (caster() instanceof ServerPlayer player) {
            CursedData data = CursedData.get(player);
            data.setVar(DANCE_VAR, (double) (this.level.getGameTime() + DANCE_TICKS));
            data.markDirty();
            CursedPowers.sync(player);
            FX.flash(player, HakariTechniques.gold(), 0.6F, 16);
        }
        Vec3 c = this.hakariPos.add(0, 2, 0);
        FX.explode(this.level, FX.dust(HakariTechniques.gold(), 2.5F), c, 120, 1.0);
        FX.burst(this.level, ParticleTypes.FIREWORK, c, 60, 1.5, 0.3);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 3.0F, 1.0F);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 3.0F, 1.0F);
    }

    private void stepDance(int t) {
        RandomSource r = this.level.getRandom();
        Vec3 h = this.hakariPos;
        // confetti from every machine and a ring of lights around the dancer
        forEachMachine(m -> {
            if (r.nextInt(3) == 0) {
                int col = switch (r.nextInt(4)) {
                    case 0 -> 0xFFD94A;
                    case 1 -> 0xFF4FB8;
                    case 2 -> 0x4AE3FF;
                    default -> 0x7CF0A0;
                };
                FX.burst(this.level, FX.dust(col, 1.4F), m.position().add(0, 3.6, 0), 4, 0.5, 0.15);
            }
        });
        FX.ring(this.level, FX.dust(t % 4 < 2 ? 0xFFD94A : 0xFF4FB8, 1.2F), h.add(0, 0.2, 0), 1.6 + Math.sin(t * 0.4) * 0.3, 16);
        if (t % 5 == 0) {
            FX.burst(this.level, ParticleTypes.NOTE, h.add(0, 2.4, 0), 2, 0.6, 0.0);
            this.level.playSound(null, h.x, h.y + 1, h.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.2F, 0.8F + (t / 5 % 4) * 0.15F);
        }
        if (t % 10 == 0) {
            FX.burst(this.level, ParticleTypes.FIREWORK, h.add((r.nextDouble() - 0.5) * 8, 4 + r.nextDouble() * 3, (r.nextDouble() - 0.5) * 8), 30, 0.3, 0.2);
            this.level.playSound(null, h.x, h.y + 4, h.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 2.0F, 1.0F);
        }
        if (t >= DANCE_TICKS) {
            payout();
            this.outcome = Outcome.JACKPOT;
            this.stage = Stage.DONE;
            DomainManager.release(this, false);
        }
    }

    /** The jackpot itself (the reward logic of the old roll). */
    private void payout() {
        if (this.paid) {
            return;
        }
        this.paid = true;
        ServerPlayer player = casterPlayer();
        if (player == null || !player.isAlive()) {
            return;
        }
        CursedData data = CursedData.get(player);
        data.removeVar(DANCE_VAR);
        data.setVar(JACKPOT_VAR, (double) (this.level.getGameTime() + JACKPOT_TICKS));
        data.setVar(JACKPOT_FLAG, 1.0);
        data.energy = data.maxEnergy();
        data.markDirty();
        CursedPowers.sync(player);

        announceLong(Component.translatable("message.jjkfruits.hakari_jackpot").withColor(HakariTechniques.gold()),
            Component.translatable("message.jjkfruits.hakari_jackpot_sub").withColor(0xFFF2B0));
        Vec3 c = player.position().add(0, 1.5, 0);
        FX.explode(this.level, FX.dust(HakariTechniques.gold(), 2.5F), c, 200, 1.2);
        FX.burst(this.level, ParticleTypes.HAPPY_VILLAGER, c, 60, 3.0, 0.2);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 2.0F, 0.8F);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 3.0F, 1.2F);
        FX.flash(player, HakariTechniques.gold(), 0.8F, 30);
        FX.shake(player, 0.5F, 20);
        HakariEvents.announceBorrowed(player, data);
    }

    private @Nullable ServerPlayer casterPlayer() {
        return this.level.getServer().getPlayerList().getPlayer(this.casterId);
    }

    // ---- client effects (the song) ----------------------------------------------------------------------------

    /** Tell everyone inside the barrier the current mode; whoever is no longer inside gets the song stopped. */
    private void broadcast(int mode) {
        this.lastMode = mode;
        Set<UUID> now = new HashSet<>();
        for (UUID id : this.trapped) {
            ServerPlayer p = this.level.getServer().getPlayerList().getPlayer(id);
            if (p != null && p.isAlive() && p.level() == this.level && contains(p.position())) {
                now.add(id);
                HakariDomainPayload.send(p, mode);
            }
        }
        for (UUID id : this.listeners) {
            if (!now.contains(id)) {
                stopFor(id);
            }
        }
        this.listeners.clear();
        this.listeners.addAll(now);
    }

    /** Switch the client effects off and stop the song for one player. */
    private void stopFor(UUID id) {
        ServerPlayer p = this.level.getServer().getPlayerList().getPlayer(id);
        if (p == null) {
            return;
        }
        HakariDomainPayload.send(p, HakariDomainPayload.OFF);
        if (p.connection != null) {
            p.connection.send(new ClientboundStopSoundPacket(HakariSounds.THEME_ID, null));
        }
    }

    @Override
    protected void onClosed() {
        // released during the dance (domain key): the jackpot was already won
        if (this.stage == Stage.DANCE && !this.paid) {
            payout();
            this.outcome = Outcome.JACKPOT;
        }
        for (BingoMachine m : this.machines) {
            if (m != null) {
                m.vanish();
            }
        }
        this.machines.clear();
        unfreezeAll();

        if (this.outcome == Outcome.NONE) {
            // dismissed or broken early: the song stops at once
            for (UUID id : this.listeners) {
                stopFor(id);
            }
        }
        // after a spin the clients fade the song out on their own (a quick retry keeps it going)
        this.listeners.clear();

        ServerPlayer player = casterPlayer();
        if (player == null) {
            return;
        }
        CursedData data = CursedData.get(player);
        data.removeVar(DANCE_VAR);
        long now = this.level.getGameTime();
        String id = HakariTechniques.IDLE_DEATH_GAMBLE.id;
        switch (this.outcome) {
            case JACKPOT -> {
                data.removeVar(ATTEMPTS_VAR);
                data.removeVar(RETRY_UNTIL_VAR);
                data.setCooldown(id, now, HakariTechniques.DOMAIN_COOLDOWN);
            }
            case MISS -> {
                if (this.attempt < MAX_ATTEMPTS) {
                    // free retry right away
                    data.setVar(ATTEMPTS_VAR, this.attempt);
                    data.setVar(RETRY_UNTIL_VAR, (double) (now + RETRY_WINDOW));
                    data.cooldowns.remove(id);
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.hakari_retry", this.attempt + 1, MAX_ATTEMPTS).withColor(HakariTechniques.gold()));
                } else {
                    data.removeVar(ATTEMPTS_VAR);
                    data.removeVar(RETRY_UNTIL_VAR);
                    data.setCooldown(id, now, HakariTechniques.DOMAIN_COOLDOWN);
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.hakari_out_of_luck").withStyle(ChatFormatting.RED));
                }
            }
            case NONE -> {
                // the streak ends; the cast cooldown (or the release cooldown) stays as it is
                data.removeVar(ATTEMPTS_VAR);
                data.removeVar(RETRY_UNTIL_VAR);
            }
        }
        data.markDirty();
        CursedPowers.sync(player);
    }

    private String reels() {
        return "[ " + this.shown[0] + " ]  [ " + this.shown[1] + " ]  [ " + this.shown[2] + " ]";
    }

    private void announce(Component title, Component sub) {
        sendTitle(title, sub, 0, 8, 4);
    }

    private void announceLong(Component title, Component sub) {
        sendTitle(title, sub, 0, 40, 10);
    }

    private void sendTitle(Component title, Component sub, int in, int stay, int out) {
        AABB near = new AABB(this.center).inflate(RADIUS + 24);
        for (ServerPlayer p : this.level.getEntitiesOfClass(ServerPlayer.class, near)) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        }
    }
}
