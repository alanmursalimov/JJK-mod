package com.jjkfruits.boss;

import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A lump of slag from Suzugama's belly. It flies in a high arc; a ring on the ground shows where it will burst. */
public class Ember extends Projectile {
    private static final double GRAVITY = 0.06;
    private static final int FLIGHT = 28;
    private static final double RADIUS = 1.9;

    private Vec3 landing = Vec3.ZERO;

    public Ember(EntityType<? extends Ember> type, Level level) {
        super(type, level);
    }

    static void lob(ServerLevel level, Suzugama from, Vec3 hand, Vec3 landing) {
        Ember ember = new Ember(BossContent.EMBER.get(), level);
        ember.setOwner(from);
        ember.setPos(hand);
        ember.landing = landing;
        Vec3 d = landing.subtract(hand);
        ember.setDeltaMovement(d.x / FLIGHT, d.y / FLIGHT + GRAVITY * (FLIGHT - 1) / 2.0, d.z / FLIGHT);
        level.addFreshEntity(ember);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && entity instanceof LivingEntity target && this.getOwner() instanceof Suzugama boss && boss.isPrey(target);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS || this.tickCount > FLIGHT + 30 || !(this.getOwner() instanceof Suzugama)) {
                this.burst(level, hit.getType() == HitResult.Type.MISS ? this.position() : hit.getLocation());
                return;
            }
            if (this.tickCount % 3 == 0) {
                FX.ring(level, FX.dust(0xFF5A14, 0.9F), this.landing.add(0, 0.12, 0), RADIUS, 14);
            }
        } else {
            this.level().addParticle(ParticleTypes.FLAME, this.getX(), this.getY() + 0.2, this.getZ(), 0, 0.01, 0);
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.3, this.getZ(), 0, 0.02, 0);
        }
        this.setPos(this.position().add(this.getDeltaMovement()));
        this.applyGravity();
    }

    private void burst(ServerLevel level, Vec3 at) {
        FX.burst(level, ParticleTypes.EXPLOSION, at, 1, 0, 0);
        FX.burst(level, ParticleTypes.LAVA, at, 10, 0.3, 0);
        FX.explode(level, ParticleTypes.FLAME, at.add(0, 0.2, 0), 16, 0.14);
        this.playSound(SoundEvents.FIRECHARGE_USE, 1.2F, 0.6F);
        if (this.getOwner() instanceof Suzugama boss && boss.isAlive()) {
            for (LivingEntity e : boss.prey(at, RADIUS, 2.0)) {
                if (boss.hit(e, 6.0F, 0.0, 0.1)) {
                    e.igniteForSeconds(2.0F);
                }
            }
            boss.burn(level, at, 50);
        }
        this.discard();
    }
}
