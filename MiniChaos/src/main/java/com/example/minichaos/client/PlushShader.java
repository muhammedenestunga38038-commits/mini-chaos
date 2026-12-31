package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;

/** Soft wrap lighting and velvet rim sheen for the plush. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PlushShader {
    private static volatile ShaderInstance shader;

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) {
        shader = null;
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(),
                            new ResourceLocation(MiniChaos.MOD_ID, "plush"),
                            DefaultVertexFormat.NEW_ENTITY),
                    loaded -> shader = loaded);
        } catch (IOException ex) {
            // The plush still renders with the vanilla cutout shader.
            LogUtils.getLogger().error("Unable to load the plush shader", ex);
        }
    }

    public static ShaderInstance get() {
        return shader;
    }

    private PlushShader() {}
}
