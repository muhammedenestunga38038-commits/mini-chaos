package com.example.minichaos.client;

import net.minecraft.client.Minecraft;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.phys.Vec3;

/** Client-only clock for the locally rendered Reality Marble environment. */
public final class UnlimitedBladeWorksVfx {
    public static final class Effect {
        public final int entityId;
        public final double x, y, z;
        public final float yaw, pitch;
        private final long receivedAt = System.nanoTime();
        private final int elapsedAtSync;

        private Effect(int entityId, double x, double y, double z, float yaw, float pitch, int elapsed) {
            this.entityId = entityId;
            this.x = x; this.y = y; this.z = z;
            this.yaw = yaw; this.pitch = pitch;
            this.elapsedAtSync = elapsed;
        }

        public float ageTicks() {
            return elapsedAtSync + (System.nanoTime() - receivedAt) / 50_000_000.0F;
        }
    }

    public static final class SwordView {
        public final int ownerEntityId;
        public final int projectileId;
        public final int modelStyle;
        public final int sourceMonumentIndex;
        public final Vec3 spawnPosition; // where this blade's gate opens
        private Vec3 position;
        private Vec3 velocity;
        private final long launchedAt = System.nanoTime();
        private long correctedAt = launchedAt;
        private long removalAt;
        private boolean removing;

        private SwordView(int ownerEntityId, int projectileId, Vec3 position, Vec3 velocity,
                          int modelStyle, int sourceMonumentIndex) {
            this.ownerEntityId = ownerEntityId;
            this.projectileId = projectileId;
            this.modelStyle = Math.floorMod(modelStyle, 7);
            this.sourceMonumentIndex = sourceMonumentIndex;
            this.spawnPosition = position;
            this.position = position;
            this.velocity = velocity;
        }

        private void updateFromServer(Vec3 position, Vec3 velocity) {
            if (removing) return;
            this.position = position;
            this.velocity = velocity;
            this.correctedAt = System.nanoTime();
        }

        private void beginRemoval(Vec3 impactPosition, Vec3 impactVelocity) {
            // Freeze on the server-confirmed contact point; impact age is independent
            // of flight age so the hit flash always receives its full eight-tick fade.
            this.position = impactPosition;
            this.velocity = impactVelocity;
            this.removalAt = System.nanoTime();
            this.removing = true;
        }

        public Vec3 currentPosition() {
            if (removing) return position;
            double ticks = Math.max(0.0D, Math.min(3.0D,
                    (System.nanoTime() - correctedAt) / 50_000_000.0D));
            return position.add(velocity.scale(ticks));
        }

        /** Time since the original spawn, preserved across server correction packets. */
        public float portalAgeTicks() {
            return (System.nanoTime() - launchedAt) / 50_000_000.0F;
        }

        /** Current animation age: flight time while active, fade time after impact/removal. */
        public float ageTicks() {
            long origin = removing ? removalAt : launchedAt;
            return (System.nanoTime() - origin) / 50_000_000.0F;
        }

        public Vec3 currentVelocity() { return velocity; }
        public boolean removing() { return removing; }
    }

    private static final Map<Integer, Effect> ACTIVE = new ConcurrentHashMap<>();
    private static final Map<Integer, SwordView> SWORDS = new ConcurrentHashMap<>();

    public static void updateSword(int ownerId, int projectileId, boolean remove,
                                   double x, double y, double z, double vx, double vy, double vz,
                                   int modelStyle, int sourceMonumentIndex) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Double.isFinite(vx) || !Double.isFinite(vy) || !Double.isFinite(vz)) return;
        Vec3 position = new Vec3(x, y, z);
        Vec3 velocity = new Vec3(vx, vy, vz);
        if (velocity.lengthSqr() > 100.0D) return;
        if (remove) {
            SwordView view = SWORDS.get(projectileId);
            if (view == null) {
                view = new SwordView(ownerId, projectileId, position, velocity, modelStyle, sourceMonumentIndex);
                SWORDS.put(projectileId, view);
            }
            view.beginRemoval(position, velocity);
            return;
        }
        if (velocity.lengthSqr() < 1.0E-6D) return;
        SwordView view = SWORDS.get(projectileId);
        if (view == null || view.removing()) {
            SWORDS.put(projectileId, new SwordView(ownerId, projectileId, position, velocity,
                    modelStyle, sourceMonumentIndex));
        } else {
            // Do not recreate the view on every two-tick server correction. Doing so
            // reset the launch clock, which made the golden source gate stay open forever.
            view.updateFromServer(position, velocity);
        }
    }

    public static Map<Integer, SwordView> swords() {
        SWORDS.entrySet().removeIf(entry -> entry.getValue().removing()
                ? entry.getValue().ageTicks() > 13.0F : entry.getValue().ageTicks() > 144.0F);
        return SWORDS;
    }

    public static void update(int id, double x, double y, double z, float yaw, float pitch,
                              int elapsed, boolean stop) {
        if (stop) {
            ACTIVE.remove(id);
            SWORDS.entrySet().removeIf(entry -> entry.getValue().ownerEntityId == id);
            UnlimitedBladeWorksRenderer.removeTerrainCache(id);
            if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.getId() == id) {
                com.example.minichaos.client.cinematic.CinematicDirector.restoreNow();
            }
            return;
        }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Float.isFinite(yaw) || !Float.isFinite(pitch) || elapsed < 0 || elapsed > 620) return;
        ACTIVE.put(id, new Effect(id, x, y, z, yaw, pitch, elapsed));
    }

    public static Map<Integer, Effect> active() {
        ACTIVE.entrySet().removeIf(entry -> {
            boolean expired = entry.getValue().ageTicks() > 620.0F;
            if (expired) UnlimitedBladeWorksRenderer.removeTerrainCache(entry.getKey());
            return expired;
        });
        return ACTIVE;
    }

    public static boolean isActive(int entityId) {
        return active().containsKey(entityId);
    }

    public static void clearAll() {
        RealityMarbleSwords.clear();
        ACTIVE.clear();
        SWORDS.clear();
        UnlimitedBladeWorksRenderer.clearTerrainCache();
        com.example.minichaos.client.cinematic.CinematicDirector.restoreNow();
    }

    private UnlimitedBladeWorksVfx() {}
}
