package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MiniChaos.MOD_ID);

    public static final RegistryObject<CreativeModeTab> MINI_CHAOS_TAB =
            CREATIVE_MODE_TABS.register("mini_chaos",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.mini_chaos"))
                            .icon(() -> new ItemStack(ModItems.CHAOS_GLOVE.get()))
                            .displayItems((parameters, output) -> {
                                output.accept(ModItems.CHAOS_GLOVE.get());
                                output.accept(ModItems.MUICHIRO_PLUSH.get());
                                output.accept(ModItems.DOOMY_SPAWN_EGG.get());
                            })
                            .build());

    private ModCreativeTabs() {}
}
