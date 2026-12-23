package com.jjkfruits.curse;

import java.util.EnumSet;

import com.jjkfruits.curse.goal.ChaseGoal;
import com.jjkfruits.curse.goal.CurseMoveGoal;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The fear of dark stairs: a staircase that learned to crawl. Climbs walls, circles its prey and grabs from behind. */
public class Stairling extends CurseBase {
    public static final byte GRAB = 2;
    public static final int GRAB_WINDUP = 12;

    private static final EntityDataAccessor<Boolean> DATA_CLIMBING = SynchedEntityData.defineId(Stairling.class, EntityDataSerializers.BOOLEAN);
    private static final float AMBUSH_BONUS = 2.0F;

    /** Client only: 0 on the ground, 1 flat against a wall. */
    private float climb;
    private float climbO;

    public Stairling(EntityType<? extends Stairling> type, Level level) {
        super(type, level);
        this.xpReward = 7;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 20.0)
            .add(Attributes.ATTACK_DAMAGE, 3.0)
            .add(Attributes.MOVEMENT_SPEED, 0.32)
            .add(Attributes.FOLLOW_RANGE, 48.0)
            .add(Attributes.STEP_HEIGHT, 1.0)
            .add(Attributes.SAFE_FALL_DISTANCE, 16.0);
    }

    @Override
    public CurseGrade grade() {
        return CurseGrade.FOUR;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(DATA_CLIMBING, false);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new GrabGoal(this));
        this.goalSelector.addGoal(2, new CircleBehindGoal(this));
        this.goalSelector.addGoal(3, new ChaseGoal(this, 1.15, 1.2));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.addTargetGoals();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.climbO = this.climb;
            this.climb = Mth.approach(this.climb, this.onClimbable() ? 1.0F : 0.0F, 0.2F);
        } else {
            this.entityData.set(DATA_CLIMBING, this.horizontalCollision && this.action() == IDLE);
        }
    }

    @Override
    public boolean onClimbable() {
        return this.entityData.get(DATA_CLIMBING);
    }

    public float climbAmount(float partialTick) {
        return Mth.lerp(partialTick, this.climbO, this.climb);
    }

    @Override
    protected float dodgeChance() {
        return 0.55F;
    }

    @Override
    protected int dodgeCooldownTicks() {
        return 80;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.CREAKING_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SPIDER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.CREAKING_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 1.25F + this.random.nextFloat() * 0.3F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.LADDER_STEP, 0.25F, 1.5F + this.random.nextFloat() * 0.3F);
    }

    /** Rears up with every hand open, then throws itself at your legs. Worse when you did not see it. */
    private static final class GrabGoal extends CurseMoveGoal<Stairling> {
        private boolean hit;

        GrabGoal(Stairling curse) {
            super(curse, GRAB, GRAB_WINDUP, 26, 35);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 4.5 && Math.abs(target.getY() - this.curse.getY()) < 2.0;
        }

        @Override
        protected void warn() {
            this.hit = false;
            this.curse.playSound(SoundEvents.CREAKING_ACTIVATE, 1.0F, 1.6F);
        }

        @Override
        protected void strike(LivingEntity target) {
            Vec3 d = target.position().subtract(this.curse.position()).horizontal();
            double power = Math.min(1.1, 0.35 + d.length() * 0.2);
            Vec3 dir = d.normalize();
            this.curse.setDeltaMovement(dir.x * power, 0.28, dir.z * power);
            this.curse.needsSync = true;
            this.curse.playSound(SoundEvents.CREAKING_ATTACK, 1.0F, 1.4F);
            this.follow(target);
        }

        @Override
        protected void follow(LivingEntity target) {
            if (this.hit || this.t > GRAB_WINDUP + 8 || !this.curse.getBoundingBox().inflate(0.35).intersects(target.getBoundingBox())) {
                return;
            }
            boolean ambush = !this.curse.isWatchedBy(target, 0.0);
            this.hit = this.curse.strike(target, ambush ? AMBUSH_BONUS : 0.0F, 0.2);
            if (this.hit && ambush) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2), this.curse);
            }
        }
    }

    /** While you look at it, it runs around you instead of at you. It loses patience after a few seconds. */
    private static final class CircleBehindGoal extends Goal {
        private static final double RADIUS = 6.5;
        private static final int PATIENCE = 120;
        private final Stairling curse;
        private int left;
        private long readyAt;
        private float side;

        CircleBehindGoal(Stairling curse) {
            this.curse = curse;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.curse.getTarget();
            return target != null && target.isAlive() && this.curse.level().getGameTime() >= this.readyAt
                && this.curse.distanceToSqr(target) < 14 * 14 && this.curse.distanceToSqr(target) > 3 * 3
                && this.curse.isWatchedBy(target, 0.3) && this.curse.getSensing().hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.curse.getTarget();
            return this.left > 0 && target != null && target.isAlive() && this.curse.distanceToSqr(target) < 18 * 18
                && this.curse.isWatchedBy(target, -0.5);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.left = PATIENCE;
            this.side = this.curse.getRandom().nextBoolean() ? 1.0F : -1.0F;
        }

        @Override
        public void tick() {
            LivingEntity target = this.curse.getTarget();
            if (target == null) {
                return;
            }
            this.curse.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (this.left-- % 8 == 0) {
                Vec3 from = this.curse.position().subtract(target.position()).horizontal().normalize();
                Vec3 to = target.position().add(from.yRot(this.side * 0.9F).scale(RADIUS));
                if (!this.curse.getNavigation().moveTo(to.x, to.y, to.z, 1.35)) {
                    this.side = -this.side;
                }
            }
        }

        @Override
        public void stop() {
            this.curse.getNavigation().stop();
            this.readyAt = this.curse.level().getGameTime() + 100;
        }
    }
}
