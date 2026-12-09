package com.jjkfruits.summons.entity;

import java.util.ArrayList;

import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Round Deer: heals the owner and allied summons nearby with RCT-like pulses and cleanses negative effects. It never
 * fights and runs from enemies.
 */
public class RoundDeer extends SummonBase {
    private static final double HEAL_RADIUS = 12.0;
    private int pulseTimer = 20;

    public RoundDeer(EntityType<? extends RoundDeer> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseAttributes(40.0, 0.32, 0.0).add(Attributes.SCALE, 1.1);
    }

    @Override
    public SummonKind kind() {
        return SummonKind.ROUND_DEER;
    }

    @Override
    protected boolean fightsForOwner() {
        return false;
    }

    @Override
    protected int fxColor() {
        return 0x7CFFA0;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, LivingEntity.class, 10.0F, 1.1, 1.6,
            e -> (e instanceof Enemy && !(e instanceof SummonBase)) || (e instanceof Mahoraga m && !m.isTamed())));
        this.goalSelector.addGoal(5, new com.jjkfruits.summons.goal.FollowOwnerGoal(this, 1.3, 4.5, 2.5));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void summonTick(ServerLevel level, ServerPlayer owner) {
        if (this.tickCount % 5 == 0) {
            double a = this.tickCount * 0.2;
            FX.point(level, ParticleTypes.HAPPY_VILLAGER, position().add(Math.cos(a) * 0.6, 1.3 + Math.sin(a) * 0.3, Math.sin(a) * 0.6));
        }
        if (--this.pulseTimer > 0) {
            return;
        }
        boolean urgent = owner.getHealth() < owner.getMaxHealth() * 0.5F;
        this.pulseTimer = urgent ? 24 : 50;
        Vec3 mouth = position().add(0, getBbHeight() * 0.9, 0);
        boolean healedAny = false;
        if (owner.distanceToSqr(this) <= HEAL_RADIUS * HEAL_RADIUS) {
            healedAny |= restore(level, owner, mouth, urgent ? 4.0F : 2.5F);
        }
        for (SummonBase s : level.getEntitiesOfClass(SummonBase.class, getBoundingBox().inflate(HEAL_RADIUS), s -> s.isAlive() && this.ownerId != null && this.ownerId.equals(s.getOwnerId()))) {
            if (!(s instanceof Mahoraga m) || m.isTamed()) {
                healedAny |= restore(level, s, mouth, 3.0F);
            }
        }
        if (healedAny) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.NEUTRAL, 1.0F, 1.5F);
        }
    }

    private boolean restore(ServerLevel level, LivingEntity e, Vec3 from, float amount) {
        boolean cleansed = false;
        for (MobEffectInstance inst : new ArrayList<>(e.getActiveEffects())) {
            if (inst.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                e.removeEffect(inst.getEffect());
                cleansed = true;
            }
        }
        boolean hurt = e.getHealth() < e.getMaxHealth();
        if (!hurt && !cleansed) {
            return false;
        }
        if (hurt) {
            e.heal(amount);
            if (e == getOwner() && this.tickCount % 2 == 0) {
                e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 0, true, false), this);
            }
        }
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
        FX.line(level, FX.dust(0x7CFFA0, 0.9F), from, c, 0.4);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0 + this.tickCount * 0.3;
            double h = (i / 12.0) * e.getBbHeight();
            FX.point(level, FX.dust(0xB8FFC8, 0.8F), e.position().add(Math.cos(a) * 0.55, h, Math.sin(a) * 0.55));
        }
        FX.burst(level, ParticleTypes.HAPPY_VILLAGER, c, 5, 0.4, 0.0);
        if (cleansed) {
            FX.burst(level, ParticleTypes.END_ROD, c, 6, 0.4, 0.04);
        }
        return true;
    }
}
