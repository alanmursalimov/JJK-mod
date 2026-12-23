package com.jjkfruits.curse;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.start.StoryContent;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A hostile cursed spirit: an original creature born from one human fear. */
public abstract class CurseBase extends Monster {
    /** Actions are small synced numbers; every curse adds its own from 2 upwards. The client animates from them. */
    public static final byte IDLE = 0;
    public static final byte DODGE = 1;

    private static final int DODGE_TICKS = 8;
    private static final double SIGHT = 16.0;
    private static final EntityDataAccessor<Byte> DATA_ACTION = SynchedEntityData.defineId(CurseBase.class, EntityDataSerializers.BYTE);

    private int actionStart;
    private int dodgeCooldown;

    protected CurseBase(EntityType<? extends CurseBase> type, Level level) {
        super(type, level);
    }

    public abstract CurseGrade grade();

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(DATA_ACTION, IDLE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_ACTION.equals(accessor)) {
            this.actionStart = this.tickCount;
        }
    }

    public final byte action() {
        return this.entityData.get(DATA_ACTION);
    }

    public final void setAction(byte action) {
        this.entityData.set(DATA_ACTION, action);
    }

    /** Ticks since the current action began, on either side. */
    public final float actionTicks(float partialTick) {
        return this.tickCount - this.actionStart + partialTick;
    }

    /** Hunts sorcerers through walls; ordinary people only when it sees them close by. */
    protected void addTargetGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, CurseBase.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, (target, level) -> this.hunts(target)) {
            {
                this.targetConditions.ignoreLineOfSight();
            }
        });
    }

    private boolean hunts(LivingEntity target) {
        return target instanceof Player p
            && (CursedData.get(p).isSorcerer() || this.distanceToSqr(p) < SIGHT * SIGHT && this.getSensing().hasLineOfSight(p));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) {
            if (this.dodgeCooldown > 0) {
                this.dodgeCooldown--;
            }
            if (this.action() == DODGE && this.actionTicks(0) >= DODGE_TICKS) {
                this.setAction(IDLE);
            }
        }
    }

    // --- Dodge -------------------------------------------------------------------------------------------------------

    /** Chance to slip a plain hit once the cooldown is over. */
    protected float dodgeChance() {
        return 0.5F;
    }

    protected int dodgeCooldownTicks() {
        return 100;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // Only plain blows and projectiles can be slipped, never techniques, and never while it is busy attacking.
        if (this.dodgeCooldown <= 0 && this.action() == IDLE && this.isAlive() && this.onGround() && this.getTarget() != null
            && this.invulnerableTime <= 10 && source.getEntity() instanceof LivingEntity attacker
            && (source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypeTags.IS_PROJECTILE))
            && this.random.nextFloat() < this.dodgeChance() && this.sidestep(attacker)) {
            return false;
        }
        return super.hurtServer(level, source, damage);
    }

    private boolean sidestep(LivingEntity attacker) {
        Vec3 away = this.position().subtract(attacker.position()).horizontal();
        if (away.lengthSqr() < 1.0E-4) {
            return false;
        }
        Vec3 side = new Vec3(-away.z, 0, away.x).normalize();
        if (this.random.nextBoolean()) {
            side = side.reverse();
        }
        for (int i = 0; i < 2; i++, side = side.reverse()) {
            AABB landing = this.getBoundingBox().move(side.x * 1.8, 0.1, side.z * 1.8);
            if (this.level().noCollision(this, landing) && !this.level().noCollision(this, landing.move(0, -1.3, 0))) {
                this.setDeltaMovement(side.x * 0.6, 0.22, side.z * 0.6);
                this.needsSync = true;
                this.setAction(DODGE);
                this.dodgeCooldown = this.dodgeCooldownTicks();
                this.playSound(SoundEvents.PHANTOM_FLAP, 0.7F, 1.5F);
                return true;
            }
        }
        return false;
    }

    // --- Attack helpers ----------------------------------------------------------------------------------------------

    /** One hit with the attack damage attribute plus a bonus; pushes the target away. */
    public final boolean strike(LivingEntity target, float bonus, double push) {
        if (!(this.level() instanceof ServerLevel level) || !target.isAlive()) {
            return false;
        }
        boolean hit = target.hurtServer(level, this.damageSources().mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) + bonus);
        if (hit) {
            target.knockback(push, this.getX() - target.getX(), this.getZ() - target.getZ());
            this.setLastHurtMob(target);
        }
        return hit;
    }

    /** True when the target's view points towards this curse (1 = straight at it, 0 = side on). */
    public final boolean isWatchedBy(LivingEntity target, double minDot) {
        Vec3 to = this.position().subtract(target.position()).horizontal().normalize();
        return Vec3.directionFromRotation(0, target.getYHeadRot()).dot(to) > minDot;
    }

    // --- Drops -------------------------------------------------------------------------------------------------------

    /** Chance to have swallowed one of the king's relics. */
    protected float relicChance() {
        return this.grade().atLeast(CurseGrade.THREE) ? 0.40F : 0.12F;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        if (killedByPlayer && this.random.nextFloat() < this.relicChance()) {
            this.spawnAtLocation(level, StoryContent.KINGS_RELIC.get());
        }
    }
}
