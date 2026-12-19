package com.example.minichaos.registry;

import net.minecraftforge.common.ForgeConfigSpec;

/** Server-owner controls for the destructive parts of the three retained abilities. */
public final class MiniChaosConfig {
    public static final ForgeConfigSpec SERVER_SPEC;
    public static final ForgeConfigSpec.BooleanValue ATOMIC_TERRAIN_ENABLED;
    public static final ForgeConfigSpec.BooleanValue HOLLOW_TERRAIN_ENABLED;
    public static final ForgeConfigSpec.DoubleValue ATOMIC_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue HOLLOW_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue GATE_VOLLEY_DAMAGE;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("abilities");
        ATOMIC_DAMAGE = builder.comment("I AM ATOMIC damage before distance falloff.")
                .defineInRange("i_am_atomic.damage", 100.0D, 0.0D, 500.0D);
        ATOMIC_TERRAIN_ENABLED = builder.comment("Allow I AM ATOMIC to remove eligible terrain blocks without drops.")
                .define("i_am_atomic.terrain_destruction", true);
        HOLLOW_DAMAGE = builder.comment("Hollow Purple damage before edge falloff.")
                .defineInRange("hollow_purple.damage", 80.0D, 0.0D, 500.0D);
        HOLLOW_TERRAIN_ENABLED = builder.comment("Allow Hollow Purple to remove eligible terrain blocks without drops.")
                .define("hollow_purple.terrain_destruction", true);
        GATE_VOLLEY_DAMAGE = builder.comment("Damage from one Gate of Babylon volley to one target.")
                .defineInRange("gate_of_babylon.volley_damage", 9.0D, 0.0D, 100.0D);
        builder.pop();
        SERVER_SPEC = builder.build();
    }

    private MiniChaosConfig() {}
}
