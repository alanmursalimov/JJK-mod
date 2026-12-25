package com.jjkfruits.chars.jogo.tech;

import java.util.LinkedHashMap;
import java.util.Map;

import com.jjkfruits.chars.jogo.JogoTasks;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Volcano: the ground cracks for a second (particles and rumble), then erupts. A ring of magma replaces the ground
 * and a lava column rises above it; everything in the column is launched upward with fire damage. The changed
 * blocks are restored five seconds later. Ground only breaks when mobGriefing allows it (canTechniqueBreak).
 */
public final class VolcanoTask implements JogoTasks.Task {
    private static final int CRACK_TICKS = 20;
    private static final int RESTORE_AFTER = 100;
    private static final int RING = 2;
    private static final int COLUMN_HEIGHT = 6;
    private static final float DAMAGE = 18.0F;

    private final ServerLevel level;
    private final ServerPlayer caster;
    private final BlockPos ground;
    /** False over a void: the eruption only burns and launches, it changes no blocks. */
    private final boolean grounded;
    private final Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
    private int age;

    public VolcanoTask(ServerLevel level, ServerPlayer caster, BlockPos ground) {
        this(level, caster, ground, true);
    }

    public VolcanoTask(ServerLevel level, ServerPlayer caster, BlockPos ground, boolean grounded) {
        this.level = level;
        this.caster = caster;
        this.ground = ground;
        this.grounded = grounded;
    }

    @Override
    public boolean tick() {
        this.age++;
        Vec3 c = Vec3.atBottomCenterOf(this.ground.above());
        if (this.age == 1) {
            Vfx.mark(this.level, c, 2.2F, Sorcerer.JOGO.color, CRACK_TICKS); // the width of the column to come
        }
        if (this.age <= CRACK_TICKS) {
            // The ground cracks: glowing fissures and rumble that grows stronger.
            double r = RING + 0.5 + this.level.getRandom().nextDouble() * 1.5;
            double a = this.level.getRandom().nextDouble() * Math.PI * 2;
            Vec3 crack = c.add(Math.cos(a) * r, 0.1, Math.sin(a) * r);
            FX.burst(this.level, ParticleTypes.LAVA, crack, 2, 0.15, 0.02);
            FX.burst(this.level, ParticleTypes.SMOKE, crack, 2, 0.2, 0.02);
            if (this.age % 4 == 0) {
                FX.shakeAround(this.level, c, 14, 0.25F + 0.02F * this.age, 2);
                this.level.playSound(null, c.x, c.y, c.z, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.8F, 0.5F);
            }
            return true;
        }
        if (this.age == CRACK_TICKS + 1) {
            erupt(c);
        }
        if (this.age <= CRACK_TICKS + 12) {
            FX.burst(this.level, ParticleTypes.FLAME, c.add(0, 2 + this.age % 6, 0), 6, 0.6, 0.25);
            FX.burst(this.level, ParticleTypes.LAVA, c.add(0, 1 + this.age % 5, 0), 2, 0.5, 0.2);
        }
        if (this.age >= CRACK_TICKS + RESTORE_AFTER) {
            restore();
            return false;
        }
        return true;
    }

    private void erupt(Vec3 c) {
        // Ring of magma around the crater (only breakable ground, and never inside a domain).
        for (int dx = -RING; dx <= RING; dx++) {
            for (int dz = -RING; dz <= RING; dz++) {
                if (!this.grounded || dx * dx + dz * dz > RING * RING) {
                    continue;
                }
                BlockPos p = this.ground.offset(dx, 0, dz);
                BlockState state = this.level.getBlockState(p);
                if (state.isAir() || !CursedPowers.canTechniqueBreak(this.level, p, state, false)) {
                    continue;
                }
                set(p, Blocks.MAGMA_BLOCK.defaultBlockState());
            }
        }
        // Lava column above the crater (replaces air only).
        for (int y = 1; y <= COLUMN_HEIGHT; y++) {
            BlockPos p = this.ground.above(y);
            if (this.grounded && this.level.getBlockState(p).isAir() && !DomainManager.isProtected(this.level, p)) {
                set(p, Blocks.LAVA.defaultBlockState());
            }
        }

        // Launch everything in the column.
        AABB box = new AABB(c.x - 2.2, c.y - 1, c.z - 2.2, c.x + 2.2, c.y + COLUMN_HEIGHT + 1, c.z + 2.2);
        for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator())) {
            e.setDeltaMovement(e.getDeltaMovement().x * 0.3, 1.5, e.getDeltaMovement().z * 0.3);
            e.hurtMarked = true;
            e.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.FLAME, this.caster), DAMAGE);
            e.setRemainingFireTicks(80);
        }

        Vfx.beam(this.level, c, c.add(0, COLUMN_HEIGHT + 1, 0), 1.3F, Sorcerer.JOGO.color, 12); // as high as it throws
        Vfx.wave(this.level, c, 3.0F, Sorcerer.JOGO.color, 12);
        FX.burst(this.level, ParticleTypes.LAVA, c.add(0, 1, 0), 30, 1.2, 0.3);
        FX.burst(this.level, ParticleTypes.FLAME, c.add(0, 2, 0), 40, 0.8, 0.4);
        FX.shakeAround(this.level, c, 30, 1.0F, 14);
        FX.flashAround(this.level, c, 20, 0xFF6A00, 0.35F, 8);
        FX.sound(this.level, c, ModSounds.IMPACT_HEAVY, 2.5F, 0.8F);
        FX.sound(this.level, c, ModSounds.FIRE, 2.5F, 0.8F);
    }

    private void set(BlockPos p, BlockState state) {
        if (DomainManager.isProtected(this.level, p)) {
            return;
        }
        this.saved.putIfAbsent(p.immutable(), this.level.getBlockState(p));
        this.level.setBlock(p, state, 3);
    }

    private void restore() {
        for (Map.Entry<BlockPos, BlockState> e : this.saved.entrySet()) {
            this.level.setBlock(e.getKey(), e.getValue(), 3);
        }
        this.saved.clear();
    }

    @Override
    public void finish() {
        restore();
    }
}
