package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.entity.DoomyEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MiniChaos.MOD_ID);

    public static final RegistryObject<EntityType<DoomyEntity>> DOOMY = ENTITIES.register("doomy",
            () -> EntityType.Builder.<DoomyEntity>of(DoomyEntity::new, MobCategory.MISC)
                    .sized(0.8F, 2.0F).clientTrackingRange(10).build("doomy"));

    private ModEntities() {}
}
