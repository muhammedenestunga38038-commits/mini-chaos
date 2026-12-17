package com.example.minichaos.client;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-only 3D meteor trajectories and impact lifetimes. */
public final class MeteorVfx {
    private record Key(int ownerId, int index) {}
    private static final Map<Key, Meteor> ACTIVE = new ConcurrentHashMap<>();

    public static final class Meteor {
        private final int ownerId;
        private final int index;
        private final int delayTicks;
        private final long startNanos;
        private volatile long impactNanos;
        private volatile Vec3 target;

        private Meteor(int ownerId, int index, Vec3 target, int delayTicks) {
            this.ownerId = ownerId;
            this.index = index;
            this.target = target;
            this.delayTicks = Math.max(0, Math.min(80, delayTicks));
            this.startNanos = System.nanoTime();
            this.impactNanos = -1L;
        }

        public int ownerId() { return ownerId; }
        public int index() { return index; }
        public Vec3 target() { return target; }
        public boolean impacted() { return impactNanos >= 0L; }
        public float fallAgeTicks() {
            return (System.nanoTime() - startNanos) / 50_000_000.0F - delayTicks;
        }
        public float impactAgeTicks() {
            return impactNanos < 0L ? 0.0F : (System.nanoTime() - impactNanos) / 50_000_000.0F;
        }
        private void impact(Vec3 position) {
            target = position;
            if (impactNanos < 0L) impactNanos = System.nanoTime();
        }
        private boolean expired() {
            return impacted() ? impactAgeTicks() > 30.0F : fallAgeTicks() > 52.0F;
        }
    }

    public static void start(int ownerId, int index, double x, double y, double z, int delayTicks) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return;
        ACTIVE.put(new Key(ownerId, index), new Meteor(ownerId, index, new Vec3(x, y, z), delayTicks));
    }

    public static void impact(int ownerId, int index, double x, double y, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return;
        Meteor meteor = ACTIVE.get(new Key(ownerId, index));
        if (meteor == null) {
            meteor = new Meteor(ownerId, index, new Vec3(x, y, z), 0);
            ACTIVE.put(new Key(ownerId, index), meteor);
        }
        meteor.impact(new Vec3(x, y, z));
    }

    public static void clearOwner(int ownerId) {
        ACTIVE.keySet().removeIf(key -> key.ownerId() == ownerId);
    }

    public static List<Meteor> active() {
        ACTIVE.entrySet().removeIf(entry -> entry.getValue().expired());
        return new ArrayList<>(ACTIVE.values());
    }

    public static void clearAll() { ACTIVE.clear(); }
    private MeteorVfx() {}
}
