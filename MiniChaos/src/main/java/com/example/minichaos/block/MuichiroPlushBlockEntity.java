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
        // The plush is 0.65 blocks tall and about half a block wide; small margin for sway.
        return new AABB(worldPosition.getX() + 0.15D, worldPosition.getY() - 0.02D,
                worldPosition.getZ() + 0.15D, worldPosition.getX() + 0.85D,
                worldPosition.getY() + 0.72D, worldPosition.getZ() + 0.85D);
    }
}
