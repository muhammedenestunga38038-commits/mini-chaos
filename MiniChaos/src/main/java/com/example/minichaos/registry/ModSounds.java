package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Original sound events for the active abilities and the Reality Marble. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MiniChaos.MOD_ID);

    public static final RegistryObject<SoundEvent> ATOMIC_INHALE = register("atomic_inhale");
    public static final RegistryObject<SoundEvent> ATOMIC_CHARGE_PEAK = register("atomic_charge_peak");
    public static final RegistryObject<SoundEvent> ATOMIC_RELEASE = register("atomic_release");
    public static final RegistryObject<SoundEvent> ATOMIC_SHOCKWAVE = register("atomic_shockwave");
    public static final RegistryObject<SoundEvent> ATOMIC_FADE = register("atomic_fade");
    public static final RegistryObject<SoundEvent> HOLLOW_CHARGE = register("hollow_charge");
    public static final RegistryObject<SoundEvent> HOLLOW_BLUE = register("hollow_blue");
    public static final RegistryObject<SoundEvent> HOLLOW_RED = register("hollow_red");
    public static final RegistryObject<SoundEvent> HOLLOW_MERGE = register("hollow_merge");
    public static final RegistryObject<SoundEvent> HOLLOW_PULSE = register("hollow_pulse");
    public static final RegistryObject<SoundEvent> HOLLOW_PEAK = register("hollow_peak");
    public static final RegistryObject<SoundEvent> HOLLOW_FIRE = register("hollow_fire");
    public static final RegistryObject<SoundEvent> HOLLOW_IMPACT = register("hollow_impact");
    public static final RegistryObject<SoundEvent> HOLLOW_SHOCKWAVE = register("hollow_shockwave");
    public static final RegistryObject<SoundEvent> HOLLOW_FADE = register("hollow_fade");
    public static final RegistryObject<SoundEvent> UBW_REALITY_OPEN = register("ubw_reality_open");
    public static final RegistryObject<SoundEvent> UBW_GEAR_RESONANCE = register("ubw_gear_resonance");
    public static final RegistryObject<SoundEvent> UBW_FIELD_STABILIZE = register("ubw_field_stabilize");
    public static final RegistryObject<SoundEvent> UBW_REALITY_CLOSE = register("ubw_reality_close");
    public static final RegistryObject<SoundEvent> TENGAI_OMEN = register("tengai_omen");
    public static final RegistryObject<SoundEvent> TENGAI_REVEAL = register("tengai_reveal");
    public static final RegistryObject<SoundEvent> TENGAI_DESCENT = register("tengai_descent");
    public static final RegistryObject<SoundEvent> TENGAI_IMPACT = register("tengai_impact");
    public static final RegistryObject<SoundEvent> TENGAI_AFTERMATH = register("tengai_aftermath");
    public static final RegistryObject<SoundEvent> UBW_PORTAL_OPEN = register("ubw_portal_open");
    public static final RegistryObject<SoundEvent> UBW_SWORD_LAUNCH = register("ubw_sword_launch");
    public static final RegistryObject<SoundEvent> UBW_SWORD_IMPACT = register("ubw_sword_impact");

    private static RegistryObject<SoundEvent> register(String name) {
        ResourceLocation id = new ResourceLocation(MiniChaos.MOD_ID, name);
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    private ModSounds() {}
}
