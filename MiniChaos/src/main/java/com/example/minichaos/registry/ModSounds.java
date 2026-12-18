package com.example.minichaos.registry;

import com.example.minichaos.MiniChaos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Original sound events used by the Celestial Judgment ultimate. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MiniChaos.MOD_ID);

    public static final RegistryObject<SoundEvent> METEOR_LOCK = register("meteor_lock");
    public static final RegistryObject<SoundEvent> METEOR_FALL = register("meteor_fall");
    public static final RegistryObject<SoundEvent> METEOR_IMPACT = register("meteor_impact");
    public static final RegistryObject<SoundEvent> ECLIPSE_HOWL_INHALE = register("eclipse_howl_inhale");
    public static final RegistryObject<SoundEvent> ECLIPSE_HOWL_PEAK = register("eclipse_howl_pressure_peak");
    public static final RegistryObject<SoundEvent> ECLIPSE_HOWL_FIRST = register("eclipse_howl_first");
    public static final RegistryObject<SoundEvent> ECLIPSE_HOWL_SECOND = register("eclipse_howl_second");
    public static final RegistryObject<SoundEvent> ECLIPSE_HOWL_FINAL = register("eclipse_howl_final");
    public static final RegistryObject<SoundEvent> ATOMIC_INHALE = register("atomic_inhale");
    public static final RegistryObject<SoundEvent> ATOMIC_CHARGE_PEAK = register("atomic_charge_peak");
    public static final RegistryObject<SoundEvent> ATOMIC_RELEASE = register("atomic_release");
    public static final RegistryObject<SoundEvent> ATOMIC_SHOCKWAVE = register("atomic_shockwave");
    public static final RegistryObject<SoundEvent> ATOMIC_FADE = register("atomic_fade");
    public static final RegistryObject<SoundEvent> GATE_OPEN = register("celestial_gate_open");
    public static final RegistryObject<SoundEvent> DRAGON_EMERGE = register("celestial_dragon_emerge");
    public static final RegistryObject<SoundEvent> DRAGON_ROAR = register("celestial_dragon_roar");
    public static final RegistryObject<SoundEvent> WING_UNFURL = register("celestial_wing_unfurl");
    public static final RegistryObject<SoundEvent> WING_FLAP = register("celestial_wing_flap");
    public static final RegistryObject<SoundEvent> COSMIC_CHARGE = register("celestial_cosmic_charge");
    public static final RegistryObject<SoundEvent> CHARGE_PEAK = register("celestial_charge_peak");
    public static final RegistryObject<SoundEvent> JUDGMENT_FIRE = register("celestial_judgment_fire");
    public static final RegistryObject<SoundEvent> JUDGMENT_IMPACT = register("celestial_judgment_impact");
    public static final RegistryObject<SoundEvent> COSMIC_EXPLOSION = register("celestial_cosmic_explosion");
    public static final RegistryObject<SoundEvent> SHOCKWAVE = register("celestial_shockwave");
    public static final RegistryObject<SoundEvent> DRAGON_DEPART = register("celestial_dragon_depart");
    public static final RegistryObject<SoundEvent> GATE_CLOSE = register("celestial_gate_close");

    private static RegistryObject<SoundEvent> register(String name) {
        ResourceLocation id = new ResourceLocation(MiniChaos.MOD_ID, name);
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    private ModSounds() {}
}
