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
        // The revised plush is about 0.72 blocks wide, 0.60 deep and 0.92 high.
        // Keep a small margin for head/hair sway without oversized debug boxes.
        return new AABB(worldPosition.getX() + 0.10D, worldPosition.getY() - 0.02D,
                worldPosition.getZ() + 0.12D, worldPosition.getX() + 0.90D,
                worldPosition.getY() + 0.98D, worldPosition.getZ() + 0.88D);
    }
}
