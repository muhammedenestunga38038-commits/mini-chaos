package com.example.minichaos.interaction;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.registry.ModItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;

/** Right-clicking blocks or entities with the Orb always opens the local ability matrix. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AbilityMenuEvents {
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        openIfOrb(event);
    }

    @SubscribeEvent
    public static void onRightClickEntity(PlayerInteractEvent.EntityInteract event) {
        openIfOrb(event);
    }

    @SubscribeEvent
    public static void onRightClickEntitySpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        openIfOrb(event);
    }

    private static void openIfOrb(PlayerInteractEvent event) {
        if (!event.getItemStack().is(ModItems.CHAOS_GLOVE.get()) || (event.getHand() == InteractionHand.OFF_HAND
                && event.getEntity().getMainHandItem().is(ModItems.CHAOS_GLOVE.get()))) return;

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> com.example.minichaos.client.ClientAbilityMenu::open);
        }
    }

    private AbilityMenuEvents() {}
}
