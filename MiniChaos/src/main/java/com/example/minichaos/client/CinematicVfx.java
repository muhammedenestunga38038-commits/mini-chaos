package com.example.minichaos.client;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

public final class CinematicVfx {
    public static final class Effect {
        public final int entityId, stage;
        public final double x, y, z;
        public final long startNanos = System.nanoTime();
        Effect(int entityId, int stage, double x, double y, double z) {
            this.entityId = entityId; this.stage = stage; this.x = x; this.y = y; this.z = z;
        }
        public float age() { return (System.nanoTime() - startNanos) / 1_000_000_000.0f; }
    }
    private static final Map<Integer, Effect> EFFECTS = new ConcurrentHashMap<>();
    public static void start(int entityId, int stage, double x, double y, double z) {
        if (stage < 0) EFFECTS.remove(entityId);
        else EFFECTS.put(entityId, new Effect(entityId, stage, x, y, z));
    }
    public static Map<Integer, Effect> effects() {
        EFFECTS.entrySet().removeIf(e -> e.getValue().age() > 12.0f);
        return EFFECTS;
    }
    private CinematicVfx() {}
}
