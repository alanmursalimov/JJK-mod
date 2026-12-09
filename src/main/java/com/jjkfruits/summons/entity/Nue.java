package com.jjkfruits.summons.entity;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * Nue: a huge owl-like bird of lightning. The owner can ride it (right-click; look to steer, jump to climb, look down
 * and move forward to dive, sneak to get off).
 *
 * Electricity:
 * - ridden: every 2 s Nue discharges a lightning arc into the enemy the rider looks at (16 blocks), or into whatever
 *   the rider just hit / whatever just hurt the rider.
 * - not ridden: it circles above its target and dive-bombs it, discharging on impact (arcs into everything around);
 *   between dives it also shoots arcs at targets within 16 blocks, so it always fights even when a dive cannot start.
 *
 * Why the old shock never showed: a ridden Nue had no attack at all, and an unridden one flew with the vanilla
 * fixed air acceleration (0.02, the FLYING_SPEED attribute is ignored there), so it rarely reached the orbit
 * point it needed before a dive could start.
 */
public class Nue extends SummonBase {
    private static final float RIDE_SPEED = 0.085F;
    /** Arc reach (blocks). */
    public static final double ZAP_RANGE = 16.0;
    private static final int RIDDEN_ZAP_COOLDOWN = 40;
    private static final int FREE_ZAP_COOLDOWN = 50;

    private static final EntityDataAccessor<Boolean> DATA_DIVING = SynchedEntityData.defineId(Nue.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_ZAP = SynchedEntityData.defineId(Nue.class, EntityDataSerializers.INT);

    private int divePhase;
    private int phaseTicks;
    private int diveCooldown = 30;
    private int zapCooldown = 20;
    private double orbit;

    // ---- client animation (smoothed per tick, read by the renderer) ----
    public float flapAmount;
    public float flapAmountO;
    public float diveAmount;
    public float diveAmountO;
    public float flapPhase;
    public float flapPhaseO;
    public float zapAmount;
    public float zapAmountO;
    private int lastZapSeen;

    public Nue(EntityType<? extends Nue> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseAttributes(70.0, 0.3, 7.0)
            .add(Attributes.FLYING_SPEED, 0.45)
            .add(Attributes.SCALE, 1.8);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DIVING, false);
        builder.define(DATA_ZAP, 0);
    }

    public boolean isDiving() {
        return this.entityData.get(DATA_DIVING);
    }

    @Override
    public SummonKind kind() {
        return SummonKind.NUE;
    }

