package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.block.MuichiroPlushBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Decorative blocks included in Mini Chaos. */
public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, MiniChaos.MOD_ID);

    public static final RegistryObject<Block> MUICHIRO_PLUSH = BLOCKS.register(
            "muichiro_plush",
            () -> new MuichiroPlushBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN)
                    .strength(0.4F)
                    .sound(SoundType.WOOL)
                    .noOcclusion()
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false))
    );

    private ModBlocks() {}
}
