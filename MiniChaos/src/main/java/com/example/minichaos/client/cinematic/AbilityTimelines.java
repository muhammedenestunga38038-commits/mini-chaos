package com.example.minichaos.client.cinematic;

import com.example.minichaos.client.AtomicVfx;
import com.example.minichaos.ability.HollowPurpleTimeline;
import com.example.minichaos.ability.TengaiTimeline;
import com.example.minichaos.client.HollowPurpleVfx;
import net.minecraft.world.phys.Vec3;

/** Single source of truth for where and when things happen, shared by shaders, camera and poses. */
public final class AbilityTimelines {
    // Cosmic Atomic: charge, release, fade.
    public static final float CHARGE_END = 200.0F, RELEASE_END = 400.0F, ATOMIC_END = 500.0F;

    public record Frame(Vec3 origin, Vec3 flat, Vec3 right, Vec3 forward) {
        /** Point relative to the caster: (to their right, up, ahead). */
        public Vec3 at(double r, double u, double f) {
            return origin.add(right.scale(r)).add(0.0D, u, 0.0D).add(flat.scale(f));
        }
    }

    public static Frame frame(double x, double y, double z, float yawDegrees, float pitchDegrees) {
        double yaw = Math.toRadians(yawDegrees), pitch = Math.toRadians(pitchDegrees);
        Vec3 flat = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
        Vec3 right = new Vec3(-Math.cos(yaw), 0.0D, -Math.sin(yaw));
        Vec3 forward = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        return new Frame(new Vec3(x, y, z), flat, right, forward);
    }

    public record Hollow(float time, Frame caster, Vec3 blue, float blueRadius, float blueIntensity,
                         Vec3 red, float redRadius, float redIntensity,
                         Vec3 purple, float purpleRadius, float purpleIntensity, float converge,
                         float fusion, float pulse,
                         Vec3 launch, float trail, Vec3 impact, float impactAge, float burstAge,
                         float darkness, float flash, float aberration) {
        public Vec3 origin() { return caster.origin(); }
    }

