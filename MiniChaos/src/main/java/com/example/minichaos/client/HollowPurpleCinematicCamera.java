package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.IdentityHashMap;
import java.util.Map;

/** Smooth local camera rail and two-hand pose for the 35-second Hollow Purple showcase. */
@Mod.EventBusSubscriber(modid=MiniChaos.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class HollowPurpleCinematicCamera {
    private record Pose(float hx,float hy,float bx,float by,float lx,float ly,float lz,float rx,float ry,float rz,float ll,float rl) {
        static Pose capture(PlayerModel<?> m){return new Pose(m.head.xRot,m.head.yRot,m.body.xRot,m.body.yRot,m.leftArm.xRot,m.leftArm.yRot,m.leftArm.zRot,m.rightArm.xRot,m.rightArm.yRot,m.rightArm.zRot,m.leftLeg.xRot,m.rightLeg.xRot);}
        void restore(PlayerModel<?> m){m.head.xRot=hx;m.head.yRot=hy;m.body.xRot=bx;m.body.yRot=by;m.leftArm.xRot=lx;m.leftArm.yRot=ly;m.leftArm.zRot=lz;m.rightArm.xRot=rx;m.rightArm.yRot=ry;m.rightArm.zRot=rz;m.leftLeg.xRot=ll;m.rightLeg.xRot=rl;}
    }
    private static final Map<PlayerModel<?>,Pose> POSES=new IdentityHashMap<>();
    private static boolean active;private static Entity previous;private static CameraType previousType;private static Marker anchor;private static Vec3 smooth;private static long last;
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;Minecraft mc=Minecraft.getInstance();if(mc.player==null||mc.level==null){restore(mc);return;}
        HollowPurpleVfx.Effect fx=HollowPurpleVfx.active().get(mc.player.getId());if(fx==null){restore(mc);return;}
        Vec3 origin=new Vec3(fx.x,fx.y,fx.z);double a=Math.toRadians(fx.yaw);Vec3 f=new Vec3(-Math.sin(a),0,Math.cos(a));Vec3 r=new Vec3(f.z,0,-f.x);float t=fx.ageTicks();Vec3 desired,look;
        if(fx.stage==0){
            // Opening hero orbit: start at a readable three-quarter view, make a slow arc,
            // then settle into a low-angle full-body shot as the two energies converge.
            double orbit=t*.0062;
            float low=smooth((t-190f)/90f);
            desired=origin.add(f.scale(9.2+Math.sin(orbit)*1.1))
                    .add(r.scale(4.2*Math.cos(orbit*.62)))
                    .add(0,3.5-1.15*low+Math.sin(orbit*.7)*.30,0);
            look=origin.add(0,1.45+low*.18,0);
        }
        else if(fx.stage==1){
            // Tight orbit around the forming purple core; camera looks just above the player's hands.
            double orbit=t*.015;
            desired=origin.add(f.scale(5.6+Math.sin(orbit)*.55))
                    .add(r.scale(2.2+Math.cos(orbit)*1.0))
                    .add(0,2.25+Math.sin(orbit*1.3)*.42,0);
            look=origin.add(f.scale(.35)).add(0,1.72,0);
        }
        else if(fx.stage==2){
            // Track the sphere's server-reported position (including an early wall stop),
            // not a separate 52-tick camera animation that could drift ahead of the projectile.
            double travelled = fx.currentProjectileDistance();
            double lateral=7.4+Math.sin(t*.022)*.55;
            desired=origin.add(f.scale(7.5+travelled*.58)).add(r.scale(lateral))
                    .add(0,5.2+2.8*smooth((float)(travelled/66.0D))+Math.sin(t*.018)*.35,0);
            look=origin.add(f.scale(1.82+travelled)).add(0,1.48,0);
        }
        else{
            // Begin on the distant impact wide shot, then dolly back toward the caster for the finish.
            float settle=smooth(t/138f);
            desired=origin.add(f.scale(39.0-28.0*settle)).add(r.scale(8.5-4.0*settle))
                    .add(0,10.5-5.2*settle,0);
            look=origin.add(f.scale(60.0-55.0*settle)).add(0,1.58,0);
        }
        if(!active){previous=mc.getCameraEntity();previousType=mc.options.getCameraType();anchor=new Marker(EntityType.MARKER,mc.level);smooth=mc.gameRenderer.getMainCamera().getPosition();active=true;last=System.nanoTime();mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.setCameraEntity(anchor);}
        long now=System.nanoTime();float dt=(float)Math.max(.001,Math.min(.1,(now-last)/1e9));last=now;smooth=smooth.lerp(desired,1-(float)Math.exp(-dt*4.8));Vec3 d=look.subtract(smooth);float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));float pitch=(float)-Math.toDegrees(Math.atan2(d.y,Math.max(.001,Math.sqrt(d.x*d.x+d.z*d.z))));anchor.setOldPosAndRot();anchor.setPos(smooth.x,smooth.y,smooth.z);anchor.setYRot(yaw);anchor.setXRot(pitch);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void pose(RenderPlayerEvent.Pre e){HollowPurpleVfx.Effect fx=HollowPurpleVfx.active().get(e.getEntity().getId());if(fx==null||e.isCanceled())return;PlayerModel<?> m=e.getRenderer().getModel();POSES.putIfAbsent(m,Pose.capture(m));float t=fx.ageTicks();float wave=(float)Math.sin(t*.055)*.045f;
        if(fx.stage==0){float gather=smooth(t/180f);float separate=smooth((t-190)/90f);float arm=-.18f-1.55f*gather-.45f*separate;m.leftArm.xRot=arm-wave;m.rightArm.xRot=arm+wave;m.leftArm.yRot=.35f;m.rightArm.yRot=-.35f;m.leftArm.zRot=.38f+wave;m.rightArm.zRot=-.38f-wave;m.body.xRot=-.05f*gather;m.body.yRot=wave*.6f;m.head.xRot=-.10f*gather;m.head.yRot=wave*.8f;}
        else if(fx.stage==1){m.leftArm.xRot=-2.1f+wave;m.rightArm.xRot=-2.1f-wave;m.leftArm.yRot=.5f;m.rightArm.yRot=-.5f;m.leftArm.zRot=.65f+wave;m.rightArm.zRot=-.65f-wave;m.body.xRot=.04f;m.body.yRot=wave;m.head.xRot=-.14f;m.head.yRot=-wave*.5f;}
        else if(fx.stage==2){m.leftArm.xRot=-2.35f;m.rightArm.xRot=-2.35f;m.leftArm.yRot=.28f;m.rightArm.yRot=-.28f;m.leftArm.zRot=.9f;m.rightArm.zRot=-.9f;m.body.xRot=.06f;m.head.xRot=-.08f;}
        else{float relax=smooth(t/130f);float arm=-2.35f*(1-relax);m.leftArm.xRot=arm;m.rightArm.xRot=arm;m.leftArm.yRot=.1f*(1-relax);m.rightArm.yRot=-.1f*(1-relax);m.leftArm.zRot=.12f*(1-relax);m.rightArm.zRot=-.12f*(1-relax);m.body.xRot=0;m.head.xRot=0;}}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void restorePose(RenderPlayerEvent.Post e){Pose p=POSES.remove(e.getRenderer().getModel());if(p!=null)p.restore(e.getRenderer().getModel());}
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov e){Minecraft mc=Minecraft.getInstance();if(mc.player==null)return;HollowPurpleVfx.Effect fx=HollowPurpleVfx.active().get(mc.player.getId());if(fx==null)return;float t=fx.ageTicks();float mul=fx.stage==2?1.12f-.10f*smooth(t/130f):fx.stage==0?.94f+.04f*smooth(t/280f):1f;e.setFOV(e.getFOV()*mul);}
    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles e){
        Minecraft mc=Minecraft.getInstance();if(mc.player==null)return;
        HollowPurpleVfx.Effect fx=HollowPurpleVfx.active().get(mc.player.getId());if(fx==null)return;
        float t=fx.ageTicks();float strength;
        if(fx.stage==0)strength=.018f+.018f*smooth(t/280f);
        else if(fx.stage==1)strength=.055f;
        else if(fx.stage==2){float impactAge=fx.currentImpactAge();float charge=.05f*(1-smooth(t/34f));float impact=impactAge<0.0F?0.0F:.22f*(1-smooth(impactAge/28f));strength=charge+impact;}
        else strength=.04f*(1-smooth(t/110f));
        float pulse=(float)Math.sin(t*.8f)*strength;
        e.setRoll(e.getRoll()+pulse);
        if(fx.stage==2){
            float impactAge=fx.currentImpactAge();
            float hit=impactAge<0.0F?0.0F:.42f*(1-smooth(impactAge/25f));
            e.setYaw(e.getYaw()+(float)Math.sin(t*1.7f)*hit);
            e.setPitch(e.getPitch()+(float)Math.cos(t*1.35f)*hit*.72f);
        }
    }

    private static void restore(Minecraft mc){if(!active&&POSES.isEmpty())return;if(mc!=null&&active){Entity target=previous;if(target==null||target.isRemoved()||target.level()!=mc.level)target=mc.player;if(target!=null)mc.setCameraEntity(target);if(previousType!=null)mc.options.setCameraType(previousType);}POSES.forEach((m,p)->p.restore(m));POSES.clear();previous=null;previousType=null;anchor=null;smooth=null;active=false;last=0;}
    private static float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}private HollowPurpleCinematicCamera(){}
}
