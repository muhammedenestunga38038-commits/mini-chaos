package com.example.minichaos.item;

import com.example.minichaos.client.ClientAbilityMenu;
import com.example.minichaos.registry.ModItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.List;

/** The Chaos Orb opens the ability selector; abilities are only fired by the separate attack input. */
public final class ChaosOrbItem extends Item {
    public ChaosOrbItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }

        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientAbilityMenu::open);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<net.minecraft.network.chat.Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.mini_chaos.chaos_orb.description"));
        tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.mini_chaos.chaos_orb.menu"));
        tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.mini_chaos.chaos_orb.cast"));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
