package com.jjkfruits.boss;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A darning needle: hangs in the air pointing at somebody, holds still for a moment, then flies. The server moves it. */
public class NuiNeedle extends Projectile {
    /** It stops following this long before it flies: time to step aside. */
    private static final int LOCK = 9;
    private static final double SPEED = 1.25;

    private @Nullable LivingEntity victim;
    private Vec3 offset = Vec3.ZERO;
    private Vec3 aim = Vec3.ZERO;
    private int hold;

    public NuiNeedle(EntityType<? extends NuiNeedle> type, Level level) {
        super(type, level);
    }

    static void hang(ServerLevel level, Nui from, LivingEntity victim, Vec3 offset, int hold) {
        NuiNeedle needle = new NuiNeedle(BossContent.NUI_NEEDLE.get(), level);
        needle.setOwner(from);
        needle.victim = victim;
        needle.offset = offset;
        needle.hold = hold;
        needle.setPos(victim.position().add(offset));
        needle.point(victim);
        level.addFreshEntity(needle);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && entity instanceof LivingEntity target && this.getOwner() instanceof Nui nui && nui.isPrey(target);
    }

    private void point(LivingEntity at) {
        this.aim = at.position().add(0, at.getBbHeight() * 0.55, 0).subtract(this.position()).normalize();
        this.setXRot((float) (Mth.atan2(this.aim.y, this.aim.horizontalDistance()) * Mth.RAD_TO_DEG));
        this.setYRot((float) (Mth.atan2(this.aim.x, this.aim.z) * Mth.RAD_TO_DEG));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (!(this.getOwner() instanceof Nui nui) || !nui.isAlive() || this.tickCount > this.hold + 40) {
            this.snap(level);
            return;
        }
        if (this.tickCount < this.hold) {
            if (this.tickCount < this.hold - LOCK && this.victim != null && this.victim.isAlive()) {
                this.setPos(this.position().lerp(this.victim.position().add(this.offset), 0.35));
                this.point(this.victim);
            }
            return;
        }
        if (this.tickCount == this.hold) {
            this.setDeltaMovement(this.aim.scale(SPEED));
            this.playSound(SoundEvents.CROSSBOW_SHOOT, 0.7F, 1.8F);
        }
        // Read the motion again: Infinity slows needles down.
        Vec3 motion = this.getDeltaMovement();
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity target) {
            nui.hit(target, 5.0F, 0.2, 0.0);
            this.snap(level);
        } else if (hit.getType() == HitResult.Type.BLOCK) {
            this.snap(level);
        } else {
            this.setPos(this.position().add(motion));
        }
    }

    private void snap(ServerLevel level) {
        FX.burst(level, ParticleTypes.CRIT, this.position(), 5, 0.1, 0.1);
        this.playSound(SoundEvents.CROSSBOW_HIT, 0.6F, 1.9F);
        this.discard();
    }
}
