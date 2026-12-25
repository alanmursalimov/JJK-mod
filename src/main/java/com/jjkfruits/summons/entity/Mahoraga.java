package com.jjkfruits.summons.entity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.summons.SummonEntities;
import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.util.FX;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Eight-Handled Sword Divergent Sila Divine General Mahoraga.
 *
 * <p>Summoning it is the exorcism ritual: it is hostile to everyone, the summoner included. Every kind of damage that
 * hits it (a damage type, "projectile", "explosion", "fire" or one mod technique) turns the wheel on its head. A weak
 * kind takes few turns, a strong one more ({@link #turnsFor}); then it is adapted and that kind does nothing any more.
 * The wheel holds {@link #MEMORY} kinds: the next one pushes out the oldest, so whoever keeps changing weapons can
 * always hurt it (without that nobody could ever win). Against a target whose defence
 * blocks its blows (Infinity, ...) it adapts its own attacks and switches to {@code summons_mahoraga_adapted}
 * damage. When it is low on health it falls back and regenerates while the wheel finishes turning.
 * No hole or cave holds it: when it cannot get to its target it leaps out, through rock if need be ({@link #burstIfStuck}).
 *
 * <p>An untamed Mahoraga only goes after players and their summons (never ordinary mobs), glows so it can always be
 * found, is saved with the world and stays when its summoner dies or leaves. The ritual ends when it is defeated or
 * after {@link #LIFE_TICKS} (then it is lost). Defeated, it is tamed and goes away: from then on its summoner can call
 * it to fight for them and send it back at will (no cooldown); a called one also leaves after {@link #LIFE_TICKS}.
 */
public class Mahoraga extends SummonBase {
    public static final int IDLE = 0;
    public static final int WINDUP = 1;
    public static final int SLASH = 2;
    public static final int LEAP = 3;
    public static final int RETREAT = 4;
    public static final int INTRO = 5;

    /** How long it stays, in the ritual and when called: 7 minutes 11 seconds. */
    public static final int LIFE_TICKS = 20 * (7 * 60 + 11);
    /** So many kinds of damage the wheel can hold. */
    private static final int MEMORY = 5;
    private static final int FEWEST_TURNS = 2;
    /** This part of every blow always gets through to a player, whatever armour or toughness they have. */
    private static final float SURE_PART = 0.2F;
    private static final int INTRO_TICKS = 40;
    private static final double REACH = 5.4;
    /** So long without getting any closer, then it leaps out of wherever it is. */
    private static final int STUCK_TICKS = 60;
    private static final int BURST_CROUCH = 12;
    /** So far above the higher end of its way the great leap goes. */
    private static final double BURST_HEIGHT = 14.0;

    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(Mahoraga.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_WHEEL = SynchedEntityData.defineId(Mahoraga.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FLASH = SynchedEntityData.defineId(Mahoraga.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ADAPTED = SynchedEntityData.defineId(Mahoraga.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_TAMED = SynchedEntityData.defineId(Mahoraga.class, EntityDataSerializers.BOOLEAN);

    /** CursedData var of the summoner: 1 once they have defeated (tamed) their Mahoraga. */
    public static final String TAMED_VAR = "megumi.mahoraga_tamed";

    /** CursedData var of the summoner: game time when the running ritual ends. */
    public static final String RITUAL_VAR = "megumi.ritual_until";

    private final ServerBossEvent bossEvent = new ServerBossEvent(UUID.randomUUID(), Component.translatable("entity.jjkfruits.mahoraga"),
        BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);

    // adaptation (server side)
    private final Map<String, Integer> points = new HashMap<>();
    private final Map<String, Integer> lastPointTick = new HashMap<>();
    /** Turns needed for a kind, decided by its first hit. */
    private final Map<String, Integer> needed = new HashMap<>();
    /** Oldest first. */
    private final Set<String> adapted = new LinkedHashSet<>();
    /** How hard the last hit was before armour, with every bonus. */
    private float lastBlow;
    /** Ritual only: game time when it is over, 0 before its first tick. */
    private long ritualEnd;
    private String lastHitKey = "";
    // attack adaptation
    private final Map<UUID, Integer> blockedHits = new HashMap<>();
    private final Set<UUID> countering = new HashSet<>();

    private int stateTicks;
    private int attackCooldown = 30;
    private int leapCooldown = 80;
    private int retreatCooldown;
    private int comboLeft;
    private Vec3 retreatPoint = Vec3.ZERO;

    // stuck in a hole or cave
    private int stuckTicks;
    private Vec3 stuckAt = Vec3.ZERO;
    private double stuckDistance;
    private Vec3 burstFrom = Vec3.ZERO;
    /** Where the great leap lands, null when it is not in one. */
    private @Nullable Vec3 burstTo;
    private int burstTicks;

    // client-side wheel animation
    private float turnAngle;
    private float turnAngleO;
    private float spin;
    private float spinO;

    public Mahoraga(EntityType<? extends Mahoraga> type, Level level) {
        super(type, level);
        this.bossEvent.setDarkenScreen(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseAttributes(1000.0, 0.38, 34.0)
            .add(Attributes.ARMOR, 20.0)
            .add(Attributes.ARMOR_TOUGHNESS, 12.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
            .add(Attributes.ATTACK_KNOCKBACK, 1.0)
            .add(Attributes.FOLLOW_RANGE, 64.0)
            .add(Attributes.SCALE, 1.8);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, INTRO);
        builder.define(DATA_WHEEL, 0);
        builder.define(DATA_FLASH, 0);
        builder.define(DATA_ADAPTED, 0);
        builder.define(DATA_TAMED, false);
    }

    @Override
    public SummonKind kind() {
        return SummonKind.MAHORAGA;
    }

    public boolean isTamed() {
        return this.entityData.get(DATA_TAMED);
    }

    /** Summoned by a sorcerer who already tamed it: loyal from the start, no ritual. */
    public void makeTamedSummon() {
        this.entityData.set(DATA_TAMED, true);
        setState(IDLE);
        this.bossEvent.setVisible(false);
    }

    @Override
    public boolean hostileToOwner() {
        return !isTamed();
    }

    @Override
    protected boolean followsOwner() {
        return isTamed();
    }

    @Override
    protected boolean staysWithoutOwner() {
        return !isTamed();
    }

    @Override
    public boolean shouldBeSaved() {
        // the untamed ritual Mahoraga is kept with the world until it is defeated or its time is up
        return !isTamed() && !(isRemoved() && getRemovalReason() != null && !getRemovalReason().shouldSave());
    }

    @Override
    protected int fxColor() {
        return 0xE8E0C8;
    }

    public int getAttackState() {
        return this.entityData.get(DATA_STATE);
    }

    private void setState(int state) {
        this.entityData.set(DATA_STATE, state);
        this.stateTicks = 0;
    }

    public int getWheelTurns() {
        return this.entityData.get(DATA_WHEEL);
    }

    public int getFlash() {
        return this.entityData.get(DATA_FLASH);
    }

    public int getAdaptedCount() {
        return this.entityData.get(DATA_ADAPTED);
    }

    public boolean hasAdapted(String key) {
        return this.adapted.contains(key);
    }

    // ---- boss bar --------------------------------------------------------------------------------------------------

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (!isTamed()) {
            this.bossEvent.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        this.bossEvent.removeAllPlayers();
        super.remove(reason);
    }

    // ---- adaptation ------------------------------------------------------------------------------------------------

    /** Key under which a damage source is tracked. Projectiles, explosions and fire are grouped; mod techniques keep their own key. */
    public static String adaptationKey(DamageSource source) {
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            return "explosion";
        }
        if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            return "projectile";
        }
        if (source.is(DamageTypeTags.IS_FIRE)) {
            return "fire";
        }
        String key = source.typeHolder().unwrapKey().map(k -> k.identifier().toString()).orElse("unknown");
        if (key.startsWith(JJKFruits.MOD_ID + ":")) {
            Entity direct = source.getDirectEntity();
            if (direct != null && !(direct instanceof Player)) {
                key += "@" + EntityType.getKey(direct.getType()).getPath();
            }
        }
        return key;
    }

    private static Component keyName(String key) {
        String path = key;
        int colon = path.indexOf(':');
        if (colon >= 0) {
            path = path.substring(colon + 1);
        }
        int at = path.indexOf('@');
        if (at >= 0) {
            path = path.substring(0, at) + " / " + path.substring(at + 1);
        }
        path = path.replace('_', ' ');
        return Component.literal(path.isEmpty() ? path : path.substring(0, 1).toUpperCase(Locale.ROOT) + path.substring(1));
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
            || source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING) || source.is(net.minecraft.world.damagesource.DamageTypes.DROWN)
            || source.getEntity() == this || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (getAttackState() == INTRO) {
            return false;
        }
        String key = adaptationKey(source);
        if (this.adapted.contains(key)) {
            blockAdapted(level, source);
            return false;
        }
        int pts = this.points.getOrDefault(key, 0);
        float scaled = amount * Math.max(0.35F, 1.0F - 0.22F * pts);
        boolean hurt = super.hurtServer(level, source, scaled);
        if (hurt && !isRemoved()) {
            this.lastHitKey = key;
            this.needed.putIfAbsent(key, turnsFor(this.lastBlow));
            addPoint(level, key, false);
        }
        return hurt;
    }

    @Override
    protected void actuallyHurt(ServerLevel level, DamageSource source, float dmg) {
        boolean onTop = this.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN); // then dmg is only the difference
        this.lastBlow = onTop ? dmg + this.lastHurt : dmg;
        super.actuallyHurt(level, source, dmg);
    }

    /** Weak things are learned fast, strong ones slowly. */
    private static int turnsFor(float damage) {
        return damage < 15.0F ? FEWEST_TURNS : damage <= 40.0F ? 3 : 5;
    }

    private void blockAdapted(ServerLevel level, DamageSource source) {
        this.entityData.set(DATA_FLASH, 14);
        Vec3 c = position().add(0, getBbHeight() * 0.6, 0);
        FX.burst(level, FX.dust(0xFFE27A, 1.2F), c, 10, 0.7, 0.05);
        FX.burst(level, ParticleTypes.END_ROD, c, 4, 0.6, 0.05);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.0F, 0.6F);
    }

    /** One more point of exposure to {@code key}: the wheel turns; after enough turns it is adapted. */
    private void addPoint(ServerLevel level, String key, boolean force) {
        int now = this.tickCount;
        Integer last = this.lastPointTick.get(key);
        if (!force && last != null && now - last < 6) {
            return;
        }
        this.lastPointTick.put(key, now);
        int pts = this.points.merge(key, 1, Integer::sum);
        this.entityData.set(DATA_WHEEL, getWheelTurns() + 1);
        Vec3 c = position().add(0, getBbHeight() + 0.2, 0);
        float pitch = 1.0F + 0.2F * pts;
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1.6F, pitch);
        FX.ring(level, FX.dust(0xFFD24A, 1.0F), c, 0.9, 16);
        int need = this.needed.getOrDefault(key, FEWEST_TURNS);
        if (pts >= need && this.adapted.add(key)) {
            Component news = Component.translatable("message.jjkfruits.summons_mahoraga_adapted", keyName(key));
            while (this.adapted.size() > MEMORY) {
                String oldest = this.adapted.iterator().next();
                this.adapted.remove(oldest);
                this.points.remove(oldest);
                this.needed.remove(oldest);
                news = Component.translatable("message.jjkfruits.summons_mahoraga_forgot", keyName(key), keyName(oldest));
            }
            this.entityData.set(DATA_ADAPTED, this.adapted.size());
            this.entityData.set(DATA_FLASH, 40);
            FX.burst(level, ParticleTypes.END_ROD, c, 30, 0.8, 0.12);
            FX.explode(level, FX.dust(0xFFE27A, 1.6F), c, 40, 0.3);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0F, 0.8F);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 2.0F, 0.5F);
            announce(level, news.copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            updateBarName();
        } else if (pts < need) {
            announce(level, Component.translatable("message.jjkfruits.summons_mahoraga_turn", keyName(key), pts, need).withStyle(ChatFormatting.YELLOW));
        }
    }

    private void updateBarName() {
        int n = this.adapted.size();
        this.bossEvent.setName(n == 0 ? Component.translatable("entity.jjkfruits.mahoraga")
            : Component.translatable("entity.jjkfruits.mahoraga").append(Component.literal("  [" + n + "]").withStyle(ChatFormatting.GOLD)));
    }

    private void announce(ServerLevel level, Component message) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) < 56.0 * 56.0) {
                p.sendOverlayMessage(message);
            }
        }
    }

    // ---- goals ----------------------------------------------------------------------------------------------------

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new ChaseGoal());
        // once tamed it walks with its master
        this.goalSelector.addGoal(5, new com.jjkfruits.summons.goal.FollowOwnerGoal(this, 1.2, 8.0, 4.0) {
            @Override
            public boolean canUse() {
                return isTamed() && getAttackState() == IDLE && super.canUse();
            }
        });
    }

    private class ChaseGoal extends Goal {
        private int recalc;

        ChaseGoal() {
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() != null && getAttackState() == IDLE;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) {
                return;
            }
            getLookControl().setLookAt(t, 40.0F, 40.0F);
            if (--this.recalc <= 0) {
                this.recalc = 6;
                getNavigation().moveTo(t, 1.55);
            }
        }
    }

    // ---- targeting ---------------------------------------------------------------------------------------------

    @Override
    protected void updateTarget(ServerLevel level, ServerPlayer owner) {
        if (isTamed()) {
            updateTamedTarget(owner);
            return;
        }
        if (this.tickCount % 16 != 0 && getTarget() != null && isValidFoe(getTarget())) {
            return;
        }
        // untamed: players and their summons only, never ordinary mobs
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(40.0), this::isValidFoe)) {
            if (!(e instanceof Player) && !(e instanceof SummonBase)) {
                continue;
            }
            double score = distanceTo(e);
            if (owner != null && e == owner) {
                score *= 0.75; // the summoner comes first unless something else is much closer
            } else if (e instanceof SummonBase) {
                score *= 1.25;
            }
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        LivingEntity current = getTarget();
        if (best != null && (current == null || !isValidFoe(current) || best == current || bestScore < distanceTo(current) * 0.6)) {
            setTarget(best);
        } else if (current != null && !isValidFoe(current)) {
            setTarget(null);
        }
    }

    /** Tamed: fights whatever attacks its master or what its master attacks (and whatever attacks it). */
    private void updateTamedTarget(ServerPlayer owner) {
        if (owner == null) {
            return;
        }
        LivingEntity wanted = null;
        LivingEntity attacker = owner.getLastHurtByMob();
        LivingEntity victim = owner.getLastHurtMob();
        LivingEntity own = getLastHurtByMob();
        if (isValidFoe(attacker) && owner.tickCount - owner.getLastHurtByMobTimestamp() < 160) {
            wanted = attacker;
        } else if (isValidFoe(victim) && owner.tickCount - owner.getLastHurtMobTimestamp() < 160) {
            wanted = victim;
        } else if (isValidFoe(own) && this.tickCount - getLastHurtByMobTimestamp() < 160) {
            wanted = own;
        }
        LivingEntity current = getTarget();
        if (wanted != null) {
            if (wanted != current) {
                setTarget(wanted);
            }
        } else if (current != null && (!isValidFoe(current) || current.distanceToSqr(owner) > 32.0 * 32.0)) {
            setTarget(null);
        }
    }

    // ---- main tick ----------------------------------------------------------------------------------------------------

    @Override
    protected void summonTick(ServerLevel level, ServerPlayer owner) {
        if (timeIsUp(level, owner)) {
            return;
        }
        this.stateTicks++;
        // the untamed one glows (visible through walls) so it can never be lost
        if (hasGlowingTag() == isTamed()) {
            setGlowingTag(!isTamed());
        }
        this.bossEvent.setProgress(getHealth() / getMaxHealth());
        int flash = getFlash();
        if (flash > 0) {
            this.entityData.set(DATA_FLASH, flash - 1);
        }
        if (this.attackCooldown > 0) {
            this.attackCooldown--;
        }
        if (this.leapCooldown > 0) {
            this.leapCooldown--;
        }
        if (this.retreatCooldown > 0) {
            this.retreatCooldown--;
        }
        if (this.tickCount % 4 == 0) {
            Vec3 w = position().add(0, getBbHeight() + 0.5, 0);
            FX.point(level, FX.dust(0xFFD24A, 0.8F), w.add((this.random.nextDouble() - 0.5) * 0.8, (this.random.nextDouble() - 0.5) * 0.8, (this.random.nextDouble() - 0.5) * 0.8));
        }
        // standing in fire or lava counts as exposure
        if (isOnFire() && this.tickCount % 25 == 0 && !this.adapted.contains("fire")) {
            addPoint(level, "fire", true);
        }
        switch (getAttackState()) {
            case INTRO -> tickIntro(level);
            case WINDUP -> tickWindup(level);
            case SLASH -> tickSlash(level);
            case LEAP -> tickLeap(level);
            case RETREAT -> tickRetreat(level);
            default -> tickIdle(level);
        }
    }

    /** 7:11 are over: it leaves. An unfinished ritual is lost, its cooldown stays. */
    private boolean timeIsUp(ServerLevel level, ServerPlayer owner) {
        if (isTamed()) {
            if (this.tickCount < LIFE_TICKS) {
                return false;
            }
            if (owner != null) {
                owner.sendOverlayMessage(Component.translatable("message.jjkfruits.summons_mahoraga_leaves").withStyle(ChatFormatting.GRAY));
            }
        } else {
            long now = level.getGameTime();
            if (this.ritualEnd == 0) {
                this.ritualEnd = now + LIFE_TICKS;
                if (owner != null) {
                    CursedData.get(owner).setVar(RITUAL_VAR, this.ritualEnd);
                }
            }
            if (now < this.ritualEnd) {
                return false;
            }
            Component lost = Component.translatable("message.jjkfruits.summons_mahoraga_lost").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
            announce(level, lost);
            ServerPlayer summoner = getOwner();
            if (summoner != null) {
                summoner.sendSystemMessage(lost);
            }
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0F, 0.5F);
        }
        dismiss();
        return true;
    }

    private void tickIntro(ServerLevel level) {
        getNavigation().stop();
        Vec3 c = position().add(0, getBbHeight() * 0.5, 0);
        FX.implode(level, FX.dust(0x101010, 1.8F), c, 5.0, 10);
        FX.implode(level, FX.dust(0xFFD24A, 1.2F), c, 4.0, 6);
        if (this.stateTicks == 1) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.4F, 0.5F);
        }
        if (this.stateTicks >= INTRO_TICKS) {
            FX.explode(level, FX.dust(0xFFFFFF, 2.0F), c, 90, 0.7);
            FX.blackFlash(level, c);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1.8F, 0.55F);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0F, 0.6F);
            FX.shakeAround(level, c, 48, 0.9F, 24);
            announce(level, Component.translatable("message.jjkfruits.summons_mahoraga_ritual").withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC));
            setState(IDLE);
            this.attackCooldown = 20;
        }
    }

    private void tickIdle(ServerLevel level) {
        if (burstIfStuck(level)) {
            return;
        }
        LivingEntity target = getTarget();
        if (target == null) {
            return;
        }
        double dist = distanceTo(target);
        // low health: fall back and regenerate while the wheel catches up with what hurt it
        if (getHealth() < getMaxHealth() * 0.35F && this.retreatCooldown <= 0 && !this.lastHitKey.isEmpty() && !this.adapted.contains(this.lastHitKey)) {
            startRetreat(level, target);
            return;
        }
        if (this.attackCooldown <= 0 && dist <= REACH - 0.6) {
            startWindup(level, 16);
            return;
        }
        if (this.leapCooldown <= 0 && dist >= 7.0 && dist <= 20.0 && onGround() && hasLineOfSight(target)) {
            startLeap(level, target);
        }
    }

    // ---- sword of extermination ----------------------------------------------------------------------------------

    private void startWindup(ServerLevel level, int ticks) {
        setState(WINDUP);
        this.comboLeft = ticks == 16 ? (this.random.nextFloat() < 0.65F ? 1 : 0) : 0;
        this.windupLength = ticks;
        getNavigation().stop();
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.HOSTILE, 1.6F, 0.5F);
    }

    private int windupLength = 16;

    private Vec3 swordTip() {
        Vec3 fwd = Vec3.directionFromRotation(0, this.yBodyRot);
        return position().add(0, getBbHeight() * 0.85, 0).add(fwd.scale(getBbWidth() * 0.9));
    }

    private void tickWindup(ServerLevel level) {
        LivingEntity target = getTarget();
        getNavigation().stop();
        if (target != null) {
            faceTowards(target.position(), 40.0F);
            getLookControl().setLookAt(target, 60.0F, 60.0F);
        }
        Vec3 tip = swordTip();
        FX.burst(level, ParticleTypes.CRIT, tip.add(0, 1.5, 0), 2, 0.5, 0.1);
        FX.point(level, FX.dust(0xFFE27A, 1.0F), tip.add(0, 1.8, 0));
        // telegraph: the danger zone glows red in front of it
        if (this.stateTicks % 3 == 0) {
            Vec3 fwd = Vec3.directionFromRotation(0, this.yBodyRot);
            for (int i = -2; i <= 2; i++) {
                Vec3 d = fwd.yRot(i * 0.5F);
                FX.point(level, FX.dust(0xFF3A3A, 0.9F), position().add(d.x * (REACH - 0.8), 0.15, d.z * (REACH - 0.8)));
            }
        }
        if (this.stateTicks >= this.windupLength) {
            setState(SLASH);
            swing(InteractionHand.MAIN_HAND, true);
            doSlash(level);
        }
    }

    private void tickSlash(ServerLevel level) {
        getNavigation().stop();
        if (this.stateTicks >= 8) {
            if (this.comboLeft > 0) {
                this.comboLeft--;
                startWindup(level, 8);
                this.comboLeft = 0;
                return;
            }
            setState(IDLE);
            this.attackCooldown = 12 + this.random.nextInt(10);
        }
    }

    private void doSlash(ServerLevel level) {
        Vec3 fwd = Vec3.directionFromRotation(0, this.yBodyRot);
        Vec3 base = position().add(0, getBbHeight() * 0.55, 0);
        // visible arc
        for (int i = -7; i <= 7; i++) {
            double a = i * 0.14;
            Vec3 d = fwd.yRot((float) a);
            Vec3 p = base.add(d.scale(REACH - 0.6));
            FX.point(level, FX.dust(0xFFFFFF, 1.0F), p);
            FX.point(level, FX.dust(0xFFE27A, 0.7F), p.add(0, 0.4, 0));
            if (i % 3 == 0) {
                FX.point(level, ParticleTypes.SWEEP_ATTACK, p);
            }
        }
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.8F, 0.4F);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.8F, 1.4F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(REACH, 2.0, REACH), this::isValidFoe)) {
            Vec3 to = new Vec3(e.getX() - getX(), 0, e.getZ() - getZ());
            double dist = to.length();
            if (dist > REACH + e.getBbWidth() * 0.5) {
                continue;
            }
            if (dist > 1.5 && to.normalize().dot(fwd) < 0.3) {
                continue;
            }
            strike(level, e, 1.0F);
            Vec3 push = to.lengthSqr() < 0.01 ? fwd : to.normalize();
            double kb = 1.0 * (1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            e.setDeltaMovement(e.getDeltaMovement().add(push.x * kb, 0.3 * kb, push.z * kb));
            e.hurtMarked = true;
        }
    }

    /** One sword blow: extra damage to undead (positive energy); counter-adapted damage against defences it has learned. */
    private void strike(ServerLevel level, LivingEntity target, float scale) {
        float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * scale;
        boolean undead = target.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD);
        if (undead) {
            dmg *= 2.5F;
            FX.burst(level, ParticleTypes.END_ROD, target.position().add(0, target.getBbHeight() * 0.5, 0), 12, 0.4, 0.15);
        }
        boolean counter = this.countering.contains(target.getUUID());
        DamageSource src = new DamageSource(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
            .getOrThrow(counter ? SummonEntities.MAHORAGA_ADAPTED : SummonEntities.MAHORAGA), this);
        boolean infinityUp = target instanceof ServerPlayer sp && CursedData.get(sp).hasPowers(com.jjkfruits.core.Sorcerer.GOJO) && CursedData.get(sp).infinity;
        int invul = target.invulnerableTime;
        boolean hurt = target.hurtServer(level, src, dmg);
        if (hurt) {
            setLastHurtMob(target);
        } else if (!counter && (infinityUp || invul <= 10) && !(target instanceof Player p && p.getAbilities().invulnerable)) {
            // the blow was nullified: remember it, after two the attack adapts to this defence
            int n = this.blockedHits.merge(target.getUUID(), 1, Integer::sum);
            if (n >= 2) {
                this.countering.add(target.getUUID());
                this.entityData.set(DATA_WHEEL, getWheelTurns() + 2);
                this.entityData.set(DATA_FLASH, 30);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0F, 0.7F);
                FX.burst(level, ParticleTypes.END_ROD, position().add(0, getBbHeight() + 0.5, 0), 24, 0.7, 0.1);
                announce(level, Component.translatable("message.jjkfruits.summons_mahoraga_counter", target.getDisplayName()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            }
        }
    }

    // ---- leap ---------------------------------------------------------------------------------------------------------

    private void startLeap(ServerLevel level, LivingEntity target) {
        setState(LEAP);
        getNavigation().stop();
        Vec3 flat = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
        double len = Math.max(0.5, flat.length());
        Vec3 h = flat.scale(Math.min(1.05, len / 16.0) / len);
        setDeltaMovement(h.x, 0.72, h.z);
        this.hurtMarked = true;
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.4F, 0.5F);
    }

    private void tickLeap(ServerLevel level) {
        if (this.burstTo != null) {
            tickBurst(level, this.burstTo);
            return;
        }
        LivingEntity t = getTarget();
        if (t != null && this.stateTicks < 12) {
            faceTowards(t.position(), 30.0F);
        }
        if (this.stateTicks > 6 && (onGround() || this.stateTicks > 45)) {
            crash(level);
        }
    }

    /** The end of a leap: whoever stands there is hit and thrown away. */
    private void crash(ServerLevel level) {
        Vec3 c = position();
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4F, 0.7F);
        FX.ring(level, ParticleTypes.CLOUD, c.add(0, 0.2, 0), 3.5, 36);
        FX.ring(level, FX.dust(0xFFFFFF, 1.4F), c.add(0, 0.3, 0), 2.0, 20);
        FX.shakeAround(level, c, 24, 0.6F, 10);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.8, 1.5, 3.8), this::isValidFoe)) {
            strike(level, e, 0.65F);
            Vec3 away = new Vec3(e.getX() - getX(), 0, e.getZ() - getZ());
            away = away.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : away.normalize();
            double kb = 0.9 * (1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            e.setDeltaMovement(away.x * kb, 0.45, away.z * kb);
            e.hurtMarked = true;
        }
        this.leapCooldown = 45 + this.random.nextInt(35);
        this.attackCooldown = Math.min(this.attackCooldown, 6);
        setState(IDLE);
    }

    // ---- out of holes and caves ---------------------------------------------------------------------------------------

    /**
     * It wants to get somewhere and does not get closer (a pit, a cave, a pillar, a wall): leap there. Without anyone to
     * chase the untamed one leaves a cave for the surface above, so it never waits somewhere out of reach.
     */
    private boolean burstIfStuck(ServerLevel level) {
        LivingEntity aim = getTarget();
        if (aim == null && isTamed()) {
            ServerPlayer owner = getOwner();
            aim = owner != null && owner.level() == level && distanceTo(owner) > 10.0F ? owner : null;
        }
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, getBlockX(), getBlockZ());
        boolean buried = aim == null && !isTamed() && !level.dimensionType().hasCeiling() && surface - getY() > 8.0;
        double distance = aim == null ? Double.MAX_VALUE : distanceTo(aim);
        if (aim == null ? !buried : canHit(aim) || distance < this.stuckDistance - 1.0 || isOnItsWay()) {
            this.stuckTicks = 0;
            this.stuckAt = position();
            this.stuckDistance = distance;
            return false;
        }
        if (++this.stuckTicks < STUCK_TICKS) {
            return false;
        }
        this.stuckTicks = STUCK_TICKS - 20; // nowhere to land: look again in a second
        Vec3 goal = aim == null ? new Vec3(getX(), surface, getZ()) : aim.position();
        Vec3 spot = landingSpot(level, goal);
        // only if it helps: under someone who flies over open ground it is already as close as it can get
        if (spot == null || spot.distanceTo(goal) > position().distanceTo(goal) - 2.0) {
            return false;
        }
        this.stuckTicks = 0;
        this.stuckDistance = Double.MAX_VALUE;
        this.burstTo = spot;
        double rise = Math.max(spot.y, getY()) + BURST_HEIGHT - Math.min(spot.y, getY());
        this.burstTicks = Mth.clamp(18 + (int) (rise / 3.0), 24, 45);
        setState(LEAP);
        getNavigation().stop();
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1.8F, 0.6F);
        return true;
    }

    private boolean canHit(LivingEntity target) {
        double reach = REACH - 0.6;
        return distanceTo(target) <= reach && getBoundingBox().inflate(reach, 2.0, reach).intersects(target.getBoundingBox());
    }

    /** It walks on a path that really leads to its target. */
    private boolean isOnItsWay() {
        Path path = getNavigation().getPath();
        return path != null && path.canReach() && position().distanceToSqr(this.stuckAt) > 1.0;
    }

    /** The place nearest to {@code goal} where it has ground (or water) under its feet and room to stand, or null. */
    private @Nullable Vec3 landingSpot(ServerLevel level, Vec3 goal) {
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos middle = BlockPos.containing(goal);
        for (int dx = -8; dx <= 8; dx += 2) {
            for (int dz = -8; dz <= 8; dz += 2) {
                if (!level.hasChunkAt(middle.offset(dx, 0, dz))) {
                    continue;
                }
                for (int dy = 6; dy >= -16; dy--) {
                    BlockPos feet = middle.offset(dx, dy, dz);
                    Vec3 at = Vec3.atBottomCenterOf(feet);
                    double d = at.distanceToSqr(goal);
                    if (d >= bestD) {
                        continue;
                    }
                    BlockState ground = level.getBlockState(feet.below());
                    if ((!ground.getCollisionShape(level, feet.below()).isEmpty() || ground.getFluidState().is(FluidTags.WATER))
                        && level.noBlockCollision(this, getBoundingBox().move(at.subtract(position()))) && domainAllows(at)) {
                        best = at;
                        bestD = d;
                    }
                }
            }
        }
        return best;
    }

    /** Nobody leaps into or out of a closed domain. */
    private boolean domainAllows(Vec3 spot) {
        Domain around = DomainManager.trappingDomain(this);
        return (around == null || !around.hasBarrier()) && DomainManager.canTeleport(this, spot);
    }

    /** Crouch, straight up through whatever is above, down on the marked spot. Blocks stay as they are. */
    private void tickBurst(ServerLevel level, Vec3 to) {
        getNavigation().stop();
        if (!domainAllows(to)) { // a domain closed around it or around the spot
            endBurst();
            setState(IDLE);
            return;
        }
        faceTowards(to, 30.0F);
        if (this.stateTicks % 3 == 0) {
            FX.ring(level, FX.dust(0xFF3A3A, 1.2F), to.add(0, 0.2, 0), 3.8, 28);
        }
        int t = this.stateTicks - BURST_CROUCH;
        if (t <= 0) {
            FX.ring(level, ParticleTypes.CLOUD, position().add(0, 0.2, 0), 1.6, 10);
            return;
        }
        if (t == 1) {
            this.burstFrom = position();
            this.noPhysics = true;
            setOnGround(false);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6F, 0.6F);
            FX.ring(level, ParticleTypes.CLOUD, position().add(0, 0.2, 0), 3.0, 30);
            FX.shakeAround(level, position(), 24, 0.7F, 12);
        }
        BlockState inside = level.getBlockState(blockPosition().above());
        if (!inside.getCollisionShape(level, blockPosition().above()).isEmpty()) {
            FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, inside), position().add(0, getBbHeight() * 0.5, 0), 24, 1.0, 0.2);
            if (t % 3 == 0) {
                level.playSound(null, getX(), getY(), getZ(), inside.getSoundType().getBreakSound(), SoundSource.HOSTILE, 1.6F, 0.6F);
            }
        }
        if (t > this.burstTicks) {
            endBurst();
            setPos(to);
            crash(level);
            return;
        }
        setDeltaMovement(burstPoint(this.burstFrom, to, (double) t / this.burstTicks).subtract(position()));
        this.hurtMarked = true;
    }

    /** The way of the great leap, {@code s} from 0 to 1: up slower and slower, over the top, down faster and faster. */
    static Vec3 burstPoint(Vec3 from, Vec3 to, double s) {
        double top = Math.max(from.y, to.y) + BURST_HEIGHT;
        double h = 1.0 - 2.0 * s;
        double y = top - (top - (h > 0 ? from.y : to.y)) * h * h;
        double flat = s * s * (3.0 - 2.0 * s);
        return new Vec3(Mth.lerp(flat, from.x, to.x), y, Mth.lerp(flat, from.z, to.z));
    }

    private void endBurst() {
        this.burstTo = null;
        this.noPhysics = false;
        setDeltaMovement(Vec3.ZERO);
        this.hurtMarked = true;
    }

    @Override
    protected void arriveAt(double x, double y, double z) {
        if (this.burstTo != null) { // called back to its master in the middle of a leap
            endBurst();
            setState(IDLE);
        }
        super.arriveAt(x, y, z);
    }

    // ---- retreat and regeneration -------------------------------------------------------------------------------------

    private void startRetreat(ServerLevel level, LivingEntity from) {
        setState(RETREAT);
        this.retreatCooldown = 500;
        Vec3 away = position().subtract(from.position());
        away = new Vec3(away.x, 0, away.z);
        away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
        this.retreatPoint = position().add(away.scale(14.0));
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1.5F, 0.5F);
    }

    private void tickRetreat(ServerLevel level) {
        if (this.stateTicks % 10 == 1) {
            getNavigation().moveTo(this.retreatPoint.x, this.retreatPoint.y, this.retreatPoint.z, 1.3);
        }
        heal(0.6F);
        Vec3 c = position().add(0, getBbHeight() * 0.5, 0);
        FX.point(level, ParticleTypes.END_ROD, c.add((this.random.nextDouble() - 0.5) * 1.5, (this.random.nextDouble() - 0.5) * 2.0, (this.random.nextDouble() - 0.5) * 1.5));
        // the wheel races to catch up with whatever hurt it last
        if (this.stateTicks % 22 == 0 && !this.lastHitKey.isEmpty() && !this.adapted.contains(this.lastHitKey)) {
            addPoint(level, this.lastHitKey, true);
        }
        if (this.stateTicks >= 100 || this.adapted.contains(this.lastHitKey)) {
            setState(IDLE);
            this.attackCooldown = 10;
            getNavigation().stop();
        }
    }

    // ---- misc ----------------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            this.turnAngleO = this.turnAngle;
            this.spinO = this.spin;
            this.turnAngle += (getWheelTurns() * 45.0F - this.turnAngle) * 0.2F;
            this.spin += 0.5F + (getFlash() > 0 ? 4.0F : 0.0F) + (getAttackState() == INTRO ? 9.0F : 0.0F);
        }
    }

    /** Wheel rotation in degrees: clicks of 45 degrees per turn plus a slow idle spin. */
    public float getWheelAngle(float partial) {
        return Mth.lerp(partial, this.turnAngleO, this.turnAngle) + Mth.lerp(partial, this.spinO, this.spin);
    }

    @Override
    public void die(DamageSource source) {
        if (!isTamed() && level() instanceof ServerLevel level) {
            tame(level, source);
            return;
        }
        super.die(source);
        if (level() instanceof ServerLevel level) {
            Vec3 c = position().add(0, getBbHeight() * 0.5, 0);
            FX.explode(level, FX.dust(0xFFFFFF, 2.5F), c, 120, 0.7);
            FX.explode(level, FX.dust(0xFFD24A, 2.0F), c, 60, 0.5);
            FX.burst(level, ParticleTypes.SOUL, c, 40, 0.8, 0.06);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 1.5F, 0.6F);
            announce(level, Component.translatable("message.jjkfruits.summons_mahoraga_dead").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    /** Defeated: the ritual is won. Instead of dying it returns to its summoner's shadow and obeys them from now on. */
    private void tame(ServerLevel level, DamageSource source) {
        this.entityData.set(DATA_TAMED, true);
        setHealth(getMaxHealth());
        Vec3 c = position().add(0, getBbHeight() * 0.5, 0);
        FX.explode(level, FX.dust(0xFFD24A, 2.2F), c, 100, 0.6);
        FX.burst(level, ParticleTypes.END_ROD, c, 40, 0.8, 0.08);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.BELL_RESONATE, SoundSource.NEUTRAL, 2.0F, 0.8F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 1.2F, 0.6F);
        if (this.ownerId != null) {
            com.jjkfruits.summons.SummonManager.mahoragaTamed(level.getServer(), this.ownerId);
        }
        ServerPlayer owner = getOwner();
        Component who = owner != null ? owner.getDisplayName() : Component.literal("?");
        announce(level, Component.translatable("message.jjkfruits.summons_mahoraga_tamed", who).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        dismiss();
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (isTamed()) {
            return super.canAttack(target);
        }
        return target != this && !(target instanceof Mob m && m.isRemoved()) && target.canBeSeenAsEnemy();
    }

    // ---- save data (only the untamed one is saved) ----------------------------------------------------------------

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("MahoragaAdapted", String.join(",", this.adapted));
        output.putInt("MahoragaWheel", getWheelTurns());
        output.putString("MahoragaTurns", this.points.entrySet().stream()
            .map(e -> e.getKey() + "=" + e.getValue() + "/" + this.needed.getOrDefault(e.getKey(), FEWEST_TURNS)).collect(Collectors.joining(",")));
        output.putLong("MahoragaEnd", this.ritualEnd);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
        super.readAdditionalSaveData(input);
        this.adapted.clear();
        for (String k : input.getStringOr("MahoragaAdapted", "").split(",")) {
            if (!k.isEmpty()) {
                this.adapted.add(k);
            }
        }
        this.points.clear();
        this.needed.clear();
        for (String turns : input.getStringOr("MahoragaTurns", "").split(",")) {
            String[] part = turns.split("[=/]");
            if (part.length == 3) {
                this.points.put(part[0], Integer.parseInt(part[1]));
                this.needed.put(part[0], Integer.parseInt(part[2]));
            }
        }
        this.ritualEnd = input.getLongOr("MahoragaEnd", 0L);
        this.entityData.set(DATA_ADAPTED, this.adapted.size());
        this.entityData.set(DATA_WHEEL, input.getIntOr("MahoragaWheel", 0));
        setState(IDLE); // no second ritual intro after a reload
    }

    /** Netherite, enchantments and Toji's body soften its sword, but never to nothing. A raised shield still stops it. */
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof Player && isMahoragaDamage(event.getSource()) && event.getNewDamage() > 0.0F
            && event.getContainer().getBlockedDamage() <= 0.0F
            && event.getContainer().getReduction(DamageContainer.Reduction.INVULNERABILITY) <= 0.0F) {
            event.setNewDamage(Math.max(event.getNewDamage(), event.getOriginalDamage() * SURE_PART));
        }
    }

    public static boolean isMahoragaDamage(DamageSource source) {
        return source.is(SummonEntities.MAHORAGA_ADAPTED) || source.is(SummonEntities.MAHORAGA);
    }
}
