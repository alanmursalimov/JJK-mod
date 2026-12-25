package com.jjkfruits.sukuna.boss;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.sukuna.SukunaFX;
import com.jjkfruits.sukuna.domain.MalevolentShrineDomain;
import com.jjkfruits.sukuna.network.SukunaChantPayload;
import com.jjkfruits.sukuna.technique.SukunaCombat;
import com.jjkfruits.sukuna.technique.SukunaTechniques;
import com.jjkfruits.sukuna.trial.SukunaTrial;
import com.jjkfruits.util.FX;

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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The king, as strong as the fingers that were eaten ({@link FingerStrength}). Four arms, telegraphed attacks, two
 * phases and Malevolent Shrine at low health. Every trial has two of him: one in the mindscape, who only fights the
 * player whose trial it is, and one who rampages where that player's body stood. Neither is ever saved, and both
 * vanish with the trial.
 */
public class SukunaShadow extends Monster {
    public static final int IDLE = 0;
    public static final int DISMANTLE = 1;
    public static final int CLEAVE = 2;
    public static final int WEB = 3;
    public static final int FUGA = 4;
    public static final int DASH = 5;
    public static final int DOMAIN = 6;
    public static final int INTRO = 7;
    public static final int WORLD_SLASH = 8;
    public static final int INTRO_TICKS = 40;
    /** The rampage stays this close to where it started, and looks this far for someone to attack. */
    private static final double LEASH = 64.0;
    private static final double SIGHT = 48.0;
    /** The most blocks one blow may remove. */
    private static final int WRECK_LIMIT = 160;

    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(SukunaShadow.class, EntityDataSerializers.INT);

