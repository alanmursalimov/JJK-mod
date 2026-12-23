package com.jjkfruits.curse;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.goal.ChaseGoal;
import com.jjkfruits.curse.goal.CurseMoveGoal;
import com.jjkfruits.util.FX;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The fear of deep water: a bloated drowned thing. Fast when it is wet, and it drags you to where it is. */
public class Drownling extends CurseBase {
    public static final byte PULL = 2;
    public static final byte SPLASH = 3;
    public static final int PULL_WINDUP = 26;
    public static final int SPLASH_WINDUP = 16;

    /** How far from the marked spot the undertow still catches you. */
    private static final double CATCH = 1.6;
    private static final AttributeModifier WET = new AttributeModifier(JJKFruits.id("drownling_wet"), 0.6, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

    public Drownling(EntityType<? extends Drownling> type, Level level) {
        super(type, level);
        this.xpReward = 15;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 52.0)
            .add(Attributes.ATTACK_DAMAGE, 6.0)
            .add(Attributes.ARMOR, 2.0)
            .add(Attributes.MOVEMENT_SPEED, 0.21)
            .add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
            .add(Attributes.FOLLOW_RANGE, 48.0)
            .add(Attributes.STEP_HEIGHT, 1.0)
            .add(Attributes.SAFE_FALL_DISTANCE, 8.0);
    }

    @Override
    public CurseGrade grade() {
        return CurseGrade.THREE;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SplashGoal(this));
        this.goalSelector.addGoal(2, new PullGoal(this));
        this.goalSelector.addGoal(3, new ChaseGoal(this, 1.0, 2.0));
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 0.7)); // it does not mind water
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.addTargetGoals();
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (this.tickCount % 10 == 0 && speed != null) {
            if (this.isInWaterOrRain()) {
                speed.addOrUpdateTransientModifier(WET);
            } else {
                speed.removeModifier(WET.id());
            }
        }
    }

    @Override
    protected float dodgeChance() {
        return 0.3F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.DROWNED_AMBIENT_WATER;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.DROWNED_HURT_WATER;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ELDER_GUARDIAN_DEATH_LAND;
    }

    @Override
    public float getVoicePitch() {
        return 0.45F + this.random.nextFloat() * 0.15F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.GUARDIAN_FLOP, 0.35F, 0.6F);
    }

    /** A ring of bubbles under your feet, then the undertow takes whoever still stands there. */
    private static final class PullGoal extends CurseMoveGoal<Drownling> {
        private Vec3 mark = Vec3.ZERO;

        PullGoal(Drownling curse) {
            super(curse, PULL, PULL_WINDUP, 44, 100);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            double d = this.curse.distanceTo(target);
            return d > 4.0 && d < 14.0;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 2.0F, 0.6F);
        }

        @Override
        public void tick() {
            LivingEntity target = this.curse.getTarget();
            // The spot stops following a moment before the pull: that is the time to get out of the ring.
            if (target != null && this.t < PULL_WINDUP - 9) {
                this.mark = target.position();
            }
            if (this.t < PULL_WINDUP && this.t % 3 == 0 && this.curse.level() instanceof ServerLevel level) {
                FX.ring(level, FX.dust(0x3E8FA0, 1.0F), this.mark.add(0, 0.15, 0), CATCH, 18);
                FX.burst(level, ParticleTypes.SPLASH, this.mark.add(0, 0.2, 0), 12, 0.7, 0.0);
            }
            super.tick();
        }

        @Override
        protected void strike(LivingEntity target) {
            if (!(this.curse.level() instanceof ServerLevel level)) {
                return;
            }
            this.curse.playSound(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.6F, 0.5F);
            FX.burst(level, ParticleTypes.SPLASH, this.mark.add(0, 0.4, 0), 40, 0.8, 0.1);
            for (LivingEntity e : Moves.prey(this.curse, this.mark, CATCH)) {
                if (!this.curse.hasLineOfSight(e)) {
                    continue;
                }
                Vec3 to = this.curse.position().subtract(e.position());
                double power = Math.min(1.5, to.horizontalDistance() * 0.17);
                Vec3 dir = to.horizontal().normalize();
                FX.line(level, ParticleTypes.BUBBLE_POP, e.position().add(0, 1, 0), this.curse.position().add(0, 1, 0), 0.3);
                e.setDeltaMovement(dir.x * power, 0.36, dir.z * power);
                e.hurtMarked = true; // players only move when the velocity is sent to them
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1), this.curse);
            }
        }
    }

    /** Heaves its belly up and drops it. */
    private static final class SplashGoal extends CurseMoveGoal<Drownling> {
        private static final double RADIUS = 3.2;
        private boolean landed;

        SplashGoal(Drownling curse) {
            super(curse, SPLASH, SPLASH_WINDUP, 40, 40);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 3.4;
        }

        @Override
        protected void warn() {
            this.landed = false;
            this.curse.playSound(SoundEvents.DROWNED_SHOOT, 1.2F, 0.4F);
        }

        @Override
        protected void strike(LivingEntity target) {
            Vec3 d = target.position().subtract(this.curse.position()).horizontal();
            Vec3 dir = d.normalize().scale(Math.min(0.45, d.length() * 0.15));
            this.curse.setDeltaMovement(dir.x, 0.5, dir.z);
            this.curse.needsSync = true;
        }

        @Override
        protected void follow(LivingEntity target) {
            if (!this.landed && this.t > SPLASH_WINDUP + 3 && (this.curse.onGround() || this.curse.isInWater())) {
                this.landed = true;
                this.curse.playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.4F, 0.6F);
                Moves.around(this.curse, RADIUS, 0.0F, 0.9);
                if (this.curse.level() instanceof ServerLevel level) {
                    FX.ring(level, ParticleTypes.SPLASH, this.curse.position().add(0, 0.2, 0), RADIUS, 48);
                    FX.ring(level, FX.dust(0x3E8FA0, 1.2F), this.curse.position().add(0, 0.2, 0), RADIUS * 0.7, 24);
                }
            }
        }
    }
}
