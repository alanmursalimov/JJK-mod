package com.jjkfruits.curse;

import com.jjkfruits.curse.goal.ChaseGoal;
import com.jjkfruits.curse.goal.CurseMoveGoal;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.phys.Vec3;

/** The fear of sickness and rot: a small, slow, feverish thing under a fungus cap. Its spores linger; dead, it bursts. */
public class Moldling extends CurseBase {
    public static final byte PUFF = 2;
    public static final byte BUTT = 3;
    public static final int PUFF_WINDUP = 22;
    public static final int BUTT_WINDUP = 11;

    public Moldling(EntityType<? extends Moldling> type, Level level) {
        super(type, level);
        this.xpReward = 5;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 16.0)
            .add(Attributes.ATTACK_DAMAGE, 4.0)
            .add(Attributes.MOVEMENT_SPEED, 0.18)
            .add(Attributes.FOLLOW_RANGE, 48.0)
            .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    public CurseGrade grade() {
        return CurseGrade.FOUR;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PuffGoal(this));
        this.goalSelector.addGoal(2, new ButtGoal(this));
        this.goalSelector.addGoal(3, new ChaseGoal(this, 1.0, 1.3));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.addTargetGoals();
    }

    @Override
    public void die(DamageSource source) {
        boolean first = !this.dead;
        super.die(source);
        // What was inside it gets out. The cloud waits a moment before it bites: time to step back.
        if (first && this.dead && this.level() instanceof ServerLevel level) {
            SporeCloud.release(level, this, this.position(), 2.6);
            this.playSound(SoundEvents.PUFFER_FISH_BLOW_OUT, 1.2F, 0.5F);
        }
    }

    @Override
    protected float dodgeChance() {
        return 0.2F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ZOMBIE_VILLAGER_AMBIENT; // a sick little cough
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.FUNGUS_BREAK;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ZOMBIE_VILLAGER_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6F;
    }

    @Override
    public float getVoicePitch() {
        return 1.7F + this.random.nextFloat() * 0.3F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.MUD_STEP, 0.3F, 1.3F);
    }

    /** The cap swells and swells, then lets go of a cloud. */
    private static final class PuffGoal extends CurseMoveGoal<Moldling> {
        PuffGoal(Moldling curse) {
            super(curse, PUFF, PUFF_WINDUP, 36, 90);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 4.5;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.PUFFER_FISH_BLOW_UP, 1.0F, 0.6F);
        }

        @Override
        protected void strike(LivingEntity target) {
            if (this.curse.level() instanceof ServerLevel level) {
                Vec3 forward = Vec3.directionFromRotation(0, this.curse.getYRot());
                SporeCloud.release(level, this.curse, this.curse.position().add(forward.scale(1.4)), 2.2);
                this.curse.playSound(SoundEvents.PUFFER_FISH_BLOW_OUT, 1.0F, 0.7F);
            }
        }
    }

    /** Leans back and knocks you with its cap. */
    private static final class ButtGoal extends CurseMoveGoal<Moldling> {
        ButtGoal(Moldling curse) {
            super(curse, BUTT, BUTT_WINDUP, 24, 25);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 1.9;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.FUNGUS_HIT, 1.0F, 0.6F);
        }

        @Override
        protected void strike(LivingEntity target) {
            this.curse.playSound(SoundEvents.FUNGUS_PLACE, 1.0F, 0.5F);
            Moves.cone(this.curse, 1.9, 0.4, 0.0F, 0.4);
        }
    }
}
