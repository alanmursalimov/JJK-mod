package com.jjkfruits.curse;

import com.jjkfruits.curse.goal.ChaseGoal;
import com.jjkfruits.curse.goal.CurseMoveGoal;
import com.jjkfruits.curse.goal.RushGoal;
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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** The fear of being late: a crooked thing of clock parts. The faster it ticks, the sooner it comes. */
public class Clockwretch extends CurseBase {
    public static final byte RUSH = 2;
    public static final byte SWEEP = 3;
    public static final int RUSH_WINDUP = 32;
    public static final int RUSH_TICKS = 16;
    public static final int SWEEP_WINDUP = 15;

    /** Ticks of the wind-up with a tick sound: closer and closer together. */
    private static final int[] BEATS = {1, 9, 15, 20, 24, 27, 29, 31};

    public Clockwretch(EntityType<? extends Clockwretch> type, Level level) {
        super(type, level);
        this.xpReward = 15;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 46.0)
            .add(Attributes.ATTACK_DAMAGE, 6.0)
            .add(Attributes.ARMOR, 3.0)
            .add(Attributes.MOVEMENT_SPEED, 0.28)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.3)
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
        this.goalSelector.addGoal(1, new SweepGoal(this));
        this.goalSelector.addGoal(2, new LateGoal(this));
        this.goalSelector.addGoal(3, new ChaseGoal(this, 1.0, 2.0));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.addTargetGoals();
    }

    /** Whoever it hits loses a moment. */
    private void stall(LivingEntity e, float bonus, double push) {
        if (this.strike(e, bonus, push)) {
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1), this);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return this.action() == IDLE ? SoundEvents.NOTE_BLOCK_HAT.value() : null; // tick ... tick
    }

    @Override
    public int getAmbientSoundInterval() {
        return 20;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ANVIL_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BELL_RESONATE;
    }

    @Override
    protected float getSoundVolume() {
        return 0.7F;
    }

    @Override
    public float getVoicePitch() {
        return 1.6F + this.random.nextFloat() * 0.15F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.TRIPWIRE_CLICK_ON, 0.4F, 0.8F + this.random.nextFloat() * 0.3F);
    }

    /** Ticking faster, an alarm, and it is there. */
    private static final class LateGoal extends RushGoal<Clockwretch> {
        private int beat;

        LateGoal(Clockwretch curse) {
            super(curse, RUSH, RUSH_WINDUP, RUSH_TICKS, 16, 110, 3.5, 13.0, 0.62);
        }

        @Override
        protected void warn() {
            super.warn();
            this.beat = 0;
        }

        @Override
        public void tick() {
            super.tick();
            if (this.beat < BEATS.length && this.t >= BEATS[this.beat]) {
                this.curse.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 1.6F, 0.7F + this.beat * 0.17F);
                this.beat++;
            }
            if (this.t == RUSH_WINDUP - 6) {
                this.curse.playSound(SoundEvents.BELL_BLOCK, 1.2F, 1.9F);
            }
        }

        @Override
        protected void follow(LivingEntity target) {
            super.follow(target);
            if (this.t <= RUSH_WINDUP + RUSH_TICKS && this.curse.level() instanceof ServerLevel level) {
                FX.burst(level, ParticleTypes.CRIT, this.curse.position().add(0, 1.1, 0), 6, 0.3, 0.05);
            }
        }

        @Override
        protected void hit(LivingEntity e) {
            this.curse.stall(e, 0.0F, 0.9);
        }

        @Override
        protected void crash() {
            this.curse.playSound(SoundEvents.ANVIL_LAND, 0.6F, 1.8F);
        }
    }

    /** Winds itself the wrong way round, then both hands go once around the dial. */
    private static final class SweepGoal extends CurseMoveGoal<Clockwretch> {
        private static final double REACH = 3.2;

        SweepGoal(Clockwretch curse) {
            super(curse, SWEEP, SWEEP_WINDUP, 32, 30);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 2.8;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.GRINDSTONE_USE, 0.8F, 1.9F);
        }

        @Override
        protected void strike(LivingEntity target) {
            this.curse.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.8F);
            for (LivingEntity e : Moves.prey(this.curse, this.curse.position(), REACH)) {
                if (this.curse.hasLineOfSight(e)) {
                    this.curse.stall(e, 0.0F, 0.7);
                }
            }
            if (this.curse.level() instanceof ServerLevel level) {
                FX.ring(level, FX.dust(0xC9A95A, 0.8F), this.curse.position().add(0, 1.1, 0), REACH - 0.6, 30);
            }
        }
    }
}
