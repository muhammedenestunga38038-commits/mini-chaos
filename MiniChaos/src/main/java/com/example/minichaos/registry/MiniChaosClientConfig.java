package com.example.minichaos.registry;

import net.minecraftforge.common.ForgeConfigSpec;

/** Legacy client option retained for config compatibility; ultimate effects use full authored detail. */
public final class MiniChaosClientConfig {
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final ForgeConfigSpec.IntValue VFX_QUALITY;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("visuals");
        VFX_QUALITY = builder
                .comment("Legacy setting retained for config compatibility. Ultimate effects now use full authored visual detail at every setting.")
                .defineInRange("ultimate_vfx_quality", 2, 0, 2);
        builder.pop();
        CLIENT_SPEC = builder.build();
    }

    private MiniChaosClientConfig() {}
}
