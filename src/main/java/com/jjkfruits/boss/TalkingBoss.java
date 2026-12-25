package com.jjkfruits.boss;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.curse.CurseGrade;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.network.DomainCardPayload;
import com.jjkfruits.story.Speech;
import com.jjkfruits.summons.entity.SummonBase;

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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A special grade that talks. It guards and dodges out of a limited stamina; when that runs out, or when everybody
 * dodged one of its big attacks, it staggers: the fair moment to hurt it. Subclasses only choose and perform attacks.
 */
public abstract class TalkingBoss extends CurseBase {
    public static final byte GUARD = 2;
    public static final byte STAGGER = 3;
    /** The change into the second phase. Subclasses number their attacks from 5. */
    public static final byte PHASE = 4;
    public static final int STAGGER_TICKS = 62;
    public static final int DEATH_TICKS = 100;

    /** Its domain, which is only a look, opens this long after the second phase began: when the shell bursts, or the mask comes off. */
    private static final int DOMAIN_AT = 24;

    protected static final double SIGHT = 48.0;
    private static final double LEASH = 40.0;
    private static final int GUARD_TICKS = 18;
    private static final int LINE_GAP = 120;
    /** Longest time a word or a domain may hold it still before it tears itself loose. */
    private static final int HOLD_LIMIT = 40;
    private static final int PARALYSIS_LIMIT = 120;
    private static final float STAMINA = 100.0F;

    /** Game time at which the second phase began, 0 before it. A time, so that late arrivals see the same as everybody else. */
    private static final EntityDataAccessor<Long> DATA_PHASE2 = SynchedEntityData.defineId(TalkingBoss.class, EntityDataSerializers.LONG);

    /** Stands and talks; on both sides, for the model and the music. */
    private static final EntityDataAccessor<Boolean> DATA_WAITING = SynchedEntityData.defineId(TalkingBoss.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bossEvent;
    private final Set<UUID> fighters = new HashSet<>();
    private final Set<UUID> mourned = new HashSet<>();
    private final int[] readyAt = new int[32];

    private boolean mercy;
    private boolean finale;
    private boolean halfway;
    private @Nullable Vec3 home;
    private int fightTicks;
    private int pause = 30;
    private int switchIn;
    private int lonely;
    private int repath;

    private float stamina = STAMINA;
    private int lastEffort;
    /** Damage taken lately; it drains again, so that no combination of techniques skips the fight. */
    private float recentDamage;
    private int heldUntil;
    private int heldAgain;
    private int paralysed;
    private int trapped;

    /** Held by a domain for so long that it moves again. */
    public boolean brokeFree() {
        return this.paralysed > PARALYSIS_LIMIT;
    }

    private Vec3 lastMotion = Vec3.ZERO;
    /** Somebody was reached by the attack that is running. */
    private boolean touched;

    private long nextLine;
    private String lastLine = "";
    private @Nullable String queued;

    /** Client: the action before this one, so that the model can blend out of it. */
    private byte shownAction;
    private byte previousAction;
    private float previousTicks;

    protected TalkingBoss(EntityType<? extends TalkingBoss> type, Level level, BossEvent.BossBarColor color) {
        super(type, level);
        this.bossEvent = new ServerBossEvent(UUID.randomUUID(), type.getDescription(), color, BossEvent.BossBarOverlay.NOTCHED_10);
        this.xpReward = 100;
    }

    /** Health and speed for one player; {@link #prepare} scales them. */
    static AttributeSupplier.Builder createAttributes(double health, double speed, double armor) {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, health)
            .add(Attributes.MOVEMENT_SPEED, speed)
            .add(Attributes.ARMOR, armor)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
            .add(Attributes.FOLLOW_RANGE, SIGHT)
            .add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    public final CurseGrade grade() {
        return CurseGrade.SPECIAL;
    }

    /** Prefix of its lines: speech.jjkfruits.ID.NAME_N. */
    protected abstract String id();

    /** Colour of its name in the subtitles. */
    protected abstract int voiceColor();

    protected abstract SoundEvent voiceSound();

    /** The next attack, or IDLE to keep walking. */
    protected abstract byte choose(ServerLevel level, LivingEntity target, double distance);

    /** One tick of an attack; t counts from 1. Ends with {@link #rest} or {@link #endBig}. */
    protected abstract void perform(ServerLevel level, LivingEntity target, byte action, int t);

    /** It saw a blow coming and has the strength to answer: dodge or guard. */
    protected abstract void react(LivingEntity from);

    protected abstract void phaseTick(ServerLevel level, int t);

    protected abstract int phaseTicks();

    /** Part of the health at which the second phase begins. */
    protected abstract float phaseAt();

    /** How close it wants to stand. */
    protected abstract double reach();

    /** Server, every tick after its death. */
    protected abstract void dying(ServerLevel level, int t);

    // --- What the story uses -----------------------------------------------------------------------------------------

    /** Before adding it to the level: strength for this many players; {@code finale} is the harder second meeting. */
    public void prepare(int players, boolean finale) {
        this.finale = finale;
        this.entityData.set(DATA_WAITING, true);
        this.setStaged();
        AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
        health.setBaseValue(health.getBaseValue() * (finale ? 1.3 : 1.0));
        this.growFor(players);
        if (finale) {
            AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
            speed.setBaseValue(speed.getBaseValue() * 1.12);
        }
    }

    /** More health for more players, all of it full. Once only. */
    public void growFor(int players) {
        AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
        health.setBaseValue(health.getBaseValue() * (1.0 + 0.6 * (Math.max(1, players) - 1)));
        this.setHealth(this.getMaxHealth());
    }

    /** Nobody runs at somebody who only talks. */
    @Override
    public boolean canBeSeenAsEnemy() {
        return !this.isWaiting() && super.canBeSeenAsEnemy();
    }

    /** Stands and talks, cannot be hurt, until {@link #startFight}. */
    public boolean isWaiting() {
        return this.entityData.get(DATA_WAITING);
    }

    /** On both sides: a fight against it is on. */
    public final boolean isFighting() {
        return this.isAlive() && !this.isWaiting() && !this.isBound();
    }

    public void startFight() {
        if (this.isWaiting()) {
            this.entityData.set(DATA_WAITING, false);
            this.pause = 30;
        }
    }

    /** Skips its second phase (a bargain in the story). */
    public void setMercy(boolean mercy) {
        this.mercy = mercy;
    }

    // --- State -------------------------------------------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(DATA_PHASE2, 0L);
        entityData.define(DATA_WAITING, false);
    }

