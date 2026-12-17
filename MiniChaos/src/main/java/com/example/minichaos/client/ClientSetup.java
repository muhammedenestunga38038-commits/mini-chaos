package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.network.StartUltimatePacket;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.common.util.Lazy;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    public static final Lazy<KeyMapping> ULTIMATE_KEY = Lazy.of(() ->
            new KeyMapping("key.mini_chaos.ultimate", GLFW.GLFW_KEY_R, "key.categories.mini_chaos"));

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(ULTIMATE_KEY.get());
    }

    @SubscribeEvent
    public static void preloadDragonMesh(FMLClientSetupEvent event) {
        // Decode the compressed mesh during client setup, not during the first cinematic frame.
        event.enqueueWork(DragonMesh::preload);
    }

    @Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ClientEvents {
        @SubscribeEvent
        public static void clientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END
                    || net.minecraft.client.Minecraft.getInstance().player == null) {
                return;
            }
            while (ULTIMATE_KEY.get().consumeClick()) {
                ModNetwork.CHANNEL.sendToServer(new StartUltimatePacket());
            }
        }
    }
    private ClientSetup() {}
}
