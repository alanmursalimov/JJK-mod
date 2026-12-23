package com.jjkfruits.curse;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.curse.goal.ChaseGoal;
import com.jjkfruits.curse.goal.CurseMoveGoal;
import com.jjkfruits.curse.goal.RushGoal;
import com.jjkfruits.util.FX;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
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
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The fear of being forgotten: a tall veiled mourner that scratches names off stones. Quiet; the light and the noise go
 * out around it. Below half health the veil tears back and it gets faster.
 */
public class Graveveil extends CurseBase {
    public static final byte SCRAPE = 2;
    public static final byte HUSH = 3;
    public static final byte EPITAPH = 4;
    public static final byte UNVEIL = 5;
    public static final byte DRIFT = 6;
    public static final int SCRAPE_WINDUP = 20;
    public static final int HUSH_WINDUP = 32;
    public static final int EPITAPH_WINDUP = 34;
    /** Time between the second set of graves being marked and coming up. */
    public static final int SECOND_WAVE = 22;
    public static final int UNVEIL_WINDUP = 34;
    public static final int DRIFT_WINDUP = 22;
    public static final int DRIFT_TICKS = 14;

    private static final double HUSH_RADIUS = 7.5;
    private static final double GRAVE_RADIUS = 1.3;
    private static final AttributeModifier UNVEILED = new AttributeModifier(JJKFruits.id("graveveil_unveiled"), 0.3, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);

    private final ServerBossEvent bar;
    private boolean unveiled;

    public Graveveil(EntityType<? extends Graveveil> type, Level level) {
        super(type, level);
        this.xpReward = 120;
        this.bar = new ServerBossEvent(UUID.randomUUID(), this.getDisplayName(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_6);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 220.0)
            .add(Attributes.ATTACK_DAMAGE, 10.0)
            .add(Attributes.ARMOR, 6.0)
            .add(Attributes.MOVEMENT_SPEED, 0.22)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
            .add(Attributes.FOLLOW_RANGE, 48.0)
            .add(Attributes.STEP_HEIGHT, 1.5)
            .add(Attributes.SAFE_FALL_DISTANCE, 32.0);
    }

    @Override
    public CurseGrade grade() {
        return CurseGrade.ONE;
    }

