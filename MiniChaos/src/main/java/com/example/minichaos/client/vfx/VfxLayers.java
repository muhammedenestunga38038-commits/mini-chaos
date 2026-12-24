package com.example.minichaos.client.vfx;

import com.example.minichaos.client.AtomicVfx;
import com.example.minichaos.client.HollowPurpleVfx;
import com.example.minichaos.client.UnlimitedBladeWorksVfx;
import com.example.minichaos.client.cinematic.AbilityTimelines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;

import static com.example.minichaos.client.vfx.VfxFrame.set;
import static com.example.minichaos.client.vfx.VfxFrame.smooth;

/** Turns each synchronised ability timeline into shader passes and grading. */
final class VfxLayers {
    static void collect(VfxFrame frame) {
        int self = Minecraft.getInstance().player == null ? Integer.MIN_VALUE : Minecraft.getInstance().player.getId();
        if (VfxShaders.blade != null) {
            for (UnlimitedBladeWorksVfx.Effect fx : UnlimitedBladeWorksVfx.active().values()) blade(frame, fx, fx.entityId == self);
        }
        if (VfxShaders.atomic != null) {
            for (AtomicVfx.Effect fx : AtomicVfx.active().values()) atomic(frame, fx, fx.entityId == self);
        }
        if (VfxShaders.hollow != null) {
            for (HollowPurpleVfx.Effect fx : HollowPurpleVfx.active().values()) hollow(frame, fx, fx.entityId == self);
        }
    }

    private static void hollow(VfxFrame frame, HollowPurpleVfx.Effect fx, boolean own) {
        AbilityTimelines.Hollow h = AbilityTimelines.hollow(fx);
        float near = Math.max(frame.proximity(h.origin(), 48.0F, 140.0F), frame.proximity(h.purple(), 32.0F, 120.0F));
        if (!own && frame.camera.distanceTo(h.purple()) > 192.0D && frame.camera.distanceTo(h.origin()) > 192.0D) return;
        frame.passes.add(new VfxFrame.Pass(VfxShaders.hollow, shader -> {
            frame.position(shader, "BluePos", h.blue());
            set(shader, "BlueR", h.blueRadius());
            set(shader, "BlueI", h.blueIntensity());
            frame.position(shader, "RedPos", h.red());
            set(shader, "RedR", h.redRadius());
            set(shader, "RedI", h.redIntensity());
            frame.position(shader, "PurplePos", h.purple());
            set(shader, "PurpleR", h.purpleRadius());
            set(shader, "PurpleI", h.purpleIntensity());
            set(shader, "Converge", h.converge());
            set(shader, "Fusion", h.fusion());
            set(shader, "Pulse", h.pulse());
            shader.safeGetUniform("FlightDir").set((float) h.caster().forward().x, (float) h.caster().forward().y,
                    (float) h.caster().forward().z);
            frame.position(shader, "LaunchPos", h.launch());
            set(shader, "Trail", h.trail());
            frame.position(shader, "ImpactPos", h.impact());
            set(shader, "ImpactAge", h.burstAge());
            set(shader, "Darkness", h.darkness() * near);
        }));
        frame.flash = Math.max(frame.flash, h.flash() * near);
        frame.aberration = Math.max(frame.aberration, h.aberration() * near);
        if (own) {
            frame.bars = smooth(0.0F, 16.0F, h.time()) * (1.0F - smooth(440.0F, 460.0F, h.time()));
            frame.vignette = 0.6F;
            frame.saturation = 1.08F;
            frame.contrast = 1.06F;
        }
    }

    private static void atomic(VfxFrame frame, AtomicVfx.Effect fx, boolean own) {
        float age = AbilityTimelines.atomicAge(fx);
        Vec3 center = AbilityTimelines.atomicCenter(fx);
        float near = frame.proximity(center, 140.0F, 260.0F);
        if (near <= 0.0F) return;
        float dark = age < 200.0F ? 0.62F * smooth(0.0F, 180.0F, age) : 0.55F * (1.0F - smooth(330.0F, 500.0F, age));
        float flash = (float) Math.exp(-Math.max(age - 202.0F, 0.0F) / 8.0F) * smooth(196.0F, 202.0F, age);
        frame.passes.add(new VfxFrame.Pass(VfxShaders.atomic, shader -> {
            frame.position(shader, "Center", center);
            set(shader, "Age", age);
            set(shader, "Darkness", dark * near);
        }));
        frame.bloom = 0.65F;
        frame.flash = Math.max(frame.flash, flash * near);
        frame.aberration = Math.max(frame.aberration, (0.25F + flash) * near);
        if (own) {
            frame.vignette = 0.55F;
            frame.contrast = 1.06F;
            frame.bars = smooth(0.0F, 20.0F, age) * (1.0F - smooth(480.0F, 500.0F, age));
        }
    }

    private static void blade(VfxFrame frame, UnlimitedBladeWorksVfx.Effect fx, boolean own) {
        Vec3 center = new Vec3(fx.x, fx.y, fx.z);
        float age = fx.ageTicks();
        // The Reality Marble only transforms the sky for players standing inside it.
        if (age > 600.0F || frame.camera.distanceTo(center) > 72.0D) return;
        frame.passes.add(new VfxFrame.Pass(VfxShaders.blade, shader -> {
            frame.position(shader, "Center", center);
            set(shader, "Age", age);
        }));
        if (own) frame.vignette = Math.max(frame.vignette, 0.4F);
    }

    private VfxLayers() {}
}