    public static Hollow hollow(HollowPurpleVfx.Effect fx) {
        float t = fx.ageTicks();
        Frame c = frame(fx.x, fx.y, fx.z, fx.yaw, fx.pitch);
        Vec3 blueHand = c.at(-0.85D, 1.35D, 0.65D), redHand = c.at(0.85D, 1.35D, 0.65D), front = c.at(0.0D, 1.6D, 1.7D);
        Vec3 launch = c.origin().add(0.0D, 1.48D, 0.0D).add(c.forward().scale(1.82D));
        Vec3 blue = blueHand, red = redHand, purple = front;
        float blueR = 0, redR = 0, purpleR = 0, blueI = 0, redI = 0, purpleI = 0, converge = 0, trail = 0;
        float fusion = -1, pulse = -1, flash = 0, aberration = 0.2F;
        float dark = 0.45F * ss(0, HollowPurpleTimeline.RED_START, t);

        if (t < HollowPurpleTimeline.CONVERGE_START) {
            // Blue compresses inward as it grows; red pushes out in pressure pulses.
            blueR = 0.42F * ss(HollowPurpleTimeline.BLUE_START, HollowPurpleTimeline.BLUE_START + 40, t)
                    * (1.0F + 0.05F * (float) Math.sin(t * 0.45F));
            blueI = ss(HollowPurpleTimeline.BLUE_START, HollowPurpleTimeline.BLUE_START + 16, t);
            redR = 0.42F * ss(HollowPurpleTimeline.RED_START, HollowPurpleTimeline.RED_START + 40, t)
                    * (1.0F + 0.09F * (float) Math.max(0.0, Math.sin(t * 0.8F)));
            redI = ss(HollowPurpleTimeline.RED_START, HollowPurpleTimeline.RED_START + 14, t);
            dark += 0.15F * ss(HollowPurpleTimeline.RED_START, HollowPurpleTimeline.RED_START + 30, t);
        } else if (t < HollowPurpleTimeline.FUSION_START) {
            // Both sources spiral around the fusion point in the caster's right/up plane.
            float k = (t - HollowPurpleTimeline.CONVERGE_START)
                    / (HollowPurpleTimeline.FUSION_START - HollowPurpleTimeline.CONVERGE_START);
            double angle = k * k * 13.0D, radius = 1.7D * (1.0D - ss(0.3F, 1.0F, k)) + 0.28D;
            Vec3 orbit = c.right().scale(-Math.cos(angle) * radius).add(0.0D, Math.sin(angle) * radius, 0.0D);
            float merge = ss(0.0F, 0.3F, k);
            blue = blueHand.lerp(front.add(orbit), merge);
            red = redHand.lerp(front.subtract(orbit), merge);
            blueR = redR = 0.4F - 0.08F * ss(0.7F, 1.0F, k);
            blueI = redI = 1.0F - 0.2F * ss(0.0F, 0.3F, k);
            converge = ss(0.05F, 0.45F, k);
            dark = 0.6F + 0.14F * k;
            aberration = 0.2F + 0.6F * k;
        } else if (t < HollowPurpleTimeline.FORM_START) {
            // Surfaces squeeze into each other while a new core grows at the meeting point.
            fusion = (t - HollowPurpleTimeline.FUSION_START)
                    / (HollowPurpleTimeline.FORM_START - HollowPurpleTimeline.FUSION_START);
            Vec3 offset = c.right().scale(-0.28D * (1.0F - ss(0.0F, 0.55F, fusion)));
            blue = front.add(offset);
            red = front.subtract(offset);
            blueR = redR = 0.32F * (1.0F - ss(0.25F, 0.75F, fusion));
            blueI = redI = 1.0F - ss(0.35F, 0.75F, fusion);
            converge = 1.0F - ss(0.3F, 0.7F, fusion);
            purpleR = 0.85F * ss(0.2F, 1.0F, fusion);
            purpleI = ss(0.2F, 0.6F, fusion);
            dark = 0.78F - 0.25F * (float) Math.exp(-sq((fusion - 0.25F) / 0.18F));
            aberration = 0.9F;
        } else if (t < HollowPurpleTimeline.RELEASE) {
            float grow = ss(HollowPurpleTimeline.FORM_START, HollowPurpleTimeline.ANTICIPATION_START, t);
            purpleR = 0.85F + 1.57F * grow;
            purpleI = 1.0F;
            purple = front.lerp(launch.add(c.forward().scale(HollowPurpleTimeline.START_DISTANCE)), grow);
            dark = 0.76F;
            aberration = 0.5F;
            if (t >= HollowPurpleTimeline.ANTICIPATION_START) {
                pulse = (t - HollowPurpleTimeline.ANTICIPATION_START)
                        / (HollowPurpleTimeline.RELEASE - HollowPurpleTimeline.ANTICIPATION_START);
                purpleR *= 1.0F - 0.14F * (float) Math.sin(Math.PI * pulse);
                purpleI = 1.0F + 0.3F * pulse;
            }
        } else {
            purple = launch.add(c.forward().scale(fx.currentProjectileDistance()));
            purpleR = 2.42F;
            purpleI = 1.0F;
            trail = ss(HollowPurpleTimeline.RELEASE, HollowPurpleTimeline.RELEASE + 8, t);
            dark = 0.6F;
            flash = 0.4F * (float) Math.exp(-(t - HollowPurpleTimeline.RELEASE) / 3.0F);
        }
        flash = Math.max(flash, 0.85F * (float) Math.exp(-sq((t - HollowPurpleTimeline.FUSION_START - 8.0F) / 4.0F)));

        Vec3 impact = launch.add(c.forward().scale(fx.currentProjectileDistance()));
        float age = fx.currentImpactAge();
        if (age >= 0.0F) {
            // Implode for seven ticks, then burst.
            float collapse = 1.0F - ss(0.0F, 7.0F, age);
            purpleR = 2.42F * collapse;
            purpleI = collapse;
            trail = (float) Math.exp(-age / 22.0F);
            flash = 0.8F * (float) Math.exp(-sq((age - 7.0F) / 5.0F));
            aberration = 0.2F + 1.5F * (float) Math.exp(-age / 15.0F);
            dark = 0.6F * (1.0F - ss(50.0F, 108.0F, age));
        }
        return new Hollow(t, c, blue, blueR, blueI, red, redR, redI, purple, purpleR, purpleI, converge, fusion,
                pulse, launch, trail, impact, age, age >= 7.0F ? age - 7.0F : -1.0F, dark, flash, aberration);
    }

    public static float atomicAge(AtomicVfx.Effect fx) {
        float local = fx.ageTicks();
        if (fx.stage == 0) return Math.min(CHARGE_END, local);
        if (fx.stage == 1) return CHARGE_END + Math.min(200.0F, local);
        return RELEASE_END + Math.min(100.0F, local);
    }

    /** Same point the server damages and craters around (8 blocks ahead). */
    public static Vec3 atomicCenter(AtomicVfx.Effect fx) {
        return frame(fx.x, fx.y, fx.z, fx.yaw, 0.0F).at(0.0D, 0.0D, 8.0D);
    }

    private static Vec3 meteorStart(com.example.minichaos.client.TengaiVfx.Effect fx) {
        Frame c = frame(fx.x, fx.y, fx.z, fx.yaw, 0.0F);
        return c.at(0.0D, TengaiTimeline.START_HEIGHT, 45.0D);
    }

    /** The meteor hangs in the clouds during the reveal, then falls with accelerating weight. */
    public static Vec3 meteor(com.example.minichaos.client.TengaiVfx.Effect fx, float age) {
        float k = Math.max(0.0F, Math.min(1.0F,
                (age - TengaiTimeline.DESCENT) / (TengaiTimeline.IMPACT - TengaiTimeline.DESCENT)));
        return meteorStart(fx).lerp(new Vec3(fx.x, fx.y + 6.0D, fx.z), k * k);
    }

    public static Vec3 meteorTrail(com.example.minichaos.client.TengaiVfx.Effect fx) {
        return meteorStart(fx).subtract(fx.x, fx.y + 6.0D, fx.z).normalize();
    }

    public static float ss(float from, float to, float x) {
        float t = Math.max(0.0F, Math.min(1.0F, (x - from) / (to - from)));
        return t * t * (3.0F - 2.0F * t);
    }

    private static float sq(float x) { return x * x; }

    private AbilityTimelines() {}
}
