package com.example.minichaos.registry;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client-side visual quality controls for cinematic effects and plush mesh LOD. */
public final class MiniChaosClientConfig {
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final ForgeConfigSpec.IntValue VFX_QUALITY;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("visuals");
        VFX_QUALITY = builder
                .comment("Visual quality: 0 = performance, 1 = balanced (recommended), 2 = cinematic / high-detail rendering (default).")
                .defineInRange("ultimate_vfx_quality", 2, 0, 2);
        builder.pop();
        CLIENT_SPEC = builder.build();
    }

    private MiniChaosClientConfig() {}
}
