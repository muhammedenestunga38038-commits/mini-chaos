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

        /** Stage-local clock, interpolated between packets. The server packet already subtracts
         * the phase start before sending elapsedTicks; subtracting it again froze every phase at 0. */
        public float ageTicks() {
            return elapsed + (System.nanoTime() - receivedNanos) / 50_000_000.0F;
        }

        public float stageAgeTicks() {
            return Math.max(0.0F, ageTicks());
        }

        /**
         * The server sends an authoritative projectile distance every projectile tick.
         * When interpolating between packets, use the 139-tick stage-local clock. The previous
         * implementation used the global elapsed counter (already ~420 at launch), teleporting
         * the orb to the end of its path immediately.
         */
        public double currentProjectileDistance() {
            if (projectileStopped) return projectileDistance;
            float u = Math.max(0.0F, Math.min(1.0F, stageAgeTicks() / 139.0F));
            float eased = u * u * (3.0F - 2.0F * u);
            double predicted = 3.0D + 63.0D * eased;
            // Never interpolate beyond the last server-confirmed point by more than one tick.
            return Math.max(projectileDistance, Math.min(projectileDistance + 0.55D, predicted));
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
        if (stage > 5 || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Float.isFinite(yaw) || !Float.isFinite(pitch) || elapsed < 0
                || !Double.isFinite(projectileDistance) || projectileDistance < 0.0D
                || projectileDistance > 80.0D || impactAge < -1) return;
        ACTIVE.put(id, new Effect(id, stage, x, y, z, yaw, pitch, elapsed,
                projectileDistance, projectileStopped, impactAge));
    }

    public static Map<Integer, Effect> active() {
        ACTIVE.entrySet().removeIf(e -> e.getValue().ageTicks() > 760.0F);
        return ACTIVE;
    }
    public static boolean isActive(int id) { return ACTIVE.containsKey(id); }
    public static void clearAll() { ACTIVE.clear(); }
    private HollowPurpleVfx() {}
}
