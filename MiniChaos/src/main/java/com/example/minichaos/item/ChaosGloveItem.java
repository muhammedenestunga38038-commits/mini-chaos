package com.example.minichaos.item;

import com.example.minichaos.client.ClientAbilityMenu;
import com.example.minichaos.registry.ModItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.List;

/** The Chaos Orb opens the ability selector; abilities are only fired by the separate attack input. */
public final class ChaosGloveItem extends Item {
    public ChaosGloveItem(Properties properties) {
        super(properties);
    }

    /** Attach one shared dynamic renderer for GUI, first-person, third-person and dropped views. */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        // Register the casting pose now, before any player model is rendered (crash otherwise).
        com.example.minichaos.client.cinematic.CastPoses.bootstrap();
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return ClientRendererHolder.INSTANCE;
            }

            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(
                    net.minecraft.world.entity.LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return com.example.minichaos.client.cinematic.CastPoses.pose(entity, stack);
            }
        });
    }

    /** Loaded only when the Forge client asks this item for its custom renderer. */
    private static final class ClientRendererHolder {
        private static final com.example.minichaos.client.ChaosGloveRenderer INSTANCE =
                new com.example.minichaos.client.ChaosGloveRenderer(
                        Minecraft.getInstance().getBlockEntityRenderDispatcher(),
                        Minecraft.getInstance().getEntityModels());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // Either hand may wear the glove; with one in each, only the main hand answers.
        if (hand == InteractionHand.OFF_HAND && player.getMainHandItem().getItem() == this) {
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
        tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.mini_chaos.chaos_glove.description"));
        tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.mini_chaos.chaos_glove.menu"));
        tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.mini_chaos.chaos_glove.cast"));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
