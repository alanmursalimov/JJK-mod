package com.jjkfruits.chars.higuruma;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;

/**
 * The Judgeman of Deadly Sentencing: a tall hooded shikigami in a black judge's robe with a pale stitched-mouth face,
 * holding the scales of justice in one hand and a big wooden gavel in the other. It floats behind the judge's bench,
 * turns its head to the accused, and its scales swing while it weighs the case; on the verdict it raises the gavel and
 * slams it down on the bench, the scales tip, and (guilty) it points the gavel at the accused. It cannot be hurt,
 * pushed or targeted, is never saved, and vanishes with its court.
 */
public class Judgeman extends Mob {
    public static final int IDLE = 0;
    /** Charge read: the scales swing while the case is weighed. */
    public static final int WEIGHING = 1;
    public static final int GUILTY = 2;
    public static final int NOT_GUILTY = 3;
    /** Client: ticks of the verdict gavel strike (raise, slam at {@link #STRIKE_IMPACT}, hold, lower). */
    public static final int STRIKE_TICKS = 26;
    public static final int STRIKE_IMPACT = 8;

    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(Judgeman.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACCUSED = SynchedEntityData.defineId(Judgeman.class, EntityDataSerializers.INT);

    /** Server only: the court this Judgeman belongs to (null after a reload: it removes itself). */
    @Nullable
    DeadlySentencing court;
    /** Server only: where it floats; nothing can move it away from here. */
    @Nullable
    Vec3 anchor;

    // ---- client animation (smoothed per tick) ----
    public float scaleTilt;
    public float scaleTiltO;
    public float headYaw;
    public float headYawO;
    public float headPitch;
    public float headPitchO;
    public float point;
    public float pointO;
    /** Ticks since the verdict strike started, or -1 when not striking. */
    public int strikeTicks = -1;
    private int lastPhase = IDLE;

    public Judgeman(EntityType<? extends Judgeman> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setInvulnerable(true);
        setPersistenceRequired();
        setNoAi(true);
        this.noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100.0).add(Attributes.MOVEMENT_SPEED, 0.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, IDLE);
        builder.define(DATA_ACCUSED, -1);
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    public void setPhase(int phase) {
        this.entityData.set(DATA_PHASE, phase);
    }

    public void setAccused(@Nullable Entity accused) {
        this.entityData.set(DATA_ACCUSED, accused == null ? -1 : accused.getId());
    }

    public @Nullable Entity getAccused() {
        int id = this.entityData.get(DATA_ACCUSED);
        return id < 0 ? null : level().getEntity(id);
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level() instanceof ServerLevel level) {
            if (this.court == null || this.court.isClosed()) {
                vanish();
                return;
            }
            if (this.anchor != null && position().distanceToSqr(this.anchor) > 0.01) {
                setPos(this.anchor);
            }
            if (this.tickCount % 5 == 0) {
                FX.point(level, FX.dust(0x1A0A0A, 1.6F), position().add((this.random.nextDouble() - 0.5) * 1.6, this.random.nextDouble() * 0.6,
                    (this.random.nextDouble() - 0.5) * 1.6));
            }
        } else {
            clientAnimTick();
        }
    }

    private void clientAnimTick() {
        this.scaleTiltO = this.scaleTilt;
        this.headYawO = this.headYaw;
        this.headPitchO = this.headPitch;
        this.pointO = this.point;
        int phase = getPhase();
        if (phase != this.lastPhase) {
            this.lastPhase = phase;
            this.strikeTicks = phase == GUILTY || phase == NOT_GUILTY ? 0 : -1;
        } else if (this.strikeTicks >= 0 && ++this.strikeTicks > STRIKE_TICKS) {
            this.strikeTicks = -1;
        }
        // until the gavel lands, the scales keep swinging; they tip on the impact
        boolean landed = this.strikeTicks < 0 || this.strikeTicks >= STRIKE_IMPACT;
        float t = this.tickCount;
        float want = switch (landed ? phase : WEIGHING) {
            case WEIGHING -> Mth.sin(t * 0.3F) * 0.4F;                 // swinging back and forth
            case GUILTY -> 0.5F + Mth.sin(t * 0.25F) * 0.03F;         // crashed down to one side
            case NOT_GUILTY -> Mth.sin(t * 0.2F) * 0.03F;            // level, at rest
            default -> Mth.sin(t * 0.05F) * 0.08F;                   // idle sway
        };
        this.scaleTilt += (want - this.scaleTilt) * (phase == GUILTY ? 0.35F : 0.25F);
        // head turns to the accused
        float wantYaw = 0.0F;
        float wantPitch = 10.0F;
        Entity accused = getAccused();
        if (accused != null) {
            double dx = accused.getX() - getX();
            double dz = accused.getZ() - getZ();
            double dy = accused.getEyeY() - getEyeY();
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            wantYaw = Mth.clamp(Mth.wrapDegrees(yaw - this.yBodyRot), -70.0F, 70.0F);
            wantPitch = Mth.clamp((float) (-Mth.atan2(dy, Math.hypot(dx, dz)) * Mth.RAD_TO_DEG), -30.0F, 40.0F);
        }
        this.headYaw += (wantYaw - this.headYaw) * 0.12F;
        this.headPitch += (wantPitch - this.headPitch) * 0.12F;
        // guilty: once the strike is over, the gavel is pointed at the accused
        boolean pointing = phase == GUILTY && (this.strikeTicks < 0 || this.strikeTicks >= 16);
        this.point += ((pointing ? 1.0F : 0.0F) - this.point) * 0.15F;
    }

    void vanish() {
        if (level() instanceof ServerLevel level && !isRemoved()) {
            Vec3 c = position().add(0, getBbHeight() * 0.5, 0);
            FX.burst(level, FX.dust(0x0A0A0A, 2.0F), c, 50, 0.8, 0.05);
            FX.burst(level, ParticleTypes.LARGE_SMOKE, c, 20, 0.7, 0.03);
        }
        discard();
    }

    // ---- untouchable -------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return true;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(Entity entity) {
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public void knockback(double power, double xd, double zd) {
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return false;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public void checkDespawn() {
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel level) {
        return false;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }
}
