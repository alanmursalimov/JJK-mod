package com.jjkfruits.summons.entity;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * Nue: a huge owl-like bird of lightning. The owner can ride it (right-click; look to steer, jump to climb, look down
 * and move forward to dive, sneak to get off). Without a rider it hovers over its target, dive-bombs it and shocks
 * everything around the impact.
 */
public class Nue extends SummonBase {
    private static final float RIDE_SPEED = 0.085F;

    private int divePhase;
    private int phaseTicks;
    private int diveCooldown = 40;
    private double orbit;

    public Nue(EntityType<? extends Nue> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseAttributes(70.0, 0.3, 7.0)
            .add(Attributes.FLYING_SPEED, 0.7)
            .add(Attributes.SCALE, 2.6);
    }

    @Override
    public SummonKind kind() {
        return SummonKind.NUE;
    }

    @Override
    protected int fxColor() {
        return 0x2A2A3A;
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
        this.goalSelector.addGoal(2, new DiveGoal());
        this.goalSelector.addGoal(5, new com.jjkfruits.summons.goal.FollowOwnerGoal(this, 1.2, 5.0, 3.0));
        this.goalSelector.addGoal(7, new HoverGoal());
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    // ---- riding -------------------------------------------------------------------------------------------------

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (isOwnedBy(player) && !player.isSecondaryUseActive() && !isVehicle()) {
            if (!level().isClientSide()) {
                player.startRiding(this);
                setTarget(null);
                this.divePhase = 0;
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && isOwnedBy(passenger);
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p && isOwnedBy(p) ? p : null;
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (passenger instanceof ServerPlayer p && !level().isClientSide()) {
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0, false, false));
        }
    }

