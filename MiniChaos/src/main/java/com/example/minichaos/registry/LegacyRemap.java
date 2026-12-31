package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

/** Old saves: a Chaos Orb in an inventory or chest becomes the Chaos Glove that replaced it. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LegacyRemap {
    @SubscribeEvent
    public static void remap(MissingMappingsEvent event) {
        for (MissingMappingsEvent.Mapping<Item> mapping : event.getMappings(ForgeRegistries.Keys.ITEMS, MiniChaos.MOD_ID)) {
            if (mapping.getKey().getPath().equals("chaos_orb")) mapping.remap(ModItems.CHAOS_GLOVE.get());
        }
    }

    private LegacyRemap() {}
}
