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
import net.minecraft.util.Mth;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The fear of walking home alone: a stooping figure whose head is a dim lamp. When its light goes out it is already
 * behind you; the light that comes back burns. Run out of the glow or hit it while it is dark.
 */
public class Lampwick extends CurseBase {
    public static final byte SWIPE = 2;
    public static final byte DARK = 3;
    public static final byte FLARE = 4;
    public static final int SWIPE_WINDUP = 14;
    public static final int FLARE_WINDUP = 24;
    public static final int DARK_TICKS = 28;

    private static final double REACH = 3.6;
    private static final double GLARE = 5.5;
    private static final int LIGHT = 0xD9E8A0;

    public Lampwick(EntityType<? extends Lampwick> type, Level level) {
        super(type, level);
        this.xpReward = 15;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 60.0)
            .add(Attributes.ATTACK_DAMAGE, 6.0)
            .add(Attributes.ARMOR, 2.0)
            .add(Attributes.MOVEMENT_SPEED, 0.27)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
            .add(Attributes.FOLLOW_RANGE, 48.0)
            .add(Attributes.STEP_HEIGHT, 1.0)
            .add(Attributes.SAFE_FALL_DISTANCE, 10.0);
    }

    @Override
    public CurseGrade grade() {
        return CurseGrade.THREE;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SlipBehindGoal(this));
        this.goalSelector.addGoal(2, new SwipeGoal(this));
        this.goalSelector.addGoal(3, new ChaseGoal(this, 1.0, 2.4));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.addTargetGoals();
    }

    @Override
    protected float dodgeChance() {
        return 0.5F;
    }

    @Override
    protected int dodgeCooldownTicks() {
        return 70;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.action() == DARK ? null : SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.LANTERN_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ILLUSIONER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.45F + this.random.nextFloat() * 0.15F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.CHAIN_STEP, 0.4F, 0.6F);
    }

    /** A free spot a few steps behind the target's back, or null. */
    private @Nullable Vec3 spotBehind(LivingEntity target) {
        Vec3 back = Vec3.directionFromRotation(0, target.getYHeadRot()).reverse();
        for (double dist : new double[] {3.5, 2.8, 4.5}) {
            for (float turn : new float[] {0.0F, 0.45F, -0.45F, 0.9F, -0.9F}) {
                Vec3 at = target.position().add(back.yRot(turn).scale(dist));
                for (int dy : new int[] {0, 1, -1, -2}) {
                    Vec3 spot = new Vec3(at.x, Mth.floor(target.getY() + 0.01) + dy, at.z);
                    AABB box = this.getDimensions(this.getPose()).makeBoundingBox(spot);
                    if (this.level().noCollision(this, box) && !this.level().containsAnyLiquid(box)
                        && !this.level().noCollision(this, box.move(0, -0.6, 0).setMaxY(spot.y))) {
                        return spot;
                    }
                }
            }
        }
        return null;
    }

    /** Long-armed rake with the three keys it grew for fingers. */
    private static final class SwipeGoal extends CurseMoveGoal<Lampwick> {
        SwipeGoal(Lampwick curse) {
            super(curse, SWIPE, SWIPE_WINDUP, 28, 30);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 3.2 && Math.abs(target.getY() - this.curse.getY()) < 2.5;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.CHAIN_HIT, 1.0F, 0.5F);
        }

        @Override
        protected void strike(LivingEntity target) {
            this.curse.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.6F);
            Vec3 forward = Vec3.directionFromRotation(0, this.curse.getYRot());
            for (LivingEntity e : this.curse.level().getEntitiesOfClass(LivingEntity.class, this.curse.getBoundingBox().inflate(REACH, 0.5, REACH),
                    e -> e == target || e instanceof Player p && !p.isCreative() && !p.isSpectator())) {
                Vec3 to = e.position().subtract(this.curse.position()).horizontal();
                if (to.length() < REACH && to.normalize().dot(forward) > 0.35 && this.curse.hasLineOfSight(e)) {
                    this.curse.strike(e, 0.0F, 0.6);
                }
            }
        }
    }

    /** Lamp out, a few silent steps, lamp on: right behind you. */
    private static final class SlipBehindGoal extends CurseMoveGoal<Lampwick> {
        private boolean arrived;
        private boolean broken;

        SlipBehindGoal(Lampwick curse) {
            super(curse, DARK, DARK_TICKS, DARK_TICKS + FLARE_WINDUP + 16, 200);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            double d = this.curse.distanceTo(target);
            return d > 3.5 && d < 14.0 && this.curse.hurtTime == 0;
        }

        @Override
        protected void warn() {
            this.arrived = false;
            this.broken = false;
            this.curse.playSound(SoundEvents.CANDLE_EXTINGUISH, 1.6F, 0.5F);
            this.curse.playSound(SoundEvents.BEACON_DEACTIVATE, 0.5F, 1.6F);
        }

        @Override
        public boolean canContinueToUse() {
            return super.canContinueToUse() && !this.broken;
        }

        @Override
        public void tick() {
            // A hit in the dark startles it: the trick fails.
            if (this.t > 0 && this.t < DARK_TICKS && this.curse.hurtTime > 0) {
                this.broken = true;
                this.curse.playSound(SoundEvents.LANTERN_BREAK, 1.0F, 0.7F);
                return;
            }
            super.tick();
        }

        /** End of the dark: change places. */
        @Override
        protected void strike(LivingEntity target) {
            Vec3 spot = this.curse.spotBehind(target);
            if (spot == null || !(this.curse.level() instanceof ServerLevel level)) {
                this.broken = true;
                return;
            }
            FX.burst(level, ParticleTypes.SMOKE, this.curse.position().add(0, 1.5, 0), 24, 0.5, 0.01);
            this.curse.teleportTo(spot.x, spot.y, spot.z);
            this.curse.setDeltaMovement(Vec3.ZERO);
            this.curse.lookAt(target, 360.0F, 90.0F);
            this.curse.setYHeadRot(this.curse.getYRot());
            this.curse.setYBodyRot(this.curse.getYRot());
            this.arrived = true;
            this.curse.setAction(FLARE);
            this.curse.playSound(SoundEvents.CHAIN_STEP, 1.2F, 0.5F);
            this.curse.playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.9F, 0.6F);
        }

        @Override
        protected void follow(LivingEntity target) {
            int f = this.t - DARK_TICKS;
            if (!this.arrived || !(this.curse.level() instanceof ServerLevel level)) {
                return;
            }
            if (f < FLARE_WINDUP) {
                this.curse.getLookControl().setLookAt(target, 20.0F, 30.0F);
                if (f % 4 == 0) {
                    // The rim of the light: where you must not stand.
                    FX.ring(level, FX.dust(LIGHT, 0.8F), this.curse.position().add(0, 0.15, 0), GLARE, 26);
                }
            } else if (f == FLARE_WINDUP) {
                this.flare(level);
            }
        }

        private void flare(ServerLevel level) {
            Vec3 lamp = this.curse.getEyePosition();
            this.curse.playSound(SoundEvents.FIRECHARGE_USE, 1.2F, 0.5F);
            this.curse.playSound(SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.7F);
            FX.explode(level, ParticleTypes.END_ROD, lamp, 40, 0.35);
            for (Player p : level.getEntitiesOfClass(Player.class, this.curse.getBoundingBox().inflate(GLARE),
                    p -> !p.isCreative() && !p.isSpectator() && this.curse.distanceTo(p) <= GLARE && this.curse.hasLineOfSight(p))) {
                this.curse.strike(p, -1.0F, 0.8);
                if (this.curse.isWatchedBy(p, 0.3)) {
                    p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0), this.curse);
                }
            }
        }
    }
}
