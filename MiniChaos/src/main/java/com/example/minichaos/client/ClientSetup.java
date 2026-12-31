package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.network.ActivateSelectedAbilityPacket;
import com.example.minichaos.network.ModNetwork;
import com.example.minichaos.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    @Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ClientEvents {
        private static ClientLevel observedLevel;

        private static void clearVisualState() {
            AtomicVfx.clearAll();
            HollowPurpleVfx.clearAll();
            UnlimitedBladeWorksVfx.clearAll();
            com.example.minichaos.client.cinematic.CinematicDirector.restoreNow();
            com.example.minichaos.client.vfx.VfxPipeline.release();
            com.example.minichaos.client.TengaiVfx.clearAll();
            com.example.minichaos.client.PhoenixVfx.clearAll();
        }

        @SubscribeEvent
        public static void clientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null || minecraft.level == null) {
                ClientAbilityState.clearSelection();
                ClientAbilityState.resetCast();
                clearVisualState();
                observedLevel = null;
                return;
            }
            // A ClientLevel instance changes on dimension/world transitions. Clear old
            // visual timelines before any new packets are rendered in the new world.
            if (observedLevel != minecraft.level) {
                clearVisualState();
                observedLevel = minecraft.level;
            }
            ClientAbilityState.clientTick();
            if (!com.example.minichaos.ability.AbilitySelectionManager.isHoldingGlove(minecraft.player)) {
                if (ClientAbilityState.selectedId() >= 0) ClientAbilityState.clearSelection();
                ClientAbilityState.resetCast();
                if (minecraft.screen instanceof AbilityMenuScreen) minecraft.setScreen(null);
            }
        }

        @SubscribeEvent
        public static void onAttackInput(InputEvent.InteractionKeyMappingTriggered event) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null) return;
            if (AtomicVfx.active().containsKey(minecraft.player.getId())
                    || HollowPurpleVfx.isActive(minecraft.player.getId())) {
                if (event.isAttack() || event.isUseItem()) {
                    event.setCanceled(true);
                    event.setSwingHand(false);
                }
                return;
            }
            if (!event.isAttack() || minecraft.screen != null
                    || !com.example.minichaos.ability.AbilitySelectionManager.isHoldingGlove(minecraft.player)) return;

            if (ClientAbilityState.selectedId() >= 0) {
                event.setCanceled(true);
                event.setSwingHand(false);
                ModNetwork.CHANNEL.sendToServer(new ActivateSelectedAbilityPacket());
                if (ClientAbilityState.selectedId() == 0) ClientAbilityState.startAtomicCast();
                if (ClientAbilityState.selectedId() == 4) ClientAbilityState.startPhoenixCast();
                ClientAbilityState.clearSelection();
            }
        }
    }

    private ClientSetup() {}
}