    private final ServerBossEvent bossEvent = new ServerBossEvent(java.util.UUID.randomUUID(), Component.translatable("entity.jjkfruits.sukuna_shadow"),
        BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private int stateTicks;
    private int attackCooldown = 40;
    private boolean phase2;
    private int domainsLeft;
    private FingerStrength strength = new FingerStrength(1);
    private boolean rampage;
    private Vec3 home = Vec3.ZERO;
    private Vec3 aim = Vec3.ZERO;
    private Vec3 landing = Vec3.ZERO;

    public SukunaShadow(EntityType<? extends SukunaShadow> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.bossEvent.setDarkenScreen(true);
        this.setPersistenceRequired();
    }

    /** Call once before adding him to the level, after setting his position. */
    public void awaken(int finger, boolean rampage) {
        this.strength = new FingerStrength(finger);
        this.rampage = rampage;
        this.home = position();
        this.domainsLeft = this.strength.domains();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(this.strength.health());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(this.strength.speed());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(7.0 * this.strength.damage());
        getAttribute(Attributes.ARMOR).setBaseValue(this.strength.armor());
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(this.strength.knockbackResistance());
        getAttribute(Attributes.SCALE).setBaseValue(this.strength.size());
        setHealth(getMaxHealth());
        this.bossEvent.setName(Component.translatable(rampage ? "entity.jjkfruits.sukuna_shadow.rampage" : "entity.jjkfruits.sukuna_shadow.finger", finger));
        this.bossEvent.setDarkenScreen(!rampage);
    }

    /** Base values only; {@link #awaken} sets the real ones. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 220.0)
            .add(Attributes.MOVEMENT_SPEED, 0.3)
            .add(Attributes.ATTACK_DAMAGE, 7.0)
            .add(Attributes.ARMOR, 6.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
            .add(Attributes.FOLLOW_RANGE, 64.0)
            .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, INTRO);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true) {
            @Override
            public boolean canUse() {
                return getAttackState() == IDLE && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return getAttackState() == IDLE && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 32.0F));
    }

    public int getAttackState() {
        return this.entityData.get(DATA_STATE);
    }

    private void setState(int state) {
        this.entityData.set(DATA_STATE, state);
        this.stateTicks = 0;
    }

    public boolean isPhase2() {
        return this.phase2;
    }

    // ---- rules ----------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (getAttackState() == INTRO && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypeTags.IS_FALL)
            || source.getEntity() == this || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    @Override
    public void checkDespawn() {
        // never despawns on its own (also not in peaceful); the trial removes it
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return (this.rampage ? !(target instanceof SukunaShadow) : target instanceof ServerPlayer) && super.canAttack(target);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) {
            Vec3 c = position().add(0, 1.2, 0);
            FX.explode(level, FX.dust(SukunaFX.CURSED_RED, 2.5F), c, 120, 0.7);
            FX.explode(level, FX.dust(0x0A0A0A, 2.5F), c, 120, 0.5);
            FX.burst(level, ParticleTypes.SOUL, c, 40, 0.6, 0.05);
            SukunaFX.sound(level, c, SoundEvents.WITHER_DEATH, 1.0F, 0.7F);
            this.bossEvent.removeAllPlayers();
            SukunaTrial.onBossKilled(this);
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit) {
            SukunaFX.slashAt(level, target.getBoundingBox().getCenter(), target.position().subtract(position()), 0.8);
        }
        return hit;
    }

    // ---- AI -------------------------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        SukunaTrial.Trial trial = SukunaTrial.trialFor(this);
        ServerPlayer owner = trial == null ? null : trial.owner(level.getServer());
        if (trial == null || owner == null || !this.rampage && owner.level() != level) {
            this.bossEvent.removeAllPlayers();
            discard();
            return;
        }
        if (this.rampage) {
            keepNearHome(level);
            if (tickCount % 10 == 0 || getTarget() != null && !getTarget().isAlive()) {
                setTarget(findVictim(level));
            }
        } else {
            if (getY() < trial.center().y - 10) {
                teleportTo(trial.center().x, trial.center().y + 1, trial.center().z - 4);
                setDeltaMovement(Vec3.ZERO);
            }
            setTarget(owner.isAlive() && !owner.isSpectator() ? owner : null);
        }
        this.bossEvent.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 3 == 0) {
            FX.point(level, FX.dust(SukunaFX.CURSED_RED, 1.0F), position().add((random.nextDouble() - 0.5) * 0.8, random.nextDouble() * 2.3, (random.nextDouble() - 0.5) * 0.8));
        }

        int state = getAttackState();
        this.stateTicks++;
        LivingEntity target = getTarget();
        if (state == INTRO) {
            tickIntro(level);
            return;
        }
        if (!this.phase2 && this.strength.finger() >= FingerStrength.PHASE2_AT && getHealth() < getMaxHealth() * 0.5F) {
            enterPhase2(level, owner);
        }
        if (this.rampage && horizontalCollision && tickCount % 8 == 0) {
            wreck(level, position().add(Vec3.directionFromRotation(0, this.yBodyRot).scale(1.4)).add(0, 1.4, 0), 1.9); // straight through walls
        }
        if (target == null) {
            if (this.rampage) {
                tickRage(level);
            } else {
                setState(IDLE);
            }
            return;
        }
        switch (state) {
            case DISMANTLE -> tickDismantle(level, target);
            case CLEAVE -> tickCleave(level, target);
            case WEB -> tickWeb(level, target);
            case FUGA -> tickFuga(level, target);
            case DASH -> tickDash(level, target);
            case DOMAIN -> tickDomain(level, owner);
            case WORLD_SLASH -> tickWorldSlash(level, target);
            default -> chooseAttack(level, target);
        }
    }

    // ---- rampage --------------------------------------------------------------------------------------------

    /** Players first, then anything that lives. */
    private @Nullable LivingEntity findVictim(ServerLevel level) {
        LivingEntity best = null;
        double bestDist = SIGHT * SIGHT;
        for (ServerPlayer p : level.players()) {
            if (distanceToSqr(p) < bestDist && fromHome(p.position()) < LEASH && !p.isSpectator() && canAttack(p)) {
                best = p;
                bestDist = distanceToSqr(p);
            }
        }
        if (best != null) {
            return best;
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SIGHT / 2), e -> e != this && e.isAlive() && canAttack(e))) {
            if (distanceToSqr(e) < bestDist && fromHome(e.position()) < LEASH) {
                best = e;
                bestDist = distanceToSqr(e);
            }
        }
        return best;
    }

    /** Sideways only: he may have started high up in the air. */
    private double fromHome(Vec3 pos) {
        return pos.subtract(this.home).horizontalDistance();
    }

    private void keepNearHome(ServerLevel level) {
        if (tickCount % 20 == 0) {
            SukunaTrial.keepLoaded(level, position()); // nobody else may be near
        }
        if (fromHome(position()) > LEASH + 16) {
            SukunaTrial.keepLoaded(level, this.home);
            teleportTo(this.home.x, this.home.y, this.home.z);
            setDeltaMovement(Vec3.ZERO);
        }
    }

    /** Nobody to fight: roam and cut the surroundings to pieces. */
    private void tickRage(ServerLevel level) {
        if (getAttackState() != DISMANTLE) {
            setState(IDLE);
            if (getNavigation().isDone()) {
                Vec3 to = this.home.add((random.nextDouble() - 0.5) * LEASH, 0, (random.nextDouble() - 0.5) * LEASH);
                getNavigation().moveTo(to.x, to.y, to.z, 1.1);
            }
            if (this.attackCooldown-- <= 0) {
                startAttack(DISMANTLE);
                setYRot(random.nextFloat() * 360.0F);
                this.yBodyRot = getYRot();
                this.yHeadRot = getYRot();
                this.aim = Vec3.directionFromRotation(random.nextFloat() * 25.0F - 10.0F, getYRot());
            }
            return;
        }
        if (this.stateTicks < 12) {
            SukunaFX.cursedGlow(level, SukunaTechniques.handPos(this), 3);
        } else {
            swing(InteractionHand.MAIN_HAND, true);
            slashVolley(level);
            endAttack();
        }
    }

    /**
     * Tear a hole into the terrain. Containers and everything else techniques may not break stay; the rest is gone
     * without drops.
     */
    private void wreck(ServerLevel level, Vec3 at, double radius) {
        BlockPos c = BlockPos.containing(at);
        int r = (int) Math.ceil(radius);
        int broken = 0;
        for (BlockPos p : BlockPos.withinManhattan(c, r, r, r)) {
            BlockState state = level.getBlockState(p);
            if (state.isAir() || state.liquid() || p.distToCenterSqr(at) > radius * radius || level.getBlockEntity(p) != null
                || !CursedPowers.canTechniqueBreak(level, p, state, true)) {
                continue;
            }
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            if (broken++ % 6 == 0) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 5, 0.3, 0.3, 0.3, 0.1);
            }
            if (broken >= WRECK_LIMIT) {
                break;
            }
        }
        if (broken > 0) {
            SukunaFX.sound(level, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2F, 0.7F);
        }
    }

    // ---- attacks --------------------------------------------------------------------------------------------

    private void tickIntro(ServerLevel level) {
        Vec3 c = position().add(0, 1.1, 0);
        FX.implode(level, FX.dust(0x0A0A0A, 1.6F), c, 2.5, 8);
        FX.implode(level, FX.dust(SukunaFX.CURSED_RED, 1.2F), c, 2.0, 5);
        getNavigation().stop();
        if (this.stateTicks >= INTRO_TICKS) {
            FX.explode(level, FX.dust(SukunaFX.CURSED_RED, 2.0F), c, 80, 0.6);
            FX.blackFlash(level, c);
            SukunaFX.sound(level, c, SoundEvents.WARDEN_ROAR, 1.5F, 0.6F);
            FX.shakeAround(level, c, 40, 0.8F, 20);
            setState(IDLE);
            this.attackCooldown = 30;
        }
    }

    private void enterPhase2(ServerLevel level, ServerPlayer owner) {
        this.phase2 = true;
        Vec3 c = position().add(0, 1.2, 0);
        FX.explode(level, FX.dust(SukunaFX.CURSED_RED, 2.5F), c, 100, 0.9);
        SukunaFX.sound(level, c, SoundEvents.RAVAGER_ROAR, 1.5F, 0.5F);
        if (!this.rampage) {
            FX.flash(owner, SukunaFX.DARK_RED, 0.5F, 16);
            owner.sendSystemMessage(Component.translatable("message.jjkfruits.boss_phase2").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
        }
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(this.strength.speed() + 0.05);
    }

    private void chooseAttack(ServerLevel level, LivingEntity target) {
        if (this.attackCooldown-- > 0) {
            return;
        }
        if (this.domainsLeft > 0 && getHealth() < getMaxHealth() * 0.3F * this.domainsLeft) {
            startAttack(DOMAIN);
            return;
        }
        double dist = distanceTo(target);
        float r = this.random.nextFloat();
        int finger = this.strength.finger();
        boolean web = finger >= FingerStrength.WEB_AT;
        boolean dash = this.phase2 && finger >= FingerStrength.DASH_AT;
        boolean fuga = this.phase2 && finger >= FingerStrength.FUGA_AT;
        if (finger >= FingerStrength.WORLD_SLASH_AT && this.phase2 && this.random.nextFloat() < 0.15F) {
            startAttack(WORLD_SLASH);
        } else if (dist < 4.0) {
            if (r < 0.45F) {
                startAttack(CLEAVE);
            } else if (web && r < 0.7F) {
                startAttack(WEB);
            } else {
                this.attackCooldown = 20; // keep punching
            }
        } else if (dist < 14.0) {
            if (r < 0.4F) {
                startAttack(DISMANTLE);
            } else if (web && r < 0.65F) {
                startAttack(WEB);
            } else if (dash && r < 0.9F) {
                startAttack(DASH);
            } else {
                startAttack(DISMANTLE);
            }
        } else if (fuga && r < 0.4F) {
            startAttack(FUGA);
        } else if (dash && r < 0.65F) {
            startAttack(DASH);
        } else {
            startAttack(DISMANTLE);
        }
    }

    private void startAttack(int state) {
        setState(state);
        getNavigation().stop();
    }

    private void endAttack() {
        setState(IDLE);
        this.attackCooldown = this.random.nextFloat() < this.strength.combo() ? 3 : this.phase2 ? this.strength.pause() * 2 / 3 : this.strength.pause();
    }

    private void face(LivingEntity target) {
        getNavigation().stop();
        getLookControl().setLookAt(target, 60.0F, 60.0F);
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
        setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    private Vec3 lowerHand(boolean right) {
        Vec3 look = Vec3.directionFromRotation(0, this.yBodyRot);
        Vec3 side = new Vec3(-look.z, 0, look.x).scale(right ? 0.45 : -0.45);
        return position().add(0, 1.15, 0).add(side).add(look.scale(0.4));
    }

    /** Dismantle volley: aim locks 6 ticks before the slashes, so strafing dodges it. */
    private void tickDismantle(ServerLevel level, LivingEntity target) {
        int t = this.stateTicks;
        if (t < 16) {
            face(target);
            SukunaFX.cursedGlow(level, SukunaTechniques.handPos(this), 3);
            if (t == 1) {
                SukunaFX.sound(level, position(), SoundEvents.TRIDENT_RETURN, 1.5F, 0.6F);
            }
            if (t == 10) {
                this.aim = target.getBoundingBox().getCenter().subtract(getEyePosition()).normalize();
            }
            if (t >= 10) {
                for (int i = -1; i <= 1; i++) {
                    Vec3 dir = this.aim.yRot(i * 0.21F);
                    FX.line(level, FX.dust(SukunaFX.CURSED_RED, 0.35F), getEyePosition().add(dir.scale(1.5)), getEyePosition().add(dir.scale(16)), 1.2);
                }
            }
        } else if (t == 16) {
            swing(InteractionHand.MAIN_HAND, true);
            slashVolley(level);
        } else if (t >= 22) {
            endAttack();
        }
    }

    private void slashVolley(ServerLevel level) {
        for (int i = -1; i <= 1; i++) {
            Vec3 dir = this.aim.yRot(i * 0.21F);
            if (this.rampage) {
                wreck(level, SukunaCombat.travel(level, getEyePosition(), dir, 24.0, true), 2.6);
            }
            SukunaTechniques.dismantleSlash(level, this, getEyePosition(), dir, 24.0, (this.phase2 ? 7.0F : 6.0F) * this.strength.damage());
        }
    }

    /** Cleave: wind-up, then a heavy adaptive slash if the player is still in reach. */
    private void tickCleave(ServerLevel level, LivingEntity target) {
        int t = this.stateTicks;
        if (t < 12) {
            face(target);
            FX.point(level, ParticleTypes.CRIT, lowerHand(true));
            FX.point(level, ParticleTypes.CRIT, lowerHand(false));
            if (t == 1) {
                SukunaFX.sound(level, position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.5F);
            }
        } else if (t == 12) {
            swing(InteractionHand.MAIN_HAND, true);
            Vec3 to = target.position().subtract(position());
            Vec3 look = Vec3.directionFromRotation(0, this.yBodyRot);
            if (to.length() <= 4.5 && to.normalize().dot(look) > 0.2) {
                SukunaTechniques.cleave(level, this, target, 5.0F, this.strength.damage());
            } else {
                SukunaFX.slashAt(level, position().add(look.scale(2)).add(0, 1.2, 0), look, 1.6);
            }
        } else if (t >= 18) {
            endAttack();
        }
    }

    /** Leap at the player; on landing a telegraphed Spiderweb. */
    private void tickWeb(ServerLevel level, LivingEntity target) {
        int t = this.stateTicks;
        if (t == 1) {
            this.landing = target.position();
            Vec3 d = new Vec3(this.landing.x - getX(), 0, this.landing.z - getZ());
            double len = Math.min(d.length(), 10.0);
            Vec3 h = len < 0.1 ? Vec3.ZERO : d.normalize().scale(len * 0.09);
            setDeltaMovement(h.x, 0.95, h.z);
            this.hurtMarked = true;
            SukunaFX.sound(level, position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.0F, 0.6F);
        }
        if (t > 1 && t % 2 == 0) {
            FX.ring(level, FX.dust(SukunaFX.CURSED_RED, 0.8F), this.landing.add(0, 0.15, 0), 6.0, 40);
        }
        if (t > 6 && onGround() || t >= 30) {
            swing(InteractionHand.MAIN_HAND, true);
            SukunaTechniques.spiderweb(level, this, position(), 6.0, (this.phase2 ? 11.0F : 10.0F) * this.strength.damage(), 6);
            if (this.rampage) {
                wreck(level, position().add(0, 1, 0), 3.4);
            }
            endAttack();
        }
    }

    /** Fuga: 1.5 s charge, then a slow flame arrow at the player's position. */
    private void tickFuga(ServerLevel level, LivingEntity target) {
        int t = this.stateTicks;
        if (t < 30) {
            face(target);
            SukunaFX.flameCharge(level, SukunaTechniques.handPos(this), t);
            if (t == 1) {
                SukunaFX.sound(level, position(), SoundEvents.FIRECHARGE_USE, 1.5F, 0.5F);
                com.jjkfruits.network.GesturePayload.send(this, com.jjkfruits.network.GesturePayload.Gesture.FLAME_BOW, 29);
                SukunaChantPayload.sendAround(level, position(), 48, "chant.jjkfruits.fuga", 0xFF6A20, 30);
            }
        } else if (t == 30) {
            swing(InteractionHand.MAIN_HAND, true);
            Vec3 hand = SukunaTechniques.handPos(this);
            SukunaTechniques.fireArrow(level, this, hand, target.getBoundingBox().getCenter().subtract(hand), 1.1, 12.0F * this.strength.damage(), 4.0,
                at -> {
                    if (this.rampage) {
                        wreck(level, at, 4.5); // no real explosion: containers stay
                    }
                }, SukunaTechniques.ARROW_MAX_TICKS);
        } else if (t >= 36) {
            endAttack();
        }
    }

    /** Flash step behind the player, short visible wind-up, slash. */
    private void tickDash(ServerLevel level, LivingEntity target) {
        int t = this.stateTicks;
        if (t == 1) {
            Vec3 from = position();
            Vec3 back = Vec3.directionFromRotation(0, target.getYRot()).scale(-2.5);
            Vec3 dest = target.position().add(back);
            if (level.getBlockState(BlockPos.containing(dest).below()).isAir()) {
                dest = target.position().add(back.yRot((float) (Math.PI / 2)));
            }
            if (level.getBlockState(BlockPos.containing(dest).below()).isAir()) {
                dest = target.position().add(back.scale(-1));
            }
            FX.line(level, FX.dust(0x0A0A0A, 1.5F), from.add(0, 1, 0), dest.add(0, 1, 0), 0.3);
            FX.burst(level, ParticleTypes.LARGE_SMOKE, from.add(0, 1, 0), 15, 0.3, 0.02);
            if (this.rampage) {
                SukunaTrial.keepLoaded(level, dest);
            }
            teleportTo(dest.x, dest.y, dest.z);
            SukunaFX.sound(level, dest, SoundEvents.ENDERMAN_TELEPORT, 1.2F, 0.5F);
        } else if (t < 9) {
            face(target);
            SukunaFX.cursedGlow(level, lowerHand(true), 3);
            SukunaFX.cursedGlow(level, lowerHand(false), 3);
        } else if (t == 9) {
            swing(InteractionHand.MAIN_HAND, true);
            if (distanceTo(target) < 4.0) {
                SukunaFX.slashComb(level, target.getBoundingBox().getCenter(), target.position().subtract(position()), 3, 1.0);
                target.hurtServer(level, CursedPowers.damage(level, CursedPowers.SLASH, this), 8.0F * this.strength.damage());
                SukunaCombat.knockFrom(target, position(), 0.5, 0.2);
            }
            SukunaFX.sound(level, position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.8F);
        } else if (t >= 14) {
            endAttack();
        }
    }

    /** The slash that cuts space: the aim locks half a second before it lands. */
    private void tickWorldSlash(ServerLevel level, LivingEntity target) {
        int t = this.stateTicks;
        if (t < 30) {
            if (t < 20) {
                face(target);
                this.aim = target.getBoundingBox().getCenter().subtract(getEyePosition()).normalize();
            }
            if (t == 1) {
                SukunaFX.sound(level, position(), SoundEvents.EVOKER_PREPARE_ATTACK, 1.5F, 0.5F);
                SukunaChantPayload.sendAround(level, position(), 48, "chant.jjkfruits.wcs.1", 0xE0303A, 28);
            }
            getNavigation().stop();
            Vec3 right = this.aim.cross(new Vec3(0, 1, 0)).normalize().scale(4.0);
            for (int side = -1; side <= 1; side++) {
                Vec3 from = getEyePosition().add(right.scale(side));
                FX.line(level, FX.dust(SukunaFX.SLASH_WHITE, 0.5F), from.add(this.aim.scale(2)), from.add(this.aim.scale(28)), 1.4);
            }
        } else if (t == 30) {
            swing(InteractionHand.MAIN_HAND, true);
            SukunaTechniques.worldSlash(level, this, getEyePosition(), this.aim, 30.0, 4.0, 14.0F * this.strength.damage());
            if (this.rampage) {
                for (int i = 4; i <= 28; i += 4) {
                    wreck(level, getEyePosition().add(this.aim.scale(i)), 2.2);
                }
            }
        } else if (t >= 44) {
            endAttack();
        }
    }

    /** Hand sign, then Domain Expansion: Malevolent Shrine at low health. */
    private void tickDomain(ServerLevel level, ServerPlayer owner) {
        int t = this.stateTicks;
        getNavigation().stop();
        Vec3 c = position().add(0, 1.2, 0);
        FX.implode(level, FX.dust(SukunaFX.CURSED_RED, 1.5F), c, 4.0, 10);
        if (t == 1) {
            SukunaFX.sound(level, c, SoundEvents.EVOKER_PREPARE_ATTACK, 1.5F, 0.4F);
            com.jjkfruits.domain.HandSign.show(this, com.jjkfruits.core.Sorcerer.SUKUNA, 30);
            if (!this.rampage) {
                owner.sendSystemMessage(Component.translatable("message.jjkfruits.boss_domain").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
            }
        }
        if (t == 30) {
            this.domainsLeft--;
            DomainManager.open(new MalevolentShrineDomain(level, this, 15, 300, 2.0F * this.strength.damage()));
        }
        if (t >= 34) {
            endAttack();
        }
    }
}
