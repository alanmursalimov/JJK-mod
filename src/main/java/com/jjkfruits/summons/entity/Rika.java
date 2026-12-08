package com.jjkfruits.summons.entity;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.util.FX;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Rika, Queen of Curses: floats beside her owner, grabs enemies and slams them into the ground, roars to blow
 * everything back. The full manifestation is bigger, much stronger and smashes the whole ground around her.
 */
public class Rika extends SummonBase {
    public static final int IDLE = 0;
    public static final int GRAB = 1;
    public static final int SMASH = 2;
    public static final int ROAR = 3;

    private static final EntityDataAccessor<Boolean> DATA_FULL = SynchedEntityData.defineId(Rika.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(Rika.class, EntityDataSerializers.INT);

    private int stateTicks;
    private int grabCd = 30;
    private int roarCd = 120;
    private int smashCd = 100;
    private int punchCd;
    private @Nullable LivingEntity held;

    public Rika(EntityType<? extends Rika> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 25, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseAttributes(170.0, 0.35, 18.0)
            .add(Attributes.FLYING_SPEED, 0.55)
            .add(Attributes.ARMOR, 6.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
            .add(Attributes.SCALE, 1.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FULL, false);
        builder.define(DATA_STATE, IDLE);
    }

    public boolean isFull() {
        return this.entityData.get(DATA_FULL);
    }

    /** Turns this Rika into the full manifestation (call before it is added to the level). */
    public void setFull() {
        this.entityData.set(DATA_FULL, true);
        setBase(Attributes.SCALE, 2.5);
        setBase(Attributes.MAX_HEALTH, 420.0);
        setBase(Attributes.ATTACK_DAMAGE, 34.0);
        setBase(Attributes.ARMOR, 12.0);
        setBase(Attributes.KNOCKBACK_RESISTANCE, 1.0);
        setBase(Attributes.FLYING_SPEED, 0.6);
        setHealth(getMaxHealth());
        refreshDimensions();
    }

    private void setBase(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, double value) {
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
        this.stateTicks = 0;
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
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        return nav;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(2, new ChaseGoal());
        this.goalSelector.addGoal(5, new GuardGoal());
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    // ---- movement ------------------------------------------------------------------------------------------------

    /** Hover beside the owner (on their right shoulder side) when nothing needs fighting. */
    private class GuardGoal extends Goal {
        GuardGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return getTarget() == null && getOwner() != null;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            ServerPlayer owner = getOwner();
            if (owner == null) {
                return;
            }
            Vec3 look = Vec3.directionFromRotation(0, owner.getYRot());
            Vec3 right = new Vec3(-look.z, 0, look.x);
            double sway = Math.sin(tickCount * 0.07) * 0.35;
            double side = 1.6 + (isFull() ? 1.8 : 0.4);
            Vec3 spot = owner.position().add(right.scale(-side)).add(look.scale(-0.6)).add(0, 1.4 + sway + (isFull() ? 1.0 : 0.0), 0);
            if (distanceToSqr(spot) > 0.6) {
                getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, owner.distanceToSqr(Rika.this) > 100 ? 1.6 : 1.0);
            }
            getLookControl().setLookAt(owner.getX() + look.x * 8, owner.getEyeY(), owner.getZ() + look.z * 8);
        }
    }

    private class ChaseGoal extends Goal {
        ChaseGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = getTarget();
            return t != null && t.isAlive() && getState() == IDLE;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) {
                return;
            }
            getLookControl().setLookAt(t, 40.0F, 40.0F);
            double reach = reach();
            Vec3 goal = t.position().add(0, Math.max(0.0, t.getBbHeight() * 0.5 - getBbHeight() * 0.35), 0);
            if (distanceTo(t) > reach * 0.8) {
                getMoveControl().setWantedPosition(goal.x, goal.y, goal.z, 1.5);
            }
        }
    }

    private double reach() {
        return 2.4 + getBbWidth() * 1.4;
    }

    // ---- combat -------------------------------------------------------------------------------------------------------

    @Override
    protected void summonTick(ServerLevel level, ServerPlayer owner) {
        this.stateTicks++;
        if (this.grabCd > 0) {
            this.grabCd--;
        }
        if (this.roarCd > 0) {
            this.roarCd--;
        }
        if (this.smashCd > 0) {
            this.smashCd--;
        }
        if (this.punchCd > 0) {
            this.punchCd--;
        }
        if (this.tickCount % 2 == 0) {
            Vec3 c = position().add((this.random.nextDouble() - 0.5) * getBbWidth(), this.random.nextDouble() * getBbHeight(), (this.random.nextDouble() - 0.5) * getBbWidth());
            FX.point(level, FX.dust(isFull() ? 0x8A2BE2 : 0x4B1A6B, 1.0F), c);
            if (isFull() && this.tickCount % 6 == 0) {
                FX.point(level, ParticleTypes.SOUL_FIRE_FLAME, c);
            }
        }
        LivingEntity target = getTarget();
        switch (getState()) {
            case GRAB -> tickGrab(level);
            case SMASH -> tickSmash(level, target);
            case ROAR -> tickRoar(level);
            default -> tickIdle(level, owner, target);
        }
    }

    private int foesAround(ServerLevel level, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius), this::isValidFoe).size();
    }

    private void tickIdle(ServerLevel level, ServerPlayer owner, @Nullable LivingEntity target) {
        int near = foesAround(level, 8.0 + getBbWidth());
        boolean ownerThreatened = owner.getHealth() < owner.getMaxHealth() * 0.5F || owner.tickCount - owner.getLastHurtByMobTimestamp() < 30;
        if (this.roarCd <= 0 && near > 0 && (near >= 2 || ownerThreatened)) {
            setState(ROAR);
            getNavigation().stop();
            return;
        }
        if (isFull() && this.smashCd <= 0 && near > 0) {
            setState(SMASH);
            getNavigation().stop();
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 2.0F, 0.4F);
            return;
        }
        if (target == null) {
            return;
        }
        double dist = distanceTo(target);
        if (this.grabCd <= 0 && dist <= reach() + 0.8 && target.getBbHeight() < 4.5) {
            this.held = target;
            setState(GRAB);
            getNavigation().stop();
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.NEUTRAL, 1.6F, 0.5F);
            return;
        }
        if (this.punchCd <= 0 && dist <= reach()) {
            this.punchCd = 18;
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            if (doHurtTarget(level, target)) {
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.NEUTRAL, 1.2F, 0.6F);
            }
        }
    }

    /** Grab: lifts the victim in front of her for a moment, then slams it into the ground. */
    private void tickGrab(ServerLevel level) {
        LivingEntity v = this.held;
        if (v == null || !v.isAlive() || v.isRemoved()) {
            this.held = null;
            this.grabCd = 40;
            setState(IDLE);
            return;
        }
        getNavigation().stop();
        faceTowards(v.position(), 40.0F);
        Vec3 fwd = Vec3.directionFromRotation(0, this.yBodyRot);
        Vec3 hand = position().add(fwd.scale(getBbWidth() * 0.6 + 0.6)).add(0, getBbHeight() * (this.stateTicks < 16 ? 0.95 : 1.2), 0);
        if (this.stateTicks < 18) {
            Vec3 to = hand.subtract(v.position().add(0, v.getBbHeight() * 0.5, 0));
            v.setDeltaMovement(to.scale(0.45));
            v.hurtMarked = true;
            v.fallDistance = 0.0;
            if (v instanceof net.minecraft.world.entity.Mob m) {
                m.getNavigation().stop();
            }
            FX.line(level, FX.dust(0x6A2A9A, 1.0F), position().add(0, getBbHeight() * 0.7, 0), v.position().add(0, v.getBbHeight() * 0.5, 0), 0.4);
        } else if (this.stateTicks == 18) {
            v.setDeltaMovement(fwd.x * 0.4, -2.4, fwd.z * 0.4);
            v.hurtMarked = true;
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.NEUTRAL, 1.5F, 0.5F);
        } else if (this.stateTicks >= 22 || (this.stateTicks > 19 && v.onGround())) {
            float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.4F;
            v.hurtServer(level, level.damageSources().mobAttack(this), dmg);
            slamEffects(level, v.position(), isFull() ? 5.5 : 3.5, dmg * 0.4F, v);
            this.held = null;
            this.grabCd = isFull() ? 50 : 80;
            setState(IDLE);
        }
    }

    private void slamEffects(ServerLevel level, Vec3 at, double radius, float dmg, @Nullable LivingEntity except) {
        BlockState ground = level.getBlockState(BlockPos.containing(at).below());
        if (ground.isAir()) {
            ground = Blocks.STONE.defaultBlockState();
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 1.4F, 0.7F);
        FX.ring(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), at.add(0, 0.2, 0), radius * 0.6, 24);
        FX.ring(level, ParticleTypes.CLOUD, at.add(0, 0.3, 0), radius, 32);
        FX.burst(level, ParticleTypes.EXPLOSION, at.add(0, 0.4, 0), 2, 0.6, 0.0);
        FX.shakeAround(level, at, 24, 0.6F, 10);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, net.minecraft.world.phys.AABB.ofSize(at, radius * 2, 4, radius * 2), this::isValidFoe)) {
            if (e == except || e.position().distanceTo(at) > radius) {
                continue;
            }
            e.hurtServer(level, level.damageSources().mobAttack(this), dmg);
            Vec3 away = new Vec3(e.getX() - at.x, 0, e.getZ() - at.z);
            away = away.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : away.normalize();
            double kb = 0.9 * (1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            e.setDeltaMovement(away.x * kb, 0.4, away.z * kb);
            e.hurtMarked = true;
        }
    }

    /** Ground smash (full manifestation): rises, then crashes down and the whole ground around her breaks. */
    private void tickSmash(ServerLevel level, @Nullable LivingEntity target) {
        getNavigation().stop();
        if (target != null) {
            faceTowards(target.position(), 30.0F);
        }
        if (this.stateTicks < 22) {
            setDeltaMovement(0, 0.12, 0);
            FX.implode(level, FX.dust(0x8A2BE2, 1.6F), position().add(0, getBbHeight() * 0.5, 0), 5.0, 8);
            return;
        }
        if (this.stateTicks == 22) {
            setDeltaMovement(0, -2.2, 0);
            this.hurtMarked = true;
            return;
        }
        BlockPos below = blockPosition();
        boolean grounded = onGround() || !level.getBlockState(below.below()).isAir() || this.stateTicks > 40;
        if (grounded) {
            Vec3 gp = position();
            slamEffects(level, gp, 10.5, 26.0F, null);
            FX.ring(level, FX.dust(0x8A2BE2, 2.0F), gp.add(0, 0.4, 0), 6.0, 48);
            level.playSound(null, gp.x, gp.y, gp.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.NEUTRAL, 1.6F, 0.6F);
            this.smashCd = 220;
            setState(IDLE);
        }
    }

    private void tickRoar(ServerLevel level) {
        getNavigation().stop();
        Vec3 c = position().add(0, getBbHeight() * 0.8, 0);
        if (this.stateTicks < 10) {
            FX.implode(level, FX.dust(0x4B1A6B, 1.4F), c, 4.0, 6);
            return;
        }
        double radius = 9.0 + getBbWidth() * 2.0;
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 2.4F, isFull() ? 0.5F : 0.7F);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.NEUTRAL, 1.2F, 0.8F);
        for (int i = 1; i <= 4; i++) {
            FX.ring(level, FX.dust(0xB06AFF, 1.2F), c, radius * i / 4.0, 20 + i * 8);
        }
        FX.burst(level, ParticleTypes.SONIC_BOOM, c, 1, 0.0, 0.0);
        FX.shakeAround(level, c, 28, 0.7F, 14);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius), this::isValidFoe)) {
            if (e.distanceTo(this) > radius) {
                continue;
            }
            Vec3 away = new Vec3(e.getX() - getX(), 0, e.getZ() - getZ());
            away = away.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : away.normalize();
            double kb = 1.7 * (1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            e.hurtServer(level, level.damageSources().mobAttack(this), isFull() ? 10.0F : 5.0F);
            e.setDeltaMovement(away.x * kb, 0.5, away.z * kb);
            e.hurtMarked = true;
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), this);
        }
        this.roarCd = isFull() ? 200 : 300;
        setState(IDLE);
    }
}
