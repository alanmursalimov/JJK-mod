package com.jjkfruits.curse;

import com.jjkfruits.curse.goal.ChaseGoal;
import com.jjkfruits.curse.goal.CurseMoveGoal;
import com.jjkfruits.curse.goal.RushGoal;
import com.jjkfruits.util.FX;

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

/** The fear of the dentist's chair and of teeth falling out: a wet sack of jaws that bites and rolls. */
public class Toothsack extends CurseBase {
    public static final byte BITE = 2;
    public static final byte ROLL = 3;
    public static final int BITE_WINDUP = 12;
    public static final int ROLL_WINDUP = 20;
    public static final int ROLL_TICKS = 18;

    public Toothsack(EntityType<? extends Toothsack> type, Level level) {
        super(type, level);
        this.xpReward = 6;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 20.0)
            .add(Attributes.ATTACK_DAMAGE, 4.0)
            .add(Attributes.MOVEMENT_SPEED, 0.26)
            .add(Attributes.FOLLOW_RANGE, 48.0)
            .add(Attributes.STEP_HEIGHT, 1.0)
            .add(Attributes.SAFE_FALL_DISTANCE, 8.0);
    }

    @Override
    public CurseGrade grade() {
        return CurseGrade.FOUR;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new BiteGoal(this));
        this.goalSelector.addGoal(2, new RollGoal(this));
        this.goalSelector.addGoal(3, new ChaseGoal(this, 1.0, 1.4));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.addTargetGoals();
    }

    @Override
    protected float dodgeChance() {
        return 0.3F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SKELETON_STEP; // teeth chattering
    }

    @Override
    public int getAmbientSoundInterval() {
        return 40;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SLIME_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BONE_BLOCK_BREAK;
    }

    @Override
    public float getVoicePitch() {
        return 1.55F + this.random.nextFloat() * 0.3F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.HONEY_BLOCK_STEP, 0.3F, 1.4F);
    }

    /** The jaws open as wide as the whole sack, then snap. */
    private static final class BiteGoal extends CurseMoveGoal<Toothsack> {
        BiteGoal(Toothsack curse) {
            super(curse, BITE, BITE_WINDUP, 26, 25);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 2.4;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.BONE_BLOCK_HIT, 1.0F, 1.6F);
        }

        @Override
        protected void strike(LivingEntity target) {
            Vec3 forward = Vec3.directionFromRotation(0, this.curse.getYRot());
            this.curse.setDeltaMovement(forward.x * 0.35, 0.2, forward.z * 0.35);
            this.curse.needsSync = true;
            this.curse.playSound(SoundEvents.EVOKER_FANGS_ATTACK, 0.8F, 1.6F);
            Moves.cone(this.curse, 2.2, 0.45, 0.0F, 0.3);
        }
    }

    /** Grinds its teeth like a drill, curls up and rolls at you. */
    private static final class RollGoal extends RushGoal<Toothsack> {
        RollGoal(Toothsack curse) {
            super(curse, ROLL, ROLL_WINDUP, ROLL_TICKS, 14, 90, 3.0, 10.0, 0.42);
        }

        @Override
        protected void warn() {
            super.warn();
            this.curse.playSound(SoundEvents.GRINDSTONE_USE, 1.0F, 1.7F);
        }

        @Override
        protected void go() {
            this.curse.playSound(SoundEvents.SLIME_JUMP, 1.0F, 0.8F);
        }

        @Override
        protected void follow(LivingEntity target) {
            super.follow(target);
            if (this.t % 3 == 0 && this.t <= ROLL_WINDUP + ROLL_TICKS) {
                this.curse.playSound(SoundEvents.BONE_BLOCK_STEP, 0.6F, 1.8F);
                if (this.curse.level() instanceof ServerLevel level) {
                    FX.burst(level, FX.dust(0xB8606A, 0.8F), this.curse.position().add(0, 0.15, 0), 4, 0.2, 0.0);
                }
            }
        }
    }
}
