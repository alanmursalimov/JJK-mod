package com.jjkfruits.curse;

import com.jjkfruits.JJKFruits;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** The fear of being crushed in a crowd: a rush hour that never got off the train. The more it is hurt, the slower and angrier. */
public class Crowdcrush extends CurseBase {
    public static final byte CHARGE = 2;
    public static final byte FLAIL = 3;
    public static final int CHARGE_WINDUP = 26;
    public static final int CHARGE_TICKS = 26;
    public static final int FLAIL_WINDUP = 18;

    private static final float ANGER_BONUS = 2.0F;

    public Crowdcrush(EntityType<? extends Crowdcrush> type, Level level) {
        super(type, level);
        this.xpReward = 40;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 116.0)
            .add(Attributes.ATTACK_DAMAGE, 8.0)
            .add(Attributes.ARMOR, 4.0)
            .add(Attributes.MOVEMENT_SPEED, 0.3)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
            .add(Attributes.FOLLOW_RANGE, 48.0)
            .add(Attributes.STEP_HEIGHT, 1.0)
            .add(Attributes.SAFE_FALL_DISTANCE, 8.0);
    }

    @Override
    public CurseGrade grade() {
        return CurseGrade.TWO;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new FlailGoal(this));
        this.goalSelector.addGoal(2, new StampedeGoal(this));
        this.goalSelector.addGoal(3, new ChaseGoal(this, 1.0, 2.2));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.addTargetGoals();
    }

    /** 0 unhurt, 1 nearly dead. */
    private float anger() {
        return 1.0F - this.getHealth() / this.getMaxHealth();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (this.tickCount % 10 == 0 && speed != null) {
            speed.addOrUpdateTransientModifier(new AttributeModifier(JJKFruits.id("crowdcrush_hurt"), -0.45 * this.anger(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    @Override
    protected float dodgeChance() {
        return 0.2F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_NO; // "excuse me"
    }

    @Override
    public int getAmbientSoundInterval() {
        return this.getHealth() < this.getMaxHealth() / 2 ? 25 : 60;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.45F + this.random.nextFloat() * 0.6F; // many voices
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.HOGLIN_STEP, 0.5F, 0.9F + this.random.nextFloat() * 0.5F);
    }

    /** Somebody shouts, everybody leans back, and then the whole crowd comes at once. */
    private static final class StampedeGoal extends RushGoal<Crowdcrush> {
        StampedeGoal(Crowdcrush curse) {
            super(curse, CHARGE, CHARGE_WINDUP, CHARGE_TICKS, 24, 130, 4.0, 15.0, 0.56);
        }

        @Override
        protected int cooldown() {
            return (int) (super.cooldown() * (1.0F - 0.5F * this.curse.anger()));
        }

        @Override
        protected void warn() {
            super.warn();
            this.curse.playSound(SoundEvents.RAVAGER_ROAR, 1.2F, 1.5F);
        }

        @Override
        protected void follow(LivingEntity target) {
            super.follow(target);
            if (this.t <= CHARGE_WINDUP + CHARGE_TICKS && this.t % 4 == 0 && this.curse.level() instanceof ServerLevel level) {
                this.curse.playSound(SoundEvents.RAVAGER_STEP, 1.0F, 1.1F);
                FX.burst(level, ParticleTypes.CLOUD, this.curse.position().add(0, 0.1, 0), 5, 0.6, 0.02);
            }
        }

        @Override
        protected void hit(LivingEntity e) {
            this.curse.strike(e, ANGER_BONUS * this.curse.anger(), 1.4);
        }

        @Override
        protected void crash() {
            this.curse.playSound(SoundEvents.GOAT_RAM_IMPACT, 1.4F, 0.6F);
        }
    }

    /** Every arm goes up, then they all come down around it. */
    private static final class FlailGoal extends CurseMoveGoal<Crowdcrush> {
        private static final double REACH = 3.6;

        FlailGoal(Crowdcrush curse) {
            super(curse, FLAIL, FLAIL_WINDUP, 38, 40);
        }

        @Override
        protected int cooldown() {
            return (int) (super.cooldown() * (1.0F - 0.6F * this.curse.anger()));
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 3.2;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.VILLAGER_HURT, 1.4F, 0.5F);
        }

        @Override
        protected void strike(LivingEntity target) {
            this.curse.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.5F);
            Moves.around(this.curse, REACH, ANGER_BONUS * this.curse.anger(), 1.0);
            if (this.curse.level() instanceof ServerLevel level) {
                FX.ring(level, ParticleTypes.CLOUD, this.curse.position().add(0, 0.2, 0), REACH - 0.4, 28);
            }
        }
    }
}
