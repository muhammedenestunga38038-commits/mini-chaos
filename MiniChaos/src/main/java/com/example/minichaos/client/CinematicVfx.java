package com.example.minichaos.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-side scene state replicated from the server. */
public final class CinematicVfx {
    public static final class Effect {
        public final int entityId;
        public final int stage;
        public final double x, y, z;
        public final float yaw;
        public final int elapsedTicks;
        public final long stageStartedNanos = System.nanoTime();

        Effect(int entityId, int stage, double x, double y, double z, float yaw, int elapsedTicks) {
            this.entityId = entityId;
            this.stage = stage;
            this.x = x;
            this.y = y;
            this.z = z;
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

    public static void start(int entityId, int stage, double x, double y, double z, float yaw, int elapsedTicks) {
        if (stage < 0) EFFECTS.remove(entityId);
        else EFFECTS.put(entityId, new Effect(entityId, stage, x, y, z, yaw, elapsedTicks));
    }

    public static Map<Integer, Effect> effects() {
        EFFECTS.entrySet().removeIf(entry -> entry.getValue().stageAgeSeconds() > 18.0F);
        return EFFECTS;
    }

    private CinematicVfx() {}
}
