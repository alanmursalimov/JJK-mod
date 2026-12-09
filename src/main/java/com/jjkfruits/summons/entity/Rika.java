package com.jjkfruits.summons.entity;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.util.FX;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/**
 * Rika Orimoto, Queen of Curses. A huge pale curse that floats right behind her owner with her long arms around him,
 * and turns on anything that threatens him with frightening speed: claw swipes, grabbing a mob with both hands and
 * crushing it before slamming it into the ground or hurling it away, two-handed hammer blows for bosses and a
 * roar that blows everything back. She floats (no gravity, passes through blocks) and never strays far from him.
 * The full manifestation is even bigger, hits much harder, moves faster and smashes the ground around her.
 *
 * <p>A grabbed victim rides Rika as a passenger, so it is placed at her hands on both sides every tick
 * ({@link #getPassengerRidingPosition}); the hand position is a function of the attack state and its timer
 * ({@link #holdOffset}), shared with the model's arm IK so the hands really close around the victim.
 */
public class Rika extends SummonBase {
    public static final int IDLE = 0;
    /** Reach out with both hands, then hold and crush the victim. */
    public static final int GRAB = 1;
    /** Two-handed overhead hammer blow (bosses / too big to grab; full form: ground smash AoE). */
    public static final int SMASH = 2;
    public static final int ROAR = 3;
    /** Holding a victim: lift it overhead and slam it into the ground. */
    public static final int SLAM = 4;
    /** Holding a victim: wind up and hurl it far away. */
    public static final int THROW = 5;
    public static final int SWIPE_R = 6;
    public static final int SWIPE_L = 7;

    public static final int GRAB_REACH = 5;
    public static final int SLAM_HIT = 10;
    public static final int THROW_RELEASE = 7;
    public static final int SMASH_HIT = 13;
    public static final int ROAR_BLAST = 8;
    public static final int ROAR_END = 22;
    public static final int SWIPE_HIT = 3;
    public static final int SWIPE_END = 7;

    private static final float SCALE_PARTIAL = 2.0F;
    private static final float SCALE_FULL = 3.2F;

    private static final EntityDataAccessor<Boolean> DATA_FULL = SynchedEntityData.defineId(Rika.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(Rika.class, EntityDataSerializers.INT);

    /** Tick (tickCount) the current state started at; tracked on both sides for animations and the hold position. */
    private int stateStart;
    private int grabCd = 20;
    private int roarCd = 100;
    private int smashCd = 60;
    private int swipeCd;
    private boolean nextSwipeLeft;
    private @Nullable LivingEntity thrown;
    private int thrownTicks;
    private @Nullable LivingEntity throwAt;

    /** Client: smoothed jaw opening (0 closed .. 1 wide open). */
    public float jaw;
    public float jawO;

    public Rika(EntityType<? extends Rika> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseAttributes(200.0, 0.5, 16.0)
            .add(Attributes.FLYING_SPEED, 1.0)
            .add(Attributes.ARMOR, 8.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
            .add(Attributes.SCALE, SCALE_PARTIAL);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FULL, false);
        builder.define(DATA_STATE, IDLE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_STATE.equals(accessor)) {
            this.stateStart = this.tickCount;
        }
    }

    public boolean isFull() {
        return this.entityData.get(DATA_FULL);
    }

    /** Turns this Rika into the full manifestation (call before it is added to the level). */
    public void setFull() {
        this.entityData.set(DATA_FULL, true);
        setBase(Attributes.SCALE, SCALE_FULL);
        setBase(Attributes.MAX_HEALTH, 460.0);
        setBase(Attributes.ATTACK_DAMAGE, 32.0);
        setBase(Attributes.ARMOR, 14.0);
        setHealth(getMaxHealth());
        refreshDimensions();
    }

    private void setBase(Holder<Attribute> attr, double value) {
        var inst = getAttribute(attr);
        if (inst != null) {
            inst.setBaseValue(value);
        }
    }

    public int getState() {
        return this.entityData.get(DATA_STATE);
    }

    private void setState(int s) {
        this.entityData.set(DATA_STATE, s);
        this.stateStart = this.tickCount;
    }

    /** Ticks since the current state started (plus the partial tick on the client). */
    public float stateTime(float partialTick) {
        return Math.max(0, this.tickCount - this.stateStart) + partialTick;
    }

    private int stateTicks() {
        return this.tickCount - this.stateStart;
    }

    public @Nullable LivingEntity getHeld() {
        return getFirstPassenger() instanceof LivingEntity l ? l : null;
    }

    @Override
    public SummonKind kind() {
        return isFull() ? SummonKind.RIKA_FULL : SummonKind.RIKA;
    }

    @Override
    protected int maxLifeTicks() {
        return 12000;
    }

    @Override
    protected int fxColor() {
        return isFull() ? 0x1A0A24 : 0x2A1A3A;
    }

    @Override
    protected void registerGoals() {
        // Rika's whole behaviour runs in summonTick (movement, facing, attacks).
    }

    // ---- floating body -------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        this.noPhysics = true;
        super.tick();
        this.noPhysics = false;
        setNoGravity(true);
        if (level().isClientSide()) {
            this.jawO = this.jaw;
            this.jaw += (jawTarget() - this.jaw) * 0.35F;
        }
    }

