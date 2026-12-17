package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.item.ChaosOrbItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MiniChaos.MOD_ID);

    public static final RegistryObject<Item> CHAOS_ORB = ITEMS.register(
            "chaos_orb",
            () -> new ChaosOrbItem(new Item.Properties().stacksTo(16))
    );

    public static final RegistryObject<Item> CHAOS_SCORCHED_STONE = ITEMS.register(
            "chaos_scorched_stone",
            () -> new BlockItem(ModBlocks.CHAOS_SCORCHED_STONE.get(), new Item.Properties())
    );

    private ModItems() {}
}
