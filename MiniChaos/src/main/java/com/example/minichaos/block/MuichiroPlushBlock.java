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
    // The block itself occupies the air cell above its support. Keep the plush's
    // selectable/collision silhouette aligned with its seated body and 1.27-block crown.
    private static final VoxelShape SHAPE = Shapes.or(
            Shapes.box(0.16D, 0.00D, 0.16D, 0.84D, 0.22D, 0.84D), // seated padded legs
            Shapes.box(0.22D, 0.16D, 0.24D, 0.78D, 0.70D, 0.76D), // soft jacket torso
            Shapes.box(0.13D, 0.48D, 0.17D, 0.87D, 1.28D, 0.83D), // chibi head and crown
            Shapes.box(0.055D, 0.22D, 0.29D, 0.23D, 0.91D, 0.76D), // left hair lock
            Shapes.box(0.77D, 0.22D, 0.29D, 0.945D, 0.91D, 0.76D)); // right hair lock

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