    /** On both sides. */
    public final boolean isPhase2() {
        return this.entityData.get(DATA_PHASE2) != 0L;
    }

    /** On both sides, in the second phase: the game time at which its domain opens. The sky is client.fx.BloodSkyVisual. */
    public final long domainSince() {
        return this.entityData.get(DATA_PHASE2) + DOMAIN_AT;
    }

    /** Client: 0 to 1, how strongly its domain answers what it is doing. */
    public abstract float domainPulse(float partialTick);

    /** Its second phase opens a domain. */
    protected boolean hasDomain() {
        return true;
    }

    /** The one place where the name of its domain is shown. */
    private void announceDomain(ServerLevel level) {
        DomainCardPayload card = new DomainCardPayload(Component.translatable("domain.jjkfruits." + this.id()), this.voiceColor());
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) < SIGHT * SIGHT && p.connection.hasChannel(DomainCardPayload.TYPE)) {
                PacketDistributor.sendToPlayer(p, card);
            }
        }
    }

    protected final boolean isFinale() {
        return this.finale;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        if (this.action() != this.shownAction) {
            this.previousAction = this.shownAction;
            this.previousTicks = this.actionTicks(0);
            this.shownAction = this.action();
        }
        super.onSyncedDataUpdated(accessor);
    }

    public final byte previousAction() {
        return this.previousAction;
    }

    /** How far the previous action had come when it ended. */
    public final float previousTicks() {
        return this.previousTicks;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        // The body always follows its own yaw, so that attacks point the same way on both sides.
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                TalkingBoss.this.yBodyRot = Mth.approachDegrees(TalkingBoss.this.yBodyRot, TalkingBoss.this.getYRot(), 30.0F);
                TalkingBoss.this.clampHeadRotationToBody();
            }
        };
    }

    // --- Rules -------------------------------------------------------------------------------------------------------

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.CRAMMING)
            || source.getEntity() == this || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    @Override
    public void checkDespawn() {
        // Stays until it is beaten or its story ends, also in peaceful.
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public boolean startRiding(Entity entity, boolean force, boolean sendEventAndTriggers) {
        return false; // nobody carries it away
    }

    @Override
    public boolean isPushable() {
        return !this.isWaiting() && super.isPushable();
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !this.isWaiting() && !effect.is(MobEffects.LEVITATION) && !(effect.is(MobEffects.SLOWNESS) && effect.getAmplifier() > 2) && super.canBeAffected(effect);
    }

    /** Spoken commands switch its mind off: only briefly, and not again right away. */
    @Override
    public void setNoAi(boolean off) {
        if (off) {
            if (this.isWaiting() || this.tickCount < this.heldAgain) {
                return;
            }
            this.heldUntil = this.tickCount + HOLD_LIMIT;
            this.heldAgain = this.tickCount + HOLD_LIMIT * 6;
        }
        super.setNoAi(off);
    }

    @Override
    protected float dodgeChance() {
        return 0.0F; // reacts out of its stamina instead
    }

    @Override
    public void tick() {
        if (this.level() instanceof ServerLevel level) {
            if (this.home == null) {
                this.home = this.position();
            }
            // Here and not in its phase attack, which a word or a domain may cut short.
            if (this.isPhase2() && this.hasDomain() && this.isAlive() && level.getGameTime() == this.domainSince()) {
                this.announceDomain(level);
            }
            if (this.isNoAi() && this.tickCount >= this.heldUntil) {
                super.setNoAi(false);
            }
            // Whatever pushed it since its last tick moves a special grade only a little.
            Vec3 pushed = this.getDeltaMovement().subtract(this.lastMotion);
            if (this.isWaiting()) {
                this.setDeltaMovement(0, Math.min(0, this.getDeltaMovement().y), 0);
                if (this.position().subtract(this.home).horizontalDistanceSqr() > 0.01) {
                    this.teleportTo(this.home.x, this.home.y, this.home.z);
                }
            } else if (pushed.lengthSqr() > 1.0E-4) {
                this.setDeltaMovement(this.lastMotion.add(pushed.scale(0.35)));
            }
            this.recentDamage = Math.max(0.0F, this.recentDamage - this.getMaxHealth() * 0.0035F);
        }
        super.tick();
        this.lastMotion = this.getDeltaMovement();
    }

    /** Moves by its own will, not weakened like a push from outside. */
    protected final void launch(Vec3 motion) {
        this.setDeltaMovement(motion);
        this.lastMotion = motion;
        this.needsSync = true;
    }

    // --- Being hit ---------------------------------------------------------------------------------------------------

    /** Weak and strong points of the body. */
    protected float soften(DamageSource source, float damage, @Nullable LivingEntity from) {
        return damage;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, damage);
        }
        if (this.isWaiting()) {
            return false;
        }
        LivingEntity from = source.getEntity() instanceof LivingEntity l ? l : null;
        if (from != null && !source.is(CursedPowers.DOMAIN)) {
            if (this.distanceToSqr(from) > SIGHT * SIGHT) {
                return false; // nobody wins from where it cannot answer
            }
        }
        if (from != null && !source.is(CursedPowers.DOMAIN) && this.invulnerableTime <= 10 && this.isAlive()) {
            this.notice(from, this.finale ? 0.85F : 0.7F);
            if (this.action() == DODGE) {
                return false;
            }
        }
        damage = this.soften(source, damage, from);
        boolean guarded = false;
        switch (this.action()) {
            case GUARD -> {
                guarded = from != null && this.isInFront(from, 0.0);
                damage *= guarded ? 0.25F : 1.0F;
            }
            case STAGGER -> damage *= 1.5F;
            case PHASE -> damage *= 0.3F;
            default -> {
            }
        }
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && this.isAlive()) {
            if (guarded) {
                this.exert(8.0F + damage * 4.0F);
                this.playSound(this.guardSound(), 1.0F, 0.8F + this.random.nextFloat() * 0.3F);
            }
            this.remark(source);
        }
        return hurt;
    }

    protected SoundEvent guardSound() {
        return SoundEvents.IRON_GOLEM_DAMAGE;
    }

    private void remark(DamageSource source) {
        if (this.random.nextInt(3) != 0) {
            return;
        }
        if (source.is(CursedPowers.FLAME) || source.is(DamageTypeTags.IS_FIRE)) {
            this.say("fire", 2, false);
        } else if (source.is(CursedPowers.SLASH) || source.is(CursedPowers.WORLD_SLASH)) {
            this.say("slash", 2, false);
        } else if (source.is(CursedPowers.HOLLOW_PURPLE)) {
            this.say("purple", 1, false);
        }
    }

    /** At most a fifth of its health at once (30% while it staggers); what drains back is the limit for a flood of hits. */
    @Override
    protected void actuallyHurt(ServerLevel level, DamageSource source, float dmg) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            DamageContainer container = this.damageContainers.peek();
            float amount = container.getNewDamage() * (source.is(CursedPowers.DOMAIN) ? 0.5F : 1.0F);
            float room = this.getMaxHealth() * (this.action() == STAGGER ? 0.3F : 0.2F) - this.recentDamage;
            amount = Math.min(amount, Math.max(room, 0.5F));
            if (!this.mercy && !this.isPhase2()) { // nothing skips the second phase
                amount = Math.min(amount, Math.max(0.0F, this.getHealth() - this.getMaxHealth() * this.phaseAt() * 0.5F));
            }
            this.recentDamage += amount;
            container.setNewDamage(amount);
        }
        super.actuallyHurt(level, source, dmg);
    }

    // --- Reacting ----------------------------------------------------------------------------------------------------

    /** Every technique passes here before it is used: bosses that see it coming get their chance. */
    static void onTechnique(ServerPlayer player, Technique technique) {
        if (technique.isToggle() || technique.owner == Sorcerer.SHARED || CursedData.get(player).onCooldown(technique.id, player.level().getGameTime())) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (data.onCooldown(CursedPowers.BURNOUT, player.level().getGameTime()) || !player.isCreative() && data.energy < CursedPowers.costFor(player, technique, data)) {
            return; // nothing will come of it
        }
        for (TalkingBoss boss : player.level().getEntitiesOfClass(TalkingBoss.class, player.getBoundingBox().inflate(24.0), TalkingBoss::isAlive)) {
            Vec3 to = boss.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
            if (to.dot(player.getLookAngle()) > 0.85) {
                boss.notice(player, 0.6F);
            }
        }
    }

    /** Something is coming from there: answer it if there is strength left. Exhausted, it breaks instead. */
    private void notice(LivingEntity from, float chance) {
        if (this.isWaiting() || this.action() != IDLE || this.getTarget() == null || !this.onGround() || !this.isPrey(from) || this.isNoAi()
            || this.tickCount - this.lastEffort < 30 || DomainManager.isParalyzed(this) && !this.brokeFree() || this.random.nextFloat() > chance) {
            return;
        }
        this.exert(28.0F);
        if (this.action() != STAGGER) {
            this.react(from);
        }
    }

    private void exert(float effort) {
        this.stamina -= effort;
        this.lastEffort = this.tickCount;
        if (this.stamina <= 0) {
            this.stagger();
        }
    }

    private void lookOut(ServerLevel level, LivingEntity target) {
        if (target instanceof Player p && p.swinging && p.swingTime <= 1 && this.distanceTo(p) < 5.5 && this.isWatchedBy(p, 0.6)) {
            this.notice(p, 0.35F);
        }
        if (this.tickCount % 2 == 0) {
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, this.getBoundingBox().inflate(6.0),
                    s -> s.getOwner() instanceof LivingEntity o && this.isPrey(o))) {
                Vec3 to = this.getBoundingBox().getCenter().subtract(shot.position());
                if (shot.getDeltaMovement().dot(to) > 0.3 * to.length()) {
                    this.notice((LivingEntity) shot.getOwner(), 0.4F);
                    return;
                }
            }
        }
    }

    protected final void stagger() {
        if (this.action() == STAGGER || !this.isAlive()) {
            return;
        }
        this.getNavigation().stop();
        this.launch(new Vec3(0, Math.min(0, this.getDeltaMovement().y), 0));
        this.setAction(STAGGER);
        this.playSound(SoundEvents.RAVAGER_STUNNED, 1.6F, 0.7F);
        this.say("stagger", 3, true);
    }

    // --- Thinking ----------------------------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.isWaiting()) {
            this.getNavigation().stop();
            Player near = level.getNearestPlayer(this, 32.0);
            if (near != null) {
                this.getLookControl().setLookAt(near, 20.0F, 30.0F);
                this.turn(near.position(), 4.0F);
            }
            return;
        }
        if (this.fightTicks++ == 0) {
            this.say("start", 3, true);
        }
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        if (this.tickCount % 10 == 0) {
            this.watchPlayers(level);
        }
        if (this.queued != null && level.getGameTime() >= this.nextLine) {
            this.speak(this.queued);
        }
        if (!this.isBound()) { // a friend stays with its player instead
            this.keepNearHome();
        }
        if (DomainManager.isParalyzed(this)) {
            if (++this.paralysed <= PARALYSIS_LIMIT) {
                this.getNavigation().stop();
                this.setAction(IDLE);
                return;
            }
        } else {
            this.paralysed = 0;
        }
        this.chooseTarget(level);
        if (this.tickCount - this.lastEffort > 30) {
            this.stamina = Math.min(STAMINA, this.stamina + 0.5F);
        }
        LivingEntity target = this.getTarget();
        int t = (int) this.actionTicks(0);
        switch (this.action()) {
            case DODGE -> {
            }
            case GUARD -> {
                this.getNavigation().stop();
                if (target != null) {
                    this.turn(target.position(), 8.0F);
                }
                if (t >= GUARD_TICKS) {
                    this.rest(6);
                }
            }
            case STAGGER -> {
                this.getNavigation().stop();
                if (t >= STAGGER_TICKS) {
                    this.stamina = STAMINA;
                    this.rest(12);
                }
            }
            case PHASE -> {
                this.getNavigation().stop();
                this.phaseTick(level, t);
                if (t >= this.phaseTicks()) {
                    this.stamina = STAMINA;
                    this.rest(10);
                }
            }
            case IDLE -> this.stand(level, target);
            default -> {
                if (target == null) {
                    this.rest(20);
                } else {
                    this.perform(level, target, this.action(), t);
                }
            }
        }
    }

    private void stand(ServerLevel level, @Nullable LivingEntity target) {
        // Also without a target: until the second phase its health does not fall below half of that mark.
        float health = this.getHealth() / this.getMaxHealth();
        if (!this.halfway && health < 0.5F) {
            this.halfway = true;
            this.say("half", 2, true);
        }
        if (health < this.phaseAt() && !this.mercy && !this.isPhase2()) {
            this.getNavigation().stop();
            this.entityData.set(DATA_PHASE2, Math.max(1L, level.getGameTime()));
            AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
            speed.setBaseValue(speed.getBaseValue() * 1.18);
            this.setAction(PHASE);
            this.say("phase", 2, true);
            return;
        }
        if (target == null) {
            // Nobody left: back to its place, and wait there.
            if (!this.isBound() && ++this.lonely % 100 == 0 && this.home != null && this.distanceToSqr(this.home) > 9.0) {
                this.getNavigation().moveTo(this.home.x, this.home.y, this.home.z, 0.8);
            }
            return;
        }
        this.lonely = 0;
        this.lookOut(level, target);
        if (this.action() != IDLE) {
            return;
        }
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double distance = this.distanceTo(target);
        if (--this.pause <= 0) {
            byte next = this.choose(level, target, distance);
            if (next != IDLE) {
                this.trapped = 0;
                this.getNavigation().stop();
                this.touched = false;
                this.setAction(next);
                return;
            }
        }
        // At the bottom of a crater, with nothing that reaches up: out of it.
        if (target.getY() - this.getY() <= 3) {
            this.trapped = 0;
        } else if (this.getDeltaMovement().horizontalDistanceSqr() < 0.0025 && ++this.trapped > 100 && !this.isBound() && this.home != null && DomainManager.trappingDomain(this) == null) {
            this.trapped = 0;
            this.goHome();
            return;
        }
        if (level.getGameTime() > this.nextLine + 160 && this.random.nextInt(120) == 0) {
            this.chat(target);
        }
        if (distance < this.reach() && this.hasLineOfSight(target)) {
            this.getNavigation().stop();
            this.turn(target.position(), 12.0F);
        } else if (--this.repath <= 0) {
            this.repath = distance > 24 ? 20 : 8;
            this.getNavigation().moveTo(target, 1.0);
        }
    }

    /** Something to say between two attacks. */
    protected void chat(LivingEntity target) {
        this.say("chat", 7, false);
    }

    /** Ends the running attack. */
    protected final void rest(int ticks) {
        this.setAction(IDLE);
        this.repath = 0;
        // At least a few ticks, or the client would never see that the attack ended.
        this.pause = Math.max(4, this.isPhase2() ? ticks * 3 / 5 : ticks);
    }

    /** Ends a big attack: if everybody got away from it, it has overreached itself. */
    protected final void endBig(int ticks) {
        if (this.touched) {
            this.rest(ticks);
        } else {
            this.stagger();
        }
    }

    protected final boolean ready(byte action) {
        return this.tickCount >= this.readyAt[action];
    }

    protected final void cooldown(byte action, int ticks) {
        this.readyAt[action] = this.tickCount + (this.isPhase2() ? ticks * 3 / 4 : ticks);
    }

    private void chooseTarget(ServerLevel level) {
        if (this.isBound()) {
            return; // its master decides
        }
        LivingEntity now = this.getTarget();
        if (now != null && --this.switchIn > 0 && this.mayTarget(now)) {
            return;
        }
        this.switchIn = 100 + this.random.nextInt(100);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (ServerPlayer p : level.players()) {
            if (this.mayTarget(p)) {
                // Mostly the nearest, but nobody is forgotten.
                double score = this.distanceTo(p) * (0.3 + this.random.nextDouble()) + (p == now ? 10.0 : 0.0);
                if (score < bestScore) {
                    best = p;
                    bestScore = score;
                }
            }
        }
        LivingEntity attacker = this.getLastHurtByMob();
        if ((attacker instanceof SummonBase || attacker instanceof CurseBase c && c.isBound()) && this.mayTarget(attacker) && (best == null || this.random.nextInt(3) == 0)) {
            best = attacker;
        }
        this.setTarget(best);
    }

    private boolean mayTarget(LivingEntity e) {
        return e.isAlive() && e.level() == this.level() && !e.isSpectator() && !(e instanceof Player p && p.isCreative())
            && this.distanceToSqr(e) < SIGHT * SIGHT && this.canAttack(e);
    }

    private void watchPlayers(ServerLevel level) {
        if (this.isBound()) {
            return;
        }
        this.bossEvent.setName(this.getDisplayName());
        for (ServerPlayer p : List.copyOf(this.bossEvent.getPlayers())) {
            if (p.level() != level || p.hasDisconnected() || p.distanceToSqr(this) > SIGHT * SIGHT) {
                this.bossEvent.removePlayer(p);
            }
        }
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) > SIGHT * SIGHT) {
                continue;
            }
            this.bossEvent.addPlayer(p);
            if (p.isCreative() || p.isSpectator()) {
                continue;
            }
            if (!p.isAlive()) {
                if (this.mourned.add(p.getUUID())) {
                    this.say("player_dies", 3, true);
                }
                continue;
            }
            this.mourned.remove(p.getUUID());
            if (this.fighters.add(p.getUUID()) && this.fighters.size() > 1 && this.fightTicks > 100) {
                this.say("joined", 2, true);
            }
        }
    }

    private void keepNearHome() {
        if (this.home != null && this.distanceToSqr(this.home) > LEASH * LEASH && DomainManager.trappingDomain(this) == null) {
            this.goHome();
        }
    }

    /** To its place, or if there is a hole now, to the nearest ground around it. */
    private void goHome() {
        Vec3 to = this.home;
        for (int i = 0; i < 40; i++) {
            Vec3 at = this.home.add(new Vec3(0, 0, i * 0.4).yRot(this.random.nextFloat() * Mth.TWO_PI));
            Vec3 spot = new Vec3(at.x, floor(this.level(), at), at.z);
            AABB there = this.getDimensions(this.getPose()).makeBoundingBox(spot.add(0, 0.05, 0));
            if (Math.abs(spot.y - this.home.y) < 1.5 && this.level().noCollision(this, there) && !this.level().noCollision(this, there.move(0, -0.6, 0))) {
                to = spot;
                break;
            }
        }
        this.teleportTo(to.x, to.y, to.z);
        this.launch(Vec3.ZERO);
        this.getNavigation().stop();
        this.rest(20);
    }

    protected final double fromHome(Vec3 at) {
        return this.home == null ? 0 : at.distanceTo(this.home);
    }

    // --- Speaking ----------------------------------------------------------------------------------------------------

    /**
     * One of its lines NAME_1 to NAME_{@code variants}: never the one said last, never sooner than six seconds after
     * it. An urgent line waits for its turn, any other is dropped.
     */
    protected final void say(String name, int variants, boolean urgent) {
        if (this.queued != null || this.isBound()) {
            return;
        }
        String key = this.id() + "." + name + "_" + (1 + this.random.nextInt(variants));
        if (key.equals(this.lastLine)) {
            if (variants == 1) {
                return;
            }
            int n = key.charAt(key.length() - 1) - '0';
            key = this.id() + "." + name + "_" + (n % variants + 1);
        }
        if (this.level().getGameTime() >= this.nextLine) {
            this.speak(key);
        } else if (urgent) {
            this.queued = key;
        }
    }

    private void speak(String key) {
        Speech.say(this, this.voiceColor(), key, SIGHT);
        this.spoke(key);
    }

    /** A line for one player's ears only. */
    protected final void whisper(ServerPlayer player, String name) {
        String key = this.id() + "." + name;
        if (this.queued == null && this.level().getGameTime() >= this.nextLine && !key.equals(this.lastLine)) {
            Speech.whisper(player, this.getDisplayName(), this.voiceColor(), key);
            this.spoke(key);
        }
    }

    private void spoke(String key) {
        this.queued = null;
        this.lastLine = key;
        this.nextLine = this.level().getGameTime() + LINE_GAP;
        this.playSound(this.voiceSound(), 1.0F, this.getVoicePitch());
    }

    // --- Tools for the attacks ---------------------------------------------------------------------------------------

    /** Hits with this much damage at normal difficulty, before armour. */
    public final boolean hit(LivingEntity e, float damage, double push, double lift) {
        if (!(this.level() instanceof ServerLevel level) || !this.isPrey(e) || !this.canAttack(e)) {
            return false;
        }
        this.touched = true; // also when it was blocked: it was not dodged
        if (!e.hurtServer(level, this.damageSources().mobAttack(this), this.finale ? damage * 1.25F : damage)) {
            return false;
        }
        e.knockback(push, this.getX() - e.getX(), this.getZ() - e.getZ());
        if (lift > 0) {
            e.push(0, lift, 0);
            e.hurtMarked = true;
        }
        this.setLastHurtMob(e);
        return true;
    }

    /** Everything it may hit whose body is this close, measured on the ground. */
    protected final List<LivingEntity> prey(Vec3 at, double radius, double height) {
        return this.level().getEntitiesOfClass(LivingEntity.class, net.minecraft.world.phys.AABB.ofSize(at, radius * 2, height * 2, radius * 2),
            e -> this.isPrey(e) && e.position().subtract(at).horizontalDistance() < radius + e.getBbWidth() * 0.5);
    }

    protected final Vec3 forward() {
        return Vec3.directionFromRotation(0, this.getYRot());
    }

    protected final boolean isInFront(Entity e, double minDot) {
        return e.position().subtract(this.position()).horizontal().normalize().dot(this.forward()) > minDot;
    }

    protected final void turn(Vec3 at, float maxDegrees) {
        Vec3 d = at.subtract(this.position());
        if (d.horizontalDistanceSqr() > 1.0E-4) {
            this.setYRot(Mth.approachDegrees(this.getYRot(), (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F, maxDegrees));
            this.yBodyRot = this.getYRot();
        }
    }

    /** Height of the floor near this point. */
    protected static double floor(Level level, Vec3 at) {
        BlockHitResult hit = level.clip(new ClipContext(at.add(0, 1.4, 0), at.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? at.y : hit.getLocation().y;
    }

    /** Tears away what techniques may break, without drops. Returns how many blocks. */
    protected final int wreck(ServerLevel level, Vec3 at, double radius, int limit) {
        int r = Mth.ceil(radius);
        int broken = 0;
        for (BlockPos p : BlockPos.withinManhattan(BlockPos.containing(at), r, r, r)) {
            BlockState state = level.getBlockState(p);
            // Never the floor under its feet.
            if (broken >= limit) {
                break;
            }
            if (state.isAir() || state.liquid() || p.getY() < this.getBlockY() || p.distToCenterSqr(at) > radius * radius || level.getBlockEntity(p) != null
                || !CursedPowers.canTechniqueBreak(level, p, state, true)) {
                continue;
            }
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            if (broken++ % 4 == 0) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.15);
            }
        }
        return broken;
    }

    // --- The end -----------------------------------------------------------------------------------------------------

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.dead && !this.level().isClientSide() && !this.isBound()) {
            this.bossEvent.removeAllPlayers();
            this.setAction(IDLE);
            this.speak(this.id() + ".death_" + (1 + this.random.nextInt(2)));
        }
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            this.dying(level, this.deathTime);
            if (this.deathTime >= DEATH_TICKS) {
                this.remove(RemovalReason.KILLED);
            }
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
}
