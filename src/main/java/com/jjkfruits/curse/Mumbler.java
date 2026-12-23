package com.jjkfruits.curse;

import com.jjkfruits.curse.goal.ChaseGoal;
import com.jjkfruits.curse.goal.CurseMoveGoal;
import com.jjkfruits.curse.goal.HopControl;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.phys.Vec3;

/** The fear of being talked about: a sagging lump of mouths and ears that hops, spits and drops itself on people. */
public class Mumbler extends CurseBase {
    public static final byte SPIT = 2;
    public static final byte SLAM = 3;
    public static final int SPIT_WINDUP = 18;
    public static final int SLAM_WINDUP = 13;

    private static final int WHISPERS = 6;
    private int nextWhisper;

    public Mumbler(EntityType<? extends Mumbler> type, Level level) {
        super(type, level);
        this.moveControl = new HopControl(this, () -> this.playSound(SoundEvents.SLIME_JUMP_SMALL, 0.5F, 0.6F));
        this.xpReward = 6;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 24.0)
            .add(Attributes.ATTACK_DAMAGE, 4.0)
            .add(Attributes.MOVEMENT_SPEED, 0.25)
            .add(Attributes.FOLLOW_RANGE, 48.0)
            .add(Attributes.SAFE_FALL_DISTANCE, 8.0);
    }

    @Override
    public CurseGrade grade() {
        return CurseGrade.FOUR;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SlamGoal(this));
        this.goalSelector.addGoal(2, new SpitGoal(this));
        this.goalSelector.addGoal(3, new ChaseGoal(this, 1.0, 1.6));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.addTargetGoals();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        // Now and then its victim catches a sentence or two.
        if (this.getTarget() instanceof ServerPlayer p && this.tickCount >= this.nextWhisper && this.distanceToSqr(p) < 100) {
            this.nextWhisper = this.tickCount + 200 + this.random.nextInt(160);
            p.sendOverlayMessage(Component.translatable("message.jjkfruits.mumbler_whisper_" + this.random.nextInt(WHISPERS), p.getDisplayName())
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        }
    }

    @Override
    protected float dodgeChance() {
        return 0.35F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 60;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SLIME_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.7F;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F + this.random.nextFloat() * 0.25F;
    }

    /** All mouths fall open, then the biggest one spits. */
    private static final class SpitGoal extends CurseMoveGoal<Mumbler> {
        SpitGoal(Mumbler curse) {
            super(curse, SPIT, SPIT_WINDUP, 30, 60);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            double d = this.curse.distanceTo(target);
            return d > 4.0 && d < 14.0;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.WITCH_DRINK, 1.0F, 0.5F);
        }

        @Override
        protected void strike(LivingEntity target) {
            if (!(this.curse.level() instanceof ServerLevel level)) {
                return;
            }
            CurseSpit spit = new CurseSpit(CurseContent.CURSE_SPIT.get(), level);
            Vec3 forward = Vec3.directionFromRotation(0, this.curse.getYRot());
            Vec3 mouth = this.curse.position().add(forward.x * 0.7, 0.6, forward.z * 0.7);
            spit.setOwner(this.curse);
            spit.setPos(mouth);
            Vec3 d = target.getEyePosition().subtract(0, 0.4, 0).subtract(mouth);
            // Aim a little high: the clot falls on the way.
            spit.shoot(d.x, d.y + d.horizontalDistance() * 0.14, d.z, 0.95F, 3.0F);
            level.addFreshEntity(spit);
            this.curse.playSound(SoundEvents.LLAMA_SPIT, 1.0F, 0.55F);
        }
    }

    /** Squeezes itself flat, jumps and lands on you. */
    private static final class SlamGoal extends CurseMoveGoal<Mumbler> {
        private boolean hit;
        private boolean landed;

        SlamGoal(Mumbler curse) {
            super(curse, SLAM, SLAM_WINDUP, 34, 25);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 3.6;
        }

        @Override
        protected void warn() {
            this.hit = false;
            this.landed = false;
            this.curse.playSound(SoundEvents.SLIME_SQUISH, 1.0F, 0.5F);
        }

        @Override
        protected void strike(LivingEntity target) {
            Vec3 d = target.position().subtract(this.curse.position()).horizontal();
            double power = Math.min(0.7, d.length() * 0.2);
            Vec3 dir = d.normalize();
            this.curse.setDeltaMovement(dir.x * power, 0.5, dir.z * power);
            this.curse.needsSync = true;
            this.curse.playSound(SoundEvents.SLIME_JUMP, 1.0F, 0.5F);
        }

        @Override
        protected void follow(LivingEntity target) {
            if (!this.hit && !this.landed && this.curse.getBoundingBox().inflate(0.2).intersects(target.getBoundingBox())) {
                this.hit = this.curse.strike(target, 0.0F, 0.5);
            }
            if (!this.landed && this.t > SLAM_WINDUP + 3 && this.curse.onGround()) {
                this.landed = true;
                this.curse.playSound(SoundEvents.SLIME_ATTACK, 1.0F, 0.6F);
                if (this.curse.level() instanceof ServerLevel level) {
                    FX.ring(level, FX.dust(0x5A2F4E, 1.0F), this.curse.position().add(0, 0.1, 0), 1.1, 14);
                }
            }
        }
    }
}
