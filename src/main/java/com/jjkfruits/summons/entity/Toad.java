package com.jjkfruits.summons.entity;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Toad: a giant frog. Its tongue grabs the owner's target (or the nearest hostile) from up to 12 blocks away and
 * yanks it to the owner. When the owner is nearly dead it hops away from the danger and pulls the owner out.
 */
public class Toad extends SummonBase {
    private static final EntityDataAccessor<Boolean> DATA_TONGUE = SynchedEntityData.defineId(Toad.class, EntityDataSerializers.BOOLEAN);
    private static final double RANGE = 12.0;

    public final AnimationState tongueAnimationState = new AnimationState();
    private int cooldown = 30;
    private int biteCooldown;
    private @Nullable LivingEntity grabbed;
    private Vec3 pullDest = Vec3.ZERO;
    private boolean rescue;
    private int grabTicks;

    public Toad(EntityType<? extends Toad> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseAttributes(50.0, 0.3, 4.0).add(Attributes.SCALE, 2.4);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TONGUE, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (accessor == DATA_TONGUE && level().isClientSide()) {
            if (this.entityData.get(DATA_TONGUE)) {
                this.tongueAnimationState.start(this.tickCount);
            } else {
                this.tongueAnimationState.stop();
            }
        }
    }

    @Override
    public SummonKind kind() {
        return SummonKind.TOAD;
    }

    @Override
    protected int fxColor() {
        return 0x1C2A14;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(5, new com.jjkfruits.summons.goal.FollowOwnerGoal(this, 1.3, 5.0, 2.5));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    private Vec3 mouth() {
        Vec3 look = Vec3.directionFromRotation(0, this.yHeadRot);
        return position().add(0, getBbHeight() * 0.45, 0).add(look.scale(getBbWidth() * 0.55));
    }

    @Override
    protected void summonTick(ServerLevel level, ServerPlayer owner) {
        if (this.cooldown > 0) {
            this.cooldown--;
        }
        if (this.biteCooldown > 0) {
            this.biteCooldown--;
        }
        LivingEntity target = getTarget();
        if (this.grabbed != null) {
            tickGrab(level, owner);
            return;
        }
        if (target != null) {
            getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (this.biteCooldown <= 0 && distanceTo(target) < getBbWidth() + 1.6) {
                this.biteCooldown = 24;
                doHurtTarget(level, target);
            }
        }
        if (this.cooldown > 0) {
            return;
        }
        boolean owner_low = owner.getHealth() <= owner.getMaxHealth() * 0.35F;
        if (owner_low) {
            LivingEntity threat = nearestThreat(level, owner, 10.0);
            if (threat == null) {
                LivingEntity hurtBy = owner.getLastHurtByMob();
                threat = isValidFoe(hurtBy) && owner.tickCount - owner.getLastHurtByMobTimestamp() < 80 ? hurtBy : null;
            }
            if (threat != null && startRescue(level, owner, threat)) {
                return;
            }
        }
        if (target != null && target.isAlive()) {
            double d = distanceTo(target);
            if (d >= 3.5 && d <= RANGE && hasLineOfSight(target) && target.distanceTo(owner) > 2.5) {
                startGrab(level, target, owner.position().add(0, 0.2, 0), false);
            }
        }
    }

    private void startGrab(ServerLevel level, LivingEntity victim, Vec3 dest, boolean isRescue) {
        this.grabbed = victim;
        this.pullDest = dest;
        this.rescue = isRescue;
        this.grabTicks = 16;
        this.entityData.set(DATA_TONGUE, true);
        getNavigation().stop();
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.FROG_TONGUE, SoundSource.NEUTRAL, 1.4F, 0.7F);
        if (!isRescue) {
            victim.hurtServer(level, level.damageSources().mobAttack(this), 3.0F);
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1), this);
        }
    }

    private void tickGrab(ServerLevel level, ServerPlayer owner) {
        LivingEntity g = this.grabbed;
        if (g == null || !g.isAlive() || g.isRemoved() || --this.grabTicks <= 0) {
            endGrab();
            return;
        }
        Vec3 dest = this.rescue ? mouth() : owner.position().add(0, 0.2, 0);
        Vec3 gc = g.position().add(0, g.getBbHeight() * 0.5, 0);
        getLookControl().setLookAt(gc.x, gc.y, gc.z);
        FX.line(level, FX.dust(0xE0607A, 1.0F), mouth(), gc, 0.25);
        FX.line(level, FX.dust(0xFF9AAE, 0.6F), mouth(), gc, 0.5);
        Vec3 to = dest.subtract(g.position());
        double dist = to.length();
        if (dist < (this.rescue ? 2.0 : 2.8)) {
            endGrab();
            return;
        }
        double resist = 1.0 - Math.min(0.9, g.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        Vec3 v = to.normalize().scale(Math.min(1.5, 0.45 + dist * 0.1) * resist);
        g.setDeltaMovement(v.x, v.y * 0.6 + 0.1 * resist, v.z);
        g.hurtMarked = true;
        g.fallDistance = 0.0;
        if (g instanceof net.minecraft.world.entity.Mob m) {
            m.getNavigation().stop();
        }
    }

    private void endGrab() {
        this.grabbed = null;
        this.rescue = false;
        this.cooldown = 80;
        this.entityData.set(DATA_TONGUE, false);
    }

    /** Hop away from the danger (towards cover on the far side of the owner), then reel the owner in. */
    private boolean startRescue(ServerLevel level, ServerPlayer owner, LivingEntity threat) {
        Vec3 away = new Vec3(owner.getX() - threat.getX(), 0, owner.getZ() - threat.getZ());
        away = away.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, owner.getYRot()).reverse() : away.normalize();
        for (int i = 0; i < 8; i++) {
            double dist = 6.0 + i * 0.8;
            Vec3 side = new Vec3(-away.z, 0, away.x).scale((this.random.nextDouble() - 0.5) * 4.0);
            Vec3 p = owner.position().add(away.scale(dist)).add(side);
            for (int dy = -2; dy <= 3; dy++) {
                if (level.noCollision(this, getBoundingBox().move(p.x - getX(), owner.getY() + dy - getY(), p.z - getZ()))
                    && !level.noCollision(this, getBoundingBox().move(p.x - getX(), owner.getY() + dy - getY() - 0.6, p.z - getZ()))) {
                    arriveAt(p.x, owner.getY() + dy, p.z);
                    owner.sendOverlayMessage(Component.translatable("message.jjkfruits.summons_toad_rescue").withStyle(ChatFormatting.DARK_GREEN));
                    startGrab(level, owner, mouth(), true);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() && this.tongueAnimationState.isStarted() && !this.entityData.get(DATA_TONGUE)) {
            this.tongueAnimationState.stop();
        }
    }
}
