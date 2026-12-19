package com.example.minichaos.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-side timeline for the 35-second Hollow Purple presentation. */
public final class HollowPurpleVfx {
    public static final class Effect {
        public final int entityId, stage, elapsed; public final double x,y,z; public final float yaw, pitch;
        public final double projectileDistance; public final boolean projectileStopped; public final int impactAge;
        private final long started=System.nanoTime();
        Effect(int id,int st,double x,double y,double z,float yaw,float pitch,int elapsed,
               double projectileDistance,boolean projectileStopped,int impactAge){
            this.entityId=id;this.stage=st;this.x=x;this.y=y;this.z=z;this.yaw=yaw;this.pitch=pitch;this.elapsed=elapsed;
            this.projectileDistance=projectileDistance;this.projectileStopped=projectileStopped;this.impactAge=impactAge;
        }
        public float ageTicks(){return elapsed+(System.nanoTime()-started)/50_000_000.0F;}
        public double currentProjectileDistance(){
            if(projectileStopped)return projectileDistance;
            // HollowPurpleManager sends elapsedTicks relative to the current stage
            // (stage 2 begins at local tick 0). Use that same local clock as the
            // server's 34-tick projectile interpolation. Subtracting the absolute
            // cast tick here pinned the orb at 3 blocks until the stopped packet arrived.
            float projectileAge=Math.max(0.0F,ageTicks());
            float u=Math.max(0.0F,Math.min(1.0F,projectileAge/34.0F));
            return 3.0D+63.0D*(u*u*(3.0F-2.0F*u));
        }
        public float currentImpactAge(){
            return impactAge < 0 ? -1.0F : impactAge + (float)((System.nanoTime()-started)/50_000_000.0D);
        }
    }
    private static final Map<Integer,Effect> ACTIVE=new ConcurrentHashMap<>();
    public static void update(int id,int stage,double x,double y,double z,float yaw,float pitch,int elapsed,
                              double projectileDistance,boolean projectileStopped,int impactAge){
        if(stage<0){ACTIVE.remove(id);return;}
        if(stage>3||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)
                ||!Float.isFinite(yaw)||!Float.isFinite(pitch)||elapsed<0
                ||!Double.isFinite(projectileDistance)||projectileDistance<0.0D||projectileDistance>80.0D
                ||impactAge < -1)return;
        ACTIVE.put(id,new Effect(id,stage,x,y,z,yaw,pitch,elapsed,projectileDistance,projectileStopped,impactAge));
    }
    public static Map<Integer,Effect> active(){ACTIVE.entrySet().removeIf(e->e.getValue().ageTicks()>760);return ACTIVE;}
    public static boolean isActive(int id){return ACTIVE.containsKey(id);}
    public static void clearAll(){ACTIVE.clear();}
    private HollowPurpleVfx(){}
}
