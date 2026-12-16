package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(ForgeRegistries.Keys.CREATIVE_MODE_TABS, MiniChaos.MOD_ID);

    public static final RegistryObject<CreativeModeTab> MINI_CHAOS_TAB =
            CREATIVE_MODE_TABS.register("mini_chaos",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.mini_chaos"))
                            .icon(() -> new ItemStack(ModItems.CHAOS_ORB.get()))
                            .displayItems((parameters, output) ->
                                    output.accept(ModItems.CHAOS_ORB.get()))
                            .build());

    private ModCreativeTabs() {}
}
