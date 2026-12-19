package com.example.minichaos.block;

import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A large, placeable seated chibi Muichiro-inspired plush decoration. */
public final class MuichiroPlushBlock extends HorizontalDirectionalBlock implements EntityBlock {
    // Small overlapping silhouette volumes follow the seated plush instead of enclosing it in a full cube.
    private static final VoxelShape SHAPE = Shapes.or(
            Shapes.box(0.17D, 0.00D, 0.15D, 0.83D, 0.38D, 0.85D), // feet and lap
            Shapes.box(0.22D, 0.28D, 0.25D, 0.78D, 0.98D, 0.75D), // torso and folded arms
            Shapes.box(0.15D, 0.78D, 0.18D, 0.85D, 1.55D, 0.82D), // rounded head
            Shapes.box(0.23D, 1.43D, 0.22D, 0.77D, 1.78D, 0.78D), // crown volume
            Shapes.box(0.035D, 0.28D, 0.29D, 0.22D, 1.43D, 0.76D), // left long hair curtain
            Shapes.box(0.78D, 0.28D, 0.29D, 0.965D, 1.43D, 0.76D)); // right long hair curtain

    public MuichiroPlushBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }


    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MuichiroPlushBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
