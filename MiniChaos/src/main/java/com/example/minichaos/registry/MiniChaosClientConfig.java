package com.example.minichaos.registry;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client-side visual budget for the custom 3D ultimate renderers. */
public final class MiniChaosClientConfig {
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final ForgeConfigSpec.IntValue VFX_QUALITY;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("visuals");
        VFX_QUALITY = builder
                .comment("Ultimate visual detail: 0=low, 1=balanced, 2=high. This affects rendering only, never damage.")
                .defineInRange("ultimate_vfx_quality", 1, 0, 2);
        builder.pop();
        CLIENT_SPEC = builder.build();
    }

    private MiniChaosClientConfig() {}
}
