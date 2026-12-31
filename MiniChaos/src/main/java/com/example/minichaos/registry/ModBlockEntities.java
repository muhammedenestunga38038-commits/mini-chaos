package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.block.MuichiroPlushBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Block-entity registrations for animated decorative blocks. */
public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MiniChaos.MOD_ID);

    public static final RegistryObject<BlockEntityType<MuichiroPlushBlockEntity>> MUICHIRO_PLUSH =
            BLOCK_ENTITY_TYPES.register("muichiro_plush", () ->
                    BlockEntityType.Builder.of(MuichiroPlushBlockEntity::new, ModBlocks.MUICHIRO_PLUSH.get()).build(null));

    private ModBlockEntities() {}
}
