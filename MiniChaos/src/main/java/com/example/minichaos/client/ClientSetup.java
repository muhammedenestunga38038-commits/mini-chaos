package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.ActivateSelectedAbilityPacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    @SubscribeEvent
    public static void preloadDragonMesh(FMLClientSetupEvent event) {
        event.enqueueWork(DragonMesh::preload);
    }

    @Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ClientEvents {
        @SubscribeEvent
        public static void clientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null) {
                ClientAbilityState.clearSelection();
                MeteorVfx.clearAll();
                AtomicVfx.clearAll();
                return;
            }
            ClientAbilityState.clientTick();
            if (!minecraft.player.getMainHandItem().is(ModItems.CHAOS_ORB.get())) {
                if (ClientAbilityState.selectedId() >= 0) ClientAbilityState.clearSelection();
                if (minecraft.screen instanceof AbilityMenuScreen) minecraft.setScreen(null);
            }
        }

        @SubscribeEvent
        public static void onAttackInput(InputEvent.InteractionKeyMappingTriggered event) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null) return;
            if (AtomicVfx.active().containsKey(minecraft.player.getId())) {
                if (event.isAttack() || event.isUseItem()) {
                    event.setCanceled(true);
                    event.setSwingHand(false);
                }
                return;
            }
            if (!event.isAttack() || minecraft.screen != null
                    || !minecraft.player.getMainHandItem().is(ModItems.CHAOS_ORB.get())) return;

            if (ClientAbilityState.selectedId() >= 0) {
                event.setCanceled(true);
                event.setSwingHand(false);
                ModNetwork.CHANNEL.sendToServer(new ActivateSelectedAbilityPacket());
                ClientAbilityState.clearSelection();
            }
        }
    }

    private ClientSetup() {}
}
