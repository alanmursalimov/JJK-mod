package com.jjkfruits.summons.entity;

import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Mahito's Idle Transfiguration result: a grotesque, reshaped human that fights for its maker for two minutes and
 * then collapses into a heap of flesh.
 */
public class TransfiguredHuman extends SummonBase {
    public static final int LIFETIME = 2400;

    public TransfiguredHuman(EntityType<? extends TransfiguredHuman> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseAttributes(34.0, 0.3, 6.0).add(Attributes.ARMOR, 2.0);
    }

    /** Scale the monster after the victim it was made from (bigger mob, bigger human), and give it part of its toughness. */
    public void shapeAfter(LivingEntity victim) {
        double scale = Math.max(0.7, Math.min(2.0, victim.getBbHeight() / 1.9));
        var s = getAttribute(Attributes.SCALE);
        if (s != null) {
            s.setBaseValue(scale);
        }
        var h = getAttribute(Attributes.MAX_HEALTH);
        if (h != null) {
            h.setBaseValue(30.0 + Math.min(60.0, victim.getMaxHealth() * 0.6));
        }
        var d = getAttribute(Attributes.ATTACK_DAMAGE);
        if (d != null) {
            d.setBaseValue(5.0 + Math.min(8.0, victim.getMaxHealth() * 0.15));
        }
        setHealth(getMaxHealth());
        refreshDimensions();
    }

    @Override
    public SummonKind kind() {
        return SummonKind.TRANSFIGURED_HUMAN;
    }

    @Override
    protected int maxLifeTicks() {
        return LIFETIME;
    }

    @Override
    protected int fxColor() {
        return 0x6B4A5A;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, true));
        this.goalSelector.addGoal(5, new com.jjkfruits.summons.goal.FollowOwnerGoal(this, 1.2, 5.0, 2.5));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void summonTick(ServerLevel level, ServerPlayer owner) {
        int left = LIFETIME - this.tickCount;
        // the body starts to give way during the last seconds
        if (left < 120 && this.tickCount % 4 == 0) {
            FX.burst(level, FX.dust(fxColor(), 1.0F), position().add(0, getBbHeight() * 0.5, 0), 3, getBbWidth() * 0.4, 0.02);
            if (left < 40 && this.tickCount % 8 == 0) {
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.8F, 0.6F);
            }
        }
    }

    @Override
    protected void vanishFx() {
        if (level() instanceof ServerLevel level) {
            Vec3 c = position().add(0, getBbHeight() * 0.4, 0);
            double w = Math.max(0.4, getBbWidth() * 0.6);
            FX.burst(level, FX.dust(0x6B4A5A, 1.6F), c, 40, w, 0.05);
            FX.burst(level, FX.dust(0x3A1F2A, 1.3F), c, 25, w, 0.03);
            FX.burst(level, ParticleTypes.SMOKE, c, 10, w, 0.02);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 1.2F, 0.5F);
        }
    }
}