    /** How wide the mouth should be open right now (client animation). */
    private float jawTarget() {
        float t = stateTime(0.0F);
        float breathe = 0.08F + 0.07F * Mth.sin(this.tickCount * 0.09F);
        return switch (getState()) {
            case ROAR -> t < ROAR_BLAST ? 0.3F + 0.7F * t / ROAR_BLAST : (t < ROAR_END - 3 ? 1.0F : 0.4F);
            case GRAB -> t < GRAB_REACH ? 0.55F : 0.3F + 0.15F * Mth.sin(t * 0.8F);
            case SLAM -> t < SLAM_HIT - 2 ? 0.25F : 0.95F;
            case THROW -> t < THROW_RELEASE ? 0.3F : 0.85F;
            case SMASH -> t < SMASH_HIT - 3 ? 0.5F : 1.0F;
            case SWIPE_R, SWIPE_L -> 0.45F;
            default -> getTarget() != null || this.hurtTime > 0 ? breathe + 0.2F : breathe;
        };
    }

    @Override
    public boolean isInWall() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public void push(Entity entity) {
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    // ---- holding a victim ------------------------------------------------------------------------------------

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty();
    }

    /**
     * Where the two hands are, relative to Rika's feet, at scale 1: {forward, up} in blocks. Same function on both
     * sides: the server places the victim there, the model aims the arms (IK) at it.
     */
    public static double[] holdOffset(int state, float t) {
        switch (state) {
            case GRAB -> {
                if (t < GRAB_REACH) {
                    double k = t / GRAB_REACH;
                    return new double[] {0.9 + 0.5 * k, 1.05};
                }
                double squeeze = Math.sin(t * 0.8) * 0.03;
                return new double[] {1.3 + squeeze, 1.12 + Math.min(0.25, (t - GRAB_REACH) * 0.02)};
            }
            case SLAM -> {
                if (t < 7) {
                    double k = smooth(t / 7.0);
                    return new double[] {Mth.lerp(k, 1.3, 0.45), Mth.lerp(k, 1.35, 2.3)};
                }
                double k = Math.min(1.0, (t - 7) / 3.0);
                k = k * k;
                return new double[] {Mth.lerp(k, 0.45, 1.6), Mth.lerp(k, 2.3, -0.1)};
            }
            case THROW -> {
                if (t < THROW_RELEASE - 1) {
                    double k = smooth(t / (THROW_RELEASE - 1.0));
                    return new double[] {Mth.lerp(k, 1.3, 0.2), Mth.lerp(k, 1.35, 2.0)};
                }
                double k = Math.min(1.0, (t - THROW_RELEASE + 1) / 2.0);
                return new double[] {Mth.lerp(k, 0.2, 1.8), Mth.lerp(k, 2.0, 1.5)};
            }
            case SMASH -> {
                if (t < SMASH_HIT - 3) {
                    double k = smooth(Math.min(1.0, t / 8.0));
                    return new double[] {Mth.lerp(k, 1.0, 0.35), Mth.lerp(k, 1.2, 2.5)};
                }
                double k = Math.min(1.0, (t - SMASH_HIT + 3) / 3.0);
                k = k * k;
                return new double[] {Mth.lerp(k, 0.35, 1.7), Mth.lerp(k, 2.5, -0.15)};
            }
            default -> {
                return new double[] {1.2, 1.1};
            }
        }
    }

