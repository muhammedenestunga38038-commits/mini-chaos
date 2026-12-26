package com.example.minichaos.client.cinematic;

import com.example.minichaos.ability.HollowPurpleTimeline;
import com.example.minichaos.client.AtomicVfx;
import com.example.minichaos.client.HollowPurpleVfx;
import com.example.minichaos.client.UnlimitedBladeWorksVfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import static com.example.minichaos.client.cinematic.AbilityTimelines.ss;

/** Shot lists. A new shot id is a hard cut; the same id glides. */
final class CinematicScripts {
    private static boolean released;

    record Shot(int id, Vec3 eye, Vec3 look, float fov, float follow, float shake) {}

    static Shot current(LocalPlayer player) {
        HollowPurpleVfx.Effect hollow = HollowPurpleVfx.active().get(player.getId());
        if (hollow != null) return hollow(AbilityTimelines.hollow(hollow));
        AtomicVfx.Effect atomic = AtomicVfx.active().get(player.getId());
        if (atomic != null) return atomic(atomic);
        UnlimitedBladeWorksVfx.Effect blades = UnlimitedBladeWorksVfx.active().get(player.getId());
        if (blades == null) {
            released = false;
        } else {
            // The sequence lasts as long as the Marble; sneaking after the reveal hands control back.
            if (blades.ageTicks() > 124.0F && Minecraft.getInstance().options.keyShift.isDown()) released = true;
            if (!released && blades.ageTicks() < 599.0F) return blades(blades, player);
        }
        return null;
    }

    /** Orbit point around the caster: angle 0 is in front, positive to their right. */
    private static Vec3 orbit(AbilityTimelines.Frame c, double degrees, double radius, double height) {
        double a = Math.toRadians(degrees);
        return c.at(Math.sin(a) * radius, height, Math.cos(a) * radius);
    }

    private static double mix(double a, double b, float k) { return a + (b - a) * k; }

