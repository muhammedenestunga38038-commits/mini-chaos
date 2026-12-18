package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.vertex.DefaultVertexFormat;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;

/** Client-only GLSL material used by the I AM ATOMIC world-space VFX. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class AtomicShader {
    private static volatile ShaderInstance shader;

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(
                new ShaderInstance(event.getResourceProvider(),
                        new ResourceLocation(MiniChaos.MOD_ID, "atomic_energy"),
                        DefaultVertexFormat.POSITION_COLOR),
                loaded -> shader = loaded
        );
    }

    public static ShaderInstance get() {
        return shader;
    }

    private AtomicShader() {}
}
