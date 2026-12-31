package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.item.ChaosGloveItem;
import com.example.minichaos.item.MuichiroPlushItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MiniChaos.MOD_ID);

    public static final RegistryObject<Item> CHAOS_GLOVE = ITEMS.register(
            "chaos_glove", () -> new ChaosGloveItem(new Item.Properties().stacksTo(1))
    );

    public static final RegistryObject<Item> MUICHIRO_PLUSH = ITEMS.register(
            "muichiro_plush",
            () -> new MuichiroPlushItem(new Item.Properties().stacksTo(16))
    );

    public static final RegistryObject<Item> DOOMY_SPAWN_EGG = ITEMS.register("doomy_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(ModEntities.DOOMY, 0x6B4A2B, 0xD83A3A,
                    new Item.Properties()));

    private ModItems() {}
}