    private static Shot hollow(AbilityTimelines.Hollow h) {
        float t = h.time(), age = h.impactAge();
        AbilityTimelines.Frame c = h.caster();
        if (age >= 0.0F) {
            Vec3 impact = h.impact();
            double a = 0.006D * age;
            Vec3 offset = c.right().scale(-20.0D * Math.cos(a)).add(c.flat().scale(-20.0D * Math.cos(a) + 14.0D * Math.sin(a)))
                    .add(0.0D, 12.0D, 0.0D);
            Vec3 eye = impact.add(offset), look = impact.add(0.0D, 1.5D, 0.0D);
            // Final three seconds: glide back to the player's own eyes.
            float home = ss(HollowPurpleTimeline.TOTAL - 60, HollowPurpleTimeline.TOTAL - 4, t);
            Vec3 own = c.at(0.0D, 1.62D, 0.0D);
            float shake = 2.2F * (float) Math.exp(-Math.abs(age - 8.0F) / 14.0F);
            return new Shot(9, eye.lerp(own, home), look.lerp(own.add(c.forward().scale(10.0D)), home),
                    (float) mix(1.08D, 1.0D, home), 0.3F, shake);
        }
        Vec3 front = c.at(0.0D, 1.6D, 1.7D);
        if (t < HollowPurpleTimeline.BLUE_START) {          // medium shot of the caster
            return new Shot(1, orbit(c, 28.0D, 4.4D, 1.7D), c.at(0.0D, 1.3D, 0.2D), 1.0F, 0.35F, 0.0F);
        }
        if (t < HollowPurpleTimeline.RED_START) {           // push in on blue
            float k = ss(HollowPurpleTimeline.BLUE_START, HollowPurpleTimeline.RED_START, t);
            return new Shot(2, orbit(c, mix(-60.0D, -28.0D, k), mix(3.8D, 2.9D, k), 1.65D),
                    c.at(-0.7D, 1.38D, 0.65D), (float) mix(1.0D, 0.9D, k), 0.35F, 0.0F);
        }
        if (t < HollowPurpleTimeline.CONVERGE_START) {      // reveal red with blue still in frame
            float k = ss(HollowPurpleTimeline.RED_START, HollowPurpleTimeline.CONVERGE_START, t);
            return new Shot(3, orbit(c, mix(36.0D, 0.0D, k), mix(4.2D, 5.4D, k), mix(1.5D, 2.1D, k)),
                    c.at(0.0D, 1.4D, 0.65D), 1.0F, 0.35F, 0.05F);
        }
        if (t < HollowPurpleTimeline.FUSION_START) {        // nearly head-on: both sources stay visible
            float k = ss(HollowPurpleTimeline.CONVERGE_START, HollowPurpleTimeline.FUSION_START, t);
            return new Shot(4, orbit(c, mix(-12.0D, 12.0D, k), mix(7.6D, 5.6D, k), mix(2.5D, 1.9D, k)), front,
                    (float) mix(1.0D, 0.9D, k), 0.35F, 0.5F * ss(160.0F, 192.0F, t));
        }
        if (t < HollowPurpleTimeline.FORM_START) {          // the collision
            float k = ss(HollowPurpleTimeline.FUSION_START, HollowPurpleTimeline.FORM_START, t);
            return new Shot(5, orbit(c, 16.0D, mix(5.4D, 4.6D, k), 1.8D), front, 0.9F, 0.3F,
                    1.5F * (float) Math.exp(-Math.abs(t - 200.0F) / 6.0F));
        }
        if (t < HollowPurpleTimeline.RELEASE) {             // hero angle on the completed sphere
            float k = ss(HollowPurpleTimeline.FORM_START, HollowPurpleTimeline.RELEASE, t);
            return new Shot(6, orbit(c, mix(22.0D, 100.0D, k), mix(7.0D, 11.0D, k), mix(0.7D, 3.2D, k)),
                    h.purple(), (float) mix(0.9D, 1.05D, k), 0.3F, 0.15F + 0.35F * ss(264.0F, 284.0F, t));
        }
        float travel = t - HollowPurpleTimeline.RELEASE;
        float side = ss(12.0F, 30.0F, travel);
        Vec3 shoulder = c.at(2.4D, 2.5D, -3.8D);
        Vec3 tracking = h.purple().add(c.right().scale(11.0D)).add(c.flat().scale(-7.0D)).add(0.0D, 3.5D, 0.0D);
        return new Shot(7, shoulder.lerp(tracking, side), h.purple().add(c.forward().scale(3.0D * side)),
                (float) mix(1.12D, 1.0D, side), 0.65F, 1.6F * (float) Math.exp(-travel / 9.0F) + 0.1F);
    }

    private static Shot atomic(AtomicVfx.Effect fx) {
        float t = AbilityTimelines.atomicAge(fx);
        AbilityTimelines.Frame c = AbilityTimelines.frame(fx.x, fx.y, fx.z, fx.yaw, 0.0F);
        Vec3 center = AbilityTimelines.atomicCenter(fx);
        if (t < 90.0F) {          // activation: close on the caster and the blade
            float k = ss(0.0F, 90.0F, t);
            return new Shot(11, orbit(c, mix(150.0D, 35.0D, k), 4.0D, mix(2.2D, 1.3D, k)), c.at(0.0D, 1.8D, 0.3D),
                    1.0F, 0.35F, 0.0F);
        }
        if (t < 165.0F) {         // gathering: orbit and rise to reveal the sigil
            float k = ss(90.0F, 165.0F, t);
            return new Shot(12, orbit(c, mix(-40.0D, -130.0D, k), mix(9.0D, 17.0D, k), mix(3.0D, 8.0D, k)),
                    c.at(0.0D, 4.5D, 5.0D), 1.05F, 0.3F, 0.2F * k);
        }
        if (t < 205.0F) {         // anticipation: low angle on the raised sword, then the strike
            return new Shot(13, orbit(c, 55.0D, 5.0D, 0.7D), c.at(0.0D, t < 196.0F ? 2.4D : 1.0D, 1.0D),
                    0.92F, 0.3F, 0.3F);
        }
        float k = ss(205.0F, 320.0F, t);
        float home = ss(440.0F, 496.0F, t);
        Vec3 eye = orbit(c, mix(150.0D, 122.0D, k), mix(34.0D, 62.0D, k), mix(9.0D, 24.0D, k));
        Vec3 look = center.add(0.0D, mix(7.0D, 15.0D, k), 0.0D);
        Vec3 own = c.at(0.0D, 1.62D, 0.0D);
        return new Shot(14, eye.lerp(own, home), look.lerp(own.add(c.flat().scale(10.0D)), home),
                (float) mix(1.1D, 1.0D, home), 0.3F, 2.6F * (float) Math.exp(-Math.abs(t - 220.0F) / 40.0F));
    }

