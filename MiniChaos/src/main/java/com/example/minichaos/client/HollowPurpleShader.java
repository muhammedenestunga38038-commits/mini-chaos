package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;

/** Animated procedural plasma material for Hollow Purple's custom world-space meshes. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HollowPurpleShader {
    private static volatile ShaderInstance shader;

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(
                new ShaderInstance(event.getResourceProvider(),
                        new ResourceLocation(MiniChaos.MOD_ID, "hollow_purple"),
                        DefaultVertexFormat.POSITION_COLOR),
                loaded -> shader = loaded
        );
    }

    public static ShaderInstance get() {
        return shader;
    }

    private HollowPurpleShader() {}
}
