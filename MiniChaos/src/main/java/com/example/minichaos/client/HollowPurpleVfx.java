package com.example.minichaos.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-side timeline for the 35-second Hollow Purple presentation. */
public final class HollowPurpleVfx {
    public static final class Effect {
        public final int entityId, stage, elapsed; public final double x,y,z; public final float yaw, pitch; private final long started=System.nanoTime();
        Effect(int id,int st,double x,double y,double z,float yaw,float pitch,int elapsed){this.entityId=id;this.stage=st;this.x=x;this.y=y;this.z=z;this.yaw=yaw;this.pitch=pitch;this.elapsed=elapsed;}
        public float ageTicks(){return elapsed+(System.nanoTime()-started)/50_000_000.0F;}
    }
    private static final Map<Integer,Effect> ACTIVE=new ConcurrentHashMap<>();
    public static void update(int id,int stage,double x,double y,double z,float yaw,float pitch,int elapsed){
        if(stage<0){ACTIVE.remove(id);return;}
        if(stage>3||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||!Float.isFinite(yaw)||!Float.isFinite(pitch)||elapsed<0)return;
        ACTIVE.put(id,new Effect(id,stage,x,y,z,yaw,pitch,elapsed));
    }
    public static Map<Integer,Effect> active(){ACTIVE.entrySet().removeIf(e->e.getValue().ageTicks()>760);return ACTIVE;}
    public static boolean isActive(int id){return ACTIVE.containsKey(id);}
    public static void clearAll(){ACTIVE.clear();}
    private HollowPurpleVfx(){}
}