    /** Launch ticks of the five salvos on the server. */
    private static final float[] SALVOS = {124.0F, 202.0F, 280.0F, 358.0F, 436.0F};

    private static Shot blades(UnlimitedBladeWorksVfx.Effect fx, LocalPlayer player) {
        float t = fx.ageTicks();
        AbilityTimelines.Frame c = AbilityTimelines.frame(fx.x, fx.y, fx.z, fx.yaw, 0.0F);
        // Follow where the caster actually stands during the battle.
        AbilityTimelines.Frame live = AbilityTimelines.frame(player.getX(), player.getY(), player.getZ(), fx.yaw, 0.0F);
        if (t < 60.0F) {                 // activation
            float k = ss(0.0F, 60.0F, t);
            return new Shot(21, orbit(c, mix(20.0D, 80.0D, k), mix(3.5D, 7.0D, k), mix(1.0D, 2.4D, k)),
                    c.at(0.0D, 1.6D, 0.0D), 0.95F, 0.3F, 0.15F);
        }
        if (t < 118.0F) {                // full reveal: climb and pull back over the sword field
            float k = ss(60.0F, 118.0F, t);
            return new Shot(22, orbit(c, mix(160.0D, 185.0D, k), mix(8.0D, 24.0D, k), mix(3.0D, 13.0D, k)),
                    c.at(0.0D, mix(3.0D, 6.0D, k), mix(6.0D, 34.0D, k)), (float) mix(1.0D, 1.12D, k), 0.3F, 0.0F);
        }
        if (t >= 520.0F) {               // conclusion, then home
            float k = ss(520.0F, 562.0F, t), home = ss(560.0F, 596.0F, t);
            Vec3 eye = orbit(live, mix(150.0D, 200.0D, k), mix(10.0D, 20.0D, k), mix(4.0D, 11.0D, k));
            Vec3 look = live.at(0.0D, mix(3.0D, 8.0D, k), 20.0D);
            Vec3 own = live.at(0.0D, 1.62D, 0.0D);
            return new Shot(40, eye.lerp(own, home), look.lerp(own.add(live.flat().scale(10.0D)), home),
                    (float) mix(1.08D, 1.0D, home), 0.3F, 0.0F);
        }
        for (int i = 0; i < SALVOS.length; i++) {
            float since = t - SALVOS[i];
            if (since < -8.0F || since >= 40.0F) continue;
            // Attack presentation: gates in the foreground, target beyond; alternate sides.
            double side = i % 2 == 0 ? 1.0D : -1.0D;
            float k = ss(-8.0F, 40.0F, since);
            return new Shot(30 + i, live.at(side * mix(9.0D, 5.0D, k), mix(3.0D, 5.0D, k), mix(-11.0D, -9.0D, k)),
                    live.at(0.0D, 3.2D, mix(0.0D, 9.0D, ss(10.0F, 30.0F, since))), 1.04F, 0.35F,
                    0.5F * (float) Math.exp(-Math.abs(since - 12.0F) / 5.0F));
        }
        // Between salvos: a slow, wide orbit of the battlefield around the caster.
        double angle = 70.0D + t * 0.42D;
        return new Shot(23, orbit(live, angle, 13.0D, 4.6D), live.at(0.0D, 2.4D, 0.0D), 1.05F, 0.14F, 0.0F);
    }

    private CinematicScripts() {}
}
