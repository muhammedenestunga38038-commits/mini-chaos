package com.example.minichaos.registry;

import net.minecraftforge.common.ForgeConfigSpec;

/** Server-owner controls for the destructive parts of the remaining destructive abilities. */
public final class MiniChaosConfig {
    public static final ForgeConfigSpec SERVER_SPEC;
    public static final ForgeConfigSpec.BooleanValue ATOMIC_TERRAIN_ENABLED;
    public static final ForgeConfigSpec.BooleanValue HOLLOW_TERRAIN_ENABLED;
    public static final ForgeConfigSpec.DoubleValue ATOMIC_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue HOLLOW_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue UBW_DAMAGE;
    public static final ForgeConfigSpec.IntValue ATOMIC_CRATER_RADIUS;
    public static final ForgeConfigSpec.IntValue ATOMIC_BLOCKS_PER_TICK;
    public static final ForgeConfigSpec.IntValue ATOMIC_MAX_BLOCKS;
    public static final ForgeConfigSpec.IntValue ATOMIC_TICK_MILLIS;
    public static final ForgeConfigSpec.DoubleValue TENGAI_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue PHOENIX_DAMAGE;
    public static final ForgeConfigSpec.IntValue TENGAI_CRATER_RADIUS;
    public static final ForgeConfigSpec.DoubleValue UBW_PULSE_RADIUS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("abilities");
        ATOMIC_DAMAGE = builder.comment("Cosmic Atomic total damage per eligible target across the full 10-second sustained release (20 pulses).")
                .defineInRange("cosmic_atomic.damage", 6500.0D, 0.0D, 10000.0D);
        ATOMIC_TERRAIN_ENABLED = builder.comment("Allow Cosmic Atomic to remove eligible terrain blocks without drops.")
                .define("i_am_atomic.terrain_destruction", true);
        ATOMIC_CRATER_RADIUS = builder.comment("Cosmic Atomic block destruction radius. 100 is the hard maximum.")
                .defineInRange("i_am_atomic.crater_radius", 100, 8, 100);
        ATOMIC_BLOCKS_PER_TICK = builder.comment("Most block positions processed per server tick, shared by all craters.")
                .defineInRange("i_am_atomic.block_budget_per_tick", 6000, 256, 32768);
        ATOMIC_TICK_MILLIS = builder.comment("Time limit per server tick for crater work, in milliseconds.")
                .defineInRange("i_am_atomic.crater_milliseconds_per_tick", 9, 2, 40);
        ATOMIC_MAX_BLOCKS = builder.comment("Most blocks one activation may remove before it stops.")
                .defineInRange("i_am_atomic.max_blocks_per_activation", 600000, 1000, 2000000);
        PHOENIX_DAMAGE = builder.comment("Phoenix Ninth Form total damage (40% dash, 60% landing).")
                .defineInRange("phoenix_form.damage", 1000.0D, 0.0D, 1000000.0D);
        TENGAI_DAMAGE = builder.comment("Tengai Shinsei impact damage (one hit per target).")
                .defineInRange("tengai_shinsei.damage", 1200.0D, 0.0D, 1000000.0D);
        TENGAI_CRATER_RADIUS = builder.comment("Tengai Shinsei crater radius in blocks.")
                .defineInRange("tengai_shinsei.crater_radius", 24, 4, 48);
        HOLLOW_DAMAGE = builder.comment("Hollow Purple damage per target hit by the moving sphere.")
                .defineInRange("hollow_purple.damage", 2500.0D, 0.0D, 10000.0D);
        HOLLOW_TERRAIN_ENABLED = builder.comment("Allow Hollow Purple to remove terrain blocks without drops.")
                .define("hollow_purple.terrain_destruction", true);
        UBW_DAMAGE = builder.comment("Legacy compatibility setting; UBW currently distributes 1850 base damage across 25 confirmed sword hits at 74 damage each.")
                .defineInRange("unlimited_blade_works.pulse_damage", 123.333D, 0.0D, 1000.0D);
        UBW_PULSE_RADIUS = builder.comment("Legacy setting retained for existing configs; direct sword projectiles use entity hitboxes instead.")
                .defineInRange("unlimited_blade_works.pulse_radius", 32.0D, 1.0D, 64.0D);
        builder.pop();
        SERVER_SPEC = builder.build();
    }

    private MiniChaosConfig() {}
}
