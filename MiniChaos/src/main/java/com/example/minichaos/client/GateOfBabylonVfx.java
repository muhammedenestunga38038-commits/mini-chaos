package com.example.minichaos.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-only timeline for the golden dimensional-gate and treasury-weapon showcase. */
public final class GateOfBabylonVfx {
    public static final class Effect {
        public final int entityId;
        public final double x, y, z;
        public final float yaw;
        private final long startedNanos = System.nanoTime();
        private final int elapsed;
        Effect(int entityId, double x, double y, double z, float yaw, int elapsed) {
            this.entityId = entityId; this.x = x; this.y = y; this.z = z;
            this.yaw = yaw; this.elapsed = elapsed;
        }
        public float ageTicks() { return elapsed + (System.nanoTime() - startedNanos) / 50_000_000.0F; }
    }
    private static final Map<Integer, Effect> ACTIVE = new ConcurrentHashMap<>();
    public static void update(int id, double x, double y, double z, float yaw, int elapsed, boolean stop) {
        if (stop) { ACTIVE.remove(id); return; }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Float.isFinite(yaw) || elapsed < 0) return;
        ACTIVE.put(id, new Effect(id, x, y, z, yaw, elapsed));
    }
    public static Map<Integer, Effect> active() {
        ACTIVE.entrySet().removeIf(e -> e.getValue().ageTicks() > 340);
        return ACTIVE;
    }
    /** Clears client-only gate state when leaving a world or changing dimensions. */
    public static boolean isActive(int id) { return active().containsKey(id); }
    public static void clearAll() { ACTIVE.clear(); }
    private GateOfBabylonVfx() {}
}
