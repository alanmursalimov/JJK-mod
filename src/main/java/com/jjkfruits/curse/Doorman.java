package com.jjkfruits.curse;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.curse.goal.ChaseGoal;
import com.jjkfruits.curse.goal.CurseMoveGoal;
import com.jjkfruits.util.FX;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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

/**
 * The fear of someone at the door at night: a warped front door on far too long arms. It knocks three times, sinks
 * away, and a door frame opens behind you.
 */
public class Doorman extends CurseBase {
    public static final byte KNOCK = 2;
    public static final byte EMERGE = 3;
    public static final byte LASH = 4;
    public static final byte SLAM = 5;
    /** Knocking, then sinking away. */
    public static final int KNOCK_WINDUP = 32;
    /** The empty frame stands behind you this long before it comes out. */
    public static final int FRAME_TICKS = 18;
    public static final int EMERGE_WINDUP = 12;
    public static final int LASH_WINDUP = 18;
    public static final int SLAM_WINDUP = 15;

    public Doorman(EntityType<? extends Doorman> type, Level level) {
        super(type, level);
        this.xpReward = 40;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 100.0)
            .add(Attributes.ATTACK_DAMAGE, 8.0)
            .add(Attributes.ARMOR, 5.0)
            .add(Attributes.MOVEMENT_SPEED, 0.23)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
            .add(Attributes.FOLLOW_RANGE, 48.0)
            .add(Attributes.STEP_HEIGHT, 1.0)
            .add(Attributes.SAFE_FALL_DISTANCE, 12.0);
    }

    @Override
    public CurseGrade grade() {
        return CurseGrade.TWO;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new CallerGoal(this));
        this.goalSelector.addGoal(2, new SlamGoal(this));
        this.goalSelector.addGoal(3, new LashGoal(this));
        this.goalSelector.addGoal(4, new ChaseGoal(this, 1.0, 2.4));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.addTargetGoals();
    }

    @Override
    protected float dodgeChance() {
        return 0.3F;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.action() == IDLE ? SoundEvents.WOODEN_DOOR_OPEN : null; // a slow creak
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR;
    }

    @Override
    protected float getSoundVolume() {
        return 0.8F;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F + this.random.nextFloat() * 0.15F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.ZOMBIE_VILLAGER_STEP, 0.4F, 0.5F);
    }

    /** Three knocks; then the frame behind you; then the door. Walk away from the frame. */
    private static final class CallerGoal extends CurseMoveGoal<Doorman> {
        private @Nullable Vec3 spot;
        private Vec3 across = Vec3.ZERO;
        private boolean arrived;

        CallerGoal(Doorman curse) {
            super(curse, KNOCK, KNOCK_WINDUP, KNOCK_WINDUP + FRAME_TICKS + EMERGE_WINDUP + 22, 220);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            double d = this.curse.distanceTo(target);
            return d > 5.0 && d < 20.0;
        }

        @Override
        protected void warn() {
            this.spot = null;
            this.arrived = false;
        }

        @Override
        public boolean canContinueToUse() {
            return super.canContinueToUse() && (this.t <= KNOCK_WINDUP || this.spot != null);
        }

        @Override
        public void tick() {
            super.tick();
            if (this.t == 2 || this.t == 11 || this.t == 20) {
                this.curse.playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 1.6F, 0.65F);
            }
        }

        /** It is gone from here: choose where the frame stands. */
        @Override
        protected void strike(LivingEntity target) {
            this.spot = Moves.spotBehind(this.curse, target);
            if (this.spot != null) {
                Vec3 face = target.position().subtract(this.spot).horizontal().normalize();
                this.across = new Vec3(-face.z, 0, face.x);
            }
        }

        @Override
        protected void follow(LivingEntity target) {
            if (this.spot == null || !(this.curse.level() instanceof ServerLevel level)) {
                return;
            }
            int f = this.t - KNOCK_WINDUP;
            if (f <= FRAME_TICKS && f % 3 == 1) {
                Vec3 left = this.spot.add(this.across.scale(0.75));
                Vec3 right = this.spot.subtract(this.across.scale(0.75));
                FX.line(level, FX.dust(0xD9B25A, 0.9F), left, left.add(0, 2.9, 0), 0.25);
                FX.line(level, FX.dust(0xD9B25A, 0.9F), right, right.add(0, 2.9, 0), 0.25);
                FX.line(level, FX.dust(0xD9B25A, 0.9F), left.add(0, 2.9, 0), right.add(0, 2.9, 0), 0.25);
                if (f == 1) {
                    level.playSound(null, this.spot.x, this.spot.y, this.spot.z, SoundEvents.WOODEN_DOOR_OPEN, this.curse.getSoundSource(), 1.4F, 0.5F);
                }
            }
            if (f == FRAME_TICKS) {
                if (!level.noCollision(this.curse, this.curse.getDimensions(this.curse.getPose()).makeBoundingBox(this.spot))) {
                    this.spot = null; // somebody walled the frame up
                    return;
                }
                this.curse.teleportTo(this.spot.x, this.spot.y, this.spot.z);
                this.curse.setDeltaMovement(Vec3.ZERO);
                this.curse.lookAt(target, 360.0F, 90.0F);
                this.curse.setYHeadRot(this.curse.getYRot());
                this.curse.setYBodyRot(this.curse.getYRot());
                this.arrived = true;
                this.curse.setAction(EMERGE);
                this.curse.playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 0.8F, 1.2F);
            }
            if (this.arrived && f == FRAME_TICKS + EMERGE_WINDUP) {
                this.curse.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.5F);
                Moves.cone(this.curse, 3.4, 0.35, 0.0F, 0.9);
                FX.burst(level, ParticleTypes.SMOKE, this.curse.position().add(0, 1.4, 0), 18, 0.6, 0.02);
            }
        }
    }

    /** One arm goes far back, then across the whole street. */
    private static final class LashGoal extends CurseMoveGoal<Doorman> {
        LashGoal(Doorman curse) {
            super(curse, LASH, LASH_WINDUP, 40, 50);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            double d = this.curse.distanceTo(target);
            return d > 2.8 && d < 6.5;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.CHEST_OPEN, 1.2F, 0.5F);
        }

        @Override
        protected void strike(LivingEntity target) {
            this.curse.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.7F);
            Moves.cone(this.curse, 6.8, 0.88, 0.0F, -0.5); // a negative push drags you closer
            if (this.curse.level() instanceof ServerLevel level) {
                Vec3 from = this.curse.position().add(0, 1.3, 0);
                FX.line(level, ParticleTypes.CRIT, from, from.add(Vec3.directionFromRotation(0, this.curse.getYRot()).scale(6.5)), 0.4);
            }
        }
    }

    /** The door swings open on the dark inside, then shuts on you. */
    private static final class SlamGoal extends CurseMoveGoal<Doorman> {
        SlamGoal(Doorman curse) {
            super(curse, SLAM, SLAM_WINDUP, 32, 40);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 3.0;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.WOODEN_DOOR_OPEN, 1.4F, 0.6F);
        }

        @Override
        protected void strike(LivingEntity target) {
            this.curse.playSound(SoundEvents.WOODEN_DOOR_CLOSE, 1.6F, 0.5F);
            Moves.cone(this.curse, 3.4, 0.3, 1.0F, 1.3);
            if (this.curse.level() instanceof ServerLevel level) {
                Vec3 front = this.curse.position().add(Vec3.directionFromRotation(0, this.curse.getYRot()).scale(1.6));
                FX.burst(level, ParticleTypes.CLOUD, front.add(0, 0.8, 0), 14, 0.5, 0.05);
            }
        }
    }
}