    private static double smooth(double k) {
        k = Mth.clamp(k, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    /** World position between the hands. */
    public Vec3 handPoint(float partialTick) {
        double[] o = holdOffset(getState(), stateTime(partialTick));
        float s = getScale();
        Vec3 fwd = Vec3.directionFromRotation(0, this.yBodyRot);
        return position().add(fwd.scale(o[0] * s)).add(0, o[1] * s, 0);
    }

    @Override
    public Vec3 getPassengerRidingPosition(Entity passenger) {
        Vec3 h = handPoint(0.0F);
        return h.subtract(0, passenger.getBbHeight() * 0.5, 0);
    }

    // ---- targeting ------------------------------------------------------------------------------------------


    @Override
    protected @Nullable LivingEntity pickTarget(ServerLevel level, ServerPlayer owner) {
        LivingEntity attacker = owner.getLastHurtByMob();
        if (isValidFoe(attacker) && owner.tickCount - owner.getLastHurtByMobTimestamp() < 160 && attacker.distanceToSqr(owner) < 20.0 * 20.0) {
            return attacker;
        }
        LivingEntity victim = owner.getLastHurtMob();
        if (isValidFoe(victim) && owner.tickCount - owner.getLastHurtMobTimestamp() < 160 && victim.distanceToSqr(owner) < 20.0 * 20.0) {
            return victim;
        }
        LivingEntity own = getLastHurtByMob();
        if (isValidFoe(own) && this.tickCount - getLastHurtByMobTimestamp() < 160 && own.distanceToSqr(owner) < 20.0 * 20.0) {
            return own;
        }
        LivingEntity current = getTarget();
        if (isValidFoe(current) && current.distanceToSqr(owner) < 18.0 * 18.0) {
            return current;
        }
        // like a loyal dog: she only fights what attacks Yuta (or her) and what Yuta attacks
        return null;
    }

    @Override
    protected void updateTarget(ServerLevel level, ServerPlayer owner) {
        super.updateTarget(level, owner);
        LivingEntity t = getTarget();
        if (t != null && t.distanceToSqr(owner) > 20.0 * 20.0) {
            setTarget(null);
        }
    }

    private boolean grabbable(LivingEntity e) {
        if (e.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES) || e.isPassenger() || e.isVehicle()) {
            return false;
        }
        float s = getScale();
        return e.getBbHeight() <= 2.0F * s + 0.2F && e.getBbWidth() <= 1.6F * s;
    }

    private float damage() {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    private void hit(ServerLevel level, LivingEntity e, float amount) {
        e.invulnerableTime = 0;
        e.hurtServer(level, level.damageSources().mobAttack(this), amount);
    }

    // ---- main loop ----------------------------------------------------------------------------------------------

    @Override
    protected void summonTick(ServerLevel level, ServerPlayer owner) {
        if (this.grabCd > 0) {
            this.grabCd--;
        }
        if (this.roarCd > 0) {
            this.roarCd--;
        }
        if (this.smashCd > 0) {
            this.smashCd--;
        }
        if (this.swipeCd > 0) {
            this.swipeCd--;
        }
        // react instantly when Yuta gets hit
        if (owner.tickCount - owner.getLastHurtByMobTimestamp() <= 1 && isValidFoe(owner.getLastHurtByMob())) {
            setTarget(owner.getLastHurtByMob());
        }
        ambientFx(level);
        tickThrown(level);

        LivingEntity target = getTarget();
        if (target != null && (!isValidFoe(target) || target.distanceToSqr(owner) > 20.0 * 20.0)) {
            setTarget(null);
            target = null;
        }

        double ownerDist = distanceTo(owner);
        if (ownerDist > 12.0 && (target == null || ownerDist > 20.0) && getHeld() == null) {
            arriveBehind(owner);
        }

        switch (getState()) {
            case GRAB -> tickGrab(level, owner);
            case SLAM -> tickSlam(level);
            case THROW -> tickThrow(level);
            case SMASH -> tickSmash(level, target);
            case ROAR -> tickRoar(level);
            case SWIPE_R, SWIPE_L -> tickSwipe(level, target);
            default -> tickIdle(level, owner, target);
        }
    }

    private void ambientFx(ServerLevel level) {
        if (this.tickCount % 3 == 0) {
            Vec3 c = position().add((this.random.nextDouble() - 0.5) * getBbWidth(), this.random.nextDouble() * getBbHeight() * 0.4,
                (this.random.nextDouble() - 0.5) * getBbWidth());
            FX.point(level, FX.dust(isFull() ? 0x2A0A3A : 0x3A2A4A, 1.4F), c);
            if (isFull() && this.tickCount % 6 == 0) {
                FX.point(level, ParticleTypes.SOUL_FIRE_FLAME, c);
            }
        }
    }

    // ---- movement --------------------------------------------------------------------------------------------------

    // Where she rests next to Yuta, like a dog: an angle around him (relative to where he faces, mostly to the sides
    // and behind so she does not block his view) and a distance; picked again every few seconds so she moves around.
    private float restAngle = 150.0F;
    private double restDist = 3.5;
    private int restTimer;

    private double minOwnerDist() {
        return 1.2 + getBbWidth() * 0.7;
    }

    private Vec3 guardSpot(ServerPlayer owner) {
        if (--this.restTimer <= 0) {
            this.restTimer = 80 + this.random.nextInt(100);
            float side = this.random.nextBoolean() ? 1.0F : -1.0F;
            this.restAngle = side * (70.0F + this.random.nextFloat() * 110.0F);
            this.restDist = minOwnerDist() + 1.0 + this.random.nextDouble() * 2.5;
        }
        Vec3 dir = Vec3.directionFromRotation(0, owner.getYRot() + this.restAngle);
        return owner.position().add(dir.scale(this.restDist)).add(0, 0.2, 0);
    }

    private void arriveBehind(ServerPlayer owner) {
        this.restTimer = 0;
        Vec3 s = guardSpot(owner);
        arriveAt(s.x, s.y, s.z);
        float yaw = (float) (Mth.atan2(owner.getZ() - s.z, owner.getX() - s.x) * Mth.RAD_TO_DEG) - 90.0F;
        this.yBodyRot = yaw;
        setYRot(yaw);
    }

    private void flyTo(Vec3 spot, double maxSpeed) {
        Vec3 diff = spot.subtract(position());
        double dist = diff.length();
        if (dist < 0.03) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        double speed = Math.min(maxSpeed, dist * 0.45 + 0.04);
        speed = Math.min(speed, dist);
        setDeltaMovement(diff.scale(speed / dist));
    }

    private void hover() {
        setDeltaMovement(getDeltaMovement().scale(0.3));
    }

    private double chaseSpeed() {
        return isFull() ? 1.5 : 1.15;
    }

    /** Fly to the spot from which her hands reach the target's middle. */
    private void approach(LivingEntity t, double speedMul) {
        double[] o = holdOffset(IDLE, 0);
        float s = getScale();
        Vec3 dir = new Vec3(t.getX() - getX(), 0, t.getZ() - getZ());
        dir = dir.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, this.yBodyRot) : dir.normalize();
        double reach = o[0] * s + t.getBbWidth() * 0.3;
        double y = t.getY() + t.getBbHeight() * 0.5 - o[1] * s;
        y = Math.max(y, t.getY() - 0.2 * s);
        Vec3 spot = new Vec3(t.getX() - dir.x * reach, y, t.getZ() - dir.z * reach);
        flyTo(spot, chaseSpeed() * speedMul);
    }

    private void face(Vec3 point, float maxTurn) {
        faceTowards(point, maxTurn);
        getLookControl().setLookAt(point.x, point.y, point.z, 60.0F, 60.0F);
    }

    /** Distance from the hands to the target's middle. */
    private double handDistance(LivingEntity t) {
        Vec3 h = handPoint(0.0F);
        Vec3 c = t.position().add(0, t.getBbHeight() * 0.5, 0);
        return h.distanceTo(c) - t.getBbWidth() * 0.5;
    }

    // ---- states --------------------------------------------------------------------------------------------------

    private int foesAround(ServerLevel level, Vec3 c, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(c, radius * 2, radius * 2, radius * 2),
            e -> isValidFoe(e) && e.position().distanceTo(c) <= radius && (e instanceof Enemy || e == getTarget())).size();
    }

