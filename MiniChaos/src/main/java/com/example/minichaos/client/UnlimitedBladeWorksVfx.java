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
        public final Vec3 position;
        public final Vec3 velocity;
        private long receivedAt = System.nanoTime();
        private boolean removing;

        private SwordView(int ownerEntityId, int projectileId, Vec3 position, Vec3 velocity,
                          int modelStyle, int sourceMonumentIndex) {
            this.ownerEntityId = ownerEntityId;
            this.projectileId = projectileId;
            this.modelStyle = Math.floorMod(modelStyle, 7);
            this.sourceMonumentIndex = sourceMonumentIndex;
            this.position = position;
            this.velocity = velocity;
        }

        private void beginRemoval(Vec3 impactPosition, Vec3 impactVelocity) {
            // Freeze at the server-confirmed collision point and keep a short fade/impact cue.
            // The entry remains renderable for eight ticks after the authoritative remove packet.
            this.positionMutable = impactPosition;
            this.velocityMutable = impactVelocity;
            this.receivedAt = System.nanoTime();
            this.removing = true;
        }

        private Vec3 positionMutable;
        private Vec3 velocityMutable;

        public Vec3 currentPosition() {
            Vec3 p = positionMutable == null ? position : positionMutable;
            Vec3 v = velocityMutable == null ? velocity : velocityMutable;
            if (removing) return p;
            double ticks = Math.min(60.0D, (System.nanoTime() - receivedAt) / 50_000_000.0D);
            return p.add(v.scale(ticks));
        }

        public float ageTicks() {
            return (System.nanoTime() - receivedAt) / 50_000_000.0F;
        }

        public Vec3 currentVelocity() {
            return velocityMutable == null ? velocity : velocityMutable;
        }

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
            if (view == null) view = new SwordView(ownerId, projectileId, position, velocity, modelStyle, sourceMonumentIndex);
            view.beginRemoval(position, velocity);
            SWORDS.put(projectileId, view);
            return;
        }
        if (velocity.lengthSqr() < 1.0E-6D) return;
        SWORDS.put(projectileId, new SwordView(ownerId, projectileId, position, velocity,
                modelStyle, sourceMonumentIndex));
    }

    public static Map<Integer, SwordView> swords() {
        SWORDS.entrySet().removeIf(entry -> entry.getValue().removing()
                ? entry.getValue().ageTicks() > 8.0F : entry.getValue().ageTicks() > 64.0F);
        return SWORDS;
    }

    public static void update(int id, double x, double y, double z, float yaw, float pitch,
                              int elapsed, boolean stop) {
        if (stop) {
            ACTIVE.remove(id);
            SWORDS.entrySet().removeIf(entry -> entry.getValue().ownerEntityId == id);
            UnlimitedBladeWorksRenderer.removeTerrainCache(id);
            if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.getId() == id) {
                UnlimitedBladeWorksCinematicCamera.restoreNow();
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
        ACTIVE.clear();
        SWORDS.clear();
        UnlimitedBladeWorksRenderer.clearTerrainCache();
        UnlimitedBladeWorksCinematicCamera.restoreNow();
    }

    private UnlimitedBladeWorksVfx() {}
}
