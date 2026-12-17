package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Blocks left behind by the impact of Mini Chaos meteors. */
public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, MiniChaos.MOD_ID);

    public static final RegistryObject<Block> CHAOS_SCORCHED_STONE = BLOCKS.register(
            "chaos_scorched_stone",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.OBSIDIAN)
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(6.0F, 18.0F)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 4))
    );

    private ModBlocks() {}
}
