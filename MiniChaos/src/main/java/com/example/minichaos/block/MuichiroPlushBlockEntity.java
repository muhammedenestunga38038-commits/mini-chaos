package com.example.minichaos.block;

import com.example.minichaos.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Render bounds for the complete seated chibi plush, including its layered side/rear hair. */
public final class MuichiroPlushBlockEntity extends BlockEntity {
    public MuichiroPlushBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MUICHIRO_PLUSH.get(), pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        // The plush is 1.25 blocks tall and fills most of the block's width.
        return new AABB(worldPosition.getX() - 0.05D, worldPosition.getY() - 0.02D,
                worldPosition.getZ() - 0.05D, worldPosition.getX() + 1.05D,
                worldPosition.getY() + 1.32D, worldPosition.getZ() + 1.05D);
    }
}
