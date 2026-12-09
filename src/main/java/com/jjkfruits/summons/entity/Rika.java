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
 * Rika Orimoto, Queen of Curses. A huge pale curse that keeps close to her owner like a loyal dog (a tamed wolf's
 * follow rules: she comes back to him when he gets a few blocks away, stops next to him on whatever side she is,
 * idles and drifts around nearby, looks at him or around, and teleports to him when left far behind), and turns on
 * anything that threatens him with frightening speed: claw swipes, grabbing a mob with both hands and hurling it far
 * away in a big arc, two-handed hammer blows for bosses and a roar that blows everything back. She floats (no
 * gravity, passes through blocks). The full manifestation is even bigger, hits much harder, moves faster and smashes
 * the ground around her.
 *
 * <p>A grabbed victim rides Rika as a passenger, so it is placed at her hands on both sides every tick
 * ({@link #getPassengerRidingPosition}); the hand position is a function of the attack state and its timer
 * ({@link #holdOffset}), shared with the model's arm IK so the hands really close around the victim.
 */
public class Rika extends SummonBase {
    public static final int IDLE = 0;
    /** Reach out with both hands and catch the victim (she then throws it). */
    public static final int GRAB = 1;
    /** Two-handed overhead hammer blow (bosses / too big to grab; full form: ground smash AoE). */
    public static final int SMASH = 2;
    public static final int ROAR = 3;
    /** Holding a victim: lift it high overhead, then hurl it far away. */
    public static final int THROW = 5;
    public static final int SWIPE_R = 6;
    public static final int SWIPE_L = 7;

    public static final int GRAB_REACH = 5;
    /** Ticks the caught victim is held in front of her before the wind-up. */
    public static final int GRAB_HOLD = 4;
    public static final int THROW_RELEASE = 9;
    public static final int THROW_END = 14;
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
    /** Horizontal unit direction of the current throw (picked when the wind-up starts). */
    private Vec3 throwDir = new Vec3(0, 0, 1);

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

    /**
     * Only a safety net: Yuta's timer (YutaEvents, 5 minutes) sends her back with {@link #returnToRing} first.
     */
    @Override
    protected int maxLifeTicks() {
        return 20 * 60 * 5 + 100;
    }

    /**
     * Rika goes back into Yuta's ring (her time is up, or he sends her back): she lets out a last low cry, crumbles
     * into dark and pink cursed energy that streams into Yuta's hand, where a ring of light closes. Then she is gone.
     */
    public void returnToRing(ServerPlayer owner) {
        if (!(level() instanceof ServerLevel level) || isRemoved()) {
            return;
        }
        Vec3 c = position().add(0, getBbHeight() * 0.5, 0);
        Vec3 hand = owner.position().add(0, owner.getBbHeight() * 0.55, 0)
            .add(owner.getLookAngle().multiply(1, 0, 1).normalize().scale(0.35));
        double w = Math.max(0.6, getBbWidth() * 0.5);
        FX.implode(level, FX.dust(0xFFB0E0, 1.8F), c, w * 2.2, 50);
        FX.burst(level, FX.dust(0x2A0A3A, 2.2F), c, 50, w, 0.04);
        FX.burst(level, ParticleTypes.SOUL, c, 16, w, 0.05);
        FX.burst(level, ParticleTypes.REVERSE_PORTAL, c, 40, w, 0.15);
        FX.line(level, FX.dust(0x2A0A3A, 0xFFB0E0, 1.4F), c, hand, 0.3);
        FX.line(level, FX.dust(0xFFFFFF, 0.8F), c, hand, 0.6);
        FX.ring(level, FX.dust(0xFFB0E0, 1.2F), owner.position().add(0, 0.1, 0), 1.2, 24);
        FX.burst(level, ParticleTypes.END_ROD, hand, 12, 0.15, 0.06);
        playSound(level, c, SoundEvents.ENDER_DRAGON_GROWL, 0.5F, 0.4F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.SOUL_ESCAPE, SoundSource.NEUTRAL, 2.0F, 0.6F);
        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0F, 1.2F);
        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 0.7F);
        dismiss();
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
            case GRAB -> t < GRAB_REACH ? 0.4F : 0.15F;
            case THROW -> t < THROW_RELEASE ? 0.2F : 0.9F; // shout on the release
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
                // held at arm's length in front of her chest (never near the mouth)
                return new double[] {1.4, 1.1 + Math.min(0.15, (t - GRAB_REACH) * 0.04)};
            }
            case THROW -> {
                if (t < THROW_RELEASE - 1) {
                    // rise first, then pull back: the victim goes up in front of her and ends high above her head
                    double k = Mth.clamp(t / (THROW_RELEASE - 1.0), 0.0, 1.0);
                    double up = smooth(Math.min(1.0, k * 1.6));
                    return new double[] {Mth.lerp(k * k, 1.4, 0.05), Mth.lerp(up, 1.25, 2.55)};
                }
                // hurl: the hands sweep forward and down (follow-through)
                double k = Math.min(1.0, (t - THROW_RELEASE + 1) / 2.0);
                return new double[] {Mth.lerp(k, 0.05, 1.9), Mth.lerp(k, 2.55, 1.4)};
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

        // like a tamed wolf: left far behind (and not busy fighting), she appears next to Yuta
        double ownerDist = distanceTo(owner);
        if (getHeld() == null && getState() != THROW && (ownerDist > 22.0 || (ownerDist > TELEPORT_DIST && target == null))) {
            teleportAround(owner);
        }

        switch (getState()) {
            case GRAB -> tickGrab(level, owner);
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

    // Following works like a tamed wolf (vanilla FollowOwnerGoal + RandomStroll + LookAtPlayer / RandomLookAround):
    // everything is measured from Yuta's body position only, never from where he looks, so she can rest on any side of
    // him. Farther than followStart() she comes back and stops at followStop() on the side she came from; close to him
    // she idles, now and then drifts to a random spot nearby, and looks at him or around; far away she teleports.
    private static final double TELEPORT_DIST = 14.0;
    private static final double HOVER = 0.2;
    private boolean following;
    private @Nullable Vec3 strollTo;
    private int strollTicks;
    private int strollCd = 60;
    private int lookTicks;
    /** Direction she is looking around in while idle; null = she watches Yuta. */
    private @Nullable Vec3 lookDir;

    private double minOwnerDist() {
        return 0.8 + getBbWidth() * 0.6;
    }

    private double followStart() {
        return 5.5 + getBbWidth() * 0.5;
    }

    private double followStop() {
        return 2.2 + getBbWidth() * 0.5;
    }

    /** Appear at a random spot around Yuta (any side), like a wolf catching up with its owner. */
    private void teleportAround(ServerPlayer owner) {
        double y = owner.getY() + HOVER;
        for (int i = 0; i < 10; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double r = minOwnerDist() + 1.0 + this.random.nextDouble() * 2.0;
            double x = owner.getX() + Math.cos(a) * r;
            double z = owner.getZ() + Math.sin(a) * r;
            if (i == 9 || level().noCollision(this, getBoundingBox().move(x - getX(), y - getY(), z - getZ()))) {
                arriveAt(x, y, z);
                break;
            }
        }
        setDeltaMovement(Vec3.ZERO);
        this.following = false;
        this.strollTo = null;
        this.strollCd = 40 + this.random.nextInt(60);
        this.lookDir = null;
        this.lookTicks = 40;
        faceTowards(owner.position(), 360.0F);
    }

    /** Idle (no foe): follow / rest / stroll around Yuta like a dog. */
    private void followOwner(ServerPlayer owner) {
        Vec3 flat = new Vec3(getX() - owner.getX(), 0, getZ() - owner.getZ());
        double d = flat.length();
        Vec3 out = d < 1.0E-3 ? Vec3.directionFromRotation(0, this.random.nextFloat() * 360.0F) : flat.scale(1.0 / d);
        double hoverY = owner.getY() + HOVER;

        if (d > followStart()) {
            this.following = true;
            this.strollTo = null;
        }
        if (this.following) {
            // come back to him and stop a little away, on whatever side she is on
            double stop = followStop();
            flyTo(new Vec3(owner.getX() + out.x * stop, hoverY, owner.getZ() + out.z * stop), Mth.clamp(0.12 + (d - stop) * 0.06, 0.2, chaseSpeed()));
            if (d <= stop + 0.3) {
                this.following = false;
                this.strollCd = 40 + this.random.nextInt(80);
            }
        } else if (d < minOwnerDist()) {
            // never inside Yuta: step out of him
            double r = minOwnerDist() + 0.6;
            flyTo(new Vec3(owner.getX() + out.x * r, hoverY, owner.getZ() + out.z * r), 0.2);
            this.strollTo = null;
        } else if (this.strollTo != null) {
            Vec3 s = this.strollTo;
            flyTo(new Vec3(s.x, hoverY, s.z), 0.13);
            double left = new Vec3(s.x - getX(), 0, s.z - getZ()).length();
            if (--this.strollTicks <= 0 || left < 0.3) {
                this.strollTo = null;
                this.strollCd = 60 + this.random.nextInt(120);
            }
        } else {
            // resting: only keep at his height (ignoring his little jumps)
            boolean settle = owner.onGround() || Math.abs(getY() - hoverY) > 1.5;
            flyTo(new Vec3(getX(), settle ? hoverY : getY(), getZ()), 0.15);
            if (--this.strollCd <= 0) {
                pickStroll(owner);
            }
        }

        // the body turns where she is going; at rest it follows the head on its own (vanilla body rotation)
        if (getDeltaMovement().horizontalDistanceSqr() > 0.0025) {
            faceTowards(position().add(getDeltaMovement()), this.following ? 25.0F : 12.0F);
        } else {
            // keep the movement yaw on the body so she does not snap back to an old heading when she sets off again
            setYRot(this.yBodyRot);
        }
        idleLook(owner);
    }

    /** A random spot a few blocks from where she is, kept within a comfortable distance of Yuta (any side). */
    private void pickStroll(ServerPlayer owner) {
        double a = this.random.nextDouble() * Math.PI * 2.0;
        double r = 1.5 + this.random.nextDouble() * 3.0;
        Vec3 rel = new Vec3(getX() + Math.cos(a) * r - owner.getX(), 0, getZ() + Math.sin(a) * r - owner.getZ());
        double len = rel.length();
        if (len < 1.0E-3) {
            rel = new Vec3(Math.cos(a), 0, Math.sin(a));
            len = 1.0;
        }
        double want = Mth.clamp(len, minOwnerDist() + 0.8, followStart() - 1.0);
        this.strollTo = owner.position().add(rel.scale(want / len));
        this.strollTicks = 100;
    }

    /** Head: watches Yuta while following him, otherwise alternates between watching him and looking around. */
    private void idleLook(ServerPlayer owner) {
        if (this.following) {
            this.lookDir = null;
        } else if (--this.lookTicks <= 0) {
            this.lookTicks = 40 + this.random.nextInt(60);
            if (this.random.nextFloat() < 0.55F) {
                this.lookDir = null;
            } else {
                double a = this.random.nextDouble() * Math.PI * 2.0;
                this.lookDir = new Vec3(Math.cos(a) * 5.0, (this.random.nextDouble() - 0.6) * 2.0, Math.sin(a) * 5.0);
            }
        }
        if (this.lookDir == null) {
            getLookControl().setLookAt(owner, 10.0F, getMaxHeadXRot());
        } else {
            Vec3 at = getEyePosition().add(this.lookDir);
            getLookControl().setLookAt(at.x, at.y, at.z, 10.0F, getMaxHeadXRot());
        }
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
            followOwner(owner);
            return;
        }
        this.following = false;
        this.strollTo = null;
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
                FX.burst(level, FX.dust(0x4B1A6B, 1.0F), e.position().add(0, e.getBbHeight() * 0.5, 0), 6, 0.3, 0.0);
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

    /** Grab: both hands reach out and close around the victim, hold it for a moment, then the wind-up starts. */
    private void tickGrab(ServerLevel level, ServerPlayer owner) {
        int t = stateTicks();
        LivingEntity target = getTarget();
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
            level.playSound(null, h.x, h.y, h.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.NEUTRAL, 1.4F, 0.6F);
            level.playSound(null, h.x, h.y, h.z, SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.NEUTRAL, 1.2F, 0.8F);
            FX.burst(level, ParticleTypes.CRIT, h, 14, 0.4, 0.3);
            return;
        }
        LivingEntity held = getHeld();
        if (held == null || !held.isAlive()) {
            endGrab(isFull() ? 10 : 16);
            return;
        }
        if (t >= GRAB_REACH + GRAB_HOLD) {
            startThrow(level, owner, held);
        }
    }

    private void endGrab(int cd) {
        ejectPassengers();
        this.grabCd = cd;
        setState(IDLE);
    }

    /** Time until the next grab: her normal claw swipes fill the gap, so throws come mixed with hits. */
    private int grabCooldown() {
        return (isFull() ? 35 : 50) + this.random.nextInt(30);
    }

    /**
     * Pick where the victim goes: at another enemy if there is one (bowling it into them), otherwise far away from
     * Yuta (the direction from him through the victim), then start lifting it overhead.
     */
    private void startThrow(ServerLevel level, ServerPlayer owner, LivingEntity held) {
        this.throwAt = pickThrowTarget(level, owner, held);
        Vec3 dir;
        if (this.throwAt != null) {
            dir = new Vec3(this.throwAt.getX() - getX(), 0, this.throwAt.getZ() - getZ());
        } else {
            dir = new Vec3(held.getX() - owner.getX(), 0, held.getZ() - owner.getZ());
            if (dir.lengthSqr() < 1.0) {
                // victim right next to Yuta: throw it the way from Yuta through Rika, never toward him
                dir = new Vec3(getX() - owner.getX(), 0, getZ() - owner.getZ());
            }
            if (dir.lengthSqr() < 1.0E-4) {
                dir = Vec3.directionFromRotation(0, this.yBodyRot);
            }
        }
        this.throwDir = dir.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : dir.normalize();
        setState(THROW);
        level.playSound(null, getX(), getY() + getBbHeight() * 0.7, getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 1.4F, 0.85F);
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

    /** Turn toward the throw direction with the victim lifted high overhead, then hurl it far away in a big arc. */
    private void tickThrow(ServerLevel level) {
        int t = stateTicks();
        hover();
        if (this.throwAt != null && this.throwAt.isAlive()) {
            Vec3 d = new Vec3(this.throwAt.getX() - getX(), 0, this.throwAt.getZ() - getZ());
            if (d.lengthSqr() > 1.0E-4) {
                this.throwDir = d.normalize();
            }
        }
        face(position().add(this.throwDir.scale(6.0)).add(0, getBbHeight() * 0.6, 0), 30.0F);
        if (t < THROW_RELEASE) {
            LivingEntity held = getHeld();
            if (held == null || !held.isAlive()) {
                endGrab(10);
                return;
            }
            if (t % 2 == 0) {
                FX.implode(level, FX.dust(0x5A3A7A, 1.2F), handPoint(0.0F), 1.5 * getScale() / 2.0, 3);
            }
            return;
        }
        if (t == THROW_RELEASE) {
            LivingEntity held = getHeld();
            if (held != null && held.isAlive()) {
                release(level, held);
            } else {
                ejectPassengers();
            }
            this.grabCd = grabCooldown();
        }
        if (t >= THROW_END) {
            setState(IDLE);
        }
    }

    private void release(ServerLevel level, LivingEntity held) {
        Vec3 h = handPoint(0.0F);
        held.stopRiding();
        held.teleportTo(h.x, h.y - held.getBbHeight() * 0.5, h.z);
        // airtime is ~20 ticks with drag 0.91 per tick: the victim flies about 10x its start speed in blocks
        double power = isFull() ? 2.6 : 2.0;
        if (this.throwAt != null && this.throwAt.isAlive()) {
            double dist = new Vec3(this.throwAt.getX() - h.x, 0, this.throwAt.getZ() - h.z).length();
            power = Mth.clamp(dist / 9.5, 0.8, power);
        }
        double up = isFull() ? 0.85 : 0.75;
        hit(level, held, damage() * 0.8F);
        // set after the hit, which applies its own small knockback
        held.setDeltaMovement(this.throwDir.x * power, up, this.throwDir.z * power);
        held.hurtMarked = true;
        this.thrown = held;
        this.thrownTicks = 0;
        level.playSound(null, h.x, h.y, h.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.NEUTRAL, 1.4F, 0.6F);
        level.playSound(null, h.x, h.y, h.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 1.5F, 0.5F);
        level.playSound(null, getX(), getY() + getBbHeight() * 0.8, getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 1.4F, 0.9F);
        FX.burst(level, ParticleTypes.GUST, h, 1, 0.0, 0.0);
        FX.burst(level, ParticleTypes.CLOUD, h, 10, 0.5, 0.15);
        FX.burst(level, ParticleTypes.SWEEP_ATTACK, h, 2, 0.4, 0.0);
    }

    private void tickThrown(ServerLevel level) {
        LivingEntity v = this.thrown;
        if (v == null) {
            return;
        }
        this.thrownTicks++;
        if (!v.isAlive() || v.isRemoved() || this.thrownTicks > 60) {
            this.thrown = null;
            return;
        }
        // flight trail so the arc is easy to follow
        Vec3 mid = v.position().add(0, v.getBbHeight() * 0.5, 0);
        FX.point(level, ParticleTypes.CLOUD, mid);
        FX.point(level, FX.dust(0x6A2A9A, 1.5F), mid);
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
