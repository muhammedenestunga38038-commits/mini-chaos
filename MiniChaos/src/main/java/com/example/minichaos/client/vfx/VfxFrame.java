package com.example.minichaos.client.vfx;

import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Everything the effect layers contribute to one rendered frame. */
final class VfxFrame {
    record Pass(ShaderInstance shader, Consumer<ShaderInstance> uniforms) {}

    final Vec3 camera;
    final List<Pass> passes = new ArrayList<>();
    float bloom = 0.5F, saturation = 1.0F, contrast = 1.0F, vignette, aberration, flash, bars;

    VfxFrame(Vec3 camera) {
        this.camera = camera;
    }

    static void set(ShaderInstance shader, String name, float value) {
        shader.safeGetUniform(name).set(value);
    }

    /** World position to the camera-relative space the shaders work in. */
    void position(ShaderInstance shader, String name, Vec3 world) {
        shader.safeGetUniform(name).set((float) (world.x - camera.x), (float) (world.y - camera.y),
                (float) (world.z - camera.z));
    }

    static float smooth(float from, float to, float x) {
        float t = Math.max(0.0F, Math.min(1.0F, (x - from) / (to - from)));
        return t * t * (3.0F - 2.0F * t);
    }

    /** 1 near the effect, fading to 0 so distant players keep their normal screen. */
    float proximity(Vec3 world, float near, float far) {
        return 1.0F - smooth(near, far, (float) camera.distanceTo(world));
    }
}
