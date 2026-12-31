package com.example.minichaos.entity;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.registry.ModEntities;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class DoomyEvents {
    @Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void attributes(EntityAttributeCreationEvent event) {
            event.put(ModEntities.DOOMY.get(), DoomyEntity.createAttributes().build());
        }
    }

    @Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class Damage {
        @SubscribeEvent
        public static void onMelee(net.minecraftforge.event.entity.player.AttackEntityEvent event) {
            if (!(event.getTarget() instanceof DoomyEntity doomy)) return;
            net.minecraft.world.item.ItemStack held = event.getEntity().getMainHandItem();
            if (held.isEmpty() || held.getItem() instanceof net.minecraft.world.item.AxeItem) {
                event.setCanceled(true);
                doomy.dismantle(event.getEntity());
            }
        }

        /** Lowest priority: every other modifier has already run, so the number is the real one. */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onDamage(LivingDamageEvent event) {
            if (event.getEntity() instanceof DoomyEntity doomy && !DoomyEntity.bypasses(event.getSource())) {
                doomy.record(event.getAmount());
                event.setAmount(0.0F);
            }
        }
    }

    private DoomyEvents() {}
}
