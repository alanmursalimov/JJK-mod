package com.jjkfruits.summons.entity;

import com.jjkfruits.core.CursedPowers;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Max Elephant: huge, slow and tanky. Sprays a water torrent from its trunk (cone: damage, knockback, puts out
 * fires) and drops its whole weight on enemies (stomp / leap shockwave).
 */
public class MaxElephant extends SummonBase {
    public static final int IDLE = 0;
    public static final int WATER = 1;
    public static final int REAR = 2;
    public static final int LEAP = 3;

    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(MaxElephant.class, EntityDataSerializers.INT);
    private static final int WATER_TICKS = 55;
    private static final double WATER_RANGE = 14.0;

    private int stateTicks;
    private int waterCd = 40;
    private int stompCd = 60;
    private int leapCd = 100;
    private int meleeCd;
    private Vec3 aim = Vec3.ZERO;

    public MaxElephant(EntityType<? extends MaxElephant> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseAttributes(200.0, 0.26, 12.0)
            .add(Attributes.ARMOR, 8.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
            .add(Attributes.SCALE, 2.2);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, IDLE);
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
        return SummonKind.MAX_ELEPHANT;
    }

    @Override
    protected int fxColor() {
        return 0x1A1A24;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(3, new net.minecraft.world.entity.ai.goal.Goal() {
            {
                setFlags(java.util.EnumSet.of(Flag.MOVE));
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
                if (t != null && distanceTo(t) > 3.4 + getBbWidth() * 0.25) {
                    getNavigation().moveTo(t, 1.0);
                } else {
                    getNavigation().stop();
                }
                if (t != null) {
                    getLookControl().setLookAt(t, 20.0F, 20.0F);
                }
            }
        });
        this.goalSelector.addGoal(5, new com.jjkfruits.summons.goal.FollowOwnerGoal(this, 1.0, 6.0, 3.5));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void summonTick(ServerLevel level, ServerPlayer owner) {
        this.stateTicks++;
        if (this.waterCd > 0) {
            this.waterCd--;
        }
        if (this.stompCd > 0) {
            this.stompCd--;
        }
        if (this.leapCd > 0) {
            this.leapCd--;
        }
        if (this.meleeCd > 0) {
            this.meleeCd--;
        }
        LivingEntity target = getTarget();
        switch (getState()) {
            case WATER -> tickWater(level, target);
            case REAR -> tickRear(level);
            case LEAP -> tickLeap(level, target);
            default -> tickIdle(level, target);
        }
    }

    private void tickIdle(ServerLevel level, LivingEntity target) {
        if (target == null) {
            return;
        }
        double dist = distanceTo(target);
        int near = countFoes(level, 5.0 + getBbWidth() * 0.5);
        if (this.stompCd <= 0 && near > 0) {
            setState(REAR);
            getNavigation().stop();
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 1.4F, 0.5F);
            return;
        }
        if (this.waterCd <= 0 && dist >= 4.5 && dist <= WATER_RANGE - 1.0 && hasLineOfSight(target)) {
            setState(WATER);
            getNavigation().stop();
            this.aim = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(trunk()).normalize();
            return;
        }
        if (this.leapCd <= 0 && dist >= 6.5 && dist <= 13.0 && onGround()) {
            setState(LEAP);
            getNavigation().stop();
            Vec3 flat = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
            Vec3 h = flat.normalize().scale(Math.min(0.55, 0.12 + flat.length() * 0.045));
            setDeltaMovement(h.x, 0.72, h.z);
            hurtMarked = true;
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 1.2F, 0.7F);
            return;
        }
        if (dist < 3.8 + getBbWidth() * 0.25 && this.meleeCd <= 0) {
            this.meleeCd = 28;
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            if (doHurtTarget(level, target)) {
                target.push(0, 0.5, 0);
            }
        }
    }

    private int countFoes(ServerLevel level, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 1.0, radius), this::isValidFoe).size();
    }

    // ---- water torrent --------------------------------------------------------------------------------------------

    private Vec3 trunk() {
        Vec3 fwd = Vec3.directionFromRotation(0, this.yBodyRot);
        return position().add(0, getBbHeight() * 0.5, 0).add(fwd.scale(getBbWidth() * 0.95));
    }

    private void tickWater(ServerLevel level, LivingEntity target) {
        if (target == null || !target.isAlive() || this.stateTicks > WATER_TICKS) {
            this.waterCd = 130;
            setState(IDLE);
            return;
        }
        getNavigation().stop();
        Vec3 origin = trunk();
        Vec3 want = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(origin).normalize();
        this.aim = this.aim.scale(0.82).add(want.scale(0.18)).normalize();
        faceTowards(target.position(), 12.0F);
        // wind-up roar, then the torrent
        if (this.stateTicks < 8) {
            FX.burst(level, FX.dust(0x9CC8FF, 1.0F), origin, 4, 0.2, 0.0);
            return;
        }
        Vec3 dir = this.aim;
        for (int i = 0; i < 14; i++) {
            double d = 0.8 + this.random.nextDouble() * (WATER_RANGE - 1.0);
            double spread = 0.12 + d * 0.07;
            Vec3 p = origin.add(dir.scale(d)).add(this.random.nextGaussian() * spread * 0.6, this.random.nextGaussian() * spread * 0.6, this.random.nextGaussian() * spread * 0.6);
            FX.point(level, this.random.nextInt(3) == 0 ? FX.dust(0xFFFFFF, 1.1F) : FX.dust(0x5FA8FF, 1.4F), p);
            if (i % 3 == 0) {
                FX.point(level, ParticleTypes.SPLASH, p);
            }
        }
        FX.point(level, ParticleTypes.FALLING_WATER, origin.add(dir.scale(WATER_RANGE * 0.7)));
        if (this.stateTicks % 6 == 0) {
            level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, 1.2F, 0.8F + this.random.nextFloat() * 0.3F);
        }
        extinguishBlocks(level, origin, dir);
        AABB box = new AABB(origin, origin.add(dir.scale(WATER_RANGE))).inflate(2.5);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive())) {
            Vec3 v = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(origin);
            double len = v.length();
            if (len > WATER_RANGE || (len > 1.5 && v.normalize().dot(dir) < 0.9)) {
                continue;
            }
            if (e.isOnFire()) {
                e.clearFire();
            }
            if (!isValidFoe(e)) {
                continue;
            }
            e.push(dir.x * 0.22, 0.05, dir.z * 0.22);
            e.hurtMarked = true;
            if (this.stateTicks % 4 == 0) {
                e.hurtServer(level, level.damageSources().mobAttack(this), 4.0F);
                e.setDeltaMovement(e.getDeltaMovement().add(dir.x * 0.7, 0.25, dir.z * 0.7));
                e.hurtMarked = true;
            }
        }
    }

    private void extinguishBlocks(ServerLevel level, Vec3 origin, Vec3 dir) {
        for (int i = 0; i < 6; i++) {
            double d = 1.0 + this.random.nextDouble() * (WATER_RANGE - 2.0);
            double spread = 0.4 + d * 0.12;
            Vec3 p = origin.add(dir.scale(d)).add((this.random.nextDouble() - 0.5) * spread * 2, (this.random.nextDouble() - 0.5) * spread * 2, (this.random.nextDouble() - 0.5) * spread * 2);
            BlockPos pos = BlockPos.containing(p);
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.FIRE) && CursedPowers.canTechniqueBreak(level, pos, state, false)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.4F);
                FX.burst(level, ParticleTypes.CLOUD, Vec3.atCenterOf(pos), 4, 0.2, 0.02);
            }
        }
    }

    // ---- weight drop ------------------------------------------------------------------------------------------------

    private void tickRear(ServerLevel level) {
        getNavigation().stop();
        LivingEntity t = getTarget();
        if (t != null) {
            faceTowards(t.position(), 20.0F);
        }
        if (this.stateTicks < 18) {
            if (this.stateTicks % 4 == 0) {
                FX.burst(level, ParticleTypes.CLOUD, position().add(0, 0.2, 0), 4, getBbWidth() * 0.4, 0.02);
            }
            return;
        }
        shockwave(level, 7.5, 14.0F);
        this.stompCd = 110;
        setState(IDLE);
    }

    private void tickLeap(ServerLevel level, LivingEntity target) {
        if (target != null) {
            faceTowards(target.position(), 25.0F);
        }
        if (this.stateTicks > 6 && (onGround() || this.stateTicks > 50)) {
            shockwave(level, 8.0, 16.0F);
            this.leapCd = 200;
            this.stompCd = Math.max(this.stompCd, 40);
            setState(IDLE);
        }
    }

    private void shockwave(ServerLevel level, double radius, float damage) {
        Vec3 c = position();
        BlockState ground = level.getBlockState(blockPosition().below());
        if (ground.isAir()) {
            ground = Blocks.STONE.defaultBlockState();
        }
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 1.6F, 0.6F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.NEUTRAL, 1.5F, 0.4F);
        for (int r = 1; r <= 4; r++) {
            FX.ring(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), c.add(0, 0.15, 0), radius * r / 4.0, 14 + r * 8);
        }
        FX.ring(level, ParticleTypes.CLOUD, c.add(0, 0.3, 0), radius * 0.7, 40);
        FX.burst(level, ParticleTypes.EXPLOSION, c.add(0, 0.5, 0), 3, 1.2, 0.0);
        FX.shakeAround(level, c, 30, 0.9F, 16);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 3.0, radius), this::isValidFoe)) {
            double dist = Math.max(0.5, e.distanceTo(this));
            if (dist > radius) {
                continue;
            }
            float dmg = (float) (damage * (1.0 - 0.45 * dist / radius));
            e.hurtServer(level, level.damageSources().mobAttack(this), dmg);
            Vec3 away = new Vec3(e.getX() - getX(), 0, e.getZ() - getZ());
            away = away.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : away.normalize();
            double kb = 1.1 * (1.0 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            e.setDeltaMovement(away.x * kb, 0.55, away.z * kb);
            e.hurtMarked = true;
        }
    }
}
