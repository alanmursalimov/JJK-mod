package com.jjkfruits.curse;

import com.jjkfruits.util.FX;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A mumbler's clot of chewed-up gossip: slow, arcing, sticky. */
public class CurseSpit extends Projectile {
    private static final float DAMAGE = 3.0F;
    private static final int LIFE = 80;

    public CurseSpit(EntityType<? extends CurseSpit> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        // Server: whatever the spitter may hit, so that a bound one can spit at other curses. The client only draws it.
        if (this.getOwner() instanceof CurseBase c && !this.level().isClientSide()) {
            return super.canHitEntity(entity) && entity instanceof LivingEntity target && c.isPrey(target);
        }
        return super.canHitEntity(entity) && !(entity instanceof CurseBase);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 movement = this.getDeltaMovement();
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS && !net.neoforged.neoforge.event.EventHooks.onProjectileImpact(this, hit)) {
            this.hitTargetOrDeflectSelf(hit);
        }
        if (this.isRemoved()) {
            return;
        }
        if (!this.level().isClientSide() && (this.tickCount > LIFE || this.isInWater())) {
            this.discard();
            return;
        }
        this.updateRotation();
        this.setPos(this.position().add(movement));
        this.setDeltaMovement(this.getDeltaMovement().scale(0.99));
        this.applyGravity();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        LivingEntity owner = this.getOwner() instanceof LivingEntity l ? l : null;
        if (this.level() instanceof ServerLevel level) {
            if (hit.getEntity().hurtServer(level, this.damageSources().mobProjectile(this, owner), DAMAGE) && hit.getEntity() instanceof LivingEntity target) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), owner);
            }
            this.splat(level);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (this.level() instanceof ServerLevel level) {
            this.splat(level);
        }
    }

    private void splat(ServerLevel level) {
        FX.burst(level, FX.dust(0x5A2F4E, 1.3F), this.position(), 14, 0.2, 0.0);
        this.playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.8F, 0.6F);
        this.discard();
    }
}
