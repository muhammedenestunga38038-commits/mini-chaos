package com.example.minichaos.client;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-only directional meteor trajectories and impact lifetimes. */
public final class MeteorVfx {
    public static final float FALL_DURATION_TICKS = 76.0F;
    private record Key(int ownerId, int index) {}
    private static final Map<Key, Meteor> ACTIVE = new ConcurrentHashMap<>();

    public static final class Meteor {
        private final int ownerId;
        private final int index;
        private final int delayTicks;
        private final long startNanos;
        private final Vec3 launch;
        private volatile long impactNanos;
        private volatile Vec3 target;

        private Meteor(int ownerId, int index, Vec3 target, Vec3 launch, int delayTicks) {
            this.ownerId = ownerId;
            this.index = index;
            this.target = target;
            this.launch = launch;
            this.delayTicks = Math.max(0, Math.min(80, delayTicks));
            this.startNanos = System.nanoTime();
            this.impactNanos = -1L;
        }
        public int ownerId() { return ownerId; }
        public int index() { return index; }
        public int delayTicks() { return delayTicks; }
        public float elapsedTicks() { return (System.nanoTime() - startNanos) / 50_000_000.0F; }
        public Vec3 target() { return target; }
        public Vec3 launch() { return launch; }
        public Vec3 travelDirection() { return target.subtract(launch).normalize(); }
        public Vec3 positionAt(float ageTicks) {
            float p = Mth.clamp(ageTicks / FALL_DURATION_TICKS, 0.0F, 1.0F);
            // Three-part cinematic fall: a restrained approach, strong acceleration, and
            // a small final correction that lands exactly on the server-locked target.
            float eased = p * p * (0.40F + 0.60F * p);
            Vec3 point = launch.lerp(target, eased);
            Vec3 direction = target.subtract(launch).normalize();
            Vec3 side = new Vec3(-direction.z, 0.0D, direction.x);
            double curvedEntry = Math.sin(Math.PI * p)
                    * Math.sin(p * Math.PI * 2.0D + index * 1.27D) * 0.42D;
            double verticalArc = Math.sin(Math.PI * p) * 0.48D;
            return point.add(side.scale(curvedEntry)).add(0.0D, verticalArc, 0.0D);
        }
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
            return impacted() ? impactAgeTicks() > 54.0F : fallAgeTicks() > FALL_DURATION_TICKS + 18.0F;
        }
    }

    public static void start(int ownerId, int index, double x, double y, double z,
                             double launchX, double launchY, double launchZ, int delayTicks) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Double.isFinite(launchX) || !Double.isFinite(launchY) || !Double.isFinite(launchZ)) return;
        ACTIVE.put(new Key(ownerId, index), new Meteor(ownerId, index,
                new Vec3(x, y, z), new Vec3(launchX, launchY, launchZ), delayTicks));
    }
    public static void impact(int ownerId, int index, double x, double y, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return;
        Meteor meteor = ACTIVE.get(new Key(ownerId, index));
        if (meteor != null) meteor.impact(new Vec3(x, y, z));
    }
    public static void clearOwner(int ownerId) { ACTIVE.keySet().removeIf(key -> key.ownerId() == ownerId); }
    public static List<Meteor> active() {
        ACTIVE.entrySet().removeIf(entry -> entry.getValue().expired());
        return new ArrayList<>(ACTIVE.values());
    }
    public static void clearAll() { ACTIVE.clear(); }
    private MeteorVfx() {}
}
