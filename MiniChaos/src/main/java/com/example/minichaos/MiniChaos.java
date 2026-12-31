package com.example.minichaos;

import com.example.minichaos.registry.ModItems;
import com.example.minichaos.registry.ModBlocks;
import com.example.minichaos.registry.ModBlockEntities;
import com.example.minichaos.registry.ModCreativeTabs;
import com.example.minichaos.registry.ModSounds;
import com.example.minichaos.registry.MiniChaosConfig;
import com.example.minichaos.registry.MiniChaosClientConfig;
import com.example.minichaos.network.ModNetwork;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

@Mod(MiniChaos.MOD_ID)
public final class MiniChaos {
    public static final String MOD_ID = "mini_chaos";

    public MiniChaos() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(modBus);
        ModBlockEntities.BLOCK_ENTITY_TYPES.register(modBus);
        com.example.minichaos.registry.ModEntities.ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModNetwork.register();
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, MiniChaosConfig.SERVER_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, MiniChaosClientConfig.CLIENT_SPEC);
    }
}
