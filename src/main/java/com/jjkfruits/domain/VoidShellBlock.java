package com.jjkfruits.domain;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Barrier block of a domain whose inside is drawn by the client (client.fx.DomainVisuals): still solid and
 * unbreakable, but not drawn while that visual is on. It never hides the faces of the terrain next to it, otherwise
 * the invisible shell would leave holes in the ground.
 */
public class VoidShellBlock extends DomainBlock {
    /** Set by the client while it draws domain insides itself. Always false on a dedicated server. */
    public static volatile boolean hidden;

    public VoidShellBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return hidden ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state) {
        return Shapes.empty();
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighborState, Direction direction) {
        return neighborState.is(this) || super.skipRendering(state, neighborState, direction);
    }

    /** No daylight gets in, although the block does not occlude. */
    @Override
    protected int getLightDampening(BlockState state) {
        return 15;
    }
}
