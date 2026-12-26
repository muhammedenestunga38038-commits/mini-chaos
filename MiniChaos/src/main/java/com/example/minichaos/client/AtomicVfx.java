package com.example.minichaos.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-only timeline mirror for the Atomic cinematic. */
public final class AtomicVfx {
    public static final class Effect {
        public final int entityId, stage, elapsed;
        public final double x, y, z;
        public final float yaw;
        public final long started = System.nanoTime();
        Effect(int id, int stage, double x, double y, double z, float yaw, int elapsed) {
            this.entityId=id; this.stage=stage; this.x=x; this.y=y; this.z=z; this.yaw=yaw; this.elapsed=elapsed;
        }
        public float ageTicks() { return elapsed + (System.nanoTime()-started)/50_000_000.0F; }
    }
    private static final Map<Integer,Effect> ACTIVE = new ConcurrentHashMap<>();
    public static void update(int id,int stage,double x,double y,double z,float yaw,int elapsed) {
        if(stage < 0) { ACTIVE.remove(id); return; }
        if(stage > 2 || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Float.isFinite(yaw) || elapsed < 0) return;
        ACTIVE.put(id,new Effect(id,stage,x,y,z,yaw,elapsed));
    }
    public static Map<Integer,Effect> active() {
        ACTIVE.entrySet().removeIf(e -> e.getValue().ageTicks() > 260
                || System.nanoTime() - e.getValue().started > 10_000_000_000L);
        return ACTIVE;
    }
    public static void clearAll() { ACTIVE.clear(); ActivationGuard.reset(); }
    private AtomicVfx() {}
}
