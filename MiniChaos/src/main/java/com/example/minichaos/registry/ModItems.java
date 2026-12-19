package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.item.ChaosOrbItem;
import com.example.minichaos.item.MuichiroPlushItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MiniChaos.MOD_ID);

    public static final RegistryObject<Item> CHAOS_ORB = ITEMS.register(
            "chaos_orb", () -> new ChaosOrbItem(new Item.Properties().stacksTo(1))
    );

    public static final RegistryObject<Item> MUICHIRO_PLUSH = ITEMS.register(
            "muichiro_plush",
            () -> new MuichiroPlushItem(new Item.Properties().stacksTo(16))
    );

    private ModItems() {}
}
