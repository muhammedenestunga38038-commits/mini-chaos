package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Original sound events for the three active abilities. */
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
    public static final RegistryObject<SoundEvent> BABYLON_GATE_OPEN = register("gate_open");
    public static final RegistryObject<SoundEvent> BABYLON_GATE_VOLLEY = register("gate_volley");
    public static final RegistryObject<SoundEvent> BABYLON_GATE_CLOSE = register("gate_close");
    public static final RegistryObject<SoundEvent> BABYLON_SWORD_RELEASE = register("gate_sword_release");
    public static final RegistryObject<SoundEvent> BABYLON_SWORD_FLIGHT = register("gate_sword_flight");

    private static RegistryObject<SoundEvent> register(String name) {
        ResourceLocation id = new ResourceLocation(MiniChaos.MOD_ID, name);
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    private ModSounds() {}
}
