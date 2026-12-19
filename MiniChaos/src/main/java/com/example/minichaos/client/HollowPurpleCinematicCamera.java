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
        Vec3 origin=new Vec3(fx.x,fx.y,fx.z);double a=Math.toRadians(fx.yaw);Vec3 f=new Vec3(-Math.sin(a),0,Math.cos(a));Vec3 r=new Vec3(f.z,0,-f.x);float t=fx.stageAgeTicks();Vec3 desired,look;
        if(fx.stage==0){
            // Blue source: three-quarter view keeps the isolated blue orb and its pull rings readable.
            double orbit=t*.009;
            desired=origin.add(f.scale(8.8+Math.sin(orbit)*.65))
                    .add(r.scale(3.8+Math.cos(orbit*.7)*.45)).add(0,3.0+Math.sin(orbit)*.22,0);
            look=origin.add(f.scale(.5)).add(0,1.55,0);
        }
        else if(fx.stage==1){
            // Red source: a mirrored angle gives the second formation its own visual beat.
            double orbit=t*.010;
            desired=origin.add(f.scale(8.4+Math.sin(orbit)*.55))
                    .add(r.scale(-3.9-Math.cos(orbit*.72)*.38)).add(0,2.85+Math.sin(orbit*1.2)*.20,0);
            look=origin.add(f.scale(.65)).add(0,1.52,0);
        }
        else if(fx.stage==2){
            // Convergence: low angle, both hands and the central violet flash in frame.
            double orbit=t*.008;
            desired=origin.add(f.scale(7.2+Math.sin(orbit)*.35))
                    .add(r.scale(2.1*Math.cos(orbit))).add(0,2.65,0);
            look=origin.add(f.scale(1.05)).add(0,1.60,0);
        }
        else if(fx.stage==3){
            // Completed orb: slow close orbit around the held, fully formed sphere.
            double orbit=t*.012;
            desired=origin.add(f.scale(5.8+Math.sin(orbit)*.35))
                    .add(r.scale(2.75*Math.cos(orbit))).add(0,2.25+Math.sin(orbit*1.3)*.22,0);
            look=origin.add(f.scale(1.35)).add(0,1.85,0);
        }
        else if(fx.stage==4){
            // Fixed side rail: the sphere crosses the frame rather than being followed and pinned.
            desired=origin.add(f.scale(33.0D)).add(r.scale(40.0D)).add(0,10.0D,0);
            look=origin.add(f.scale(33.0D)).add(0,1.48D,0);
        }
        else{
            // Impact wide shot, then a smooth dolly-back toward the caster during the aftermath.
            float settle=smooth(t/138f);
            desired=origin.add(f.scale(39.0-28.0*settle)).add(r.scale(8.5-4.0*settle))
                    .add(0,10.5-5.2*settle,0);
            look=origin.add(f.scale(60.0-55.0*settle)).add(0,1.58,0);
        }
        if(!active){previous=mc.getCameraEntity();previousType=mc.options.getCameraType();anchor=new Marker(EntityType.MARKER,mc.level);smooth=mc.gameRenderer.getMainCamera().getPosition();active=true;last=System.nanoTime();mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.setCameraEntity(anchor);}
        long now=System.nanoTime();float dt=(float)Math.max(.001,Math.min(.1,(now-last)/1e9));last=now;smooth=smooth.lerp(desired,1-(float)Math.exp(-dt*4.8));Vec3 d=look.subtract(smooth);float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));float pitch=(float)-Math.toDegrees(Math.atan2(d.y,Math.max(.001,Math.sqrt(d.x*d.x+d.z*d.z))));anchor.setOldPosAndRot();anchor.setPos(smooth.x,smooth.y,smooth.z);anchor.setYRot(yaw);anchor.setXRot(pitch);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void pose(RenderPlayerEvent.Pre e){HollowPurpleVfx.Effect fx=HollowPurpleVfx.active().get(e.getEntity().getId());if(fx==null||e.isCanceled())return;PlayerModel<?> m=e.getRenderer().getModel();POSES.putIfAbsent(m,Pose.capture(m));float t=fx.stageAgeTicks();float wave=(float)Math.sin(t*.055)*.045f;
        if(fx.stage==0){float lift=smooth(t/70f);float arm=-.30f-1.05f*lift;m.leftArm.xRot=arm-wave;m.rightArm.xRot=arm+wave;m.leftArm.yRot=.42f;m.rightArm.yRot=-.16f;m.leftArm.zRot=.34f+wave;m.rightArm.zRot=-.24f-wave;m.body.xRot=-.03f*lift;m.head.xRot=-.08f*lift;m.head.yRot=wave;}
        else if(fx.stage==1){float lift=smooth(t/70f);float arm=-.30f-1.05f*lift;m.leftArm.xRot=arm-wave;m.rightArm.xRot=arm+wave;m.leftArm.yRot=.16f;m.rightArm.yRot=-.42f;m.leftArm.zRot=.24f+wave;m.rightArm.zRot=-.34f-wave;m.body.xRot=.03f*lift;m.head.xRot=-.10f;m.head.yRot=-wave;}
        else if(fx.stage==2){float merge=smooth(t/100f);float arm=-1.35f-.72f*merge;m.leftArm.xRot=arm-wave;m.rightArm.xRot=arm+wave;m.leftArm.yRot=.28f*(1-merge);m.rightArm.yRot=-.28f*(1-merge);m.leftArm.zRot=.48f;m.rightArm.zRot=-.48f;m.body.xRot=-.04f;m.head.xRot=-.12f;}
        else if(fx.stage==3){m.leftArm.xRot=-2.12f+wave;m.rightArm.xRot=-2.12f-wave;m.leftArm.yRot=.42f;m.rightArm.yRot=-.42f;m.leftArm.zRot=.58f+wave;m.rightArm.zRot=-.58f-wave;m.body.xRot=.025f;m.head.xRot=-.10f;}
        else if(fx.stage==4){m.leftArm.xRot=-2.35f;m.rightArm.xRot=-2.35f;m.leftArm.yRot=.28f;m.rightArm.yRot=-.28f;m.leftArm.zRot=.9f;m.rightArm.zRot=-.9f;m.body.xRot=.06f;m.head.xRot=-.08f;}
        else{float relax=smooth(t/130f);float arm=-2.35f*(1-relax);m.leftArm.xRot=arm;m.rightArm.xRot=arm;m.leftArm.yRot=.1f*(1-relax);m.rightArm.yRot=-.1f*(1-relax);m.leftArm.zRot=.12f*(1-relax);m.rightArm.zRot=-.12f*(1-relax);m.body.xRot=0;m.head.xRot=0;}}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void restorePose(RenderPlayerEvent.Post e){Pose p=POSES.remove(e.getRenderer().getModel());if(p!=null)p.restore(e.getRenderer().getModel());}
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov e){Minecraft mc=Minecraft.getInstance();if(mc.player==null)return;HollowPurpleVfx.Effect fx=HollowPurpleVfx.active().get(mc.player.getId());if(fx==null)return;float t=fx.stageAgeTicks();float mul=fx.stage==4?1.15f-.04f*smooth(t/139f):fx.stage==0||fx.stage==1?.96f+.02f*smooth(t/80f):fx.stage==5?1.0f+.025f*(1-smooth(t/80f)):1f;e.setFOV(e.getFOV()*mul);}
    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles e){
        Minecraft mc=Minecraft.getInstance();if(mc.player==null)return;
        HollowPurpleVfx.Effect fx=HollowPurpleVfx.active().get(mc.player.getId());if(fx==null)return;
        float t=fx.stageAgeTicks();float strength;
        if(fx.stage==0||fx.stage==1)strength=.018f+.018f*smooth(t/80f);
        else if(fx.stage==2||fx.stage==3)strength=.045f;
        else if(fx.stage==4){float impactAge=fx.currentImpactAge();float charge=.035f*(1-smooth(t/139f));float impact=impactAge<0.0F?0.0F:.22f*(1-smooth(impactAge/28f));strength=charge+impact;}
        else strength=.08f*(1-smooth(t/70f));
        float pulse=(float)Math.sin(t*.8f)*strength;
        e.setRoll(e.getRoll()+pulse);
        if(fx.stage==4){
            float impactAge=fx.currentImpactAge();
            float hit=impactAge<0.0F?0.0F:.42f*(1-smooth(impactAge/25f));
            e.setYaw(e.getYaw()+(float)Math.sin(t*1.7f)*hit);
            e.setPitch(e.getPitch()+(float)Math.cos(t*1.35f)*hit*.72f);
        }
    }

    private static void restore(Minecraft mc){if(!active&&POSES.isEmpty())return;if(mc!=null&&active){Entity target=previous;if(target==null||target.isRemoved()||target.level()!=mc.level)target=mc.player;if(target!=null)mc.setCameraEntity(target);if(previousType!=null)mc.options.setCameraType(previousType);}POSES.forEach((m,p)->p.restore(m));POSES.clear();previous=null;previousType=null;anchor=null;smooth=null;active=false;last=0;}
    private static float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}private HollowPurpleCinematicCamera(){}
}
