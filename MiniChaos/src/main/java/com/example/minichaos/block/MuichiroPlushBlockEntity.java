package com.example.minichaos.block;

import com.example.minichaos.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Animated seated plush; culling bounds enclose the full head and hanging hair. */
public final class MuichiroPlushBlockEntity extends BlockEntity {
    public MuichiroPlushBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MUICHIRO_PLUSH.get(), pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        // Model bounds are approximately 0.08..0.92 blocks wide and 0.01..1.25 high.
        return new AABB(worldPosition.getX() + 0.02D, worldPosition.getY() - 0.02D,
                worldPosition.getZ() + 0.02D, worldPosition.getX() + 0.98D,
                worldPosition.getY() + 1.32D, worldPosition.getZ() + 0.98D);
    }
}