    @Override
    protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
        float strafe = controller.xxa;
        float forward = 0.0F;
        float up = 0.0F;
        if (controller.zza != 0.0F) {
            float pitch = controller.getXRot() * (float) (Math.PI / 180.0);
            forward = Mth.cos(pitch);
            up = -Mth.sin(pitch);
            if (controller.zza < 0.0F) {
                forward *= -0.5F;
                up *= -0.5F;
            }
        }
        if (controller.isJumping()) {
            up += 0.7F;
        }
        return new Vec3(strafe * 0.8F, up, forward);
    }

    @Override
    protected void tickRidden(Player controller, Vec3 riddenInput) {
        super.tickRidden(controller, riddenInput);
        Vec2 rot = new Vec2(controller.getXRot() * 0.5F, controller.getYRot());
        float yaw = getYRot();
        yaw += Mth.wrapDegrees(rot.y - yaw) * 0.12F;
        setRot(yaw, rot.x);
        this.yRotO = this.yBodyRot = this.yHeadRot = yaw;
        getNavigation().stop();
    }

    @Override
    protected float getRiddenSpeed(Player controller) {
        return RIDE_SPEED;
    }

    @Override
    public void travel(Vec3 input) {
        if (getControllingPassenger() != null) {
            travelFlying(input, RIDE_SPEED, RIDE_SPEED, RIDE_SPEED);
        } else {
            super.travel(input);
        }
    }

    @Override
    protected void summonTick(ServerLevel level, ServerPlayer owner) {
        if (this.diveCooldown > 0) {
            this.diveCooldown--;
        }
        if (this.tickCount % 4 == 0) {
            FX.point(level, ParticleTypes.ELECTRIC_SPARK, position().add((this.random.nextDouble() - 0.5) * getBbWidth(), this.random.nextDouble() * getBbHeight(), (this.random.nextDouble() - 0.5) * getBbWidth()));
        }
    }

    // ---- combat ---------------------------------------------------------------------------------------------------

    private class DiveGoal extends Goal {
        private Vec3 aim = Vec3.ZERO;

        DiveGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = getTarget();
            return t != null && t.isAlive() && getControllingPassenger() == null && distanceToSqr(t) < 48.0 * 48.0;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            divePhase = 0;
            phaseTicks = 0;
        }

        @Override
        public void stop() {
            divePhase = 0;
            getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) {
                return;
            }
            ServerLevel level = getServerLevel(Nue.this);
            phaseTicks++;
            Vec3 center = t.position().add(0, t.getBbHeight() * 0.5, 0);
            switch (divePhase) {
                case 0 -> { // circle above
                    orbit += 0.07;
                    Vec3 want = t.position().add(Math.cos(orbit) * 7.0, 8.0 + Math.sin(orbit * 0.5), Math.sin(orbit) * 7.0);
                    getMoveControl().setWantedPosition(want.x, want.y, want.z, 1.3);
                    getLookControl().setLookAt(t, 30.0F, 30.0F);
                    boolean above = getY() > t.getY() + 4.5;
                    if (diveCooldown <= 0 && above && phaseTicks > 25 && hasLineOfSight(t)) {
                        divePhase = 1;
                        phaseTicks = 0;
                        playSound(SoundEvents.PHANTOM_SWOOP, 2.0F, 0.6F);
                    }
                }
                case 1 -> { // dive
                    Vec3 dir = center.subtract(position().add(0, getBbHeight() * 0.3, 0));
                    double dist = dir.length();
                    Vec3 vel = dir.normalize().scale(Math.min(1.5, 0.7 + phaseTicks * 0.1));
                    setDeltaMovement(vel);
                    hurtMarked = true;
                    faceTowards(center, 40.0F);
                    setXRot(Mth.clamp((float) (-Math.atan2(dir.y, Math.hypot(dir.x, dir.z)) * 180.0 / Math.PI), -60.0F, 60.0F));
                    FX.line(level, FX.dust(0xFFF7B0, 0.9F), position().add(0, getBbHeight() * 0.4, 0), position().subtract(vel.scale(2.0)).add(0, getBbHeight() * 0.4, 0), 0.4);
                    if (dist < 2.2 + getBbWidth() * 0.4 || phaseTicks > 28 || horizontalCollision || verticalCollision) {
                        strike(level, center, t);
                        divePhase = 2;
                        phaseTicks = 0;
                    }
                }
                default -> { // pull up
                    Vec3 away = position().subtract(center);
                    Vec3 flat = new Vec3(away.x, 0, away.z);
                    flat = flat.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : flat.normalize();
                    getMoveControl().setWantedPosition(getX() + flat.x * 6.0, t.getY() + 8.0, getZ() + flat.z * 6.0, 1.4);
                    if (phaseTicks > 14) {
                        divePhase = 0;
                        phaseTicks = 0;
                        diveCooldown = 45 + random.nextInt(30);
                    }
                }
            }
        }
    }

    private void strike(ServerLevel level, Vec3 impact, LivingEntity main) {
        zap(level, impact, main, 1.0F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(impact, impact).inflate(3.5), this::isValidFoe)) {
            if (e != main) {
                zap(level, e.position().add(0, e.getBbHeight() * 0.5, 0), e, 0.6F);
            }
        }
        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, impact, 60, 0.9, 0.35);
        FX.burst(level, ParticleTypes.CRIT, impact, 20, 0.6, 0.3);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.NEUTRAL, 1.0F, 1.4F);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.NEUTRAL, 1.2F, 1.0F);
        FX.shakeAround(level, impact, 14, 0.4F, 8);
    }

    private void zap(ServerLevel level, Vec3 at, LivingEntity e, float mult) {
        e.hurtServer(level, level.damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * mult);
        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 70, 2), this);
        // jagged bolt from the sky
        Vec3 from = at.add(0, 7, 0);
        Vec3 prev = from;
        for (int i = 1; i <= 7; i++) {
            Vec3 p = from.add((this.random.nextDouble() - 0.5) * 1.3, -i * 1.0, (this.random.nextDouble() - 0.5) * 1.3);
            if (i == 7) {
                p = at;
            }
            FX.line(level, FX.dust(0xDDF4FF, 1.0F), prev, p, 0.3);
            FX.line(level, FX.dust(0xFFEE55, 0.6F), prev, p, 0.6);
            prev = p;
        }
        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, at, 16, 0.4, 0.2);
    }

    /** Idle: hover near the owner at a gentle height instead of sinking. */
    private class HoverGoal extends Goal {
        HoverGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return getControllingPassenger() == null && getTarget() == null;
        }

        @Override
        public void tick() {
            ServerPlayer owner = getOwner();
            if (owner != null && getNavigation().isDone() && random.nextInt(25) == 0) {
                double a = random.nextDouble() * Math.PI * 2;
                getMoveControl().setWantedPosition(owner.getX() + Math.cos(a) * 4.0, owner.getY() + 2.5 + random.nextDouble() * 1.5, owner.getZ() + Math.sin(a) * 4.0, 0.8);
            }
        }
    }
}
