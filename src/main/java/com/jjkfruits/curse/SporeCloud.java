package com.jjkfruits.curse;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.util.FX;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** A moldling's spores: hang in the air for a few seconds and sicken its prey. Only particles; never saved. */
public class SporeCloud extends Entity {
    private static final int LIFE = 80;
    private static final int PULSE = 20;
    private static final float DAMAGE = 1.5F;

    private @Nullable CurseBase owner;
    private double radius = 2.0;

    public SporeCloud(EntityType<? extends SporeCloud> type, Level level) {
        super(type, level);
    }

    static void release(ServerLevel level, CurseBase owner, Vec3 at, double radius) {
        SporeCloud cloud = new SporeCloud(CurseContent.SPORE_CLOUD.get(), level);
        cloud.owner = owner;
        cloud.radius = radius;
        cloud.setPos(at);
        level.addFreshEntity(cloud);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.owner == null || this.tickCount > LIFE) {
            this.discard();
            return;
        }
        if (this.tickCount % 3 == 1) {
            FX.burst(level, FX.dust(0x8FA23A, 1.6F), this.position().add(0, 0.6, 0), 9, this.radius * 0.45, 0.0);
            FX.burst(level, FX.dust(0x4C5A2A, 1.1F), this.position().add(0, 0.3, 0), 5, this.radius * 0.5, 0.0);
        }
        if (this.tickCount % PULSE == 0) {
            for (LivingEntity e : Moves.prey(this.owner, this.position(), this.radius)) {
                if (e.hurtServer(level, this.damageSources().indirectMagic(this, this.owner), DAMAGE)) {
                    e.addEffect(new MobEffectInstance(MobEffects.POISON, 30, 0), this.owner);
                }
            }
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
