package com.jjkfruits.chars.higuruma;

import com.jjkfruits.domain.DomainBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The invisible wall around the defendant's dock: solid for movement (nobody walks, jumps or flies out of the dock),
 * but it has no outline, so it can neither be targeted nor does it stop a melee swing (the Executioner's Sword reaches
 * the accused over the fence). Placed and removed by {@link DeadlySentencing}; leftovers clean themselves up like every
 * other {@link DomainBlock}.
 */
public class DockBarrierBlock extends DomainBlock {
    public DockBarrierBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }
}
