package com.example.minichaos.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Vanilla cutout state (texture, lightmap, no cull) with the plush shader swapped in. */
final class PlushRenderTypes {
    private static final Map<ResourceLocation, RenderType> CACHE = new ConcurrentHashMap<>();

    static RenderType get(ResourceLocation texture) {
        if (PlushShader.get() == null) return RenderType.entityCutoutNoCull(texture);
        return CACHE.computeIfAbsent(texture, PlushRenderTypes::create);
    }

    private static RenderType create(ResourceLocation texture) {
        RenderType base = RenderType.entityCutoutNoCull(texture);
        return new RenderType("mini_chaos_plush", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                65536, false, false,
                () -> {
                    base.setupRenderState();
                    RenderSystem.setShader(PlushShader::get);
                },
                base::clearRenderState) { };
    }

    private PlushRenderTypes() {}
}
