package com.example.minichaos.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-side scene state replicated from the server. */
public final class CinematicVfx {
    public static final class Effect {
        public final int entityId;
        public final int stage;
        public final double x, y, z;
        public final double groundY;
        public final float yaw;
        public final int elapsedTicks;
        public final long stageStartedNanos = System.nanoTime();

        Effect(int entityId, int stage, double x, double y, double z,
               double groundY, float yaw, int elapsedTicks) {
            this.entityId = entityId;
            this.stage = stage;
            this.x = x;
            this.y = y;
            this.z = z;
            this.groundY = groundY;
            this.yaw = yaw;
            this.elapsedTicks = elapsedTicks;
        }

        public float stageAgeSeconds() {
            return (System.nanoTime() - stageStartedNanos) / 1_000_000_000.0F;
        }

        public float stageAgeTicks() {
            return stageAgeSeconds() * 20.0F;
        }
    }

    private static final Map<Integer, Effect> EFFECTS = new ConcurrentHashMap<>();

    public static void start(int entityId, int stage, double x, double y, double z,
                             double groundY, float yaw, int elapsedTicks) {
        if (stage < 0) {
            EFFECTS.remove(entityId);
            return;
        }
        // Reject malformed visual packets before they can introduce NaN transforms or
        // invalid stage indices into the render loop. Damage remains server-authoritative.
        if (stage > 9 || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Double.isFinite(groundY) || !Float.isFinite(yaw) || elapsedTicks < 0) {
            return;
        }
        EFFECTS.put(entityId, new Effect(entityId, stage, x, y, z, groundY, yaw, elapsedTicks));
    }

    public static Map<Integer, Effect> effects() {
        EFFECTS.entrySet().removeIf(entry -> entry.getValue().stageAgeSeconds() > 18.0F);
        return EFFECTS;
    }

    /** Remove stale scene state when the client leaves a world or disconnects. */
    public static void clearAll() {
        EFFECTS.clear();
    }

    private CinematicVfx() {}
}