    private void tickIdle(ServerLevel level, ServerPlayer owner, @Nullable LivingEntity target) {
        if (target == null) {
            Vec3 spot = guardSpot(owner);
            Vec3 flat = new Vec3(getX() - owner.getX(), 0, getZ() - owner.getZ());
            double ownerDist = flat.length();
            if (ownerDist < minOwnerDist()) {
                // never inside Yuta: step back out of him
                Vec3 away = ownerDist < 1.0E-3 ? Vec3.directionFromRotation(0, owner.getYRot() + 180.0F) : flat.scale(1.0 / ownerDist);
                spot = owner.position().add(away.scale(minOwnerDist() + 0.8)).add(0, 0.2, 0);
            }
            double far = spot.distanceTo(position());
            flyTo(spot, far > 6.0 ? chaseSpeed() : (far > 2.5 ? 0.45 : 0.18));
            if (getDeltaMovement().horizontalDistance() > 0.2) {
                faceTowards(position().add(getDeltaMovement()), 20.0F); // looks where she is going
            } else {
                faceTowards(owner.position(), 12.0F); // resting: watches Yuta
            }
            getLookControl().setLookAt(owner.getX(), owner.getEyeY(), owner.getZ(), 30.0F, 30.0F);
            return;
        }
        Vec3 tc = target.position().add(0, target.getBbHeight() * 0.5, 0);
        face(tc, 50.0F);
        float s = getScale();
        int nearMe = foesAround(level, position(), 3.5 * s);
        boolean ownerHurt = owner.tickCount - owner.getLastHurtByMobTimestamp() < 40;

        if (this.roarCd <= 0 && (nearMe >= 3 || (ownerHurt && foesAround(level, owner.position(), 6.0) >= 2))) {
            setState(ROAR);
            hover();
            return;
        }
        if (isFull() && this.smashCd <= 0 && nearMe >= 2) {
            startSmash(level);
            return;
        }
        double hd = handDistance(target);
        boolean close = hd < 0.9 * s;
        if (close && grabbable(target) && this.grabCd <= 0 && getHeld() == null) {
            setState(GRAB);
            level.playSound(null, getX(), getY() + getBbHeight() * 0.6, getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.NEUTRAL, 1.6F, 0.55F);
            hover();
            return;
        }
        if (close && !grabbable(target) && this.smashCd <= 0) {
            startSmash(level);
            return;
        }
        if (hd < 1.1 * s && this.swipeCd <= 0) {
            setState(this.nextSwipeLeft ? SWIPE_L : SWIPE_R);
            this.nextSwipeLeft = !this.nextSwipeLeft;
            this.swipeCd = isFull() ? 4 : 6;
            level.playSound(null, getX(), getY() + getBbHeight() * 0.6, getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 1.3F, 0.5F);
        }
        approach(target, 1.0);
    }

