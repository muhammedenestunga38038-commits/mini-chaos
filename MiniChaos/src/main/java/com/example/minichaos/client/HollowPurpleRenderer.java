package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.registry.MiniChaosClientConfig;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.Map;

/** Custom world-space 3D geometry for the Hollow Purple cinematic. */
@Mod.EventBusSubscriber(modid=MiniChaos.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class HollowPurpleRenderer {
    private static int quality() {
        try { return MiniChaosClientConfig.VFX_QUALITY.get(); }
        catch (RuntimeException ignored) { return 1; }
    }
    private static int detail(int low, int balanced, int high) {
        return switch (quality()) { case 0 -> low; case 2 -> high; default -> balanced; };
    }
    private static double rangeSq() {
        double range = detail(90, 128, 160);
        return range * range;
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        Map<Integer,HollowPurpleVfx.Effect> all=HollowPurpleVfx.active();
        if(all.isEmpty())return;
        Camera camera=event.getCamera();
        Vec3 cameraPos=camera.getPosition();
        double rangeSq = rangeSq();
        int maxEffects = detail(1, 2, 3);
        int visibleEffects = 0;
        for (HollowPurpleVfx.Effect fx : all.values()) {
            double dx=fx.x-cameraPos.x, dy=fx.y-cameraPos.y, dz=fx.z-cameraPos.z;
            if (dx*dx+dy*dy+dz*dz <= rangeSq && ++visibleEffects >= maxEffects) break;
        }
        if (visibleEffects == 0) return;
        PoseStack pose=event.getPoseStack();
        Tesselator tess=Tesselator.getInstance();
        BufferBuilder b=tess.getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();
        ShaderInstance plasmaShader = HollowPurpleShader.get();
        if (plasmaShader != null) {
            RenderSystem.setShader(() -> plasmaShader);
            if (plasmaShader.getUniform("Time") != null) {
                plasmaShader.getUniform("Time").set((System.nanoTime() % 120_000_000_000L) / 1_000_000_000.0F);
            }
            if (plasmaShader.getUniform("CameraPos") != null) {
                plasmaShader.getUniform("CameraPos").set((float) cameraPos.x, (float) cameraPos.y, (float) cameraPos.z);
            }
        } else {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
        b.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
        try{
            // Limit simultaneous full geometry passes; the a small simultaneous-cast cap limits CPU mesh generation.
            int rendered = 0;
            for(HollowPurpleVfx.Effect fx:all.values()){
                double dx=fx.x-cameraPos.x,dy=fx.y-cameraPos.y,dz=fx.z-cameraPos.z;
                if(dx*dx+dy*dy+dz*dz<=rangeSq && rendered < maxEffects) {
                    drawEffect(b,pose,cameraPos,fx);
                    rendered++;
                }
            }
            BufferUploader.drawWithShader(b.end());
        }finally{
            RenderSystem.depthMask(true);RenderSystem.enableCull();RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();RenderSystem.disableBlend();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
    }
    private static void drawEffect(BufferBuilder b,PoseStack pose,Vec3 cameraPos,HollowPurpleVfx.Effect fx){
        Vec3 origin=new Vec3(fx.x,fx.y,fx.z);
        float t=fx.ageTicks();
        double yaw=Math.toRadians(fx.yaw), pitch=Math.toRadians(fx.pitch);
        Vec3 forward=new Vec3(-Math.sin(yaw)*Math.cos(pitch),-Math.sin(pitch),Math.cos(yaw)*Math.cos(pitch)).normalize();
        Vec3 right=new Vec3(Math.cos(yaw),0,Math.sin(yaw)).normalize();
        Vec3 up=forward.cross(right).normalize();
        pose.pushPose();
        pose.translate(origin.x-cameraPos.x,origin.y-cameraPos.y,origin.z-cameraPos.z);
        Matrix4f m=pose.last().pose();
        if(fx.stage==0)convergence(b,m,t,right,up,forward);
        else if(fx.stage==1)singularity(b,m,t,right,up,forward);
        else if(fx.stage==2)projection(b,m,t,right,up,forward);
        else afterimage(b,m,t,right,up,forward);
        pose.popPose();
    }
    private static void convergence(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 up,Vec3 f){
        // Blue and Red are two distinct techniques, staged clearly in front of the player's hands.
        // Their lateral gap closes gradually; no decorative orbit rings surround the character.
        float gather=smooth(t/280f);
        float merge=smooth((t-244f)/36f);
        float pulse=1.0f+.045f*(float)Math.sin(t*.12f);
        Vec3 handPoint=new Vec3(0,1.48,0).add(f.scale(1.82));
        double separation=1.42D-.92D*gather;
        double bob=.075D*Math.sin(t*.055D);
        Vec3 blue=handPoint.add(right.scale(-separation)).add(f.scale(.05*Math.sin(t*.045))).add(up.scale(bob));
        Vec3 red=handPoint.add(right.scale(separation)).add(f.scale(.05*Math.cos(t*.047))).add(up.scale(-bob));
        float sourceAlpha=1.0f-.92f*merge;
        double radius=.38D+.07D*gather;
        // Blue: saturated azure outer corona, cyan-white inner core.
        sphere(b,m,blue,radius*1.28*pulse,.055f,.28f,1.0f,.26f*sourceAlpha,18,24);
        sphere(b,m,blue,radius*pulse,.12f,.48f,1.0f,.82f*sourceAlpha,18,24);
        sphere(b,m,blue,radius*.54,.62f,.88f,1.0f,.96f*sourceAlpha,16,20);
        // Red: vivid scarlet outer corona, warm white centre.
        sphere(b,m,red,radius*1.28*pulse,1.0f,.055f,.12f,.25f*sourceAlpha,18,24);
        sphere(b,m,red,radius*pulse,1.0f,.12f,.20f,.82f*sourceAlpha,18,24);
        sphere(b,m,red,radius*.54,1.0f,.68f,.70f,.96f*sourceAlpha,16,20);

        // Thin energy tethers form only during the final merge; they are open arcs, not rings.
        if(t>145f){
            int strands=detail(5,7,10);
            for(int i=0;i<strands;i++){
                double u=(i+1.0)/(strands+1.0);
                Vec3 a=blue.lerp(handPoint,u*.88);
                Vec3 d=red.lerp(handPoint,u*.88);
                Vec3 bend=handPoint.add(up.scale(.18*Math.sin(t*.04+i)));
                segment(b,m,a,bend,.018,.18f,.52f,1f,.44f*sourceAlpha);
                segment(b,m,bend,d,.018,1f,.18f,.25f,.44f*sourceAlpha);
            }
        }
        // As the source energies meet, one violet-white forming core replaces them in place.
        if(merge>.02f){
            Vec3 core=handPoint.add(f.scale(.10));
            sphere(b,m,core,.50*merge,.34f,.07f,.82f,.34f*merge,24,32);
            sphere(b,m,core,.31*merge,.68f,.56f,1f,.76f*merge,22,30);
            sphere(b,m,core,.16*merge,.98f,.96f,1f,.98f*merge,18,24);
        }
        // Blue and red plasma ribbons spiral inward on separate helical paths before collapsing into violet.
        for(int polarity=0;polarity<2;polarity++){
            Vec3 source=polarity==0?blue:red;
            int ribbonCount=detail(3,4,5);
            for(int ribbon=0;ribbon<ribbonCount;ribbon++){
                Vec3 previous=source;
                int ribbonSteps=detail(20,30,40);
                for(int step=1;step<=ribbonSteps;step++){
                    double u=step/(double)ribbonSteps;
                    double phase=t*.065+u*Math.PI*5.0+ribbon*Math.PI*2.0/ribbonCount+polarity*Math.PI;
                    double ribbonRadius=(.10+.58*(1.0-u))*(1.0-.55*merge);
                    Vec3 centre=source.lerp(handPoint,u);
                    Vec3 next=centre.add(right.scale(Math.cos(phase)*ribbonRadius))
                            .add(up.scale(Math.sin(phase)*ribbonRadius*.66))
                            .add(f.scale(.10*Math.sin(phase*1.7)*u));
                    if(polarity==0) segment(b,m,previous,next,.024,.13f,.56f,1f,.76f*sourceAlpha);
                    else segment(b,m,previous,next,.024,1f,.16f,.22f,.74f*sourceAlpha);
                    previous=next;
                }
            }
        }
        // Sparse forked arcs keep the charge alive without enclosing the player in geometry.
        int arcCount=detail(5,7,9);
        for(int i=0;i<arcCount;i++){
            double q=t*.021+i*Math.PI*2.0/arcCount;
            Vec3 a=handPoint.add(right.scale(Math.cos(q)*.66)).add(up.scale(.30*Math.sin(q*1.7)));
            Vec3 d=handPoint.add(right.scale(Math.cos(q+.78)*.98)).add(f.scale(.22*Math.sin(q))).add(up.scale(.32*Math.cos(q*1.4)));
            arc(b,m,a,d,up,.014,.72f,.58f,1f,.38f*(1f-.35f*merge));
        }
    }
    private static void singularity(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 up,Vec3 f){
        float pulse=1f+.055f*(float)Math.sin(t*.16f);
        Vec3 c=new Vec3(0,1.48,0).add(f.scale(1.92));
        // Purple-white density core. Its centre stays beyond the player's collision box.
        sphere(b,m,c,1.02*pulse,.13f,.012f,.43f,.24f,28,36);
        sphere(b,m,c,.78*pulse,.30f,.055f,.72f,.48f,26,34);
        sphere(b,m,c,.54*pulse,.52f,.24f,.94f,.74f,24,32);
        sphere(b,m,c,.32*pulse,.80f,.72f,1f,.98f,22,30);
        sphere(b,m,c,.145*pulse,1f,.99f,1f,1f,18,24);
        int arcs=detail(8,12,18);
        for(int i=0;i<arcs;i++){
            double q=t*.031+i*Math.PI*2.0/arcs;
            Vec3 a=c.add(right.scale(Math.cos(q)*.58)).add(f.scale(Math.sin(q)*.38)).add(up.scale(.22*Math.sin(q*1.9)));
            Vec3 d=c.add(right.scale(Math.cos(q+.72)*1.05)).add(f.scale(Math.sin(q+.72)*.64)).add(up.scale(.38*Math.cos(q*1.3)));
            arc(b,m,a,d,up,.018,.70f,.46f,1f,.66f);
        }
        // Three true 3D toroidal energy shells intersect through the core, rather than flat orbit lines.
        torus(b,m,c,1.12F,.035F,f,.72F,.42F,1.0F,.62F);
        torus(b,m,c,.86F,.026F,right,.34F,.62F,1.0F,.52F);
        torus(b,m,c,.72F,.022F,up,.88F,.45F,1.0F,.48F);
        // Short fragments are pulled into the core, not spun around it.
        int fragments=detail(7,10,14);
        for(int i=0;i<fragments;i++){
            double q=i*Math.PI*2.0/fragments+t*.008;
            Vec3 from=c.add(right.scale(Math.cos(q)*1.2)).add(f.scale(Math.sin(q)*.88));
            Vec3 to=c.add(right.scale(Math.cos(q+.18)*.52)).add(f.scale(Math.sin(q+.18)*.42));
            segment(b,m,from,to,.026,.76f,.62f,1f,.62f);
        }
    }
    private static void projection(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 up,Vec3 f){
        Vec3 start=new Vec3(0,1.48,0).add(f.scale(1.82));
        float grow=smooth(t/34f);
        double length=3+63*grow;
        float beamPulse=1.0f+.045f*(float)Math.sin(t*.22f);
        // A compact, tapered 3D body: the bright core stays readable and the violet sheath
        // never balloons into a screen-filling wake behind the projectile.
        taperedTube(b,m,start,f,length,.14,2.25*beamPulse,.32f,.045f,.82f,.25f);
        taperedTube(b,m,start,f,length*.997,.18,1.78*beamPulse,.18f,.025f,.68f,.19f);
        taperedTube(b,m,start,f,length*.989,.035,.54*beamPulse,.86f,.91f,1f,.88f);
        taperedTube(b,m,start,f,length*.98,.30,2.05*beamPulse,.42f,.14f,1f,.14f);

        // Two restrained displaced skins preserve a volumetric edge without overwhelming
        // the core or making the trail several times wider than the projectile itself.
        drawWarpedBeamSkin(b,m,start,f,right,up,length,.92D,2.08D,t,.58F,.24F,1.0F,.14F*grow);
        drawWarpedBeamSkin(b,m,start,f,right,up,length,.62D,1.54D,-t*1.13F,.80F,.56F,1.0F,.16F*grow);

        // A dense 3D destructive core rides the exact same advancing front as the
        // server collision sweep. It stops at the terminal point instead of looping.
        double travel=Math.min(length,3.0D+63.0D*grow);
        Vec3 travellingFront=start.add(f.scale(travel));
        float frontPulse=1.0F+.045F*(float)Math.sin(t*.24F);
        sphere(b,m,travellingFront,2.42D*frontPulse,.24f,.035f,.66f,.18f*grow,28,36);
        sphere(b,m,travellingFront,1.96D*frontPulse,.48f,.15f,.88f,.28f*grow,26,34);
        sphere(b,m,travellingFront,1.42D*frontPulse,.72f,.54f,1f,.43f*grow,24,32);
        sphere(b,m,travellingFront,.82D*frontPulse,.91f,.88f,1f,.72f*grow,22,30);
        sphere(b,m,travellingFront,.38D*frontPulse,1f,.99f,1f,.92f*grow,18,26);
        torus(b,m,travellingFront,2.48F,.060F,f,.52F,.23F,1F,.48F*grow);
        torus(b,m,travellingFront,1.88F,.045F,right,.76F,.52F,1F,.42F*grow);
        torus(b,m,travellingFront,1.34F,.035F,up,.94F,.80F,1F,.50F*grow);
        int frontArcs=detail(5,8,11);
        for(int arcIndex=0;arcIndex<frontArcs;arcIndex++){
            double a0=arcIndex*Math.PI*2.0D/frontArcs+t*.055D;
            double a1=a0+.68D;
            Vec3 a=travellingFront.add(right.scale(Math.cos(a0)*2.10D)).add(up.scale(Math.sin(a0)*2.10D));
            Vec3 d=travellingFront.add(right.scale(Math.cos(a1)*2.72D)).add(up.scale(Math.sin(a1)*2.72D));
            segment(b,m,a,d,.034D,.78F,.56F,1F,.58F*grow);
        }

        // Curved plasma streamers twist around the beam's length on both sides.
        int streamerSegments = detail(40,64,88);
        for(int side=-1;side<=1;side+=2){
            Vec3 prev=start.add(right.scale(side*.35));
            for(int i=1;i<=streamerSegments;i++){
                double u=i/(double)streamerSegments;
                double wave=Math.sin(u*18+t*.11+side)*(.10+u*.20);
                Vec3 next=start.add(f.scale(length*u))
                        .add(right.scale(side*(.18+wave)))
                        .add(up.scale(Math.cos(u*16+t*.09+side)*(.10+u*.15)));
                segment(b,m,prev,next,.032,.58f,.24f,1f,.48f);prev=next;
            }
        }
        // Four counter-rotating filaments add a layered, braided 3D silhouette.
        int strandCount = detail(3,5,7);
        int strandSegments = detail(40,64,88);
        for(int strand=0;strand<strandCount;strand++){
            Vec3 prev=start.add(right.scale(.24));
            for(int i=1;i<=strandSegments;i++){
                double u=i/(double)strandSegments,q=u*Math.PI*15+t*.082+strand*Math.PI*2/strandCount;
                double radius=.18+.08*Math.sin(u*8+t*.05);
                Vec3 next=start.add(f.scale(length*u))
                        .add(right.scale(Math.cos(q)*radius))
                        .add(up.scale(Math.sin(q)*radius));
                segment(b,m,prev,next,.026,.74f,.46f,1f,.48f);prev=next;
            }
        }
        // A translucent, twisted outer sheath adds volume around the bright core instead of leaving a bare tube.
        for (int shell=0; shell<detail(1,2,3); shell++) {
            double shellRadius = 1.18D + shell*.26D;
            double phase = t*.028D + shell*Math.PI*.66D;
            Vec3 previous = start.add(right.scale(shellRadius));
            int shellSteps=detail(50,80,105);
            for (int step=1; step<=shellSteps; step++) {
                double u=step/(double)shellSteps;
                double angle=phase + u*Math.PI*18.0D;
                double wobble=.18D*Math.sin(u*31.0D-t*.11D+shell);
                Vec3 next=start.add(f.scale(length*u))
                        .add(right.scale(Math.cos(angle)*(shellRadius+wobble)))
                        .add(up.scale(Math.sin(angle)*(shellRadius+wobble)));
                segment(b,m,previous,next,.022D,.35F+.12F*shell,.16F,.98F,.16F*grow);
                previous=next;
            }
        }

        // Paired white-violet compression filaments pulse along the beam axis.
        for (int filament=0;filament<detail(3,5,7);filament++) {
            double a=filament*Math.PI*2.0D/detail(3,5,7)+t*.019D;
            Vec3 previous=start.add(right.scale(Math.cos(a)*.12D)).add(up.scale(Math.sin(a)*.12D));
            int filamentSteps=detail(28,40,52);
            for (int step=1;step<=filamentSteps;step++) {
                double u=step/(double)filamentSteps;
                double twist=a+u*Math.PI*4.0D;
                double r=.11D+.045D*Math.sin(u*9.0D+t*.06D);
                Vec3 next=start.add(f.scale(length*u))
                        .add(right.scale(Math.cos(twist)*r)).add(up.scale(Math.sin(twist)*r));
                segment(b,m,previous,next,.018D,.86F,.76F,1.0F,.62F*grow);
                previous=next;
            }
        }

        // Broken spatial-shear crescents bend around the beam at staggered depths.
        int shearBands = detail(5,8,12);
        for (int band=0; band<shearBands; band++) {
            double u=(band+1.0)/(shearBands+1.0);
            Vec3 center=start.add(f.scale(length*u));
            double phase=t*.035+band*1.71;
            for (int arcPart=0; arcPart<3; arcPart++) {
                double a0=phase+arcPart*2.094;
                double a1=a0+.72;
                Vec3 a=center.add(right.scale(Math.cos(a0)*(.78+u*.55)))
                        .add(up.scale(Math.sin(a0)*(.78+u*.55)));
                Vec3 d=center.add(right.scale(Math.cos(a1)*(.78+u*.55)))
                        .add(up.scale(Math.sin(a1)*(.78+u*.55)));
                    segment(b,m,a,d,.020,.62f,.34f,1f,.30f);
            }
        }
        // Small side arcs flicker out from the outer shell without using vanilla particles.
        for(int bolt=0;bolt<detail(6,9,12);bolt++){
            double u=.055+bolt*.067;
            double q=t*.075+bolt*2.31;
            Vec3 base=start.add(f.scale(length*u)).add(right.scale(Math.cos(q)*.96)).add(up.scale(Math.sin(q)*.96));
            Vec3 tip=base.add(right.scale(Math.cos(q+1.1)*(.28+.12*Math.sin(t*.12+bolt))))
                    .add(up.scale(.22*Math.sin(t*.16+bolt*1.7))).add(f.scale(.10*Math.cos(q)));
            segment(b,m,base,tip,.022,.66f,.42f,1f,.46f);
        }

        Vec3 end=start.add(f.scale(length));
        float impactAge=t-34.0f;
        float impactIn=smooth(impactAge/7.0f);
        float impactFade=1.0f-smooth((impactAge-10.0f)/44.0f);
        float impactPulse=1.0f+.16f*(float)Math.sin(t*.20f);
        // The terminal corona blooms when the visible beam front reaches its full 66-block range.
        sphere(b,m,end,.68*impactPulse,.62f,.32f,1f,.58f*impactIn,20,26);
        sphere(b,m,end,.30*impactPulse,.92f,.90f,1f,.88f*impactIn,18,22);
        if(impactAge>=0){
            double radius=.78+Math.max(0,impactAge)*.27;
            // The impact bloom has three intersecting volumetric shock shells, not one flat ring.
            sphere(b,m,end,Math.min(8.5,radius*.56),.30f,.075f,.82f,.17f*impactFade,28,36);
            sphere(b,m,end,Math.min(5.5,radius*.37),.70f,.48f,1f,.22f*impactFade,24,32);
            torus(b,m,end,(float)Math.min(8.0,radius),.070F,f,.68F,.35F,1.0F,.56F*impactFade);
            torus(b,m,end,(float)Math.min(6.0,radius*.82),.052F,right,.42F,.62F,1.0F,.42F*impactFade);
            torus(b,m,end,(float)Math.min(5.4,radius*.74),.045F,up,.91F,.55F,1.0F,.38F*impactFade);
            // Twenty asymmetrical fracture lances make the impact read as a spatial rupture.
            if(impactAge<42){
                for(int spoke=0;spoke<detail(8,12,16);spoke++){
                    double q=spoke*Math.PI*2.0/detail(8,12,16)+impactAge*.014;
                    Vec3 radial=right.scale(Math.cos(q)).add(up.scale(Math.sin(q))).normalize();
                    double reach=1.6+impactAge*.17+Math.sin(spoke*1.9)*.38;
                    Vec3 a=end.add(radial.scale(.22));
                    Vec3 elbow=end.add(radial.scale(reach*.58)).add(f.scale(.18*Math.sin(q*3+t*.07)));
                    Vec3 d=end.add(radial.scale(reach)).add(f.scale(.32*Math.cos(q*2.0+t*.05)));
                    segment(b,m,a,elbow,.060,.92f,.72f,1f,.80f*impactFade);
                    segment(b,m,elbow,d,.038,.62f,.35f,1f,.64f*impactFade);
                }
            }
            // A final pale inner shell contracts into the hit point while the violet perimeter fades.
            float collapse=smooth((impactAge-22.0F)/18.0F);
            if(collapse>0.0F){
                sphere(b,m,end,.42*(1.0-collapse*.45),.84f,.72f,1f,.34f*impactFade,18,24);
                torus(b,m,end,(float)(4.0+collapse*5.5),.040F,f,.88F,.73F,1.0F,.38F*impactFade);
            }
        }
    }

    private static void afterimage(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 up,Vec3 f){
        float fade=1f-smooth(t/140f);
        Vec3 impact=new Vec3(0,1.48,0).add(f.scale(67.82));
        sphere(b,m,impact,.58,.38f,.16f,.92f,.22f*fade,24,32);
        sphere(b,m,impact,.26,.90f,.82f,1f,.34f*fade,20,28);
        int rays=detail(8,12,18);
        for(int i=0;i<rays;i++){
            double q=i*Math.PI*2.0/rays+t*.004;
            Vec3 radial=right.scale(Math.cos(q)).add(up.scale(.35*Math.sin(q*1.4))).add(f.scale(Math.sin(q))).normalize();
            Vec3 a=impact.add(radial.scale(.30));
            Vec3 d=impact.add(radial.scale(1.4+Math.min(3.2,t*.035)));
            segment(b,m,a,d,.025,.72f,.54f,1f,.42f*fade);
        }
        torus(b,m,impact,2.35F,.046F,up,.62F,.38F,1F,.34F*fade);
        torus(b,m,impact,1.62F,.038F,f,.88F,.62F,1F,.28F*fade);
        torus(b,m,impact,1.10F,.032F,right,.52F,.32F,1F,.24F*fade);
        int beadCount=detail(8,14,20);
        for(int i=0;i<beadCount;i++){
            double u=i/(double)Math.max(1,beadCount-1);
            double drift=(t*.045+i*.73)%2.8;
            Vec3 bead=new Vec3(0,1.48,0).add(f.scale(49*(1-u)+1.82-drift))
                    .add(right.scale(Math.sin(t*.035+i*1.7)*(.25+u*.45)))
                    .add(up.scale(Math.cos(t*.04+i*2.1)*(.18+u*.32)));
            sphere(b,m,bead,.045+.035*(1-u),.48f,.35f,1f,.42f*fade,7,9);
        }
        Vec3 handPoint=new Vec3(0,1.48,0).add(f.scale(1.82));
        sphere(b,m,handPoint,.22,.52f,.30f,1f,.16f*fade,12,16);
    }
    /** Dense, animated 3D ribbon shell with a distorted cross-section around the beam axis. */
    private static void drawWarpedBeamSkin(BufferBuilder b, Matrix4f m, Vec3 start, Vec3 forward,
                                           Vec3 right, Vec3 up, double length, double startRadius,
                                           double endRadius, float time, float red, float green,
                                           float blue, float alpha) {
        final int sections=detail(40,64,96), sides=detail(16,22,28);
        for(int section=0; section<sections; section++) {
            double u0=section/(double)sections, u1=(section+1)/(double)sections;
            double taper0=startRadius+(endRadius-startRadius)*smooth((float)u0);
            double taper1=startRadius+(endRadius-startRadius)*smooth((float)u1);
            for(int side=0; side<sides; side++) {
                double a0=2.0D*Math.PI*side/sides, a1=2.0D*Math.PI*(side+1)/sides;
                Vec3 p00=warpedBeamPoint(start,forward,right,up,length,u0,a0,taper0,time);
                Vec3 p01=warpedBeamPoint(start,forward,right,up,length,u0,a1,taper0,time);
                Vec3 p10=warpedBeamPoint(start,forward,right,up,length,u1,a0,taper1,time);
                Vec3 p11=warpedBeamPoint(start,forward,right,up,length,u1,a1,taper1,time);
                float shimmer=(float)(.82D+.18D*Math.sin(a0*7.0D+u0*29.0D-time*.14D));
                float edge=(float)(.80D+.20D*Math.cos(a0*5.0D-u0*17.0D+time*.09D));
                tri(b,m,p00,p10,p11,red*shimmer,green*shimmer,blue,alpha*edge);
                tri(b,m,p00,p11,p01,red*edge,green*edge,blue,alpha*shimmer);
            }
        }
    }

    private static Vec3 warpedBeamPoint(Vec3 start,Vec3 forward,Vec3 right,Vec3 up,
                                        double length,double u,double angle,double radius,float time) {
        double ripple=1.0D+.085D*Math.sin(angle*7.0D+u*31.0D+time*.12D)
                +.045D*Math.sin(angle*13.0D-u*19.0D-time*.17D);
        double r=radius*ripple;
        double drift=.16D*Math.sin(u*22.0D+time*.08D);
        Vec3 center=start.add(forward.scale(length*u)).add(right.scale(drift));
        return center.add(right.scale(Math.cos(angle)*r)).add(up.scale(Math.sin(angle)*r));
    }

    private static void sphere(BufferBuilder b,Matrix4f m,Vec3 c,double r,float cr,float cg,float cb,float alpha,int rings,int sides){
        double meshScale = quality() == 0 ? 0.58D : quality() == 2 ? 1.0D : 0.76D;
        rings = Math.max(7, (int)Math.round(rings * meshScale));
        sides = Math.max(10, (int)Math.round(sides * meshScale));
        for(int y=0;y<rings;y++){double p0=-Math.PI/2+Math.PI*y/rings,p1=-Math.PI/2+Math.PI*(y+1)/rings;
            for(int x=0;x<sides;x++){double q0=2*Math.PI*x/sides,q1=2*Math.PI*(x+1)/sides;
                Vec3 a=sp(c,r,p0,q0),bb=sp(c,r,p1,q0),cc=sp(c,r,p1,q1),d=sp(c,r,p0,q1);
                tri(b,m,a,bb,cc,cr,cg,cb,alpha);tri(b,m,a,cc,d,cr,cg,cb,alpha);
            }}
    }
    private static Vec3 sp(Vec3 c,double r,double p,double q){return c.add(r*Math.cos(p)*Math.cos(q),r*Math.sin(p),r*Math.cos(p)*Math.sin(q));}
    private static void torus(BufferBuilder b,Matrix4f m,Vec3 c,float major,float minor,Vec3 normal,float r,float g,float blue,float alpha){
        Vec3 n=normal.normalize(),u=Math.abs(n.y)<.9?new Vec3(0,1,0).cross(n).normalize():new Vec3(1,0,0);Vec3 v=n.cross(u).normalize();int seg=detail(36,60,88),side=detail(8,10,12);
        for(int i=0;i<seg;i++)for(int j=0;j<side;j++){
            Vec3 a=tor(c,u,v,major,minor,i,j,seg,side),bb=tor(c,u,v,major,minor,i+1,j,seg,side),cc=tor(c,u,v,major,minor,i+1,j+1,seg,side),d=tor(c,u,v,major,minor,i,j+1,seg,side);
            tri(b,m,a,bb,cc,r,g,blue,alpha);tri(b,m,a,cc,d,r,g,blue,alpha);
        }
    }
    private static Vec3 tor(Vec3 c,Vec3 u,Vec3 v,float major,float minor,int i,int j,int seg,int side){double a=2*Math.PI*i/seg,z=2*Math.PI*j/side;return c.add(u.scale((major+minor*Math.cos(z))*Math.cos(a))).add(v.scale((major+minor*Math.cos(z))*Math.sin(a))).add(u.cross(v).scale(minor*Math.sin(z)));}
    private static void taperedTube(BufferBuilder b,Matrix4f m,Vec3 start,Vec3 direction,double length,
                                   double startRadius,double endRadius,float r,float g,float blue,float alpha){
        Vec3 f=direction.normalize(),u=new Vec3(0,1,0).cross(f);
        if(u.lengthSqr()<1e-5)u=new Vec3(1,0,0);
        u=u.normalize();Vec3 v=f.cross(u).normalize();
        final int sections=detail(12,18,24),sides=detail(12,18,24);
        for(int i=0;i<sections;i++){
            double t0=i/(double)sections,t1=(i+1)/(double)sections;
            double radius0=startRadius+(endRadius-startRadius)*smooth((float)t0);
            double radius1=startRadius+(endRadius-startRadius)*smooth((float)t1);
            Vec3 c0=start.add(f.scale(length*t0)),c1=start.add(f.scale(length*t1));
            for(int j=0;j<sides;j++){
                double a0=2*Math.PI*j/sides,a1=2*Math.PI*(j+1)/sides;
                Vec3 p0=c0.add(u.scale(Math.cos(a0)*radius0)).add(v.scale(Math.sin(a0)*radius0));
                Vec3 p1=c0.add(u.scale(Math.cos(a1)*radius0)).add(v.scale(Math.sin(a1)*radius0));
                Vec3 q0=c1.add(u.scale(Math.cos(a0)*radius1)).add(v.scale(Math.sin(a0)*radius1));
                Vec3 q1=c1.add(u.scale(Math.cos(a1)*radius1)).add(v.scale(Math.sin(a1)*radius1));
                tri(b,m,p0,q0,q1,r,g,blue,alpha);tri(b,m,p0,q1,p1,r,g,blue,alpha);
            }
        }
    }
    private static void arc(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 d,Vec3 up,double width,float r,float g,float blue,float alpha){
        Vec3 prev=a;int arcSteps=detail(8,14,24);for(int i=1;i<=arcSteps;i++){double u=i/(double)arcSteps;Vec3 p=a.lerp(d,u).add(up.scale(Math.sin(u*Math.PI)*.28));segment(b,m,prev,p,width,r,g,blue,alpha);prev=p;}
    }
    private static void segment(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 c,double w,float r,float g,float blue,float alpha){Vec3 d=c.subtract(a);if(d.lengthSqr()<1e-8)return;Vec3 side=d.cross(new Vec3(0,1,0));if(side.lengthSqr()<1e-6)side=d.cross(new Vec3(1,0,0));side=side.normalize().scale(w);tri(b,m,a.add(side),a.subtract(side),c.add(side),r,g,blue,alpha);tri(b,m,a.subtract(side),c.subtract(side),c.add(side),r,g,blue,alpha);}
    private static void tri(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 c,Vec3 d,float r,float g,float blue,float alpha){vertex(b,m,a,r,g,blue,alpha);vertex(b,m,c,r,g,blue,alpha);vertex(b,m,d,r,g,blue,alpha);}
    private static void vertex(BufferBuilder b,Matrix4f m,Vec3 p,float r,float g,float blue,float a){b.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(r,g,blue,a).endVertex();}
    private static float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    private HollowPurpleRenderer(){}
}
