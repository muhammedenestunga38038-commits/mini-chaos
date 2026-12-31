package com.example.minichaos.client.vfx;

import com.example.minichaos.MiniChaos;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.io.IOException;
import java.util.function.Consumer;

/** Loads every post-process program. Runs again on each resource reload; a failed program stays null. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class VfxShaders {
    private static final Logger LOG = LogUtils.getLogger();
    static ShaderInstance hollow, atomic, blade, tengai, phoenix, down, up, composite;

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) {
        hollow = atomic = blade = tengai = phoenix = down = up = composite = null;
        load(event, "vfx_hollow", shader -> hollow = shader);
        load(event, "vfx_atomic", shader -> atomic = shader);
        load(event, "vfx_blade", shader -> blade = shader);
        load(event, "vfx_tengai", shader -> tengai = shader);
        load(event, "vfx_phoenix", shader -> phoenix = shader);
        load(event, "vfx_down", shader -> down = shader);
        load(event, "vfx_up", shader -> up = shader);
        load(event, "vfx_final", shader -> composite = shader);
    }

    private static void load(RegisterShadersEvent event, String name, Consumer<ShaderInstance> sink) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    new ResourceLocation(MiniChaos.MOD_ID, name), DefaultVertexFormat.POSITION), sink);
        } catch (IOException ex) {
            LOG.error("Mini Chaos shader '{}' failed to load; its ability uses the fallback look", name, ex);
        }
    }

    static void disablePost() {
        composite = null;
    }

    static boolean postReady() {
        return down != null && up != null && composite != null;
    }

    private VfxShaders() {}
}
