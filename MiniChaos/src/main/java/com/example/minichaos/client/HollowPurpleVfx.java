package com.example.minichaos.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-side state for the six-stage Hollow Purple formation and projectile. */
public final class HollowPurpleVfx {

    public static final class Effect {
        public final int entityId, stage, elapsed;
        public final double x, y, z;
        public final float yaw, pitch;
        public final double projectileDistance;
        public final boolean projectileStopped;
        public final int impactAge;
        private final long receivedNanos = System.nanoTime();

        Effect(int id, int stage, double x, double y, double z, float yaw, float pitch,
               int elapsed, double projectileDistance, boolean projectileStopped, int impactAge) {
            this.entityId = id; this.stage = stage; this.x = x; this.y = y; this.z = z;
            this.yaw = yaw; this.pitch = pitch; this.elapsed = elapsed;
            this.projectileDistance = projectileDistance;
            this.projectileStopped = projectileStopped; this.impactAge = impactAge;
        }

        /** Ticks since the cast began, interpolated between server packets. */
        public float ageTicks() {
            return elapsed + (System.nanoTime() - receivedNanos) / 50_000_000.0F;
        }

        public double currentProjectileDistance() {
            if (projectileStopped) return projectileDistance;
            double predicted = com.example.minichaos.ability.HollowPurpleTimeline.distance(
                    ageTicks() - com.example.minichaos.ability.HollowPurpleTimeline.RELEASE);
            // Never run more than about one tick ahead of the server-confirmed position.
            return Math.max(projectileDistance, Math.min(projectileDistance + 1.8D, predicted));
        }

        public float currentImpactAge() {
            return impactAge < 0 ? -1.0F
                    : impactAge + (System.nanoTime() - receivedNanos) / 50_000_000.0F;
        }
    }

    private static final Map<Integer, Effect> ACTIVE = new ConcurrentHashMap<>();

    public static void update(int id, int stage, double x, double y, double z,
                              float yaw, float pitch, int elapsed, double projectileDistance,
                              boolean projectileStopped, int impactAge) {
        if (stage < 0) { ACTIVE.remove(id); return; }
        if (stage > 7 || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Float.isFinite(yaw) || !Float.isFinite(pitch) || elapsed < 0
                || !Double.isFinite(projectileDistance) || projectileDistance < 0.0D
                || projectileDistance > 80.0D || impactAge < -1) return;
        ACTIVE.put(id, new Effect(id, stage, x, y, z, yaw, pitch, elapsed,
                projectileDistance, projectileStopped, impactAge));
    }

    public static Map<Integer, Effect> active() {
        ACTIVE.entrySet().removeIf(e -> e.getValue().ageTicks() > 520.0F
                || System.nanoTime() - e.getValue().receivedNanos > 10_000_000_000L);
        return ACTIVE;
    }
    public static boolean isActive(int id) { return ACTIVE.containsKey(id); }
    public static void clearAll() { ACTIVE.clear(); ActivationGuard.reset(); }
    private HollowPurpleVfx() {}
}
