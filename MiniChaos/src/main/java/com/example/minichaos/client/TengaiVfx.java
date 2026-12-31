package com.example.minichaos.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Synchronised meteor state per caster. */
public final class TengaiVfx {
    private static final Map<Integer, Effect> ACTIVE = new ConcurrentHashMap<>();

    public static final class Effect {
        public final int entityId;
        public final double x, y, z; // impact point
        public final float yaw;
        private final int elapsed;
        private final long received = System.nanoTime();

        private Effect(int entityId, double x, double y, double z, float yaw, int elapsed) {
            this.entityId = entityId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.elapsed = elapsed;
        }

        public float ageTicks() {
            return elapsed + (System.nanoTime() - received) / 50_000_000.0F;
        }
    }

    public static void update(int entityId, double x, double y, double z, float yaw, int elapsed, boolean stop) {
        if (stop) ACTIVE.remove(entityId);
        else ACTIVE.put(entityId, new Effect(entityId, x, y, z, yaw, elapsed));
    }

    public static Map<Integer, Effect> active() {
        ACTIVE.values().removeIf(e -> e.ageTicks() > 480.0F || System.nanoTime() - e.received > 10_000_000_000L);
        return ACTIVE;
    }

    public static void clearAll() {
        ACTIVE.clear();
    }

    private TengaiVfx() {}
}
