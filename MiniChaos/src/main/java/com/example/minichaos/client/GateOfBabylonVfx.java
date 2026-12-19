package com.example.minichaos.client;

import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Client-only timeline for the golden dimensional-gate and treasury-weapon showcase. */
public final class GateOfBabylonVfx {
    public static final class Effect {
        public final int entityId;
        public final double x, y, z;
        public final float yaw, pitch;
        private final long startedNanos = System.nanoTime();
        private final int elapsed;
        Effect(int entityId, double x, double y, double z, float yaw, float pitch, int elapsed) {
            this.entityId = entityId; this.x = x; this.y = y; this.z = z;
            this.yaw = yaw; this.pitch = pitch; this.elapsed = elapsed;
        }
        public float ageTicks() { return elapsed + (System.nanoTime() - startedNanos) / 50_000_000.0F; }
    }
    public static final class Impact {
        public final double x, y, z;
        public final int weaponType;
        private final long createdNanos = System.nanoTime();
        Impact(double x, double y, double z, int weaponType) {
            this.x = x; this.y = y; this.z = z; this.weaponType = weaponType;
        }
        public float ageTicks() { return (System.nanoTime() - createdNanos) / 50_000_000.0F; }
    }
    private static final Map<Integer, Effect> ACTIVE = new ConcurrentHashMap<>();
    private static final ConcurrentLinkedQueue<Impact> IMPACTS = new ConcurrentLinkedQueue<>();
    public static void update(int id, double x, double y, double z, float yaw, float pitch, int elapsed, boolean stop) {
        if (stop) { ACTIVE.remove(id); return; }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Float.isFinite(yaw) || !Float.isFinite(pitch) || elapsed < 0) return;
        ACTIVE.put(id, new Effect(id, x, y, z, yaw, pitch, elapsed));
    }
    public static Map<Integer, Effect> active() {
        ACTIVE.entrySet().removeIf(e -> e.getValue().ageTicks() > 340);
        return ACTIVE;
    }
    public static void addImpact(double x, double y, double z, int weaponType) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return;
        IMPACTS.add(new Impact(x, y, z, Math.floorMod(weaponType, 4)));
    }
    public static List<Impact> impacts() {
        List<Impact> visible = new ArrayList<>();
        IMPACTS.removeIf(impact -> impact.ageTicks() > 34.0F);
        visible.addAll(IMPACTS);
        return visible;
    }
    /** Clears client-only gate state when leaving a world or changing dimensions. */
    public static boolean isActive(int id) { return active().containsKey(id); }
    public static void clearAll() { ACTIVE.clear(); IMPACTS.clear(); }
    private GateOfBabylonVfx() {}
}
