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
        ATOMIC_DAMAGE = builder.comment("Cosmic Atomic damage per eligible target.")
                .defineInRange("cosmic_atomic.damage", 6500.0D, 0.0D, 10000.0D);
        ATOMIC_TERRAIN_ENABLED = builder.comment("Allow Cosmic Atomic to remove eligible terrain blocks without drops.")
                .define("i_am_atomic.terrain_destruction", true);
        HOLLOW_DAMAGE = builder.comment("Hollow Purple damage per target hit by the beam.")
                .defineInRange("hollow_purple.damage", 2500.0D, 0.0D, 10000.0D);
        HOLLOW_TERRAIN_ENABLED = builder.comment("Allow Hollow Purple to remove eligible terrain blocks without drops.")
                .define("hollow_purple.terrain_destruction", true);
        GATE_VOLLEY_DAMAGE = builder.comment("Total Gate of Babylon damage per target across all four coordinated volleys.")
                .defineInRange("gate_of_babylon.total_damage", 4538.0D, 0.0D, 10000.0D);
        builder.pop();
        SERVER_SPEC = builder.build();
    }

    private MiniChaosConfig() {}
}
