package com.example.minichaos.block;

import com.example.minichaos.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Animated plush companion with an expanded render bound for the taller chibi model. */
public final class MuichiroPlushBlockEntity extends BlockEntity {
    public MuichiroPlushBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MUICHIRO_PLUSH.get(), pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1.25D, 2.30D, 1.25D);
    }
}
