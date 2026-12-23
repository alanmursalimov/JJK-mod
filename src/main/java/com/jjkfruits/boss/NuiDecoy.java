package com.jjkfruits.boss;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.curse.CurseGrade;
import com.jjkfruits.curse.goal.ChaseGoal;
import com.jjkfruits.curse.goal.CurseMoveGoal;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Nui made of cloth: no light in the eyes, buttons where the real one has a crack. One hit takes it apart. */
public class NuiDecoy extends CurseBase {
    private static final int LIFE = 260;

    private @Nullable Nui maker;

    public NuiDecoy(EntityType<? extends NuiDecoy> type, Level level) {
        super(type, level);
    }

    static void sew(ServerLevel level, Nui maker, Vec3 at, LivingEntity target) {
        NuiDecoy decoy = new NuiDecoy(BossContent.NUI_DECOY.get(), level);
        decoy.maker = maker;
        decoy.setStaged();
        decoy.snapTo(at.x, at.y, at.z, maker.getYRot(), 0.0F);
        decoy.setTarget(target);
        level.addFreshEntity(decoy);
    }

    @Override
    public CurseGrade grade() {
        return CurseGrade.FOUR;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new RakeGoal(this));
        this.goalSelector.addGoal(2, new ChaseGoal(this, 0.9, 2.2));
    }

    @Override
    protected float dodgeChance() {
        return 0.0F;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            if (this.maker == null || !this.maker.isAlive() || this.maker.isPhase2() || this.tickCount > LIFE) {
                this.unravel(level);
            } else if (this.getTarget() != this.maker.getTarget()) {
                this.setTarget(this.maker.getTarget());
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.getEntity() instanceof LivingEntity e && e != this.maker && !(e instanceof NuiDecoy) && !this.isRemoved()) {
            if (this.maker != null) {
                this.maker.decoyGone();
            }
            this.unravel(level);
            return true;
        }
        return false;
    }

    private void unravel(ServerLevel level) {
        Vec3 c = this.position().add(0, 1.2, 0);
        FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PURPLE_WOOL.defaultBlockState()), c, 40, 0.4, 0.1);
        FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WHITE_WOOL.defaultBlockState()), c, 20, 0.4, 0.1);
        this.playSound(SoundEvents.WOOL_BREAK, 1.6F, 0.7F);
        this.discard();
    }

    private static final class RakeGoal extends CurseMoveGoal<NuiDecoy> {
        RakeGoal(NuiDecoy curse) {
            super(curse, Nui.RAKE, Nui.RAKE_HIT, 28, 40);
        }

        @Override
        protected boolean inRange(LivingEntity target) {
            return this.curse.distanceTo(target) < 3.2;
        }

        @Override
        protected void warn() {
            this.curse.playSound(SoundEvents.WOOL_PLACE, 1.0F, 1.4F);
        }

        @Override
        protected void strike(LivingEntity target) {
            if (this.curse.maker != null && this.curse.distanceTo(target) < 3.6) {
                target.hurtServer((ServerLevel) this.curse.level(), this.curse.damageSources().mobAttack(this.curse), 3.0F);
            }
        }
    }
}