    /** Second phase; health is synced, so the client can ask too. */
    public boolean isUnveiled() {
        return this.getHealth() <= this.getMaxHealth() / 2;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new UnveilGoal(this));
        this.goalSelector.addGoal(2, new HushGoal(this));
        this.goalSelector.addGoal(3, new ScrapeGoal(this));
        this.goalSelector.addGoal(4, new EpitaphGoal(this));
        this.goalSelector.addGoal(4, new DriftGoal(this));
        this.goalSelector.addGoal(5, new ChaseGoal(this, 1.0, 2.8));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.5));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.addTargetGoals();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.bar.setProgress(this.getHealth() / this.getMaxHealth());
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (this.unveiled && this.tickCount % 10 == 0 && speed != null) {
            speed.addOrUpdateTransientModifier(UNVEILED);
        }
        // The light gets thin around it.
        if (this.tickCount % 80 == 0 && this.getTarget() != null) {
            for (LivingEntity e : Moves.prey(this, this.position(), 6.0)) {
                e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0), this);
                FX.line(level, FX.dust(0x101018, 0.9F), e.getEyePosition(), this.getEyePosition(), 0.5);
            }
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (!this.isBound()) {
            this.bar.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bar.removePlayer(player);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // Nothing reaches it while the veil tears.
        if (this.action() == UNVEIL && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    protected float dodgeChance() {
        return 0.35F;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isUnveiled() ? SoundEvents.SOUL_ESCAPE.value() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SCULK_CATALYST_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WARDEN_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.55F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        // It makes none.
    }

    private int pause(int ticks) {
        return this.isUnveiled() ? ticks * 2 / 3 : ticks;
    }

    /** The long chisel hand draws a line through everything in front of it. */
    private static final class ScrapeGoal extends CurseMoveGoal<Graveveil> {
        ScrapeGoal(Graveveil curse) {
            super(curse, SCRAPE, SCRAPE_WINDUP, 42, 36);
        }

        @Override
        protected int cooldown() {
            return this.curse.pause(super.cooldown());
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 4.0;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.GRINDSTONE_USE, 1.4F, 0.5F);
        }

        @Override
        protected void strike(LivingEntity target) {
            this.curse.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.5F);
            Moves.cone(this.curse, 4.6, 0.2, 0.0F, 0.9);
            if (this.curse.level() instanceof ServerLevel level) {
                for (float a = -1.3F; a <= 1.3F; a += 0.1F) {
                    Vec3 at = this.curse.position().add(Vec3.directionFromRotation(0, this.curse.getYRot()).yRot(a).scale(3.8));
                    FX.point(level, FX.dust(0xC9D2E0, 0.9F), at.add(0, 1.1 + a * 0.4, 0));
                }
            }
        }
    }

    /** Both arms up; the ring closes; inside it there is nothing to hear or see. Run out. */
    private static final class HushGoal extends CurseMoveGoal<Graveveil> {
        HushGoal(Graveveil curse) {
            super(curse, HUSH, HUSH_WINDUP, 56, 220);
        }

        @Override
        protected int cooldown() {
            return this.curse.pause(super.cooldown());
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 6.0;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.SCULK_SHRIEKER_SHRIEK, 1.0F, 0.5F);
        }

        @Override
        public void tick() {
            super.tick();
            if (this.t < HUSH_WINDUP && this.t % 3 == 0 && this.curse.level() instanceof ServerLevel level) {
                Vec3 at = this.curse.position().add(0, 0.2, 0);
                FX.ring(level, FX.dust(0xC9D2E0, 1.1F), at, HUSH_RADIUS, 44);
                FX.ring(level, FX.dust(0x0A0A12, 1.6F), at, HUSH_RADIUS * (1.0 - (double) this.t / HUSH_WINDUP), 30);
            }
        }

        @Override
        protected void strike(LivingEntity target) {
            if (!(this.curse.level() instanceof ServerLevel level)) {
                return;
            }
            this.curse.playSound(SoundEvents.WARDEN_SONIC_BOOM, 0.8F, 0.6F);
            FX.sphere(level, FX.dust(0x08080E, 2.6F), this.curse.position().add(0, 1.5, 0), HUSH_RADIUS * 0.6, 160, true);
            for (LivingEntity e : Moves.prey(this.curse, this.curse.position(), HUSH_RADIUS)) {
                if (!this.curse.hasLineOfSight(e)) {
                    continue;
                }
                this.curse.strike(e, -3.0F, 0.4);
                e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0), this.curse);
                if (e instanceof ServerPlayer p) {
                    p.connection.send(new ClientboundStopSoundPacket(null, null));
                }
            }
        }
    }

    /** Names the places where you stand; then stones come up there. Keep moving. */
    private static final class EpitaphGoal extends CurseMoveGoal<Graveveil> {
        private final List<Vec3> marks = new ArrayList<>();

        EpitaphGoal(Graveveil curse) {
            super(curse, EPITAPH, EPITAPH_WINDUP, 70, 130);
        }

        @Override
        protected int cooldown() {
            return this.curse.pause(super.cooldown());
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            double d = this.curse.distanceTo(target);
            return d > 3.5 && d < 24.0;
        }

        @Override
        protected void warn() {
            this.mark();
            this.curse.playSound(SoundEvents.SCULK_CLICKING, 1.6F, 0.5F);
        }

        private void mark() {
            this.marks.clear();
            for (LivingEntity e : Moves.prey(this.curse, this.curse.position(), 24.0)) {
                if (this.marks.size() < 4) {
                    this.marks.add(e.position());
                }
            }
        }

        private void show() {
            if (this.curse.level() instanceof ServerLevel level) {
                for (Vec3 m : this.marks) {
                    FX.ring(level, FX.dust(0xC9D2E0, 0.9F), m.add(0, 0.12, 0), GRAVE_RADIUS, 16);
                    FX.burst(level, FX.dust(0x2A2620, 1.2F), m.add(0, 0.15, 0), 5, 0.4, 0.0);
                }
            }
        }

        private void erupt() {
            if (!(this.curse.level() instanceof ServerLevel level)) {
                return;
            }
            for (Vec3 m : this.marks) {
                level.playSound(null, m.x, m.y, m.z, SoundEvents.EVOKER_FANGS_ATTACK, this.curse.getSoundSource(), 1.2F, 0.5F);
                // A stone slab of dust, rounded at the top.
                for (double x = -0.5; x <= 0.5; x += 0.2) {
                    FX.line(level, FX.dust(0x8A8F96, 1.3F), m.add(x, 0, 0), m.add(x, 1.7 - x * x * 1.6, 0), 0.2);
                }
                for (LivingEntity e : Moves.prey(this.curse, m, GRAVE_RADIUS)) {
                    if (this.curse.strike(e, -2.0F, 0.0)) {
                        e.setDeltaMovement(e.getDeltaMovement().add(0, 0.45, 0));
                        e.hurtMarked = true;
                    }
                }
            }
            this.marks.clear();
        }

        @Override
        public void tick() {
            super.tick();
            if (this.t < EPITAPH_WINDUP && this.t % 4 == 0) {
                this.show();
            }
        }

        @Override
        protected void strike(LivingEntity target) {
            this.erupt();
        }

        @Override
        protected void follow(LivingEntity target) {
            if (!this.curse.isUnveiled()) {
                return;
            }
            int f = this.t - EPITAPH_WINDUP;
            if (f == 4) {
                this.mark();
            }
            if (f > 4 && f < 4 + SECOND_WAVE && f % 4 == 0) {
                this.show();
            }
            if (f == 4 + SECOND_WAVE) {
                this.erupt();
            }
        }
    }

    /** Second phase only: it glides through you. */
    private static final class DriftGoal extends RushGoal<Graveveil> {
        DriftGoal(Graveveil curse) {
            super(curse, DRIFT, DRIFT_WINDUP, DRIFT_TICKS, 14, 110, 5.0, 14.0, 0.75);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.isUnveiled() && super.inRange(target);
        }

        @Override
        protected void warn() {
            super.warn();
            this.curse.playSound(SoundEvents.SOUL_ESCAPE.value(), 2.0F, 0.5F);
        }

        @Override
        protected void follow(LivingEntity target) {
            super.follow(target);
            if (this.t <= DRIFT_WINDUP + DRIFT_TICKS && this.curse.level() instanceof ServerLevel level) {
                FX.burst(level, FX.dust(0x14121C, 2.0F), this.curse.position().add(0, 1.4, 0), 10, 0.45, 0.0);
            }
        }
    }

    /** Once, at half health: the veil tears back and the candles catch. */
    private static final class UnveilGoal extends CurseMoveGoal<Graveveil> {
        UnveilGoal(Graveveil curse) {
            super(curse, UNVEIL, UNVEIL_WINDUP, 52, 0);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return !this.curse.unveiled && this.curse.isUnveiled();
        }

        @Override
        public boolean canUse() {
            // Even without sight of anyone, and in the air.
            LivingEntity target = this.curse.getTarget();
            return target != null && this.curse.action() == IDLE && this.inRange(target);
        }

        @Override
        protected void warn() {
            this.curse.unveiled = true;
            this.curse.playSound(SoundEvents.WARDEN_ROAR, 1.6F, 1.4F);
        }

        @Override
        protected void strike(LivingEntity target) {
            if (!(this.curse.level() instanceof ServerLevel level)) {
                return;
            }
            this.curse.playSound(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 1.6F, 0.5F);
            FX.explode(level, ParticleTypes.SOUL_FIRE_FLAME, this.curse.position().add(0, 2.6, 0), 60, 0.35);
            // A shove, no damage: room to see what it has become.
            for (LivingEntity e : Moves.prey(this.curse, this.curse.position(), 6.0)) {
                e.knockback(1.4, this.curse.getX() - e.getX(), this.curse.getZ() - e.getZ());
                e.hurtMarked = true;
            }
        }
    }
}