    private void startSmash(ServerLevel level) {
        setState(SMASH);
        hover();
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 2.0F, isFull() ? 0.45F : 0.6F);
    }

    private void tickSwipe(ServerLevel level, @Nullable LivingEntity target) {
        int t = stateTicks();
        if (target != null) {
            face(target.position().add(0, target.getBbHeight() * 0.5, 0), 50.0F);
            approach(target, 0.6);
        } else {
            hover();
        }
        if (t == SWIPE_HIT) {
            float s = getScale();
            Vec3 h = handPoint(0.0F);
            boolean any = false;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(h, 1.6 * s, 1.8 * s, 1.6 * s), this::isValidFoe)) {
                if (e == getHeld()) {
                    continue;
                }
                hit(level, e, damage());
                Vec3 away = new Vec3(e.getX() - getX(), 0, e.getZ() - getZ());
                away = away.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, this.yBodyRot) : away.normalize();
                double kb = 0.8 * (1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                e.setDeltaMovement(e.getDeltaMovement().add(away.x * kb, 0.25, away.z * kb));
                e.hurtMarked = true;
                FX.burst(level, ParticleTypes.CRIT, e.position().add(0, e.getBbHeight() * 0.5, 0), 8, 0.3, 0.3);
                FX.burst(level, FX.dust(0x7A0A14, 1.0F), e.position().add(0, e.getBbHeight() * 0.5, 0), 6, 0.3, 0.0);
                any = true;
            }
            if (any) {
                level.playSound(null, h.x, h.y, h.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.NEUTRAL, 1.2F, 0.6F);
            }
            FX.burst(level, ParticleTypes.SWEEP_ATTACK, h, 1, 0.0, 0.0);
        }
        if (t >= SWIPE_END) {
            setState(IDLE);
        }
    }

    /** Grab: both hands reach out and close around the victim, then crush it. */
    private void tickGrab(ServerLevel level, ServerPlayer owner) {
        int t = stateTicks();
        LivingEntity target = getTarget();
        LivingEntity held = getHeld();
        hover();
        if (t < GRAB_REACH) {
            if (target == null) {
                endGrab(10);
                return;
            }
            face(target.position().add(0, target.getBbHeight() * 0.5, 0), 60.0F);
            approach(target, 0.5);
            return;
        }
        if (t == GRAB_REACH) {
            if (target == null || !grabbable(target) || handDistance(target) > 1.3 * getScale()) {
                endGrab(8);
                return;
            }
            if (!target.startRiding(this, true, true)) {
                endGrab(20);
                return;
            }
            if (target instanceof Mob m) {
                m.getNavigation().stop();
            }
            Vec3 h = handPoint(0.0F);
            level.playSound(null, h.x, h.y, h.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.NEUTRAL, 1.0F, 0.6F);
            level.playSound(null, h.x, h.y, h.z, SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.NEUTRAL, 1.4F, 0.7F);
            FX.burst(level, ParticleTypes.CRIT, h, 14, 0.4, 0.3);
            return;
        }
        if (held == null || !held.isAlive()) {
            endGrab(isFull() ? 10 : 16);
            return;
        }
        int squeezeEvery = isFull() ? 6 : 8;
        if ((t - GRAB_REACH) % squeezeEvery == 0) {
            hit(level, held, damage() * 0.3F);
            Vec3 h = handPoint(0.0F);
            FX.burst(level, FX.dust(0x7A0A14, 1.2F), h, 10, held.getBbWidth() * 0.5, 0.02);
            FX.burst(level, ParticleTypes.DAMAGE_INDICATOR, h, 3, 0.3, 0.1);
            level.playSound(null, h.x, h.y, h.z, SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 1.2F, 0.5F);
            level.playSound(null, h.x, h.y, h.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.NEUTRAL, 1.3F, 0.6F);
            if (!held.isAlive()) {
                endGrab(10);
                return;
            }
        }
        int holdFor = isFull() ? 22 : 30;
        if (t >= GRAB_REACH + holdFor) {
            this.throwAt = pickThrowTarget(level, owner, held);
            if (this.throwAt != null || this.random.nextFloat() < 0.3F) {
                setState(THROW);
            } else {
                setState(SLAM);
            }
        }
    }

    private void endGrab(int cd) {
        ejectPassengers();
        this.grabCd = cd;
        setState(IDLE);
    }

    private @Nullable LivingEntity pickThrowTarget(ServerLevel level, ServerPlayer owner, LivingEntity held) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(18.0), this::isValidFoe)) {
            if (e == held || !(e instanceof Enemy) || e.distanceToSqr(owner) > 20.0 * 20.0) {
                continue;
            }
            double d = e.distanceToSqr(this);
            if (d > 4.0 * 4.0 && d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    /** Lift the victim overhead, then slam it into the ground. */
    private void tickSlam(ServerLevel level) {
        int t = stateTicks();
        hover();
        LivingEntity held = getHeld();
        if (held == null || !held.isAlive()) {
            endGrab(10);
            return;
        }
        if (t == 2) {
            level.playSound(null, getX(), getY() + getBbHeight() * 0.7, getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 1.5F, 0.8F);
        }
        if (t >= SLAM_HIT) {
            Vec3 h = handPoint(0.0F);
            held.stopRiding();
            Vec3 ground = groundBelow(level, h, 8);
            held.teleportTo(ground.x, ground.y, ground.z);
            float dmg = damage() * 1.8F;
            hit(level, held, dmg);
            held.setDeltaMovement(0, 0.35, 0);
            held.hurtMarked = true;
            slamEffects(level, ground, isFull() ? 6.0 : 3.8, dmg * 0.4F, held);
            this.grabCd = isFull() ? 22 : 34;
            setState(IDLE);
        }
    }

    /** Wind up and hurl the victim (at another enemy if there is one). */
    private void tickThrow(ServerLevel level) {
        int t = stateTicks();
        hover();
        LivingEntity held = getHeld();
        if (held == null || !held.isAlive()) {
            endGrab(10);
            return;
        }
        if (this.throwAt != null && this.throwAt.isAlive()) {
            face(this.throwAt.position(), 30.0F);
        }
        if (t >= THROW_RELEASE) {
            Vec3 h = handPoint(0.0F);
            held.stopRiding();
            held.teleportTo(h.x, h.y - held.getBbHeight() * 0.5, h.z);
            Vec3 dir;
            if (this.throwAt != null && this.throwAt.isAlive()) {
                dir = this.throwAt.position().add(0, this.throwAt.getBbHeight() * 0.5, 0).subtract(h).normalize();
            } else {
                dir = Vec3.directionFromRotation(-8.0F, this.yBodyRot);
            }
            double power = isFull() ? 3.4 : 2.6;
            held.setDeltaMovement(dir.x * power, Math.max(0.35, dir.y * power + 0.35), dir.z * power);
            held.hurtMarked = true;
            hit(level, held, damage() * 0.8F);
            held.setDeltaMovement(dir.x * power, Math.max(0.35, dir.y * power + 0.35), dir.z * power);
            held.hurtMarked = true;
            this.thrown = held;
            this.thrownTicks = 0;
            level.playSound(null, h.x, h.y, h.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.NEUTRAL, 1.5F, 0.4F);
            level.playSound(null, h.x, h.y, h.z, SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 1.4F, 0.9F);
            this.grabCd = isFull() ? 22 : 34;
            setState(IDLE);
        }
    }

    private void tickThrown(ServerLevel level) {
        LivingEntity v = this.thrown;
        if (v == null) {
            return;
        }
        this.thrownTicks++;
        if (!v.isAlive() || v.isRemoved() || this.thrownTicks > 40) {
            this.thrown = null;
            return;
        }
        FX.point(level, ParticleTypes.CLOUD, v.position().add(0, v.getBbHeight() * 0.5, 0));
        boolean hitSomething = this.thrownTicks > 2 && (v.horizontalCollision || v.onGround() || v.verticalCollision);
        if (!hitSomething) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, v.getBoundingBox().inflate(0.4), this::isValidFoe)) {
                if (e != v) {
                    hitSomething = true;
                    break;
                }
            }
        }
        if (hitSomething) {
            float dmg = damage() * 0.9F;
            hit(level, v, dmg);
            slamEffects(level, v.position(), isFull() ? 4.0 : 2.8, dmg * 0.6F, v);
            this.thrown = null;
        }
    }

    /** Two-handed hammer blow: arms overhead, then crash down in front of her (full form: big ground smash). */
    private void tickSmash(ServerLevel level, @Nullable LivingEntity target) {
        int t = stateTicks();
        hover();
        if (target != null) {
            face(target.position(), 30.0F);
            if (t < SMASH_HIT - 3) {
                approach(target, 0.35);
            }
        }
        if (t < SMASH_HIT - 3) {
            FX.implode(level, FX.dust(isFull() ? 0x8A2BE2 : 0x5A3A7A, 1.4F), handPoint(0.0F), 3.0, 4);
            return;
        }
        if (t == SMASH_HIT) {
            Vec3 h = handPoint(0.0F);
            Vec3 ground = groundBelow(level, h, 8);
            float dmg = damage() * (isFull() ? 1.6F : 2.0F);
            if (target != null && target.position().distanceTo(ground) < 2.5 * getScale()) {
                hit(level, target, dmg);
            }
            double radius = isFull() ? 10.0 : 4.5;
            slamEffects(level, ground, radius, isFull() ? 24.0F : dmg * 0.4F, target);
            if (isFull()) {
                FX.ring(level, FX.dust(0x8A2BE2, 2.0F), ground.add(0, 0.4, 0), 6.0, 48);
                level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.NEUTRAL, 1.6F, 0.6F);
            }
            level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.NEUTRAL, 2.0F, 0.6F);
        }
        if (t >= SMASH_HIT + 4) {
            this.smashCd = isFull() ? 70 : 110;
            setState(IDLE);
        }
    }

    private void tickRoar(ServerLevel level) {
        int t = stateTicks();
        hover();
        Vec3 mouth = position().add(Vec3.directionFromRotation(0, this.yBodyRot).scale(0.6 * getScale())).add(0, getBbHeight() * 0.85, 0);
        if (t < ROAR_BLAST) {
            FX.implode(level, FX.dust(0x4B1A6B, 1.4F), mouth, 3.0 * getScale() / 2.0, 6);
            return;
        }
        if (t == ROAR_BLAST) {
            double radius = 8.0 + getScale() * 2.5;
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 2.6F, isFull() ? 0.45F : 0.65F);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.NEUTRAL, 1.5F, 0.9F);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GHAST_SCREAM, SoundSource.NEUTRAL, 1.2F, 0.5F);
            for (int i = 1; i <= 4; i++) {
                FX.ring(level, FX.dust(0xD8D0E0, 1.6F), position().add(0, 0.3, 0), radius * i / 4.0, 20 + i * 10);
                FX.ring(level, FX.dust(0x6A2A9A, 1.2F), mouth, radius * i / 6.0, 14 + i * 6);
            }
            FX.burst(level, ParticleTypes.SONIC_BOOM, mouth, 1, 0.0, 0.0);
            FX.burst(level, ParticleTypes.EXPLOSION, mouth, 2, 0.5, 0.0);
            FX.shakeAround(level, mouth, 28, 0.8F, 16);
            LivingEntity held = getHeld();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius), this::isValidFoe)) {
                if (e == held || e.distanceTo(this) > radius) {
                    continue;
                }
                Vec3 away = new Vec3(e.getX() - getX(), 0, e.getZ() - getZ());
                away = away.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : away.normalize();
                double kb = 2.0 * Math.max(0.2, 1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                hit(level, e, isFull() ? 12.0F : 6.0F);
                e.setDeltaMovement(away.x * kb, 0.6, away.z * kb);
                e.hurtMarked = true;
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 2), this);
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), this);
            }
        } else if (t < ROAR_END - 4 && t % 3 == 0) {
            FX.burst(level, FX.dust(0x6A2A9A, 1.2F), mouth, 6, 0.5, 0.15);
        }
        if (t >= ROAR_END) {
            this.roarCd = isFull() ? 160 : 240;
            setState(IDLE);
        }
    }

    // ---- shared effects ---------------------------------------------------------------------------------------

    private static Vec3 groundBelow(ServerLevel level, Vec3 from, int maxDepth) {
        BlockPos.MutableBlockPos p = BlockPos.containing(from).mutable();
        for (int i = 0; i < maxDepth; i++) {
            BlockState st = level.getBlockState(p.below());
            if (!st.getCollisionShape(level, p.below()).isEmpty()) {
                if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                    return new Vec3(from.x, p.getY(), from.z);
                }
                p.move(0, 1, 0);
                return new Vec3(from.x, p.getY(), from.z);
            }
            p.move(0, -1, 0);
        }
        return new Vec3(from.x, p.getY(), from.z);
    }

    private void slamEffects(ServerLevel level, Vec3 at, double radius, float dmg, @Nullable LivingEntity except) {
        BlockState ground = level.getBlockState(BlockPos.containing(at).below());
        if (ground.isAir()) {
            ground = Blocks.STONE.defaultBlockState();
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 1.4F, 0.7F);
        playSound(level, at, SoundEvents.MACE_SMASH_GROUND, 1.6F, 0.7F);
        FX.ring(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), at.add(0, 0.2, 0), radius * 0.6, 28);
        FX.ring(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), at.add(0, 0.2, 0), radius * 0.3, 16);
        FX.ring(level, ParticleTypes.CLOUD, at.add(0, 0.3, 0), radius, 36);
        FX.burst(level, ParticleTypes.EXPLOSION, at.add(0, 0.4, 0), 2, 0.6, 0.0);
        FX.shakeAround(level, at, 24, 0.6F, 10);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, radius * 2, 5, radius * 2), this::isValidFoe)) {
            if (e == except || e == getHeld() || e.position().distanceTo(at) > radius) {
                continue;
            }
            hit(level, e, dmg);
            Vec3 away = new Vec3(e.getX() - at.x, 0, e.getZ() - at.z);
            away = away.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : away.normalize();
            double kb = 1.0 * (1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            e.setDeltaMovement(away.x * kb, 0.45, away.z * kb);
            e.hurtMarked = true;
        }
    }

    private static void playSound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, volume, pitch);
    }

    @Override
    public void remove(RemovalReason reason) {
        ejectPassengers();
        super.remove(reason);
    }
}
