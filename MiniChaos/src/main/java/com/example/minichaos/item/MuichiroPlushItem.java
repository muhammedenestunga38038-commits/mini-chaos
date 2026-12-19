package com.example.minichaos.item;

import com.example.minichaos.registry.ModBlocks;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;

/** Block item with a dedicated, independently posed Muichiro plush display model. */
public final class MuichiroPlushItem extends BlockItem {
    public MuichiroPlushItem(Item.Properties properties) {
        super(ModBlocks.MUICHIRO_PLUSH.get(), properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return ClientRendererHolder.INSTANCE;
            }
        });
    }

    /** Loaded only when a client asks this item for its custom renderer. */
    private static final class ClientRendererHolder {
        private static final com.example.minichaos.client.MuichiroPlushItemRenderer INSTANCE =
                new com.example.minichaos.client.MuichiroPlushItemRenderer(
                        net.minecraft.client.Minecraft.getInstance().getBlockEntityRenderDispatcher(),
                        net.minecraft.client.Minecraft.getInstance().getEntityModels());
    }
}
