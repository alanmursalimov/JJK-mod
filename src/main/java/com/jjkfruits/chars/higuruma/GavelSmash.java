package com.jjkfruits.chars.higuruma;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Higuruma's giant gavel, conjured over the target by the Gavel technique: it rears back, slams down on the spot this
 * entity stands on (facing along its yaw, away from the caster) and fades. The hit itself is dealt on the server
 * when the head lands ({@link #IMPACT_TICK}). Purely visual otherwise: no collision, never saved.
 */
public class GavelSmash extends Entity {
    /** Ticks: wind-up until {@link #WINDUP_TICK}, slam lands at {@link #IMPACT_TICK}, gone at {@link #LIFE}. */
    public static final int WINDUP_TICK = 3;
    public static final int IMPACT_TICK = 6;
    public static final int LIFE = 20;

    /** Server only. */
    @Nullable
    ServerPlayer owner;
    @Nullable
    LivingEntity target;

    public GavelSmash(EntityType<? extends GavelSmash> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        setNoGravity(true);
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            if (this.tickCount == IMPACT_TICK) {
                if (this.owner != null && this.owner.isAlive() && !this.owner.isRemoved() && this.owner.level() == level) {
                    HigurumaTechniques.gavelImpact(level, this.owner, this.target, position());
                }
            }
            if (this.tickCount >= LIFE) {
                discard();
            }
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    protected boolean couldAcceptPassenger() {
        return false;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public void push(Entity entity) {
    }
}