    @Override
    protected int fxColor() {
        return 0xC8CCD8;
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

    /** Vanilla gives every unridden mob a fixed 0.02 air acceleration; use the FLYING_SPEED attribute instead. */
    @Override
    protected float getFlyingSpeed() {
        if (getControllingPassenger() == null) {
            return getSpeed() * 0.1F;
        }
        return super.getFlyingSpeed();
    }

    // ---- riding -------------------------------------------------------------------------------------------------

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (isOwnedBy(player) && !player.isSecondaryUseActive() && !isVehicle()) {
            if (!level().isClientSide()) {
                player.startRiding(this);
                setTarget(null);
                this.divePhase = 0;
                this.entityData.set(DATA_DIVING, false);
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
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        // sit on the back, between the wings
        return new Vec3(0.0, dimensions.height() * 0.92, 0.0);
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

    // ---- ticking ------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            clientAnimTick();
        }
    }

    private void clientAnimTick() {
        this.flapAmountO = this.flapAmount;
        this.diveAmountO = this.diveAmount;
        this.flapPhaseO = this.flapPhase;
        this.zapAmountO = this.zapAmount;
        double dy = getY() - this.yo;
        double dh = Math.hypot(getX() - this.xo, getZ() - this.zo);
        boolean diving = isDiving() || dy < -0.28;
        float flapWant;
        if (diving) {
            flapWant = 0.0F;
        } else if (dy > 0.03) {
            flapWant = 1.0F; // climbing: big fast beats
        } else if (onGround()) {
            flapWant = 0.25F;
        } else {
            flapWant = dh > 0.3 ? 0.35F : 0.12F; // gliding
        }
        this.flapAmount += (flapWant - this.flapAmount) * 0.15F;
        this.diveAmount += ((diving ? 1.0F : 0.0F) - this.diveAmount) * 0.2F;
        this.flapPhase += 0.1F + this.flapAmount * 0.5F;
        int zap = this.entityData.get(DATA_ZAP);
        if (zap != this.lastZapSeen) {
            this.lastZapSeen = zap;
            this.zapAmount = 1.0F;
        } else {
            this.zapAmount = Math.max(0.0F, this.zapAmount - 0.08F);
        }
    }

    @Override
    protected void summonTick(ServerLevel level, ServerPlayer owner) {
        if (this.diveCooldown > 0) {
            this.diveCooldown--;
        }
        if (this.zapCooldown > 0) {
            this.zapCooldown--;
        }
        if (this.tickCount % 3 == 0) {
            FX.point(level, ParticleTypes.ELECTRIC_SPARK, position().add((this.random.nextDouble() - 0.5) * getBbWidth() * 2.5,
                this.random.nextDouble() * getBbHeight() * 1.3, (this.random.nextDouble() - 0.5) * getBbWidth() * 2.5));
        }
        LivingEntity rider = getControllingPassenger();
        if (rider instanceof ServerPlayer p) {
            if (isDiving()) {
                this.entityData.set(DATA_DIVING, false);
            }
            if (this.zapCooldown <= 0) {
                LivingEntity t = riderTarget(level, p);
                if (t != null) {
                    discharge(level, t, 1.0F);
                    this.zapCooldown = RIDDEN_ZAP_COOLDOWN;
                }
            }
        } else if (this.divePhase == 0 && this.zapCooldown <= 0) {
            // between dives: arc into the target when it is close enough
            LivingEntity t = getTarget();
            if (t != null && isValidFoe(t) && distanceToSqr(t) < ZAP_RANGE * ZAP_RANGE && hasLineOfSight(t)) {
                discharge(level, t, 0.8F);
                this.zapCooldown = FREE_ZAP_COOLDOWN;
            }
        }
    }

    /**
     * Ridden: the enemy the rider looks at (16 blocks), else what the rider just hit, else what just hurt the rider.
     * Looking only picks fights with monsters, players and things already in a fight with the rider, so a glance at
     * a villager or a cow never fries it.
     */
    private @Nullable LivingEntity riderTarget(ServerLevel level, ServerPlayer rider) {
        LivingEntity hitRecently = rider.getLastHurtMob();
        boolean hitOk = isValidFoe(hitRecently) && rider.tickCount - rider.getLastHurtMobTimestamp() < 60;
        LivingEntity hurtBy = rider.getLastHurtByMob();
        boolean hurtOk = isValidFoe(hurtBy) && rider.tickCount - rider.getLastHurtByMobTimestamp() < 100;

        Vec3 eye = rider.getEyePosition();
        Vec3 end = eye.add(rider.getLookAngle().scale(ZAP_RANGE + 2.0));
        BlockHitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, rider));
        Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(rider, eye, stop, new AABB(eye, stop).inflate(1.5),
            e -> e instanceof LivingEntity && e != this && e.isAlive() && !e.isSpectator(), eye.distanceToSqr(stop));
        if (hit != null && hit.getEntity() instanceof LivingEntity looked && isValidFoe(looked) && inZapRange(looked)) {
            boolean fair = looked instanceof Enemy || looked instanceof Player || looked == getTarget()
                || (hitOk && looked == hitRecently) || (hurtOk && looked == hurtBy)
                || (looked instanceof Mob m && m.getTarget() == rider);
            if (fair) {
                return looked;
            }
        }
        if (hitOk && inZapRange(hitRecently)) {
            return hitRecently;
        }
        if (hurtOk && inZapRange(hurtBy)) {
            return hurtBy;
        }
        return null;
    }

    private boolean inZapRange(LivingEntity e) {
        return distanceToSqr(e) < ZAP_RANGE * ZAP_RANGE && hasLineOfSight(e);
    }

    /** Where arcs leave the bird: between the talons. */
    private Vec3 arcOrigin() {
        return position().add(0, getBbHeight() * 0.25, 0);
    }

    /** A lightning arc from Nue into one target: zig-zag bolt, sparks, flash, crack of thunder, damage and stun. */
    public void discharge(ServerLevel level, LivingEntity target, float damageMult) {
        Vec3 to = target.position().add(0, target.getBbHeight() * 0.55, 0);
        lightningArc(level, arcOrigin(), to, this.random, true);
        shock(level, target, damageMult);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.NEUTRAL, 1.6F, 1.5F + this.random.nextFloat() * 0.3F);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.NEUTRAL, 0.7F, 1.8F);
        this.entityData.set(DATA_ZAP, this.entityData.get(DATA_ZAP) + 1);
        if (getControllingPassenger() == null) {
            faceTowards(to, 60.0F);
        }
    }

    private void shock(ServerLevel level, LivingEntity e, float mult) {
        e.hurtServer(level, level.damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * mult);
        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 3), this);
        e.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 60, 1), this);
        if (e instanceof Mob m && !(e instanceof SummonBase)) {
            // stunned: the current movement is cut off
            m.getNavigation().stop();
        }
        e.setDeltaMovement(e.getDeltaMovement().multiply(0.2, 0.5, 0.2));
        e.hurtMarked = true;
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, c, 30, Math.max(0.3, e.getBbWidth() * 0.6), 0.25);
        FX.burst(level, FX.dust(0xBFE9FF, 0.8F), c, 14, Math.max(0.3, e.getBbWidth() * 0.5), 0.02);
        FX.burst(level, ColorParticleOption.create(ParticleTypes.FLASH, 0xCFEFFF), c, 1, 0, 0);
    }

    /**
     * Jagged lightning between two points: a bright core with a pale-blue halo, sparks at the kinks and a couple of
     * short forks. Server-side particles (forced, visible from far away).
     */
    public static void lightningArc(ServerLevel level, Vec3 from, Vec3 to, RandomSource r, boolean forks) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 0.2) {
            return;
        }
        Vec3 dir = d.scale(1.0 / len);
        Vec3 side = Math.abs(dir.y) < 0.95 ? dir.cross(new Vec3(0, 1, 0)).normalize() : dir.cross(new Vec3(1, 0, 0)).normalize();
        Vec3 up = dir.cross(side).normalize();
        int segs = Math.max(4, (int) (len / 0.9));
        double jitter = Math.min(0.9, 0.25 + len * 0.05);
        Vec3 prev = from;
        for (int i = 1; i <= segs; i++) {
            double t = (double) i / segs;
            Vec3 p = from.add(d.scale(t));
            if (i < segs) {
                double taper = Math.sin(t * Math.PI);
                p = p.add(side.scale((r.nextDouble() - 0.5) * 2 * jitter * taper)).add(up.scale((r.nextDouble() - 0.5) * 2 * jitter * taper));
            }
            FX.line(level, FX.dust(0xFFFFFF, 0.7F), prev, p, 0.12);
            FX.line(level, FX.dust(0x7FD4FF, 1.3F), prev, p, 0.3);
            if (r.nextInt(2) == 0) {
                FX.point(level, ParticleTypes.ELECTRIC_SPARK, p);
            }
            if (forks && i < segs && r.nextInt(3) == 0) {
                Vec3 f = p;
                Vec3 fdir = dir.add(side.scale((r.nextDouble() - 0.5) * 2.4)).add(up.scale((r.nextDouble() - 0.5) * 2.4)).normalize();
                for (int k = 0; k < 2; k++) {
                    Vec3 n = f.add(fdir.scale(0.6 + r.nextDouble() * 0.5)).add((r.nextDouble() - 0.5) * 0.4, (r.nextDouble() - 0.5) * 0.4, (r.nextDouble() - 0.5) * 0.4);
                    FX.line(level, FX.dust(0xDDF4FF, 0.5F), f, n, 0.14);
                    f = n;
                }
            }
            prev = p;
        }
        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, to, 12, 0.3, 0.3);
    }

    // ---- free combat: dive-bomb ---------------------------------------------------------------------------------

    private class DiveGoal extends Goal {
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
            entityData.set(DATA_DIVING, false);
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
                    orbit += 0.045;
                    Vec3 want = t.position().add(Math.cos(orbit) * 6.0, 7.0 + Math.sin(orbit * 0.5), Math.sin(orbit) * 6.0);
                    getMoveControl().setWantedPosition(want.x, want.y, want.z, 1.6);
                    getLookControl().setLookAt(t, 30.0F, 30.0F);
                    boolean above = getY() > t.getY() + 3.0;
                    // dive once high enough, or after a while anyway (low ceilings, caves)
                    if (diveCooldown <= 0 && hasLineOfSight(t) && ((above && phaseTicks > 15) || phaseTicks > 90)) {
                        divePhase = 1;
                        phaseTicks = 0;
                        entityData.set(DATA_DIVING, true);
                        getMoveControl().setWantedPosition(center.x, center.y, center.z, 0.1);
                        playSound(SoundEvents.PHANTOM_SWOOP, 2.0F, 0.5F);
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
                    Vec3 mid = position().add(0, getBbHeight() * 0.4, 0);
                    FX.line(level, FX.dust(0xE6F6FF, 1.0F), mid, mid.subtract(vel.scale(2.0)), 0.35);
                    if (phaseTicks % 2 == 0) {
                        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, mid, 6, 0.5, 0.1);
                    }
                    if (dist < 2.2 + getBbWidth() * 0.4 || phaseTicks > 28 || horizontalCollision || verticalCollision) {
                        strike(level, center, t);
                        divePhase = 2;
                        phaseTicks = 0;
                        entityData.set(DATA_DIVING, false);
                    }
                }
                default -> { // pull up
                    Vec3 away = position().subtract(center);
                    Vec3 flat = new Vec3(away.x, 0, away.z);
                    flat = flat.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : flat.normalize();
                    getMoveControl().setWantedPosition(getX() + flat.x * 6.0, t.getY() + 7.0, getZ() + flat.z * 6.0, 1.6);
                    if (phaseTicks > 14) {
                        divePhase = 0;
                        phaseTicks = 0;
                        diveCooldown = 40 + random.nextInt(25);
                    }
                }
            }
        }
    }

    /** Dive impact: a bolt from the sky onto the target, arcs into everything around, thunder. */
    private void strike(ServerLevel level, Vec3 impact, LivingEntity main) {
        skyBolt(level, impact);
        lightningArc(level, arcOrigin(), impact, this.random, true);
        shock(level, main, 1.3F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(impact, impact).inflate(4.0), this::isValidFoe)) {
            if (e != main) {
                lightningArc(level, impact, e.position().add(0, e.getBbHeight() * 0.5, 0), this.random, false);
                shock(level, e, 0.6F);
            }
        }
        FX.burst(level, ParticleTypes.ELECTRIC_SPARK, impact, 70, 1.0, 0.4);
        FX.ring(level, FX.dust(0x9FDCFF, 1.4F), new Vec3(impact.x, main.getY() + 0.1, impact.z), 3.0, 36);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.NEUTRAL, 2.0F, 1.2F);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.NEUTRAL, 1.4F, 1.0F);
        this.entityData.set(DATA_ZAP, this.entityData.get(DATA_ZAP) + 1);
        FX.shakeAround(level, impact, 14, 0.4F, 8);
    }

    /** Jagged bolt from 8 blocks above down onto a point. */
    private void skyBolt(ServerLevel level, Vec3 at) {
        Vec3 from = at.add((this.random.nextDouble() - 0.5) * 2.0, 8.0, (this.random.nextDouble() - 0.5) * 2.0);
        lightningArc(level, from, at, this.random, true);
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
